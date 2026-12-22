package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ScreenshotStorage
import com.example.data.TradeImageAuditor
import com.example.data.TradeRepository
import com.example.model.AiAuditUiState
import com.example.model.DisciplineAnalytics
import com.example.model.RiskStrategy
import com.example.model.RuleCategory
import com.example.model.StrategyVerdict
import com.example.model.TradeEntry
import com.example.model.TradeOutcome
import com.example.model.TradingRule
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class TradeGuardViewModel(
    private val repository: TradeRepository,
    private val currentUserId: String,
    private val tradeImageAuditor: TradeImageAuditor = TradeImageAuditor()
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private val _aiAuditState = MutableStateFlow<AiAuditUiState>(AiAuditUiState.Idle)
    val aiAuditState: StateFlow<AiAuditUiState> = _aiAuditState.asStateFlow()

    val strategyState: StateFlow<UiState<RiskStrategy>> = repository.observeStrategy(currentUserId)
        .map<RiskStrategy?, UiState<RiskStrategy>> { strategy ->
            UiState.Success(strategy ?: RiskStrategy(userId = currentUserId))
        }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreError(error, "Failed to load risk strategy")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val rulesState: StateFlow<UiState<List<TradingRule>>> = repository.observeRules(currentUserId)
        .map<List<TradingRule>, UiState<List<TradingRule>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreError(error, "Failed to load trading rules")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val tradesState: StateFlow<UiState<List<TradeEntry>>> = repository.observeTrades(currentUserId)
        .map<List<TradeEntry>, UiState<List<TradeEntry>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreError(error, "Failed to load trade journal")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val analytics: StateFlow<DisciplineAnalytics> = combine(tradesState, strategyState) { tradesUi, strategyUi ->
        val trades = (tradesUi as? UiState.Success)?.data ?: emptyList()
        val strategy = (strategyUi as? UiState.Success)?.data ?: RiskStrategy(userId = currentUserId)
        computeAnalytics(trades, strategy)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DisciplineAnalytics()
    )

    fun saveStrategy(strategy: RiskStrategy, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.saveStrategy(currentUserId, strategy)
            result.onSuccess {
                _events.tryEmit("Risk management strategy saved")
                onComplete(true)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Failed to save strategy")
                onComplete(false)
            }
        }
    }

    fun addRule(title: String, category: RuleCategory, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val currentCount = (rulesState.value as? UiState.Success)?.data?.size ?: 0
            val result = repository.addRule(currentUserId, title, category, currentCount + 1)
            result.onSuccess {
                _events.tryEmit("Trading rule added")
                onComplete(true)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Failed to add rule")
                onComplete(false)
            }
        }
    }

    fun seedStarterRules() {
        viewModelScope.launch {
            val result = repository.seedStarterRules(currentUserId)
            result.onSuccess {
                _events.tryEmit("Starter trading rules loaded")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Failed to load starter rules")
            }
        }
    }

    fun toggleRuleActive(ruleId: String, active: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleRuleActive(currentUserId, ruleId, active)
            result.onFailure { err ->
                _events.tryEmit(err.message ?: "Failed to update rule")
            }
        }
    }

    fun updateRule(ruleId: String, title: String, category: RuleCategory, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.updateRule(currentUserId, ruleId, title, category)
            result.onSuccess {
                _events.tryEmit("Rule updated")
                onComplete(true)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Failed to update rule")
                onComplete(false)
            }
        }
    }

    fun deleteRule(ruleId: String) {
        viewModelScope.launch {
            val result = repository.deleteRule(currentUserId, ruleId)
            result.onSuccess {
                _events.tryEmit("Rule removed")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Failed to delete rule")
            }
        }
    }

    fun logTrade(trade: TradeEntry, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = repository.addTrade(currentUserId, trade)
            result.onSuccess {
                _events.tryEmit("Trade logged & verified")
                onComplete(true)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Failed to log trade")
                onComplete(false)
            }
        }
    }

    fun updateTradeOutcome(
        tradeId: String,
        exitPrice: Double,
        pnlAmount: Double,
        outcome: TradeOutcome,
        reflection: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.updateTradeOutcome(
                userId = currentUserId,
                tradeId = tradeId,
                exitPrice = exitPrice,
                pnlAmount = pnlAmount,
                outcome = outcome,
                reflection = reflection
            )
            result.onSuccess {
                _events.tryEmit("Trade outcome updated")
                onComplete(true)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Failed to update trade")
                onComplete(false)
            }
        }
    }

    fun deleteTrade(tradeId: String, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteTrade(currentUserId, tradeId)
            result.onSuccess {
                _events.tryEmit("Trade deleted")
                onComplete(true)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Failed to delete trade")
                onComplete(false)
            }
        }
    }

    fun clearAiAudit() {
        _aiAuditState.value = AiAuditUiState.Idle
    }

    fun analyzeTradeScreenshot(
        localPath: String,
        rules: List<TradingRule>,
        strategy: RiskStrategy,
        todayTradeCount: Int,
        todayLossPercent: Double
    ) {
        viewModelScope.launch {
            _aiAuditState.value = AiAuditUiState.Analyzing
            var bitmap: android.graphics.Bitmap? = null
            try {
                bitmap = ScreenshotStorage.loadAnalysisBitmap(localPath)
                if (bitmap == null) {
                    _aiAuditState.value = AiAuditUiState.Error("Unable to load screenshot for inspection.")
                    return@launch
                }
                val result = tradeImageAuditor.analyzeTradeScreenshot(
                    bitmap = bitmap,
                    rules = rules,
                    strategy = strategy,
                    todayTradeCount = todayTradeCount,
                    todayLossPercent = todayLossPercent
                )
                _aiAuditState.value = AiAuditUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Trade screenshot analysis timed out", e)
                _aiAuditState.value = AiAuditUiState.Error(
                    "Screenshot analysis timed out. Please check your connection and tap Retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Trade screenshot analysis failed", e)
                _aiAuditState.value = AiAuditUiState.Error(
                    e.localizedMessage ?: "Could not analyze trade screenshot."
                )
            } finally {
                bitmap?.recycle()
            }
        }
    }

    private fun computeAnalytics(
        trades: List<TradeEntry>,
        strategy: RiskStrategy
    ): DisciplineAnalytics {
        if (trades.isEmpty()) return DisciplineAnalytics()

        val followed = trades.count { it.parsedVerdict == StrategyVerdict.FOLLOWED }
        val partial = trades.count { it.parsedVerdict == StrategyVerdict.PARTIAL }
        val violated = trades.count { it.parsedVerdict == StrategyVerdict.VIOLATED }
        val avgCompliance = trades.map { it.compliancePercent.toInt() }.average().toInt()

        val closed = trades.filter {
            it.parsedOutcome == TradeOutcome.WIN || it.parsedOutcome == TradeOutcome.LOSS
        }
        val wins = closed.count { it.parsedOutcome == TradeOutcome.WIN }
        val winRate = if (closed.isEmpty()) 0 else (wins * 100) / closed.size
        val netPnl = trades.sumOf { it.pnlAmount }
        val rrTrades = trades.filter { it.plannedRR > 0.0 }
        val avgRR = if (rrTrades.isEmpty()) 0.0 else rrTrades.map { it.plannedRR }.average()

        var streak = 0
        for (trade in trades.sortedByDescending { it.tradedAtMillis }) {
            if (trade.parsedVerdict == StrategyVerdict.FOLLOWED) streak++ else break
        }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.timeInMillis
        val todayTrades = trades.filter { it.tradedAtMillis >= startOfDay }
        val todayNetLoss = todayTrades.sumOf { it.pnlAmount }.let { if (it < 0.0) -it else 0.0 }
        val todayLossPct = if (strategy.accountCapital > 0.0) {
            (todayNetLoss / strategy.accountCapital) * 100.0
        } else 0.0

        val isOvertradingToday = todayTrades.size > strategy.maxTradesPerDay ||
            todayLossPct >= strategy.maxDailyLossPercent

        return DisciplineAnalytics(
            totalTrades = trades.size,
            followedCount = followed,
            partialCount = partial,
            violatedCount = violated,
            disciplineScorePercent = avgCompliance,
            winRatePercent = winRate,
            netPnl = netPnl,
            averageRR = avgRR,
            currentStreak = streak,
            todayTradeCount = todayTrades.size,
            todayLossPercent = todayLossPct,
            isOvertradingToday = isOvertradingToday
        )
    }

    private fun unwrapFirestoreError(error: Throwable, fallback: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return rootError.message ?: fallback
    }

    private companion object {
        const val TAG = "TradeGuardVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
