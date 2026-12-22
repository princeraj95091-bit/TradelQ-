package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.abs

enum class RuleCategory(val label: String) {
    ENTRY("Entry Setup"),
    RISK("Risk & Sizing"),
    EXIT("Exit & Target"),
    PSYCHOLOGY("Mindset")
}

enum class TradeDirection(val label: String) {
    LONG("BUY / LONG"),
    SHORT("SELL / SHORT")
}

enum class TradeOutcome(val label: String) {
    WIN("Win"),
    LOSS("Loss"),
    BREAKEVEN("Breakeven"),
    OPEN("Open")
}

enum class StrategyVerdict(val label: String) {
    FOLLOWED("Strategy Followed"),
    PARTIAL("Partial Compliance"),
    VIOLATED("Rule Broken")
}

@Keep
@IgnoreExtraProperties
data class RiskStrategy(
    @DocumentId val id: String = "profile",
    val userId: String = "",
    val strategyName: String = "Price Action & Risk Guard",
    val currencySymbol: String = "₹",
    val accountCapital: Double = 100000.0,
    val maxRiskPercent: Double = 1.0,
    val minRiskReward: Double = 2.0,
    val maxDailyLossPercent: Double = 3.0,
    val maxTradesPerDay: Long = 3L,
    val requireStopLoss: Boolean = true,
    val notes: String = "Wait for confirmation candle, place hard stop-loss, and never exceed daily risk limit.",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TradingRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = RuleCategory.RISK.name,
    val active: Boolean = true,
    val priority: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: RuleCategory
        get() = RuleCategory.entries.firstOrNull { it.name == category } ?: RuleCategory.RISK
}

@Keep
@IgnoreExtraProperties
data class TradeEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val direction: String = TradeDirection.LONG.name,
    val entryPrice: Double = 0.0,
    val stopLoss: Double = 0.0,
    val targetPrice: Double = 0.0,
    val exitPrice: Double = 0.0,
    val pnlAmount: Double = 0.0,
    val riskPercent: Double = 1.0,
    val plannedRR: Double = 0.0,
    val outcome: String = TradeOutcome.OPEN.name,
    val verdict: String = StrategyVerdict.FOLLOWED.name,
    val followedRuleIds: List<String> = emptyList(),
    val brokenRuleIds: List<String> = emptyList(),
    val followedRuleTitles: List<String> = emptyList(),
    val brokenRuleTitles: List<String> = emptyList(),
    val totalActiveRules: Long = 0L,
    val compliancePercent: Long = 100L,
    val screenshotAttached: Boolean = false,
    val localScreenshotPath: String? = null,
    val screenshotBase64: String? = null,
    val notes: String = "",
    val reflection: String = "",
    val tradedAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedDirection: TradeDirection
        get() = TradeDirection.entries.firstOrNull { it.name == direction } ?: TradeDirection.LONG

    val parsedOutcome: TradeOutcome
        get() = TradeOutcome.entries.firstOrNull { it.name == outcome } ?: TradeOutcome.OPEN

    val parsedVerdict: StrategyVerdict
        get() = StrategyVerdict.entries.firstOrNull { it.name == verdict } ?: StrategyVerdict.FOLLOWED
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DisciplineAnalytics(
    val totalTrades: Int = 0,
    val followedCount: Int = 0,
    val partialCount: Int = 0,
    val violatedCount: Int = 0,
    val disciplineScorePercent: Int = 100,
    val winRatePercent: Int = 0,
    val netPnl: Double = 0.0,
    val averageRR: Double = 0.0,
    val currentStreak: Int = 0,
    val todayTradeCount: Int = 0,
    val todayLossPercent: Double = 0.0,
    val isOvertradingToday: Boolean = false
)

enum class RuleAuditStatus(val label: String) {
    FOLLOWED("Followed"),
    NOT_FOLLOWED("Not Followed"),
    UNCLEAR("Needs Check")
}

data class RuleAuditFinding(
    val ruleId: String,
    val ruleTitle: String,
    val status: RuleAuditStatus,
    val reason: String
)

enum class OvertradeLevel(val label: String) {
    SAFE("No Overtrading"),
    WARNING("Near Daily Limit"),
    OVERTRADING("Overtrading Detected")
}

data class TradeImageAuditResult(
    val symbol: String = "",
    val direction: TradeDirection? = null,
    val entryPrice: Double = 0.0,
    val stopLoss: Double = 0.0,
    val targetPrice: Double = 0.0,
    val exitPrice: Double = 0.0,
    val pnlAmount: Double = 0.0,
    val outcome: TradeOutcome? = null,
    val estimatedRiskPercent: Double = 0.0,
    val tradesVisibleInImage: Int = 1,
    val overtradeLevel: OvertradeLevel = OvertradeLevel.SAFE,
    val isOvertrading: Boolean = false,
    val overtradeReason: String = "",
    val ruleFindings: List<RuleAuditFinding> = emptyList(),
    val summary: String = ""
)

sealed interface AiAuditUiState {
    data object Idle : AiAuditUiState
    data object Analyzing : AiAuditUiState
    data class Success(val result: TradeImageAuditResult) : AiAuditUiState
    data class Error(val message: String) : AiAuditUiState
}

object RiskMath {
    fun calculatePlannedRR(
        direction: TradeDirection,
        entryPrice: Double,
        stopLoss: Double,
        targetPrice: Double
    ): Double {
        if (entryPrice <= 0.0 || stopLoss <= 0.0 || targetPrice <= 0.0) return 0.0
        val risk = when (direction) {
            TradeDirection.LONG -> entryPrice - stopLoss
            TradeDirection.SHORT -> stopLoss - entryPrice
        }
        val reward = when (direction) {
            TradeDirection.LONG -> targetPrice - entryPrice
            TradeDirection.SHORT -> entryPrice - targetPrice
        }
        if (risk <= 0.0 || reward <= 0.0) return 0.0
        return reward / risk
    }

    fun calculateStopDistancePercent(entryPrice: Double, stopLoss: Double): Double {
        if (entryPrice <= 0.0 || stopLoss <= 0.0) return 0.0
        return (abs(entryPrice - stopLoss) / entryPrice) * 100.0
    }

    fun calculateRecommendedPositionUnits(
        accountCapital: Double,
        maxRiskPercent: Double,
        entryPrice: Double,
        stopLoss: Double
    ): Double {
        val riskPerUnit = abs(entryPrice - stopLoss)
        if (accountCapital <= 0.0 || maxRiskPercent <= 0.0 || riskPerUnit <= 0.0) return 0.0
        val maxRiskAmount = accountCapital * (maxRiskPercent / 100.0)
        return maxRiskAmount / riskPerUnit
    }

    fun computeVerdict(
        followedCount: Int,
        totalEvaluated: Int,
        riskViolation: Boolean
    ): StrategyVerdict {
        if (totalEvaluated == 0) {
            return if (riskViolation) StrategyVerdict.VIOLATED else StrategyVerdict.FOLLOWED
        }
        val pct = (followedCount * 100) / totalEvaluated
        return when {
            !riskViolation && followedCount == totalEvaluated -> StrategyVerdict.FOLLOWED
            pct >= 60 && !riskViolation -> StrategyVerdict.PARTIAL
            followedCount > 0 -> StrategyVerdict.PARTIAL
            else -> StrategyVerdict.VIOLATED
        }
    }
}
