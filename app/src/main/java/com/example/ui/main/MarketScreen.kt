package com.example.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GoldMarketState
import com.example.data.MarketTimeframe
import com.example.data.TradeDirection
import com.example.data.TradeRecord
import com.example.data.TradeStatus
import com.example.data.UserAccount
import com.example.ui.components.CandlestickChart
import com.example.ui.components.DarkPanelCard
import com.example.ui.components.FeedStatusBadge
import com.example.ui.components.formatBdt
import com.example.ui.components.formatGoldPrice
import com.example.ui.theme.BearRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullGreen
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

private val QUICK_AMOUNTS = listOf(100.0, 250.0, 500.0, 1000.0, 5000.0)
private val DURATION_OPTIONS = listOf(
    15L to "15s",
    30L to "30s",
    60L to "60s",
    120L to "2m",
    300L to "5m"
)

@Composable
fun MarketScreen(
    user: UserAccount,
    market: GoldMarketState,
    trades: List<TradeRecord>,
    nowMs: Long,
    isPlacingTrade: Boolean,
    onSelectTimeframe: (MarketTimeframe) -> Unit,
    onPlaceTrade: (TradeDirection, Double, Long) -> Unit
) {
    var amountText by remember { mutableStateOf("100") }
    var selectedDuration by remember { mutableLongStateOf(30L) }
    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val potentialReturn = parsedAmount * 1.85
    val openTrades = trades.filter { it.tradeStatus == TradeStatus.OPEN }
    val isPositive = market.changePercent24h >= 0.0
    val changeColor = if (isPositive) BullGreen else BearRed

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("market_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Price & 24h Header
        item {
            DarkPanelCard(modifier = Modifier.fillMaxWidth()) {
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
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                FeedStatusBadge(status = market.feedStatus)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = formatGoldPrice(market.displayPrice),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = GoldPrimary,
                                modifier = Modifier.testTag("market_live_price")
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = changeColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${if (isPositive) "+" else "-"}${"%.2f".format(abs(market.changePercent24h))}%",
                                    style = MonoNumberStyle.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = changeColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "H ${formatGoldPrice(market.high24h)}",
                                style = MonoNumberStyle.copy(fontSize = 11.sp),
                                color = TextSecondary
                            )
                            Text(
                                text = "L ${formatGoldPrice(market.low24h)}",
                                style = MonoNumberStyle.copy(fontSize = 11.sp),
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Timeframe Switcher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MarketTimeframe.entries.forEach { tf ->
                            val selected = tf == market.timeframe
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onSelectTimeframe(tf) }
                                    .testTag("tf_${tf.label}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) GoldContainer else SurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) GoldPrimary else BorderSubtle
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = tf.label,
                                        style = MonoNumberStyle.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (selected) GoldPrimary else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Continuous Candlestick Chart
        item {
            DarkPanelCard(modifier = Modifier.fillMaxWidth()) {
                CandlestickChart(
                    candles = market.candles,
                    currentPrice = market.displayPrice,
                    openTrades = openTrades,
                    interactive = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(275.dp)
                        .testTag("market_candlestick_chart")
                )
            }
        }

        // Trade Order Panel
        item {
            DarkPanelCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = GoldPrimary.copy(alpha = 0.28f)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "YOUR BALANCE",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                        Text(
                            text = formatBdt(user.balance),
                            style = MonoNumberStyle.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = TextPrimary
                        )
                    }

                    // Amount Input
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() || it == '.' } && input.count { it == '.' } <= 1) {
                                amountText = input
                            }
                        },
                        label = { Text("Trade Amount (৳)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trade_amount_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = BorderSubtle,
                            focusedContainerColor = SurfaceElevated,
                            unfocusedContainerColor = SurfaceElevated,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = GoldPrimary,
                            unfocusedLabelColor = TextSecondary
                        )
                    )

                    // Quick Amount Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_AMOUNTS.forEach { preset ->
                            val isSelected = parsedAmount == preset
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable { amountText = preset.toInt().toString() },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) GoldContainer else SurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) GoldPrimary else BorderSubtle
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "৳${preset.toInt()}",
                                        style = MonoNumberStyle.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (isSelected) GoldPrimary else TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Duration Selector
                    Text(
                        text = "DURATION",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DURATION_OPTIONS.forEach { (seconds, label) ->
                            val selected = selectedDuration == seconds
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { selectedDuration = seconds }
                                    .testTag("duration_${label}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) GoldContainer else SurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) GoldPrimary else BorderSubtle
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MonoNumberStyle.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (selected) GoldPrimary else TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Payout Preview
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Estimated Payout (+85%)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = formatBdt(potentialReturn),
                            style = MonoNumberStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = BullGreen
                        )
                    }

                    // BUY & SELL Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { onPlaceTrade(TradeDirection.BUY, parsedAmount, selectedDuration) },
                            enabled = !isPlacingTrade && user.activeAccount,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("buy_trade_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BullGreen,
                                contentColor = ObsidianBg,
                                disabledContainerColor = BullGreen.copy(alpha = 0.35f)
                            )
                        ) {
                            if (isPlacingTrade) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = ObsidianBg,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Rounded.TrendingUp,
                                    contentDescription = "Buy",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "BUY",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = { onPlaceTrade(TradeDirection.SELL, parsedAmount, selectedDuration) },
                            enabled = !isPlacingTrade && user.activeAccount,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("sell_trade_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BearRed,
                                contentColor = TextPrimary,
                                disabledContainerColor = BearRed.copy(alpha = 0.35f)
                            )
                        ) {
                            if (isPlacingTrade) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = TextPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Rounded.TrendingDown,
                                    contentDescription = "Sell",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "SELL",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                )
                            }
                        }
                    }

                    if (market.errorMessage != null) {
                        Text(
                            text = market.errorMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                    }
                }
            }
        }

        // Open Active Positions
        if (openTrades.isNotEmpty()) {
            item {
                Text(
                    text = "OPEN ORDERS (${openTrades.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldPrimary
                )
            }
            items(openTrades, key = { "mkt_open_${it.id}" }) { trade ->
                val remainingSec = ((trade.expiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
                TradeHistoryRow(trade = trade, remainingSeconds = remainingSec)
            }
        }
    }
}
