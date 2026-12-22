package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.OvertradeLevel
import com.example.model.RiskStrategy
import com.example.model.RuleAuditFinding
import com.example.model.RuleAuditStatus
import com.example.model.TradeDirection
import com.example.model.TradeImageAuditResult
import com.example.model.TradeOutcome
import com.example.model.TradingRule
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

class TradeImageAuditor {

    private val auditSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "symbol" to Schema.string(description = "Instrument symbol or pair visible in the trade screenshot, uppercase, or empty string if unclear"),
                "direction" to Schema.enumeration(
                    values = listOf("LONG", "SHORT", "UNKNOWN"),
                    description = "Trade direction detected from chart position or broker order"
                ),
                "entryPrice" to Schema.double(description = "Detected entry price, or 0.0 if not visible"),
                "stopLoss" to Schema.double(description = "Detected stop-loss price, or 0.0 if missing or not visible"),
                "targetPrice" to Schema.double(description = "Detected take-profit/target price, or 0.0 if missing or not visible"),
                "exitPrice" to Schema.double(description = "Detected exit price if closed, or 0.0 if still open or unclear"),
                "pnlAmount" to Schema.double(description = "Detected realized or unrealized profit/loss numeric value, negative if loss, or 0.0 if unclear"),
                "outcome" to Schema.enumeration(
                    values = listOf("WIN", "LOSS", "BREAKEVEN", "OPEN", "UNKNOWN"),
                    description = "Outcome visible in screenshot"
                ),
                "estimatedRiskPercent" to Schema.double(description = "Estimated % of capital risked if inferable from SL/P&L vs account capital, or 0.0 if unclear"),
                "tradesVisibleInImage" to Schema.integer(description = "Number of distinct trades, orders, or executions visible in this screenshot (minimum 1)"),
                "imageShowsOvertrading" to Schema.boolean(description = "True if the screenshot shows multiple rapid orders, revenge entries, excessive trade count, or over-leveraging"),
                "overtradeReason" to Schema.string(description = "Short 1-sentence explanation of overtrading check combining image executions and daily trade/loss limits"),
                "summary" to Schema.string(description = "Concise 1-2 sentence overall audit summary of what the trade screenshot shows"),
                "ruleEvaluations" to Schema.array(
                    description = "Evaluation for each active trading rule provided in the prompt",
                    items = Schema.obj(
                        properties = mapOf(
                            "ruleId" to Schema.string(description = "Exact ruleId string provided in the prompt"),
                            "status" to Schema.enumeration(
                                values = listOf("FOLLOWED", "NOT_FOLLOWED", "UNCLEAR"),
                                description = "FOLLOWED if screenshot supports compliance, NOT_FOLLOWED if screenshot violates or lacks required proof (e.g. missing SL), UNCLEAR if mindset/off-chart rule cannot be confirmed visually"
                            ),
                            "reason" to Schema.string(description = "Short 1-sentence evidence from the screenshot for this rule")
                        )
                    )
                )
            )
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = auditSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeTradeScreenshot(
        bitmap: Bitmap,
        rules: List<TradingRule>,
        strategy: RiskStrategy,
        todayTradeCount: Int,
        todayLossPercent: Double
    ): TradeImageAuditResult {
        val activeRules = rules.filter { it.active }
        val rulesBlock = if (activeRules.isEmpty()) {
            "No custom rules configured yet."
        } else {
            activeRules.joinToString("\n") { rule ->
                "- ruleId=\"${rule.id}\" | category=${rule.parsedCategory.label} | rule=\"${rule.title}\""
            }
        }

        val promptText = """
            You are an expert trading risk & discipline auditor inspecting a trader's uploaded trade screenshot (chart, TradingView position tool, or broker order/P&L screen).

            TRADER RISK MANAGEMENT STRATEGY:
            - Strategy Name: ${strategy.strategyName}
            - Account Capital: ${strategy.currencySymbol}${strategy.accountCapital}
            - Max Risk Per Trade: ${strategy.maxRiskPercent}%
            - Minimum Risk:Reward Ratio: 1:${strategy.minRiskReward}
            - Max Daily Loss Cap: ${strategy.maxDailyLossPercent}%
            - Max Trades Per Day: ${strategy.maxTradesPerDay}
            - Mandatory Stop-Loss: ${strategy.requireStopLoss}
            - Strategy Notes: ${strategy.notes}

            TODAY'S SESSION CONTEXT BEFORE THIS SCREENSHOT:
            - Trades already logged today: $todayTradeCount
            - Daily loss realized so far today: ${String.format(Locale.US, "%.2f", todayLossPercent)}%

            ACTIVE TRADING RULES TO VERIFY:
            $rulesBlock

            TASKS:
            1. Read visible trade execution/chart numbers carefully (symbol, LONG/SHORT, entryPrice, stopLoss, targetPrice, exitPrice, pnlAmount, outcome, estimatedRiskPercent). Set 0.0 or UNKNOWN if truly not visible.
            2. Count how many separate trades/executions/orders are visible in this screenshot (`tradesVisibleInImage`, at least 1).
            3. Evaluate EVERY active rule listed above using its exact `ruleId`:
               - Mark `FOLLOWED` when the screenshot clearly shows compliance (e.g., visible hard stop-loss on chart/order, good R:R box >= ${strategy.minRiskReward}, clean breakout/candle close).
               - Mark `NOT_FOLLOWED` when the screenshot shows a violation (e.g., missing stop-loss when required, R:R below 1:${strategy.minRiskReward}, over-risking > ${strategy.maxRiskPercent}%, chasing extended candle, multiple rapid/revenge orders).
               - Mark `UNCLEAR` only if the rule cannot be visually verified from this image (e.g., an internal mindset rule with no visual sign of violation).
            4. Assess OVERTRADING (`imageShowsOvertrading` and `overtradeReason`):
               - Flag overtrading if the screenshot shows multiple rapid orders/re-entries/revenge trades, OR if `todayTradeCount + tradesVisibleInImage > ${strategy.maxTradesPerDay}`, OR if `todayLossPercent >= ${strategy.maxDailyLossPercent}`.
        """.trimIndent()

        val prompt = content {
            image(bitmap)
            text(promptText)
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty audit response.")
        }

        return parseResponse(
            jsonString = jsonString,
            activeRules = activeRules,
            strategy = strategy,
            todayTradeCount = todayTradeCount,
            todayLossPercent = todayLossPercent
        )
    }

    private fun parseResponse(
        jsonString: String,
        activeRules: List<TradingRule>,
        strategy: RiskStrategy,
        todayTradeCount: Int,
        todayLossPercent: Double
    ): TradeImageAuditResult {
        val json = JSONObject(jsonString)

        val symbol = json.optString("symbol", "").trim().uppercase().take(30)
        val direction = when (json.optString("direction", "UNKNOWN").uppercase()) {
            "LONG" -> TradeDirection.LONG
            "SHORT" -> TradeDirection.SHORT
            else -> null
        }
        val entryPrice = json.optDouble("entryPrice", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
        val stopLoss = json.optDouble("stopLoss", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
        val targetPrice = json.optDouble("targetPrice", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
        val exitPrice = json.optDouble("exitPrice", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
        val pnlAmount = json.optDouble("pnlAmount", 0.0).takeIf { !it.isNaN() } ?: 0.0
        val outcome = when (json.optString("outcome", "UNKNOWN").uppercase()) {
            "WIN" -> TradeOutcome.WIN
            "LOSS" -> TradeOutcome.LOSS
            "BREAKEVEN" -> TradeOutcome.BREAKEVEN
            "OPEN" -> TradeOutcome.OPEN
            else -> null
        }
        val estimatedRiskPct = json.optDouble("estimatedRiskPercent", 0.0)
            .takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0
        val tradesVisible = json.optInt("tradesVisibleInImage", 1).coerceIn(1, 50)
        val imageShowsOvertrading = json.optBoolean("imageShowsOvertrading", false)
        val aiOvertradeReason = json.optString("overtradeReason", "").trim()
        val summary = json.optString("summary", "").trim()

        val evalArray = json.optJSONArray("ruleEvaluations")
        val parsedByRuleId = mutableMapOf<String, Pair<RuleAuditStatus, String>>()
        if (evalArray != null) {
            for (i in 0 until evalArray.length()) {
                val item = evalArray.optJSONObject(i) ?: continue
                val id = item.optString("ruleId", "").trim()
                if (id.isBlank()) continue
                val status = when (item.optString("status", "UNCLEAR").uppercase()) {
                    "FOLLOWED" -> RuleAuditStatus.FOLLOWED
                    "NOT_FOLLOWED" -> RuleAuditStatus.NOT_FOLLOWED
                    else -> RuleAuditStatus.UNCLEAR
                }
                val reason = item.optString("reason", "").trim()
                parsedByRuleId[id] = status to reason
            }
        }

        val findings = activeRules.map { rule ->
            val match = parsedByRuleId[rule.id]
            RuleAuditFinding(
                ruleId = rule.id,
                ruleTitle = rule.title,
                status = match?.first ?: RuleAuditStatus.UNCLEAR,
                reason = match?.second?.ifBlank { "Check visually against your setup." }
                    ?: "Could not verify automatically from this image."
            )
        }

        val projectedTodayTrades = todayTradeCount + tradesVisible
        val maxDailyTrades = strategy.maxTradesPerDay.toInt().coerceAtLeast(1)
        val exceedsDailyTradeCap = projectedTodayTrades > maxDailyTrades
        val exceedsDailyLossCap = todayLossPercent >= strategy.maxDailyLossPercent
        val atDailyTradeLimit = projectedTodayTrades == maxDailyTrades

        val isOvertrading = imageShowsOvertrading || exceedsDailyTradeCap || exceedsDailyLossCap
        val overtradeLevel = when {
            isOvertrading -> OvertradeLevel.OVERTRADING
            atDailyTradeLimit || todayLossPercent >= (strategy.maxDailyLossPercent * 0.75) -> OvertradeLevel.WARNING
            else -> OvertradeLevel.SAFE
        }

        val finalOvertradeReason = buildString {
            if (exceedsDailyTradeCap) {
                append("Daily limit exceeded ($projectedTodayTrades of $maxDailyTrades max trades/day). ")
            }
            if (exceedsDailyLossCap) {
                append("Daily loss cap reached (${String.format(Locale.US, "%.1f", todayLossPercent)}% / ${strategy.maxDailyLossPercent}%). ")
            }
            if (aiOvertradeReason.isNotBlank()) {
                append(aiOvertradeReason)
            } else if (!exceedsDailyTradeCap && !exceedsDailyLossCap) {
                append("$tradesVisible trade(s) visible in image; within $maxDailyTrades/day limit.")
            }
        }.trim()

        return TradeImageAuditResult(
            symbol = symbol,
            direction = direction,
            entryPrice = entryPrice,
            stopLoss = stopLoss,
            targetPrice = targetPrice,
            exitPrice = exitPrice,
            pnlAmount = pnlAmount,
            outcome = outcome,
            estimatedRiskPercent = estimatedRiskPct,
            tradesVisibleInImage = tradesVisible,
            overtradeLevel = overtradeLevel,
            isOvertrading = isOvertrading,
            overtradeReason = finalOvertradeReason,
            ruleFindings = findings,
            summary = summary
        )
    }

    private companion object {
        const val TAG = "TradeImageAuditor"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L

        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
