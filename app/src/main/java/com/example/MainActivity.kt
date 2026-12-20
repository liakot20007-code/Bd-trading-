package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GoldMarketRepository
import com.example.data.TradingRepository
import com.example.data.UiState
import com.example.data.signOutWithCleanup
import com.example.ui.admin.AdminDeepLink
import com.example.ui.admin.AdminPanelScreen
import com.example.ui.admin.AdminViewModel
import com.example.ui.admin.PrivateAdminAuthGate
import com.example.ui.auth.AuthScreen
import com.example.ui.main.MainTradingScaffold
import com.example.ui.main.TradingViewModel
import com.example.ui.theme.BDTradingTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {

    private var openAdminRoute by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color(0xFF0B0E14).toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color(0xFF131823).toArgb())
        )
        val launchedFromDeepLink = consumeAdminDeepLink(intent)
        openAdminRoute = launchedFromDeepLink ||
            (savedInstanceState?.getBoolean(STATE_OPEN_ADMIN_ROUTE, false) == true)

        setContent {
            BDTradingTheme {
                AppRoot(
                    isAdminRoute = openAdminRoute,
                    onExitAdminRoute = { openAdminRoute = false }
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_OPEN_ADMIN_ROUTE, openAdminRoute)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (consumeAdminDeepLink(intent)) {
            openAdminRoute = true
        }
    }

    private fun consumeAdminDeepLink(intent: Intent?): Boolean {
        val matched = AdminDeepLink.isAdminDeepLink(intent)
        if (matched) {
            setIntent(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_MAIN))
        }
        return matched
    }

    private companion object {
        const val STATE_OPEN_ADMIN_ROUTE = "state_open_admin_route"
    }
}

@Composable
private fun AppRoot(
    isAdminRoute: Boolean,
    onExitAdminRoute: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var pendingFullName by remember { mutableStateOf("") }
    var pendingEmail by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val performSignOut: () -> Unit = {
        pendingFullName = ""
        pendingEmail = ""
        signOutWithCleanup(credentialManager = credentialManager, scope = scope)
    }

    if (isAdminRoute) {
        val user = currentUser
        if (user == null) {
            PrivateAdminAuthGate(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onExitToPublic = onExitAdminRoute
            )
        } else {
            val uid = user.uid
            key("admin_$uid") {
                val adminViewModel: AdminViewModel = viewModel(
                    key = "admin_$uid",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val db = FirebaseFirestore.getInstance(
                                app.getString(R.string.firestore_database_id)
                            )
                            AdminViewModel(
                                repository = TradingRepository(db),
                                currentUserId = uid
                            )
                        }
                    }
                )
                AdminPanelScreen(
                    viewModel = adminViewModel,
                    onSignOut = performSignOut,
                    onExitToPublic = onExitAdminRoute
                )
            }
        }
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onLoginSuccess = {
                pendingFullName = ""
                pendingEmail = ""
                currentUser = Firebase.auth.currentUser
            },
            onRegistrationStarted = { fullName, email ->
                pendingFullName = fullName
                pendingEmail = email
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            val tradingViewModel: TradingViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(
                            app.getString(R.string.firestore_database_id)
                        )
                        TradingViewModel(
                            repository = TradingRepository(db),
                            marketRepository = GoldMarketRepository(),
                            currentUserId = uid
                        )
                    }
                }
            )
            val userState by tradingViewModel.userState.collectAsStateWithLifecycle()

            // Automatically finish atomic Firestore sequential ID registration
            // immediately after Email/Password account creation.
            LaunchedEffect(uid, userState, pendingFullName, pendingEmail) {
                if (userState is UiState.Success && (userState as UiState.Success).data == null) {
                    val regName = pendingFullName.trim()
                    val regEmail = pendingEmail.trim().ifBlank { user.email ?: "" }
                    if (regName.length >= 2 && regEmail.isNotBlank()) {
                        tradingViewModel.completeRegistration(regName, regEmail)
                        pendingFullName = ""
                        pendingEmail = ""
                    }
                }
            }

            MainTradingScaffold(
                viewModel = tradingViewModel,
                authDisplayName = pendingFullName.ifBlank { user.displayName ?: "" },
                authEmail = user.email ?: pendingEmail,
                onSignOut = performSignOut
            )
        }
    }
}
