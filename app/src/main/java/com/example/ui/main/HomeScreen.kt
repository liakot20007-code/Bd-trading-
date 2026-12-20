package com.example.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GoldMarketState
import com.example.data.TradeDirection
import com.example.data.TradeRecord
import com.example.data.TradeStatus
import com.example.data.UserAccount
import com.example.ui.components.BdTradingLogoMark
import com.example.ui.components.CandlestickChart
import com.example.ui.components.DarkPanelCard
import com.example.ui.components.FeedStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.UserIdBadge
import com.example.ui.components.formatBdt
import com.example.ui.components.formatGoldPrice
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.BearRed
import com.example.ui.theme.BearRedContainer
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullGreen
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.OnGold
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

@Composable
fun HomeScreen(
    user: UserAccount,
    market: GoldMarketState,
    trades: List<TradeRecord>,
    nowMs: Long,
    onOpenMarket: () -> Unit,
    onOpenWallet: () -> Unit
) {
    val openTrades = trades.filter { it.tradeStatus == TradeStatus.OPEN }
    val recentTrades = trades.take(5)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BdTradingLogoMark(size = 38.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "BD TRADING",
                            style = MaterialTheme.typography.titleLarge.copy(
                                letterSpacing = 1.4.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = TextPrimary
                        )
                        Text(
                            text = "Welcome, ${user.fullName.split(" ").firstOrNull() ?: user.fullName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
                UserIdBadge(userNumber = user.userNumber)
            }
        }

        // Suspended warning banner if applicable
        if (!user.activeAccount) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = BearRedContainer,
                    border = BorderStroke(1.dp, BearRed.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Warning,
                            contentDescription = "Suspended",
                            tint = BearRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Your account is currently suspended. Trading is disabled until reactivated.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BearRed
                        )
                    }
                }
            }
        }

        // Hero YOUR BALANCE card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_balance_card"),
                shape = RoundedCornerShape(22.dp),
                color = SurfaceDark,
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    GoldPrimary.copy(alpha = 0.16f),
                                    Color.Transparent,
                                    BullGreen.copy(alpha = 0.06f)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "YOUR BALANCE",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    letterSpacing = 1.2.sp
                                ),
                                color = GoldPrimary
                            )
                            StatusPill(
                                text = if (user.activeAccount) "DEMO ACTIVE" else "SUSPENDED",
                                color = if (user.activeAccount) BullGreen else BearRed
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = formatBdt(user.balance),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = TextPrimary,
                            modifier = Modifier.testTag("home_balance_value")
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenMarket,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_trade_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = OnGold
                                )
                            ) {
                                Icon(
                                    Icons.Rounded.CandlestickChart,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "TRADE GOLD",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(0.75f)
                                    .height(48.dp)
                                    .clickable(onClick = onOpenWallet),
                                shape = RoundedCornerShape(12.dp),
                                color = SurfaceElevated,
                                border = BorderStroke(1.dp, BorderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "WALLET",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live GOLD / XAUUSD Preview Card
        item {
            val isPositive = market.changePercent24h >= 0.0
            val changeColor = if (isPositive) BullGreen else BearRed
            DarkPanelCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMarket)
                    .testTag("home_gold_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "GOLD / XAUUSD",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                FeedStatusBadge(status = market.feedStatus)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Live Spot • 85% Demo Payout",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatGoldPrice(market.displayPrice),
                                style = MonoNumberStyle.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPrimary
                            )
                            Text(
                                text = "${if (isPositive) "+" else "-"}${"%.2f".format(abs(market.changePercent24h))}%",
                                style = MonoNumberStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = changeColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    CandlestickChart(
                        candles = market.candles.takeLast(28),
                        currentPrice = market.displayPrice,
                        openTrades = openTrades,
                        interactive = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                }
            }
        }

        // Open Trades Active Strip
        if (openTrades.isNotEmpty()) {
            item {
                Text(
                    text = "ACTIVE POSITIONS (${openTrades.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(openTrades, key = { "open_${it.id}" }) { trade ->
                val remainingSec = ((trade.expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
                TradeHistoryRow(trade = trade, remainingSeconds = remainingSec)
            }
        }

        // Recent History
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RECENT TRADES",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                if (trades.isNotEmpty()) {
                    Text(
                        text = "View All",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = GoldPrimary,
                        modifier = Modifier
                            .clickable(onClick = onOpenWallet)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (recentTrades.isEmpty()) {
            item {
                DarkPanelCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.CandlestickChart,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No trades yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Open the Market tab to place your first GOLD / XAUUSD demo trade.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(recentTrades, key = { "recent_${it.id}" }) { trade ->
                val remainingSec = if (trade.tradeStatus == TradeStatus.OPEN) {
                    ((trade.expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
                } else null
                TradeHistoryRow(trade = trade, remainingSeconds = remainingSec)
            }
        }
    }
}

@Composable
fun TradeHistoryRow(
    trade: TradeRecord,
    remainingSeconds: Long? = null,
    modifier: Modifier = Modifier
) {
    val isBuy = trade.tradeDirection == TradeDirection.BUY
    val dirColor = if (isBuy) BullGreen else BearRed
    val statusColor = when (trade.tradeStatus) {
        TradeStatus.OPEN -> GoldPrimary
        TradeStatus.WON -> BullGreen
        TradeStatus.LOST -> BearRed
        TradeStatus.DRAW -> TextSecondary
    }

    DarkPanelCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = dirColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isBuy) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                            contentDescription = trade.direction,
                            tint = dirColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${trade.symbol} • ${trade.direction}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusPill(
                            text = if (remainingSeconds != null) "${remainingSeconds}s" else trade.status,
                            color = statusColor
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Entry ${formatGoldPrice(trade.entryPrice)}",
                            style = MonoNumberStyle.copy(fontSize = 11.sp),
                            color = TextSecondary
                        )
                        if (trade.exitPrice != null) {
                            Text(
                                text = " → ${formatGoldPrice(trade.exitPrice)}",
                                style = MonoNumberStyle.copy(fontSize = 11.sp),
                                color = TextMuted
                            )
                        }
                        Text(
                            text = " • ${formatTimestamp(trade.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatBdt(trade.amount),
                    style = MonoNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                val resultText = when (trade.tradeStatus) {
                    TradeStatus.OPEN -> "${trade.durationSeconds}s"
                    TradeStatus.WON -> "+${formatBdt(trade.payout)}"
                    TradeStatus.DRAW -> "Refunded"
                    TradeStatus.LOST -> "-${formatBdt(trade.amount)}"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (trade.tradeStatus == TradeStatus.OPEN) {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = GoldPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Text(
                        text = resultText,
                        style = MonoNumberStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = statusColor
                    )
                }
            }
        }
    }
}
