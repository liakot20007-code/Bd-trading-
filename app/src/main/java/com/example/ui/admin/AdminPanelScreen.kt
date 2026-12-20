package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AdminActivityLog
import com.example.data.AuthValidator
import com.example.data.ContactSettings
import com.example.data.TradeRecord
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.signInWithEmailPassword
import com.example.ui.components.DarkPanelCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UserIdBadge
import com.example.ui.components.formatBdt
import com.example.ui.components.formatTimestamp
import com.example.ui.main.TradeHistoryRow
import com.example.ui.theme.BearRed
import com.example.ui.theme.BearRedContainer
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullGreen
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnGold
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

/**
 * Private admin sign-in gate reachable ONLY via unlinked deep link `bdtrading://secure-admin-panel`.
 * Never referenced in user-facing UI, navigation, login page, or account screen.
 */
@Composable
fun PrivateAdminAuthGate(
    onAuthSuccess: () -> Unit,
    onExitToPublic: () -> Unit
) {
    BackHandler(onBack = onExitToPublic)
    val scope = rememberCoroutineScope()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GoldPrimary,
        unfocusedBorderColor = BorderSubtle,
        focusedContainerColor = SurfaceElevated,
        unfocusedContainerColor = SurfaceElevated,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Rounded.AdminPanelSettings,
                contentDescription = "Restricted Admin Portal",
                tint = GoldPrimary,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = "RESTRICTED PORTAL",
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.6.sp),
                color = TextPrimary
            )
            Text(
                text = "Authorized administrator sign-in required.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            errorMessage?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = BearRedContainer,
                    border = BorderStroke(1.dp, BearRed.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BearRed,
                        modifier = Modifier.padding(12.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    errorMessage = null
                },
                label = { Text("Admin Email") },
                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = GoldPrimary) },
                singleLine = true,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_email_input"),
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMessage = null
                },
                label = { Text("Password") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = GoldPrimary) },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password",
                            tint = TextSecondary
                        )
                    }
                },
                singleLine = true,
                enabled = !isLoading,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_password_input"),
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors
            )

            Button(
                onClick = {
                    val emailErr = AuthValidator.validateEmail(email)
                    val passErr = AuthValidator.validateLoginPassword(password)
                    if (emailErr != null || passErr != null) {
                        errorMessage = emailErr ?: passErr
                        return@Button
                    }
                    errorMessage = null
                    isLoading = true
                    scope.launch {
                        val result = signInWithEmailPassword(email, password)
                        isLoading = false
                        result.onSuccess {
                            onAuthSuccess()
                        }.onFailure { err ->
                            errorMessage = err.message ?: "Admin login failed."
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("admin_login_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = OnGold
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = OnGold, strokeWidth = 2.dp)
                } else {
                    Text("VERIFY ADMIN ACCOUNT", fontWeight = FontWeight.Bold)
                }
            }

            TextButton(onClick = onExitToPublic) {
                Text("Return", color = TextSecondary)
            }
        }
    }
}

