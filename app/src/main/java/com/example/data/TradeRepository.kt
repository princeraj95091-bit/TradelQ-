package com.example.data

import android.content.Context
import com.example.R
import com.example.model.RiskStrategy
import com.example.model.RuleCategory
import com.example.model.TradeEntry
import com.example.model.TradeOutcome
import com.example.model.TradingRule
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TradeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        return uid
    }

    fun observeStrategy(userId: String): Flow<RiskStrategy?> {
        val path = "users/$userId/strategy/profile"
        return db.collection("users").document(userId)
            .collection("strategy").document("profile")
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(RiskStrategy::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logFlowErrorIfSignedIn(error, userId, OperationType.GET, path)
                throw error
            }
    }

    suspend fun saveStrategy(userId: String, strategy: RiskStrategy): Result<Unit> {
        val path = "users/$userId/strategy/profile"
        return try {
            val uid = requireUserId(userId)
            val name = strategy.strategyName.trim().take(80).ifBlank { "My Risk Strategy" }
            val currency = strategy.currencySymbol.trim().take(6).ifBlank { "₹" }
            val capital = strategy.accountCapital.coerceIn(1.0, 1_000_000_000.0)
            val maxRisk = strategy.maxRiskPercent.coerceIn(0.1, 25.0)
            val minRR = strategy.minRiskReward.coerceIn(0.5, 50.0)
            val maxDailyLoss = strategy.maxDailyLossPercent.coerceIn(0.1, 50.0)
            val maxTrades = strategy.maxTradesPerDay.coerceIn(1L, 50L)
            val notes = strategy.notes.trim().take(600)

            val docRef = db.collection("users").document(uid)
                .collection("strategy").document("profile")
            val exists = docRef.get().await().exists()

            if (exists) {
                docRef.update(
                    mapOf(
                        "strategyName" to name,
                        "currencySymbol" to currency,
                        "accountCapital" to capital,
                        "maxRiskPercent" to maxRisk,
                        "minRiskReward" to minRR,
                        "maxDailyLossPercent" to maxDailyLoss,
                        "maxTradesPerDay" to maxTrades,
                        "requireStopLoss" to strategy.requireStopLoss,
                        "notes" to notes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "strategyName" to name,
                        "currencySymbol" to currency,
                        "accountCapital" to capital,
                        "maxRiskPercent" to maxRisk,
                        "minRiskReward" to minRR,
                        "maxDailyLossPercent" to maxDailyLoss,
                        "maxTradesPerDay" to maxTrades,
                        "requireStopLoss" to strategy.requireStopLoss,
                        "notes" to notes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeRules(userId: String): Flow<List<TradingRule>> {
        val path = "users/$userId/rules"
        return db.collection("users").document(userId)
            .collection("rules")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(TradingRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<TradingRule> { it.priority }.thenBy { it.createdAt?.seconds ?: 0L })
            }
            .catch { error ->
                logFlowErrorIfSignedIn(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun addRule(
        userId: String,
        title: String,
        category: RuleCategory,
        priority: Int
    ): Result<Unit> {
        var path = "users/$userId/rules"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.length >= 2) { "Rule must be at least 2 characters." }
            val docRef = db.collection("users").document(uid).collection("rules").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "category" to category.name,
                    "active" to true,
                    "priority" to priority.coerceIn(0, 1000).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterRules(userId: String): Result<Unit> {
        val path = "users/$userId/rules"
        return try {
            val uid = requireUserId(userId)
            val starter = listOf(
                Triple("Wait for candle close at key support/resistance before entry", RuleCategory.ENTRY, 1L),
                Triple("Risk at most max allowed % of capital with a hard stop-loss", RuleCategory.RISK, 2L),
                Triple("Minimum Risk:Reward ratio meets my strategy threshold", RuleCategory.RISK, 3L),
                Triple("No widening stop-loss or averaging down on a losing trade", RuleCategory.EXIT, 4L),
                Triple("Calm mindset: not revenge trading or chasing FOMO moves", RuleCategory.PSYCHOLOGY, 5L)
            )
            val batch = db.batch()
            val rulesCol = db.collection("users").document(uid).collection("rules")
            starter.forEach { (title, category, priority) ->
                val ref = rulesCol.document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "title" to title,
                        "category" to category.name,
                        "active" to true,
                        "priority" to priority,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRuleActive(userId: String, ruleId: String, active: Boolean): Result<Unit> {
        val path = "users/$userId/rules/$ruleId"
        return try {
            val uid = requireUserId(userId)
            require(ruleId.isNotBlank()) { "Rule ID cannot be blank." }
            db.collection("users").document(uid).collection("rules").document(ruleId)
                .update(
                    mapOf(
                        "active" to active,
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

    suspend fun updateRule(
        userId: String,
        ruleId: String,
        title: String,
        category: RuleCategory
    ): Result<Unit> {
        val path = "users/$userId/rules/$ruleId"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(160)
            require(ruleId.isNotBlank() && cleanTitle.length >= 2) { "Rule must be at least 2 characters." }
            db.collection("users").document(uid).collection("rules").document(ruleId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "category" to category.name,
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

    suspend fun deleteRule(userId: String, ruleId: String): Result<Unit> {
        val path = "users/$userId/rules/$ruleId"
        return try {
            val uid = requireUserId(userId)
            require(ruleId.isNotBlank()) { "Rule ID cannot be blank." }
            db.collection("users").document(uid).collection("rules").document(ruleId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeTrades(userId: String): Flow<List<TradeEntry>> {
        val path = "users/$userId/trades"
        return db.collection("users").document(userId)
            .collection("trades")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(TradeEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.tradedAtMillis }
            }
            .catch { error ->
                logFlowErrorIfSignedIn(error, userId, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun addTrade(userId: String, trade: TradeEntry): Result<Unit> {
        var path = "users/$userId/trades"
        return try {
            val uid = requireUserId(userId)
            val cleanSymbol = trade.symbol.trim().uppercase().take(30)
            require(cleanSymbol.isNotBlank()) { "Instrument symbol is required." }
            require(trade.entryPrice > 0.0) { "Entry price must be greater than zero." }

            val docRef = db.collection("users").document(uid).collection("trades").document()
            path = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "symbol" to cleanSymbol,
                "direction" to trade.parsedDirection.name,
                "entryPrice" to trade.entryPrice.coerceIn(0.0001, 1_000_000_000.0),
                "stopLoss" to trade.stopLoss.coerceIn(0.0, 1_000_000_000.0),
                "targetPrice" to trade.targetPrice.coerceIn(0.0, 1_000_000_000.0),
                "exitPrice" to trade.exitPrice.coerceIn(0.0, 1_000_000_000.0),
                "pnlAmount" to trade.pnlAmount.coerceIn(-1_000_000_000.0, 1_000_000_000.0),
                "riskPercent" to trade.riskPercent.coerceIn(0.0, 100.0),
                "plannedRR" to trade.plannedRR.coerceIn(0.0, 100.0),
                "outcome" to trade.parsedOutcome.name,
                "verdict" to trade.parsedVerdict.name,
                "followedRuleIds" to trade.followedRuleIds.take(50),
                "brokenRuleIds" to trade.brokenRuleIds.take(50),
                "followedRuleTitles" to trade.followedRuleTitles.take(50),
                "brokenRuleTitles" to trade.brokenRuleTitles.take(50),
                "totalActiveRules" to trade.totalActiveRules.coerceIn(0L, 50L),
                "compliancePercent" to trade.compliancePercent.coerceIn(0L, 100L),
                "screenshotAttached" to trade.screenshotAttached,
                "localScreenshotPath" to trade.localScreenshotPath?.take(500)?.takeIf { it.isNotBlank() },
                "screenshotBase64" to trade.screenshotBase64?.take(159_999)?.takeIf { it.isNotBlank() },
                "notes" to trade.notes.trim().take(800),
                "reflection" to trade.reflection.trim().take(800),
                "tradedAtMillis" to trade.tradedAtMillis.coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTradeOutcome(
        userId: String,
        tradeId: String,
        exitPrice: Double,
        pnlAmount: Double,
        outcome: TradeOutcome,
        reflection: String
    ): Result<Unit> {
        val path = "users/$userId/trades/$tradeId"
        return try {
            val uid = requireUserId(userId)
            require(tradeId.isNotBlank()) { "Trade ID cannot be blank." }
            db.collection("users").document(uid).collection("trades").document(tradeId)
                .update(
                    mapOf(
                        "exitPrice" to exitPrice.coerceIn(0.0, 1_000_000_000.0),
                        "pnlAmount" to pnlAmount.coerceIn(-1_000_000_000.0, 1_000_000_000.0),
                        "outcome" to outcome.name,
                        "reflection" to reflection.trim().take(800),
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

    suspend fun deleteTrade(userId: String, tradeId: String): Result<Unit> {
        val path = "users/$userId/trades/$tradeId"
        return try {
            val uid = requireUserId(userId)
            require(tradeId.isNotBlank()) { "Trade ID cannot be blank." }
            db.collection("users").document(uid).collection("trades").document(tradeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logFlowErrorIfSignedIn(
        error: Throwable,
        userId: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
