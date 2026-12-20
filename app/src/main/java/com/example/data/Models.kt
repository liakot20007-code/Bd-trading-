package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AccountStatus {
    ACTIVE,
    SUSPENDED;

    companion object {
        fun fromRaw(raw: String): AccountStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class TradeDirection {
    BUY,
    SELL;

    companion object {
        fun fromRaw(raw: String): TradeDirection =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BUY
    }
}

enum class TradeStatus {
    OPEN,
    WON,
    LOST,
    DRAW;

    companion object {
        fun fromRaw(raw: String): TradeStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val userNumber: Long = 0L,
    val fullName: String = "",
    val email: String = "",
    val balance: Double = 0.0,
    val status: String = AccountStatus.ACTIVE.name,
    val lastTradeId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val accountStatus: AccountStatus
        get() = AccountStatus.fromRaw(status)

    val activeAccount: Boolean
        get() = accountStatus == AccountStatus.ACTIVE
}

@Keep
@IgnoreExtraProperties
data class TradeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userNumber: Long = 0L,
    val userName: String = "",
    val symbol: String = "XAUUSD",
    val direction: String = TradeDirection.BUY.name,
    val amount: Double = 0.0,
    val durationSeconds: Long = 30L,
    val entryPrice: Double = 0.0,
    val exitPrice: Double? = null,
    val payoutRate: Double = 0.85,
    val payout: Double = 0.0,
    val status: String = TradeStatus.OPEN.name,
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val settledAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val tradeDirection: TradeDirection
        get() = TradeDirection.fromRaw(direction)

    val tradeStatus: TradeStatus
        get() = TradeStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AdminActivityLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetUserId: String? = null,
    val targetUserNumber: Long? = null,
    val amount: Double? = null,
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContactSettings(
    @DocumentId val id: String = "",
    val telegramHandle: String = DEFAULT_TELEGRAM_HANDLE,
    val telegramUrl: String = DEFAULT_TELEGRAM_URL,
    val supportHours: String = "24/7 Live Support",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_TELEGRAM_HANDLE = "@bdtrading00"
        const val DEFAULT_TELEGRAM_URL = "https://t.me/bdtrading00"
    }
}

enum class BalanceTxType {
    ADMIN_CREDIT,
    ADMIN_DEBIT,
    TRADE_OPEN_DEBIT,
    TRADE_WIN_CREDIT,
    TRADE_DRAW_REFUND
}

@Keep
@IgnoreExtraProperties
data class BalanceTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userNumber: Long = 0L,
    val type: String = BalanceTxType.ADMIN_CREDIT.name,
    val amount: Double = 0.0,
    val balanceBefore: Double = 0.0,
    val balanceAfter: Double = 0.0,
    val referenceId: String? = null,
    val note: String? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class MarketTimeframe(val label: String, val binanceInterval: String, val intervalMs: Long) {
    M1("1m", "1m", 60_000L),
    M5("5m", "5m", 300_000L),
    M15("15m", "15m", 900_000L),
    H1("1h", "1h", 3_600_000L)
}

enum class MarketFeedStatus {
    CONNECTING,
    LIVE,
    RECONNECTING,
    OFFLINE
}

data class Candle(
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double = 0.0
)

data class GoldMarketState(
    val symbol: String = "XAUUSD",
    val displayPrice: Double = 0.0,
    val open24h: Double = 0.0,
    val high24h: Double = 0.0,
    val low24h: Double = 0.0,
    val changePercent24h: Double = 0.0,
    val candles: List<Candle> = emptyList(),
    val timeframe: MarketTimeframe = MarketTimeframe.M1,
    val feedStatus: MarketFeedStatus = MarketFeedStatus.CONNECTING,
    val lastUpdatedMs: Long = 0L,
    val errorMessage: String? = null
) {
    val hasLivePrice: Boolean
        get() = displayPrice > 0.0
}

fun roundMoney(value: Double): Double = kotlin.math.round(value * 100.0) / 100.0
