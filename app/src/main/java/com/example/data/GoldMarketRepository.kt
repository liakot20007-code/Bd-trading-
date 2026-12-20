package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GoldMarketRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    private val binanceHosts = listOf(
        "https://data-api.binance.vision",
        "https://api.binance.com"
    )

    fun observeGoldMarket(timeframe: MarketTimeframe): Flow<GoldMarketState> = flow {
        var currentState = GoldMarketState(
            timeframe = timeframe,
            feedStatus = MarketFeedStatus.CONNECTING
        )
        emit(currentState)

        var lastKlinesFetchMs = 0L

        while (currentCoroutineContext().isActive) {
            val now = System.currentTimeMillis()
            val shouldRefreshKlines = currentState.candles.isEmpty() || (now - lastKlinesFetchMs) >= 12_000L

            if (shouldRefreshKlines) {
                val candles = fetchKlines(timeframe)
                val ticker = fetchTicker24h()
                if (candles.isNotEmpty()) {
                    lastKlinesFetchMs = now
                    val latestPrice = ticker?.price ?: candles.last().close
                    val mergedCandles = mergeLatestPrice(candles, latestPrice, timeframe.intervalMs, now)
                    currentState = currentState.copy(
                        displayPrice = roundMoney(latestPrice),
                        open24h = ticker?.openPrice ?: candles.first().open,
                        high24h = ticker?.highPrice ?: candles.maxOf { it.high },
                        low24h = ticker?.lowPrice ?: candles.minOf { it.low },
                        changePercent24h = ticker?.changePercent ?: computeChangePct(candles.first().open, latestPrice),
                        candles = mergedCandles,
                        feedStatus = MarketFeedStatus.LIVE,
                        lastUpdatedMs = now,
                        errorMessage = null
                    )
                    emit(currentState)
                } else {
                    val spotFallback = fetchSpotGoldPrice()
                    if (spotFallback != null && spotFallback > 0.0) {
                        val merged = updateFallbackCandle(currentState.candles, spotFallback, timeframe.intervalMs, now)
                        currentState = currentState.copy(
                            displayPrice = roundMoney(spotFallback),
                            high24h = maxOf(currentState.high24h, spotFallback),
                            low24h = if (currentState.low24h > 0.0) minOf(currentState.low24h, spotFallback) else spotFallback,
                            candles = merged,
                            feedStatus = MarketFeedStatus.LIVE,
                            lastUpdatedMs = now,
                            errorMessage = null
                        )
                        emit(currentState)
                    } else {
                        currentState = currentState.copy(
                            feedStatus = if (currentState.hasLivePrice) MarketFeedStatus.RECONNECTING else MarketFeedStatus.OFFLINE,
                            errorMessage = "Unable to reach live XAUUSD feed. Retrying..."
                        )
                        emit(currentState)
                    }
                }
            } else {
                val ticker = fetchTicker24h()
                val livePrice = ticker?.price ?: fetchSpotGoldPrice()
                if (livePrice != null && livePrice > 0.0) {
                    val merged = mergeLatestPrice(currentState.candles, livePrice, timeframe.intervalMs, now)
                    currentState = currentState.copy(
                        displayPrice = roundMoney(livePrice),
                        high24h = ticker?.highPrice ?: maxOf(currentState.high24h, livePrice),
                        low24h = ticker?.lowPrice ?: if (currentState.low24h > 0.0) minOf(currentState.low24h, livePrice) else livePrice,
                        changePercent24h = ticker?.changePercent ?: currentState.changePercent24h,
                        candles = merged,
                        feedStatus = MarketFeedStatus.LIVE,
                        lastUpdatedMs = now,
                        errorMessage = null
                    )
                    emit(currentState)
                } else if (currentState.feedStatus == MarketFeedStatus.LIVE) {
                    currentState = currentState.copy(feedStatus = MarketFeedStatus.RECONNECTING)
                    emit(currentState)
                }
            }

            delay(2_500L)
        }
    }.flowOn(Dispatchers.IO)

    private fun fetchKlines(timeframe: MarketTimeframe): List<Candle> {
        for (host in binanceHosts) {
            val url = "$host/api/v3/klines?symbol=PAXGUSDT&interval=${timeframe.binanceInterval}&limit=55"
            val body = executeGet(url) ?: continue
            val parsed = parseKlines(body)
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    private fun fetchTicker24h(): TickerPayload? {
        for (host in binanceHosts) {
            val url = "$host/api/v3/ticker/24hr?symbol=PAXGUSDT"
            val body = executeGet(url) ?: continue
            val parsed = parseTicker(body)
            if (parsed != null && parsed.price > 0.0) return parsed
        }
        return null
    }

    private fun fetchSpotGoldPrice(): Double? {
        val body = executeGet("https://api.gold-api.com/price/XAU") ?: return null
        return runCatching {
            val json = JSONObject(body)
            val price = json.optDouble("price", 0.0)
            if (price > 0.0) price else null
        }.getOrNull()
    }

    private fun executeGet(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.body?.string() else null
        }
    }.getOrNull()

    private fun parseKlines(raw: String): List<Candle> = runCatching {
        val arr = JSONArray(raw)
        val out = ArrayList<Candle>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONArray(i) ?: continue
            val openTime = item.optLong(0, 0L)
            val open = item.optString(1).toDoubleOrNull() ?: continue
            val high = item.optString(2).toDoubleOrNull() ?: continue
            val low = item.optString(3).toDoubleOrNull() ?: continue
            val close = item.optString(4).toDoubleOrNull() ?: continue
            val volume = item.optString(5).toDoubleOrNull() ?: 0.0
            out.add(Candle(openTime, open, high, low, close, volume))
        }
        out
    }.getOrDefault(emptyList())

    private fun parseTicker(raw: String): TickerPayload? = runCatching {
        val json = JSONObject(raw)
        TickerPayload(
            price = json.optString("lastPrice").toDoubleOrNull() ?: return null,
            openPrice = json.optString("openPrice").toDoubleOrNull() ?: 0.0,
            highPrice = json.optString("highPrice").toDoubleOrNull() ?: 0.0,
            lowPrice = json.optString("lowPrice").toDoubleOrNull() ?: 0.0,
            changePercent = json.optString("priceChangePercent").toDoubleOrNull() ?: 0.0
        )
    }.getOrNull()

    private fun mergeLatestPrice(
        candles: List<Candle>,
        price: Double,
        intervalMs: Long,
        nowMs: Long
    ): List<Candle> {
        if (candles.isEmpty()) return listOf(Candle(nowMs, price, price, price, price))
        val mutable = candles.toMutableList()
        val last = mutable.last()
        val bucketTime = (nowMs / intervalMs) * intervalMs
        if (bucketTime > last.openTimeMs) {
            mutable.add(Candle(bucketTime, last.close, maxOf(last.close, price), minOf(last.close, price), price))
            if (mutable.size > 60) mutable.removeAt(0)
        } else {
            mutable[mutable.lastIndex] = last.copy(
                high = maxOf(last.high, price),
                low = minOf(last.low, price),
                close = price
            )
        }
        return mutable
    }

    private fun updateFallbackCandle(
        candles: List<Candle>,
        price: Double,
        intervalMs: Long,
        nowMs: Long
    ): List<Candle> = mergeLatestPrice(candles, price, intervalMs, nowMs)

    private fun computeChangePct(open: Double, current: Double): Double =
        if (open > 0.0) ((current - open) / open) * 100.0 else 0.0

    private data class TickerPayload(
        val price: Double,
        val openPrice: Double,
        val highPrice: Double,
        val lowPrice: Double,
        val changePercent: Double
    )
}