@Composable
fun AdminPanelScreen(
    viewModel: AdminViewModel,
    onSignOut: () -> Unit,
    onExitToPublic: () -> Unit
) {
    BackHandler(onBack = onExitToPublic)
    val authStatus by viewModel.authStatus.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    when (val status = authStatus) {
        is AdminAuthStatus.Checking -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = GoldPrimary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Verifying administrator permissions...", color = TextSecondary)
                }
            }
        }

        is AdminAuthStatus.Denied -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                DarkPanelCard(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .testTag("admin_access_denied_card"),
                    borderColor = BearRed.copy(alpha = 0.5f)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.Block,
                            contentDescription = "Access Denied",
                            tint = BearRed,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "ACCESS DENIED",
                            style = MaterialTheme.typography.headlineMedium,
                            color = BearRed
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = status.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onExitToPublic,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_exit_button")
                                ) {
                                    Text("Exit", color = TextPrimary, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.verifyAccess() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_retry_button")
                                ) {
                                    Text("Retry", color = GoldPrimary, maxLines = 1)
                                }
                            }
                            Button(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_signout_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = BearRed, contentColor = TextPrimary)
                            ) {
                                Text("Sign Out", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        is AdminAuthStatus.Authorized -> {
            val usersState by viewModel.usersState.collectAsStateWithLifecycle()
            val tradesState by viewModel.tradesState.collectAsStateWithLifecycle()
            val logsState by viewModel.logsState.collectAsStateWithLifecycle()
            val contactSettings by viewModel.contactSettings.collectAsStateWithLifecycle()
            val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

            var selectedTab by remember { mutableIntStateOf(0) }
            var selectedUser by remember { mutableStateOf<UserAccount?>(null) }

            val allUsers = (usersState as? UiState.Success)?.data ?: emptyList()
            val allTrades = (tradesState as? UiState.Success)?.data ?: emptyList()
            val allLogs = (logsState as? UiState.Success)?.data ?: emptyList()

            Scaffold(
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceDark)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onExitToPublic) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                            }
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = GoldPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ADMIN CONSOLE",
                                style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.2.sp),
                                color = TextPrimary
                            )
                        }
                        IconButton(onClick = onSignOut) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign Out", tint = BearRed)
                        }
                    }

                    // Tabs
                    val tabItems = listOf(
                        "Users" to Icons.Rounded.People,
                        "Trades" to Icons.AutoMirrored.Rounded.ShowChart,
                        "Logs" to Icons.Rounded.History,
                        "Contact" to Icons.Rounded.Settings
                    )
                    PrimaryTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = SurfaceDark,
                        contentColor = GoldPrimary,
                        indicator = {
                            TabRowDefaults.PrimaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(selectedTab, matchContentSize = true),
                                color = GoldPrimary
                            )
                        }
                    ) {
                        tabItems.forEachIndexed { idx, (label, icon) ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp)) },
                                text = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                selectedContentColor = GoldPrimary,
                                unselectedContentColor = TextMuted
                            )
                        }
                    }

                    when (selectedTab) {
                        0 -> AdminUsersTab(
                            users = allUsers,
                            trades = allTrades,
                            isBusy = isBusy,
                            onSelectUser = { selectedUser = it }
                        )
                        1 -> AdminTradesTab(trades = allTrades)
                        2 -> AdminLogsTab(logs = allLogs)
                        3 -> AdminContactTab(
                            settings = contactSettings,
                            isBusy = isBusy,
                            onSave = viewModel::saveTelegramSettings
                        )
                    }
                }
            }

            selectedUser?.let { activeUser ->
                val latestUser = allUsers.firstOrNull { it.uid == activeUser.uid } ?: activeUser
                val userTrades = allTrades.filter { it.userId == latestUser.uid }
                AdminUserDetailDialog(
                    user = latestUser,
                    userTrades = userTrades,
                    isBusy = isBusy,
                    onAdjustBalance = { isCredit, amount, note ->
                        viewModel.adjustBalance(latestUser, isCredit, amount, note)
                    },
                    onToggleSuspension = { viewModel.toggleUserSuspension(latestUser) },
                    onDismiss = { selectedUser = null }
                )
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    users: List<UserAccount>,
    trades: List<TradeRecord>,
    isBusy: Boolean,
    onSelectUser: (UserAccount) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(users, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) users
        else users.filter {
            it.userNumber.toString().contains(q) ||
                it.fullName.lowercase().contains(q) ||
                it.email.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search by User ID, name or email") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = GoldPrimary) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("admin_user_search"),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GoldPrimary,
                unfocusedBorderColor = BorderSubtle,
                focusedContainerColor = SurfaceElevated,
                unfocusedContainerColor = SurfaceElevated,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "REGISTERED USERS (${filtered.size}) • TRADES (${trades.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
            items(filtered, key = { it.uid }) { u ->
                DarkPanelCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isBusy) { onSelectUser(u) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(u.fullName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                UserIdBadge(userNumber = u.userNumber)
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(u.email, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatBdt(u.balance),
                                style = MonoNumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                color = GoldPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusPill(
                                text = u.status,
                                color = if (u.activeAccount) BullGreen else BearRed
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUserDetailDialog(
    user: UserAccount,
    userTrades: List<TradeRecord>,
    isBusy: Boolean,
    onAdjustBalance: (Boolean, Double, String) -> Unit,
    onToggleSuspension: () -> Unit,
    onDismiss: () -> Unit
) {
    var deltaText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    val deltaVal = deltaText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(user.fullName, color = TextPrimary, style = MaterialTheme.typography.titleLarge)
                UserIdBadge(userNumber = user.userNumber)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(user.email, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Balance: ${formatBdt(user.balance)}",
                        style = MonoNumberStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = GoldPrimary
                    )
                    StatusPill(text = user.status, color = if (user.activeAccount) BullGreen else BearRed)
                }

                OutlinedTextField(
                    value = deltaText,
                    onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) deltaText = it },
                    label = { Text("Practice Amount (৳)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Reason / Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            if (deltaVal > 0.0) {
                                onAdjustBalance(true, deltaVal, noteText)
                                deltaText = ""
                                noteText = ""
                            }
                        },
                        enabled = !isBusy && deltaVal > 0.0,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BullGreen, contentColor = ObsidianBg)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ADD", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            if (deltaVal > 0.0) {
                                onAdjustBalance(false, deltaVal, noteText)
                                deltaText = ""
                                noteText = ""
                            }
                        },
                        enabled = !isBusy && deltaVal > 0.0 && user.balance >= deltaVal,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BearRed, contentColor = TextPrimary)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("DEDUCT", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onToggleSuspension,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    border = BorderStroke(1.dp, if (user.activeAccount) BearRed else BullGreen)
                ) {
                    Icon(
                        if (user.activeAccount) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (user.activeAccount) BearRed else BullGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (user.activeAccount) "SUSPEND ACCOUNT" else "REACTIVATE ACCOUNT",
                        color = if (user.activeAccount) BearRed else BullGreen,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "TRADING HISTORY (${userTrades.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                userTrades.take(4).forEach { trade ->
                    Text(
                        text = "${trade.symbol} ${trade.direction} • ${formatBdt(trade.amount)} • ${trade.status}",
                        style = MonoNumberStyle.copy(fontSize = 11.sp),
                        color = TextPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = GoldPrimary)
            }
        }
    )
}

