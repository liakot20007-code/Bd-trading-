package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Candle
import com.example.data.TradeDirection
import com.example.data.TradeRecord
import com.example.ui.theme.BearRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BullGreen
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CandlestickChart(
    candles: List<Candle>,
    currentPrice: Double,
    openTrades: List<TradeRecord>,
    modifier: Modifier = Modifier,
    interactive: Boolean = true
) {
    val textMeasurer = rememberTextMeasurer()
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    Box(
        modifier = modifier
            .background(ObsidianBg.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
    ) {
        if (candles.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Connecting to live XAUUSD chart feed...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            return@Box
        }

        val visibleCandles = if (candles.size > 48) candles.takeLast(48) else candles

        val gestureModifier = if (interactive) {
            Modifier
                .pointerInput(visibleCandles.size) {
                    detectTapGestures(
                        onPress = { offset ->
                            val chartWidth = size.width * 0.84f
                            val idx = ((offset.x / chartWidth) * visibleCandles.size)
                                .toInt()
                                .coerceIn(0, visibleCandles.lastIndex)
                            selectedIndex = idx
                            tryAwaitRelease()
                            selectedIndex = null
                        }
                    )
                }
                .pointerInput(visibleCandles.size) {
                    detectHorizontalDragGestures(
                        onDragEnd = { selectedIndex = null },
                        onDragCancel = { selectedIndex = null },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val chartWidth = size.width * 0.84f
                            val idx = ((change.position.x / chartWidth) * visibleCandles.size)
                                .toInt()
                                .coerceIn(0, visibleCandles.lastIndex)
                            selectedIndex = idx
                        }
                    )
                }
        } else {
            Modifier
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(gestureModifier)
                .padding(top = 12.dp, bottom = 12.dp, start = 8.dp, end = 6.dp)
        ) {
            val rightAxisWidth = size.width * 0.17f
            val chartWidth = (size.width - rightAxisWidth).coerceAtLeast(1f)
            val chartHeight = size.height.coerceAtLeast(1f)

            var minPrice = visibleCandles.minOf { it.low }
            var maxPrice = visibleCandles.maxOf { it.high }
            if (currentPrice > 0.0) {
                minPrice = min(minPrice, currentPrice)
                maxPrice = max(maxPrice, currentPrice)
            }
            openTrades.forEach {
                if (it.entryPrice > 0.0) {
                    minPrice = min(minPrice, it.entryPrice)
                    maxPrice = max(maxPrice, it.entryPrice)
                }
            }

            val rawRange = (maxPrice - minPrice).coerceAtLeast(0.5)
            val paddedMin = minPrice - rawRange * 0.12
            val paddedMax = maxPrice + rawRange * 0.12
            val priceRange = (paddedMax - paddedMin).coerceAtLeast(0.5)

            fun priceToY(price: Double): Float {
                val ratio = ((price - paddedMin) / priceRange).toFloat().coerceIn(0f, 1f)
                return chartHeight * (1f - ratio)
            }

            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            val axisStyle = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = TextMuted
            )

            // Horizontal price grid lines + right axis labels
            val gridSteps = 4
            for (i in 0..gridSteps) {
                val ratio = i.toFloat() / gridSteps
                val price = paddedMax - (priceRange * ratio)
                val y = chartHeight * ratio
                drawLine(
                    color = BorderSubtle.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(chartWidth, y),
                    strokeWidth = 1f,
                    pathEffect = dashEffect
                )
                val label = "%.2f".format(price)
                val measured = textMeasurer.measure(label, axisStyle)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        x = chartWidth + 6f,
                        y = (y - measured.size.height / 2f).coerceIn(0f, chartHeight - measured.size.height)
                    )
                )
            }

            // Candles
            val step = chartWidth / visibleCandles.size.toFloat()
            val bodyWidth = (step * 0.62f).coerceIn(3f, 20f)
            val wickWidth = (bodyWidth * 0.18f).coerceIn(1.2f, 3f)

            visibleCandles.forEachIndexed { index, candle ->
                val centerX = step * index + step / 2f
                val isBull = candle.close >= candle.open
                val color = if (isBull) BullGreen else BearRed

                val highY = priceToY(candle.high)
                val lowY = priceToY(candle.low)
                val openY = priceToY(candle.open)
                val closeY = priceToY(candle.close)
                val bodyTop = min(openY, closeY)
                val bodyHeight = max(2f, kotlin.math.abs(closeY - openY))

                // Wick
                drawLine(
                    color = color.copy(alpha = 0.9f),
                    start = Offset(centerX, highY),
                    end = Offset(centerX, lowY),
                    strokeWidth = wickWidth
                )

                // Subtle glow on latest live candle
                if (index == visibleCandles.lastIndex) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = 0.25f), Color.Transparent)
                        ),
                        topLeft = Offset(centerX - bodyWidth, bodyTop),
                        size = Size(bodyWidth * 2f, bodyHeight + 16f)
                    )
                }

                // Body
                drawRect(
                    color = color,
                    topLeft = Offset(centerX - bodyWidth / 2f, bodyTop),
                    size = Size(bodyWidth, bodyHeight)
                )
            }

            // Open Trade Entry Lines
            openTrades.forEach { trade ->
                val y = priceToY(trade.entryPrice)
                val tradeColor = if (trade.tradeDirection == TradeDirection.BUY) BullGreen else BearRed
                drawLine(
                    color = tradeColor,
                    start = Offset(0f, y),
                    end = Offset(chartWidth, y),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                )
                val tag = if (trade.tradeDirection == TradeDirection.BUY) "BUY" else "SELL"
                val tagMeasured = textMeasurer.measure(
                    "$tag %.2f".format(trade.entryPrice),
                    TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianBg
                    )
                )
                drawRoundRect(
                    color = tradeColor,
                    topLeft = Offset(4f, (y - tagMeasured.size.height - 4f).coerceAtLeast(0f)),
                    size = Size(tagMeasured.size.width + 12f, tagMeasured.size.height + 4f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                )
                drawText(
                    textLayoutResult = tagMeasured,
                    topLeft = Offset(10f, (y - tagMeasured.size.height - 2f).coerceAtLeast(2f))
                )
            }

            // Live current price dashed line + right-axis pill
            if (currentPrice > 0.0) {
                val liveY = priceToY(currentPrice)
                drawLine(
                    color = GoldPrimary.copy(alpha = 0.85f),
                    start = Offset(0f, liveY),
                    end = Offset(chartWidth, liveY),
                    strokeWidth = 1.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 4f), 0f)
                )
                val priceLabel = "%.2f".format(currentPrice)
                val measured = textMeasurer.measure(
                    priceLabel,
                    TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianBg
                    )
                )
                val pillTop = (liveY - measured.size.height / 2f - 3f)
                    .coerceIn(0f, chartHeight - measured.size.height - 6f)
                drawRoundRect(
                    color = GoldPrimary,
                    topLeft = Offset(chartWidth + 2f, pillTop),
                    size = Size(rightAxisWidth - 2f, measured.size.height + 6f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(chartWidth + 6f, pillTop + 3f)
                )
            }

            // Crosshair selection indicator
            selectedIndex?.let { idx ->
                val clamped = idx.coerceIn(0, visibleCandles.lastIndex)
                val cx = step * clamped + step / 2f
                drawLine(
                    color = TextPrimary.copy(alpha = 0.45f),
                    start = Offset(cx, 0f),
                    end = Offset(cx, chartHeight),
                    strokeWidth = 1.2f,
                    pathEffect = dashEffect
                )
            }
        }

        // Crosshair O/H/L/C inspection overlay
        selectedIndex?.let { idx ->
            val candle = visibleCandles.getOrNull(idx)
            if (candle != null) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = SurfaceElevated.copy(alpha = 0.94f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OhlcChip("O", candle.open)
                        OhlcChip("H", candle.high, BullGreen)
                        OhlcChip("L", candle.low, BearRed)
                        OhlcChip("C", candle.close, GoldPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun OhlcChip(label: String, value: Double, valueColor: Color = TextPrimary) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Text(
            text = "%.2f".format(value),
            style = MonoNumberStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = valueColor
        )
    }
}
