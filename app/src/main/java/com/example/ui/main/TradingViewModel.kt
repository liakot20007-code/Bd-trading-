package com.example.ui.main

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ContactSettings
import com.example.data.GoldMarketRepository
import com.example.data.GoldMarketState
import com.example.data.MarketTimeframe
import com.example.data.TradeDirection
import com.example.data.TradeRecord
import com.example.data.TradeStatus
import com.example.data.TradingRepository
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.unwrapFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TradingViewModel(
    private val repository: TradingRepository,
    private val marketRepository: GoldMarketRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedTimeframe = MutableStateFlow(MarketTimeframe.M1)
    val selectedTimeframe: StateFlow<MarketTimeframe> = _selectedTimeframe.asStateFlow()

    private val _isRegistering = MutableStateFlow(false)
    val isRegistering: StateFlow<Boolean> = _isRegistering.asStateFlow()

    private val _registrationError = MutableStateFlow<String?>(null)
    val registrationError: StateFlow<String?> = _registrationError.asStateFlow()

    private val _isPlacingTrade = MutableStateFlow(false)
    val isPlacingTrade: StateFlow<Boolean> = _isPlacingTrade.asStateFlow()

    private val _nowMs = MutableStateFlow(System.currentTimeMillis())
    val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    val userState: StateFlow<UiState<UserAccount?>> = repository.observeUserProfile(currentUserId)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .catch { error ->
            val root = error.unwrapFirestoreException()
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val tradesState: StateFlow<UiState<List<TradeRecord>>> = repository.observeUserTrades(currentUserId)
        .map<List<TradeRecord>, UiState<List<TradeRecord>>> { UiState.Success(it) }
        .catch { error ->
            val root = error.unwrapFirestoreException()
            Log.w(TAG, "Error observing trades", root)
            emit(UiState.Error(root.message ?: "Failed to load trading history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val contactSettings: StateFlow<ContactSettings> = repository.observeContactSettings()
        .catch { emit(ContactSettings()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ContactSettings()
        )

    val marketState: StateFlow<GoldMarketState> = _selectedTimeframe
        .flatMapLatest { tf -> marketRepository.observeGoldMarket(tf) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = GoldMarketState()
        )

    private val settlingIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            while (true) {
                val currentMs = System.currentTimeMillis()
                _nowMs.value = currentMs
                autoSettleExpiredTrades(currentMs)
                delay(1_000L)
            }
        }
    }

    fun selectTimeframe(timeframe: MarketTimeframe) {
        _selectedTimeframe.value = timeframe
    }

    fun notify(message: String) {
        _toastMessage.tryEmit(message)
    }

    fun completeRegistration(fullName: String, email: String) {
        if (_isRegistering.value) return
        _isRegistering.value = true
        _registrationError.value = null
        viewModelScope.launch {
            repository.registerUser(fullName, email)
                .onSuccess {
                    _toastMessage.tryEmit("Welcome! Your User ID is #${it.userNumber}")
                }
                .onFailure { err ->
                    _registrationError.value = err.message ?: "Unable to create account."
                }
            _isRegistering.value = false
        }
    }

    fun updateDisplayName(newName: String) {
        viewModelScope.launch {
            repository.updateUserName(currentUserId, newName)
                .onSuccess { _toastMessage.tryEmit("Profile name updated.") }
                .onFailure { err -> _toastMessage.tryEmit(err.message ?: "Update failed.") }
        }
    }

    fun placeTrade(direction: TradeDirection, amount: Double, durationSeconds: Long) {
        val user = (userState.value as? UiState.Success)?.data
        if (user == null) {
            _toastMessage.tryEmit("Account not ready yet.")
            return
        }
        if (!user.activeAccount) {
            _toastMessage.tryEmit("Your account is suspended. Contact support.")
            return
        }
        if (amount < 10.0) {
            _toastMessage.tryEmit("Minimum trade amount is ৳10.00.")
            return
        }
        if (amount > 100000.0) {
            _toastMessage.tryEmit("Maximum trade amount is ৳100,000.00.")
            return
        }
        if (user.balance < amount) {
            _toastMessage.tryEmit("Insufficient balance. Contact support to add practice funds.")
            return
        }
        val entryPrice = marketState.value.displayPrice
        if (entryPrice <= 0.0) {
            _toastMessage.tryEmit("Waiting for live XAUUSD price. Try again in a moment.")
            return
        }
        if (_isPlacingTrade.value) return

        _isPlacingTrade.value = true
        viewModelScope.launch {
            repository.openTrade(
                user = user,
                direction = direction,
                amount = amount,
                durationSeconds = durationSeconds,
                entryPrice = entryPrice
            ).onSuccess {
                _toastMessage.tryEmit("${direction.name} order opened at $${"%.2f".format(entryPrice)}")
            }.onFailure { err ->
                _toastMessage.tryEmit(err.message ?: "Order rejected.")
            }
            _isPlacingTrade.value = false
        }
    }

    private fun autoSettleExpiredTrades(currentMs: Long) {
        val trades = (tradesState.value as? UiState.Success)?.data ?: return
        val livePrice = marketState.value.displayPrice
        if (livePrice <= 0.0) return

        val expired = trades.filter {
            it.tradeStatus == TradeStatus.OPEN &&
                it.expiresAtMs in 1..currentMs &&
                it.id.isNotBlank() &&
                !settlingIds.contains(it.id)
        }
        if (expired.isEmpty()) return

        expired.forEach { trade ->
            settlingIds.add(trade.id)
            viewModelScope.launch {
                try {
                    repository.settleTrade(trade, livePrice)
                        .onSuccess { status ->
                            when (status) {
                                TradeStatus.WON -> {
                                    val payout = trade.amount * (1.0 + trade.payoutRate)
                                    _toastMessage.tryEmit("Trade WON! +৳${"%.2f".format(payout)}")
                                }
                                TradeStatus.LOST -> _toastMessage.tryEmit("Trade closed: LOST")
                                TradeStatus.DRAW -> _toastMessage.tryEmit("Trade closed: DRAW (stake refunded)")
                                else -> Unit
                            }
                        }
                } catch (e: CancellationException) {
                    throw e
                } finally {
                    settlingIds.remove(trade.id)
                }
            }
        }
    }

    private companion object {
        const val TAG = "TradingVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