@Composable
private fun AdminTradesTab(trades: List<TradeRecord>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("ALL TRADING RECORDS (${trades.size})", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
        items(trades, key = { it.id }) { trade ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${trade.userName} (#${trade.userNumber})",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldPrimary
                )
                TradeHistoryRow(trade = trade)
            }
        }
    }
}

@Composable
private fun AdminLogsTab(logs: List<AdminActivityLog>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("ACTIVITY LOGS (${logs.size})", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
        items(logs, key = { it.id }) { log ->
            DarkPanelCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusPill(text = log.action, color = GoldPrimary)
                        Text(formatTimestamp(log.createdAt), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(log.details, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("By ${log.adminEmail}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun AdminContactTab(
    settings: ContactSettings,
    isBusy: Boolean,
    onSave: (String, String) -> Unit
) {
    var handle by remember(settings.telegramHandle) { mutableStateOf(settings.telegramHandle) }
    var hours by remember(settings.supportHours) { mutableStateOf(settings.supportHours) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("TELEGRAM CONTACT SETTINGS", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        DarkPanelCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("Telegram Handle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hours,
                    onValueChange = { hours = it },
                    label = { Text("Support Hours") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSave(handle, hours) },
                    enabled = !isBusy && handle.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = OnGold)
                ) {
                    Text("SAVE SETTINGS", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
