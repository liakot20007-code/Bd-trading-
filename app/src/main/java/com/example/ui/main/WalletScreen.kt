package com.example.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TradeRecord
import com.example.data.TradeStatus
import com.example.data.UserAccount
import com.example.ui.components.DarkPanelCard
import com.example.ui.components.formatBdt
import com.example.ui.theme.BearRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullGreen
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class WalletFilter(val label: String) {
    ALL("ALL"),
    OPEN("OPEN"),
    WON("WON"),
    LOST("LOST")
}

@Composable
fun WalletScreen(
    user: UserAccount,
    trades: List<TradeRecord>,
    nowMs: Long,
    telegramHandle: String,
    onOpenContact: () -> Unit
) {
    var filter by remember { mutableStateOf(WalletFilter.ALL) }

    val settledTrades = trades.filter { it.tradeStatus != TradeStatus.OPEN }
    val wonCount = settledTrades.count { it.tradeStatus == TradeStatus.WON }
    val winRate = if (settledTrades.isNotEmpty()) (wonCount * 100.0) / settledTrades.size else 0.0
    val totalVolume = trades.sumOf { it.amount }

    val filteredTrades = when (filter) {
        WalletFilter.ALL -> trades
        WalletFilter.OPEN -> trades.filter { it.tradeStatus == TradeStatus.OPEN }
        WalletFilter.WON -> trades.filter { it.tradeStatus == TradeStatus.WON }
        WalletFilter.LOST -> trades.filter { it.tradeStatus == TradeStatus.LOST }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wallet_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "WALLET",
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.4.sp),
                color = TextPrimary
            )
        }

        // Main Balance Card
        item {
            DarkPanelCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = GoldPrimary.copy(alpha = 0.35f)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = GoldPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "YOUR BALANCE",
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                            color = GoldPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = formatBdt(user.balance),
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                        color = TextPrimary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenContact),
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Text(
                            text = "Need virtual practice funds? Contact support on Telegram ($telegramHandle).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Performance Stats
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WalletStatTile(
                    label = "TOTAL TRADES",
                    value = trades.size.toString(),
                    valueColor = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                WalletStatTile(
                    label = "WIN RATE",
                    value = "${"%.0f".format(winRate)}%",
                    valueColor = if (winRate >= 50.0) BullGreen else BearRed,
                    modifier = Modifier.weight(1f)
                )
                WalletStatTile(
                    label = "VOLUME",
                    value = formatBdt(totalVolume),
                    valueColor = GoldPrimary,
                    modifier = Modifier.weight(1.25f)
                )
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WalletFilter.entries.forEach { option ->
                    val selected = filter == option
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { filter = option },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) GoldContainer else SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) GoldPrimary else BorderSubtle
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) GoldPrimary else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "TRADING HISTORY (${filteredTrades.size})",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
        }

        if (filteredTrades.isEmpty()) {
            item {
                DarkPanelCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.History,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No matching records",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        } else {
            items(filteredTrades, key = { "wallet_${it.id}" }) { trade ->
                val remaining = if (trade.tradeStatus == TradeStatus.OPEN) {
                    ((trade.expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
                } else null
                TradeHistoryRow(trade = trade, remainingSeconds = remaining)
            }
        }
    }
}

@Composable
private fun WalletStatTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    DarkPanelCard(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MonoNumberStyle.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor,
                maxLines = 1
            )
        }
    }
}
