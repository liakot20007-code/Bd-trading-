package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.tasks.await
import java.util.UUID

class TradingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in before accessing BD Trading data." }
        return uid
    }

    // --- User Profile ---

    fun observeUserProfile(userId: String): Flow<UserAccount?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val unwrapped = error.unwrapFirestoreException()
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(unwrapped, OperationType.GET, path)
                    }
                    throw unwrapped
                }
        )
    }

    suspend fun registerUser(fullName: String, email: String): Result<UserAccount> {
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim()
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val userPath = "users/$uid"

        return try {
            require(trimmedName.length in 2..80) { "Full name must be between 2 and 80 characters." }
            require(trimmedEmail.length in 3..120) { "Valid email address is required." }

            val userRef = db.collection("users").document(uid)
            val counterRef = db.collection("counters").document("userId")

            val createdAccount = db.runTransaction { transaction ->
                val existingUser = transaction.get(userRef)
                if (existingUser.exists()) {
                    return@runTransaction UserAccount(
                        id = uid,
                        uid = uid,
                        userNumber = existingUser.getLong("userNumber") ?: 1000L,
                        fullName = existingUser.getString("fullName") ?: trimmedName,
                        email = existingUser.getString("email") ?: trimmedEmail,
                        balance = roundMoney(existingUser.getDouble("balance") ?: 0.0),
                        status = existingUser.getString("status") ?: AccountStatus.ACTIVE.name
                    )
                }

                val counterSnap = transaction.get(counterRef)
                val assignedNumber = if (counterSnap.exists()) {
                    counterSnap.getLong("nextId") ?: 1000L
                } else {
                    1000L
                }

                if (counterSnap.exists()) {
                    transaction.update(
                        counterRef,
                        mapOf(
                            "nextId" to assignedNumber + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.set(
                        counterRef,
                        mapOf(
                            "nextId" to 1001L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                transaction.set(
                    userRef,
                    mapOf(
                        "uid" to uid,
                        "userNumber" to assignedNumber,
                        "fullName" to trimmedName,
                        "email" to trimmedEmail,
                        "balance" to 0.0,
                        "status" to AccountStatus.ACTIVE.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                UserAccount(
                    id = uid,
                    uid = uid,
                    userNumber = assignedNumber,
                    fullName = trimmedName,
                    email = trimmedEmail,
                    balance = 0.0,
                    status = AccountStatus.ACTIVE.name
                )
            }.await()

            Result.success(createdAccount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserName(userId: String, newFullName: String): Result<Unit> {
        val trimmed = newFullName.trim()
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account mismatch." }
            require(trimmed.length in 2..80) { "Full name must be between 2 and 80 characters." }

            db.collection("users").document(userId).update(
                mapOf(
                    "fullName" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- User Trades ---

    fun observeUserTrades(userId: String): Flow<List<TradeRecord>> = flow {
        val path = "trades"
        emitAll(
            db.collection("trades")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TradeRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val unwrapped = error.unwrapFirestoreException()
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    throw unwrapped
                }
        )
    }

    fun observeUserBalanceTransactions(userId: String): Flow<List<BalanceTransaction>> = flow {
        val path = "balanceTransactions"
        emitAll(
            db.collection("balanceTransactions")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BalanceTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val unwrapped = error.unwrapFirestoreException()
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    throw unwrapped
                }
        )
    }

    suspend fun openTrade(
        user: UserAccount,
        direction: TradeDirection,
        amount: Double,
        durationSeconds: Long,
        entryPrice: Double
    ): Result<TradeRecord> {
        val cleanAmount = roundMoney(amount)
        val cleanEntry = roundMoney(entryPrice)
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val tradeId = "tr_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val tradePath = "trades/$tradeId"

        return try {
            check(uid == user.uid) { "Signed-in account changed." }
            require(user.activeAccount) { "Your account is currently suspended." }
            require(cleanAmount in 10.0..100000.0) { "Trade amount must be between ৳10 and ৳100,000." }
            require(durationSeconds in listOf(15L, 30L, 60L, 120L, 300L)) { "Unsupported duration." }
            require(cleanEntry > 0.0) { "Waiting for live XAUUSD price feed." }

            val userRef = db.collection("users").document(uid)
            val tradeRef = db.collection("trades").document(tradeId)
            val expiresAtMs = System.currentTimeMillis() + (durationSeconds * 1000L)
            val payoutRate = 0.85

            db.runTransaction { transaction ->
                val userSnap = transaction.get(userRef)
                val currentStatus = userSnap.getString("status") ?: AccountStatus.ACTIVE.name
                require(currentStatus == AccountStatus.ACTIVE.name) { "Your account is suspended." }
                val currentBalance = roundMoney(userSnap.getDouble("balance") ?: 0.0)
                require(currentBalance >= cleanAmount) { "Insufficient practice balance." }
                val newBalance = roundMoney(currentBalance - cleanAmount)

                val traderName = (userSnap.getString("fullName") ?: user.fullName)
                    .trim()
                    .ifBlank { "Trader" }
                    .take(80)
                val traderNumber = userSnap.getLong("userNumber") ?: user.userNumber

                transaction.update(
                    userRef,
                    mapOf(
                        "balance" to newBalance,
                        "lastTradeId" to tradeId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                transaction.set(
                    tradeRef,
                    mapOf(
                        "userId" to uid,
                        "userNumber" to traderNumber,
                        "userName" to traderName,
                        "symbol" to "XAUUSD",
                        "direction" to direction.name,
                        "amount" to cleanAmount,
                        "durationSeconds" to durationSeconds,
                        "entryPrice" to cleanEntry,
                        "payoutRate" to payoutRate,
                        "payout" to 0.0,
                        "status" to TradeStatus.OPEN.name,
                        "expiresAtMs" to expiresAtMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val txRef = db.collection("balanceTransactions")
                    .document("tx_${UUID.randomUUID().toString().replace("-", "").take(20)}")
                transaction.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "userNumber" to traderNumber,
                        "type" to BalanceTxType.TRADE_OPEN_DEBIT.name,
                        "amount" to cleanAmount,
                        "balanceBefore" to currentBalance,
                        "balanceAfter" to newBalance,
                        "referenceId" to tradeId,
                        "note" to "Opened ${direction.name} XAUUSD (${durationSeconds}s)",
                        "createdByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(
                TradeRecord(
                    id = tradeId,
                    userId = uid,
                    userNumber = user.userNumber,
                    userName = user.fullName,
                    symbol = "XAUUSD",
                    direction = direction.name,
                    amount = cleanAmount,
                    durationSeconds = durationSeconds,
                    entryPrice = cleanEntry,
                    payoutRate = payoutRate,
                    payout = 0.0,
                    status = TradeStatus.OPEN.name,
                    expiresAtMs = expiresAtMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, tradePath)
            Result.failure(e)
        }
    }

    suspend fun settleTrade(trade: TradeRecord, exitPrice: Double): Result<TradeStatus> {
        val cleanExit = roundMoney(exitPrice)
        val tradePath = "trades/${trade.id}"
        return try {
            val uid = requireUserId()
            check(uid == trade.userId) { "Cross-user trade settlement denied." }
            require(trade.id.isNotBlank()) { "Trade ID missing." }
            require(cleanExit > 0.0) { "Exit price unavailable." }

            val tradeRef = db.collection("trades").document(trade.id)
            val userRef = db.collection("users").document(uid)

            val outcome = db.runTransaction { transaction ->
                val tradeSnap = transaction.get(tradeRef)
                if (!tradeSnap.exists()) return@runTransaction null
                val statusRaw = tradeSnap.getString("status") ?: TradeStatus.OPEN.name
                if (statusRaw != TradeStatus.OPEN.name) return@runTransaction TradeStatus.fromRaw(statusRaw)

                val direction = TradeDirection.fromRaw(tradeSnap.getString("direction") ?: "BUY")
                val entryPrice = tradeSnap.getDouble("entryPrice") ?: cleanExit
                val amount = roundMoney(tradeSnap.getDouble("amount") ?: 0.0)
                val payoutRate = tradeSnap.getDouble("payoutRate") ?: 0.85

                val resolvedStatus = when {
                    kotlin.math.abs(cleanExit - entryPrice) < 0.005 -> TradeStatus.DRAW
                    direction == TradeDirection.BUY && cleanExit > entryPrice -> TradeStatus.WON
                    direction == TradeDirection.SELL && cleanExit < entryPrice -> TradeStatus.WON
                    else -> TradeStatus.LOST
                }

                val payout = when (resolvedStatus) {
                    TradeStatus.WON -> roundMoney(amount * (1.0 + payoutRate))
                    TradeStatus.DRAW -> amount
                    else -> 0.0
                }

                if (resolvedStatus == TradeStatus.WON || resolvedStatus == TradeStatus.DRAW) {
                    val userSnap = transaction.get(userRef)
                    val currentBalance = roundMoney(userSnap.getDouble("balance") ?: 0.0)
                    val updatedBalance = roundMoney(currentBalance + payout)
                    val traderNumber = userSnap.getLong("userNumber") ?: trade.userNumber
                    transaction.update(
                        userRef,
                        mapOf(
                            "balance" to updatedBalance,
                            "lastTradeId" to trade.id,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val txType = if (resolvedStatus == TradeStatus.WON) {
                        BalanceTxType.TRADE_WIN_CREDIT
                    } else {
                        BalanceTxType.TRADE_DRAW_REFUND
                    }
                    val txRef = db.collection("balanceTransactions")
                        .document("tx_${UUID.randomUUID().toString().replace("-", "").take(20)}")
                    transaction.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "userNumber" to traderNumber,
                            "type" to txType.name,
                            "amount" to payout,
                            "balanceBefore" to currentBalance,
                            "balanceAfter" to updatedBalance,
                            "referenceId" to trade.id,
                            "note" to if (resolvedStatus == TradeStatus.WON) "Trade WON payout" else "Trade DRAW refund",
                            "createdByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                transaction.update(
                    tradeRef,
                    mapOf(
                        "status" to resolvedStatus.name,
                        "exitPrice" to cleanExit,
                        "payout" to payout,
                        "settledAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                resolvedStatus
            }.await()

            Result.success(outcome ?: TradeStatus.OPEN)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, tradePath)
            Result.failure(e)
        }
    }

    // --- Telegram Contact Settings ---

    fun observeContactSettings(): Flow<ContactSettings> = flow {
        val path = "app_settings/contact"
        emitAll(
            db.collection("app_settings").document("contact")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        ContactSettings()
                    } else {
                        snapshot.toObject(
                            ContactSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: ContactSettings()
                    }
                }
                .catch { error ->
                    val unwrapped = error.unwrapFirestoreException()
                    handleFirestoreError(unwrapped, OperationType.GET, path)
                    emit(ContactSettings())
                }
        )
    }

    // --- Admin Authorization & Operations ---

    suspend fun verifyAdminAccess(): Result<Boolean> {
        val user = auth.currentUser ?: return Result.success(false)
        return try {
            // Refresh Firebase Auth profile and ID token so email verification
            // changes take effect immediately before querying Firestore rules.
            try {
                user.reload().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Proceed to token refresh; server check below still enforces access.
            }
            user.getIdToken(true).await()

            // Server-only check against firestore.rules `allow list: if isAdmin()`.
            // Never trusts cached client email/verification flags or offline cache.
            db.collection("admins")
                .limit(1)
                .get(Source.SERVER)
                .await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val unwrapped = e.unwrapFirestoreException()
            if (unwrapped is FirebaseFirestoreException &&
                unwrapped.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            ) {
                return Result.success(false)
            }
            handleFirestoreError(unwrapped, OperationType.LIST, "admins")
            Result.failure(unwrapped)
        }
    }

    fun observeAllUsers(): Flow<List<UserAccount>> = flow {
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.userNumber }
                }
                .catch { error ->
                    val unwrapped = error.unwrapFirestoreException()
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                    throw unwrapped
                }
        )
    }

    fun observeAllTrades(): Flow<List<TradeRecord>> = flow {
        val path = "trades"
        emitAll(
            db.collection("trades")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TradeRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val unwrapped = error.unwrapFirestoreException()
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                    throw unwrapped
                }
        )
    }

    fun observeAdminLogs(): Flow<List<AdminActivityLog>> = flow {
        val path = "admin_logs"
        emitAll(
            db.collection("admin_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminActivityLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val unwrapped = error.unwrapFirestoreException()
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                    throw unwrapped
                }
        )
    }

    suspend fun adjustUserBalance(
        targetUser: UserAccount,
        isCredit: Boolean,
        amount: Double,
        note: String
    ): Result<Double> {
        val cleanAmount = roundMoney(amount)
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val admin = auth.currentUser ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        val adminEmail = admin.email ?: "admin"
        val userRef = db.collection("users").document(targetUser.uid)
        val logRef = db.collection("admin_logs").document(logId)

        return try {
            require(cleanAmount > 0.0 && cleanAmount <= 10_000_000.0) { "Enter a valid positive amount." }
            val newBalance = db.runTransaction { transaction ->
                val userSnap = transaction.get(userRef)
                val currentBalance = roundMoney(userSnap.getDouble("balance") ?: 0.0)
                val nextBalance = if (isCredit) {
                    roundMoney(currentBalance + cleanAmount)
                } else {
                    require(currentBalance >= cleanAmount) { "Deduction exceeds current balance." }
                    roundMoney(currentBalance - cleanAmount)
                }
                val action = if (isCredit) "ADD_BALANCE" else "DEDUCT_BALANCE"
                val detailText = buildString {
                    append(if (isCredit) "Added " else "Deducted ")
                    append("৳%.2f ".format(cleanAmount))
                    append(if (isCredit) "to " else "from ")
                    append("ID #${targetUser.userNumber}")
                    if (note.isNotBlank()) append(" — ${note.trim()}")
                }.take(300)

                transaction.update(
                    userRef,
                    mapOf(
                        "balance" to nextBalance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val logPayload = mapOf(
                    "adminUid" to admin.uid,
                    "adminEmail" to adminEmail.take(120),
                    "action" to action,
                    "targetUserId" to targetUser.uid,
                    "targetUserNumber" to targetUser.userNumber,
                    "amount" to if (isCredit) cleanAmount else -cleanAmount,
                    "details" to detailText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                transaction.set(logRef, logPayload)

                val txRef = db.collection("balanceTransactions")
                    .document("tx_${UUID.randomUUID().toString().replace("-", "").take(20)}")
                val txMap = mapOf(
                    "userId" to targetUser.uid,
                    "userNumber" to targetUser.userNumber,
                    "type" to if (isCredit) BalanceTxType.ADMIN_CREDIT.name else BalanceTxType.ADMIN_DEBIT.name,
                    "amount" to cleanAmount,
                    "balanceBefore" to currentBalance,
                    "balanceAfter" to nextBalance,
                    "referenceId" to logId,
                    "note" to detailText.take(240),
                    "createdByUid" to admin.uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                transaction.set(txRef, txMap)
                nextBalance
            }.await()

            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${targetUser.uid}")
            Result.failure(e)
        }
    }

    suspend fun setUserSuspended(targetUser: UserAccount, suspend: Boolean): Result<Unit> {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val admin = auth.currentUser ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        val adminEmail = admin.email ?: "admin"
        val userRef = db.collection("users").document(targetUser.uid)
        val logRef = db.collection("admin_logs").document(logId)
        val newStatus = if (suspend) AccountStatus.SUSPENDED.name else AccountStatus.ACTIVE.name
        val action = if (suspend) "SUSPEND_USER" else "REACTIVATE_USER"
        val details = "${if (suspend) "Suspended" else "Reactivated"} user #${targetUser.userNumber} (${targetUser.fullName})".take(300)

        return try {
            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "adminUid" to admin.uid,
                    "adminEmail" to adminEmail.take(120),
                    "action" to action,
                    "targetUserId" to targetUser.uid,
                    "targetUserNumber" to targetUser.userNumber,
                    "details" to details,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${targetUser.uid}")
            Result.failure(e)
        }
    }

    suspend fun updateContactSettings(
        rawHandle: String,
        supportHours: String
    ): Result<ContactSettings> {
        val admin = auth.currentUser ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        val adminEmail = admin.email ?: "admin"
        val cleaned = rawHandle.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_+]"), "")
        val normalizedHandle = "@$cleaned"
        val url = "https://t.me/$cleaned"
        val hours = supportHours.trim().ifBlank { "24/7 Live Support" }.take(120)
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(20)}"

        return try {
            require(cleaned.length in 3..60) { "Enter a valid Telegram username." }
            val batch = db.batch()
            batch.set(
                db.collection("app_settings").document("contact"),
                mapOf(
                    "telegramHandle" to normalizedHandle,
                    "telegramUrl" to url,
                    "supportHours" to hours,
                    "updatedBy" to admin.uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("admin_logs").document(logId),
                mapOf(
                    "adminUid" to admin.uid,
                    "adminEmail" to adminEmail.take(120),
                    "action" to "UPDATE_TELEGRAM",
                    "details" to "Updated Telegram contact to $normalizedHandle ($hours)".take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(
                ContactSettings(
                    id = "contact",
                    telegramHandle = normalizedHandle,
                    telegramUrl = url,
                    supportHours = hours,
                    updatedBy = admin.uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_settings/contact")
            Result.failure(e)
        }
    }

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "liakot20007@gmail.com"
    }
}
