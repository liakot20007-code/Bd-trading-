package com.example.ui.admin

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminActivityLog
import com.example.data.ContactSettings
import com.example.data.TradeRecord
import com.example.data.TradingRepository
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.unwrapFirestoreException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch

sealed interface AdminAuthStatus {
    data object Checking : AdminAuthStatus
    data object Authorized : AdminAuthStatus
    data class Denied(val reason: String) : AdminAuthStatus
}

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val repository: TradingRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _authStatus = MutableStateFlow<AdminAuthStatus>(AdminAuthStatus.Checking)
    val authStatus: StateFlow<AdminAuthStatus> = _authStatus.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val authorizedTrigger = _authStatus.map { it is AdminAuthStatus.Authorized }

    val usersState: StateFlow<UiState<List<UserAccount>>> = authorizedTrigger
        .flatMapLatest { ok ->
            if (!ok) emptyFlow()
            else repository.observeAllUsers()
                .map<List<UserAccount>, UiState<List<UserAccount>>> { UiState.Success(it) }
                .catch { error ->
                    val root = error.unwrapFirestoreException()
                    Log.w(TAG, "Admin users list failed", root)
                    emit(UiState.Error(root.message ?: "Permission denied"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val tradesState: StateFlow<UiState<List<TradeRecord>>> = authorizedTrigger
        .flatMapLatest { ok ->
            if (!ok) emptyFlow()
            else repository.observeAllTrades()
                .map<List<TradeRecord>, UiState<List<TradeRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val root = error.unwrapFirestoreException()
                    Log.w(TAG, "Admin trades list failed", root)
                    emit(UiState.Error(root.message ?: "Permission denied"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val logsState: StateFlow<UiState<List<AdminActivityLog>>> = authorizedTrigger
        .flatMapLatest { ok ->
            if (!ok) emptyFlow()
            else repository.observeAdminLogs()
                .map<List<AdminActivityLog>, UiState<List<AdminActivityLog>>> { UiState.Success(it) }
                .catch { error ->
                    val root = error.unwrapFirestoreException()
                    Log.w(TAG, "Admin logs list failed", root)
                    emit(UiState.Error(root.message ?: "Permission denied"))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val contactSettings: StateFlow<ContactSettings> = authorizedTrigger
        .flatMapLatest { ok ->
            if (!ok) emptyFlow()
            else repository.observeContactSettings().catch { emit(ContactSettings()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ContactSettings())

    init {
        verifyAccess()
    }

    fun verifyAccess() {
        _authStatus.value = AdminAuthStatus.Checking
        viewModelScope.launch {
            repository.verifyAdminAccess()
                .onSuccess { isAdmin ->
                    _authStatus.value = if (isAdmin) {
                        AdminAuthStatus.Authorized
                    } else {
                        AdminAuthStatus.Denied("Access denied. This account does not have administrator permissions.")
                    }
                }
                .onFailure { err ->
                    _authStatus.value = AdminAuthStatus.Denied(
                        err.message ?: "Unable to verify administrator role."
                    )
                }
        }
    }

    fun adjustBalance(target: UserAccount, isCredit: Boolean, amount: Double, note: String) {
        if (_authStatus.value !is AdminAuthStatus.Authorized || _isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            repository.adjustUserBalance(target, isCredit, amount, note)
                .onSuccess { newBal ->
                    _toastMessage.tryEmit("Updated #${target.userNumber} balance to ৳${"%.2f".format(newBal)}")
                }
                .onFailure { err ->
                    _toastMessage.tryEmit(err.message ?: "Balance update rejected.")
                }
            _isBusy.value = false
        }
    }

    fun toggleUserSuspension(target: UserAccount) {
        if (_authStatus.value !is AdminAuthStatus.Authorized || _isBusy.value) return
        val shouldSuspend = target.activeAccount
        _isBusy.value = true
        viewModelScope.launch {
            repository.setUserSuspended(target, shouldSuspend)
                .onSuccess {
                    _toastMessage.tryEmit(
                        if (shouldSuspend) "Suspended user #${target.userNumber}"
                        else "Reactivated user #${target.userNumber}"
                    )
                }
                .onFailure { err ->
                    _toastMessage.tryEmit(err.message ?: "Status update failed.")
                }
            _isBusy.value = false
        }
    }

    fun saveTelegramSettings(handle: String, supportHours: String) {
        if (_authStatus.value !is AdminAuthStatus.Authorized || _isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            repository.updateContactSettings(handle, supportHours)
                .onSuccess { saved ->
                    _toastMessage.tryEmit("Saved Telegram contact ${saved.telegramHandle}")
                }
                .onFailure { err ->
                    _toastMessage.tryEmit(err.message ?: "Unable to save Telegram settings.")
                }
            _isBusy.value = false
        }
    }

    private companion object {
        const val TAG = "AdminVM"
    }
}
