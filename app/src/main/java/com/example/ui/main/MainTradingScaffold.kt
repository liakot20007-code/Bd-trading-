package com.example.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TradeRecord
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.ui.auth.CompleteRegistrationScreen
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

/**
 * Exactly five navigation destinations per specification:
 * HOME, MARKET, WALLET, CONTACT, ACCOUNT.
 */
enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("HOME", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    MARKET("MARKET", Icons.Rounded.CandlestickChart, Icons.Outlined.CandlestickChart, "nav_market"),
    WALLET("WALLET", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallet"),
    CONTACT("CONTACT", Icons.Rounded.SupportAgent, Icons.Outlined.SupportAgent, "nav_contact"),
    ACCOUNT("ACCOUNT", Icons.Rounded.Person, Icons.Outlined.Person, "nav_account")
}

@Composable
fun MainTradingScaffold(
    viewModel: TradingViewModel,
    authDisplayName: String,
    authEmail: String,
    onSignOut: () -> Unit
) {
    val userState by viewModel.userState.collectAsStateWithLifecycle()
    val tradesState by viewModel.tradesState.collectAsStateWithLifecycle()
    val marketState by viewModel.marketState.collectAsStateWithLifecycle()
    val contactSettings by viewModel.contactSettings.collectAsStateWithLifecycle()
    val isRegistering by viewModel.isRegistering.collectAsStateWithLifecycle()
    val registrationError by viewModel.registrationError.collectAsStateWithLifecycle()
    val isPlacingTrade by viewModel.isPlacingTrade.collectAsStateWithLifecycle()
    val nowMs by viewModel.nowMs.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(MainTab.HOME) }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    when (val state = userState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = GoldPrimary)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
            }
        }

        is UiState.Success -> {
            val user: UserAccount? = state.data
            if (user == null) {
                CompleteRegistrationScreen(
                    initialFullName = authDisplayName,
                    email = authEmail,
                    isSubmitting = isRegistering,
                    errorMessage = registrationError,
                    onCreateAccount = { fullName ->
                        viewModel.completeRegistration(fullName, authEmail)
                    },
                    onSignOut = onSignOut
                )
            } else {
                val trades: List<TradeRecord> = (tradesState as? UiState.Success)?.data ?: emptyList()

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 700.dp

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = ObsidianBg,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = SurfaceDark,
                                    tonalElevation = 0.dp
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = tab == currentTab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            modifier = Modifier.testTag(tab.tag),
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 10.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    maxLines = 1
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = GoldPrimary,
                                                selectedTextColor = GoldPrimary,
                                                indicatorColor = GoldContainer,
                                                unselectedIconColor = TextMuted,
                                                unselectedTextColor = TextMuted
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = SurfaceDark,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = tab == currentTab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = GoldPrimary,
                                                selectedTextColor = GoldPrimary,
                                                indicatorColor = GoldContainer,
                                                unselectedIconColor = TextMuted,
                                                unselectedTextColor = TextMuted
                                            )
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 720.dp)
                                ) {
                                    when (currentTab) {
                                        MainTab.HOME -> HomeScreen(
                                            user = user,
                                            market = marketState,
                                            trades = trades,
                                            nowMs = nowMs,
                                            onOpenMarket = { currentTab = MainTab.MARKET },
                                            onOpenWallet = { currentTab = MainTab.WALLET }
                                        )
                                        MainTab.MARKET -> MarketScreen(
                                            user = user,
                                            market = marketState,
                                            trades = trades,
                                            nowMs = nowMs,
                                            isPlacingTrade = isPlacingTrade,
                                            onSelectTimeframe = viewModel::selectTimeframe,
                                            onPlaceTrade = viewModel::placeTrade
                                        )
                                        MainTab.WALLET -> WalletScreen(
                                            user = user,
                                            trades = trades,
                                            nowMs = nowMs,
                                            telegramHandle = contactSettings.telegramHandle,
                                            onOpenContact = { currentTab = MainTab.CONTACT }
                                        )
                                        MainTab.CONTACT -> ContactScreen(
                                            contactSettings = contactSettings,
                                            userNumber = user.userNumber,
                                            onShowMessage = viewModel::notify
                                        )
                                        MainTab.ACCOUNT -> AccountScreen(
                                            user = user,
                                            trades = trades,
                                            onUpdateName = viewModel::updateDisplayName,
                                            onSignOut = onSignOut
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
