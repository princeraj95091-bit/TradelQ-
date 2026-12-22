package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ScreenshotStorage
import com.example.model.AiAuditUiState
import com.example.model.OvertradeLevel
import com.example.model.RiskMath
import com.example.model.RiskStrategy
import com.example.model.RuleAuditStatus
import com.example.model.TradeDirection
import com.example.model.TradeEntry
import com.example.model.TradeOutcome
import com.example.model.TradingRule
import com.example.ui.components.TradeScreenshotImage
import com.example.ui.components.VerdictBadge
import com.example.ui.components.formatCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTradeGuardColors
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogTradeScreen(
    strategy: RiskStrategy,
    rules: List<TradingRule>,
    todayTradeCount: Int,
    todayLossPercent: Double,
    aiAuditState: AiAuditUiState,
    onAnalyzeScreenshot: (String) -> Unit,
    onClearAiAudit: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenRules: () -> Unit,
    onSaveTrade: (TradeEntry, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tradeColors = LocalTradeGuardColors.current

    val activeRules = remember(rules) { rules.filter { it.active } }
    val ruleChecks = remember(activeRules) {
        mutableStateMapOf<String, Boolean>().apply {
            activeRules.forEach { put(it.id, true) }
        }
    }

    var symbol by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(TradeDirection.LONG) }
    var entryText by remember { mutableStateOf("") }
    var stopLossText by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var exitText by remember { mutableStateOf("") }
    var riskPercentText by remember { mutableStateOf(strategy.maxRiskPercent.toString()) }
    var pnlText by remember { mutableStateOf("") }
    var outcome by remember { mutableStateOf(TradeOutcome.OPEN) }
    var notes by remember { mutableStateOf("") }
    var reflection by remember { mutableStateOf("") }

    var localScreenshotPath by remember { mutableStateOf<String?>(null) }
    var screenshotBase64 by remember { mutableStateOf<String?>(null) }
    var isProcessingScreenshot by remember { mutableStateOf(false) }
    var screenshotError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val aiResult = (aiAuditState as? AiAuditUiState.Success)?.result
    val findingsByRuleId = remember(aiResult) {
        aiResult?.ruleFindings?.associateBy { it.ruleId }.orEmpty()
    }

    // Apply AI-extracted fields and rule audit verdicts whenever a new AI audit succeeds
    LaunchedEffect(aiResult) {
        if (aiResult != null) {
            if (symbol.isBlank() && aiResult.symbol.isNotBlank()) {
                symbol = aiResult.symbol
            }
            if (aiResult.direction != null) {
                direction = aiResult.direction
            }
            if (entryText.isBlank() && aiResult.entryPrice > 0.0) {
                entryText = aiResult.entryPrice.toBigDecimal().stripTrailingZeros().toPlainString()
            }
            if (stopLossText.isBlank() && aiResult.stopLoss > 0.0) {
                stopLossText = aiResult.stopLoss.toBigDecimal().stripTrailingZeros().toPlainString()
            }
            if (targetText.isBlank() && aiResult.targetPrice > 0.0) {
                targetText = aiResult.targetPrice.toBigDecimal().stripTrailingZeros().toPlainString()
            }
            if (exitText.isBlank() && aiResult.exitPrice > 0.0) {
                exitText = aiResult.exitPrice.toBigDecimal().stripTrailingZeros().toPlainString()
            }
            if (aiResult.outcome != null) {
                outcome = aiResult.outcome
            }
            if (pnlText.isBlank() && aiResult.pnlAmount != 0.0) {
                pnlText = aiResult.pnlAmount.toBigDecimal().stripTrailingZeros().toPlainString()
            }
            if (aiResult.estimatedRiskPercent > 0.0) {
                riskPercentText = String.format(Locale.US, "%.2f", aiResult.estimatedRiskPercent)
            }
            aiResult.ruleFindings.forEach { finding ->
                ruleChecks[finding.ruleId] = (finding.status == RuleAuditStatus.FOLLOWED)
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingScreenshot = true
            screenshotError = null
            onClearAiAudit()
            scope.launch {
                val res = ScreenshotStorage.saveFromUri(context, uri)
                isProcessingScreenshot = false
                res.onSuccess { processed ->
                    localScreenshotPath = processed.localPath
                    screenshotBase64 = processed.base64Thumbnail
                    onAnalyzeScreenshot(processed.localPath)
                }.onFailure { err ->
                    screenshotError = err.message ?: "Failed to attach screenshot"
                }
            }
        }
    }

    val entryVal = entryText.toDoubleOrNull() ?: 0.0
    val stopVal = stopLossText.toDoubleOrNull() ?: 0.0
    val targetVal = targetText.toDoubleOrNull() ?: 0.0
    val riskPctVal = riskPercentText.toDoubleOrNull() ?: strategy.maxRiskPercent

    val plannedRR = RiskMath.calculatePlannedRR(direction, entryVal, stopVal, targetVal)
    val suggestedUnits = RiskMath.calculateRecommendedPositionUnits(
        accountCapital = strategy.accountCapital,
        maxRiskPercent = strategy.maxRiskPercent,
        entryPrice = entryVal,
        stopLoss = stopVal
    )

    val slMissingViolation = strategy.requireStopLoss && stopVal <= 0.0
    val riskExceededViolation = riskPctVal > strategy.maxRiskPercent
    val rrViolation = targetVal > 0.0 && stopVal > 0.0 && plannedRR < strategy.minRiskReward
    val tradesAdded = aiResult?.tradesVisibleInImage?.coerceAtLeast(1) ?: 1
    val projectedDailyTrades = todayTradeCount + tradesAdded
    val dailyCapViolation = projectedDailyTrades > strategy.maxTradesPerDay
    val dailyLossViolation = todayLossPercent >= strategy.maxDailyLossPercent
    val overtradeDetected = dailyCapViolation || dailyLossViolation || (aiResult?.isOvertrading == true)
    val hasRiskViolation = slMissingViolation || riskExceededViolation || overtradeDetected

    val followedRules = activeRules.filter { ruleChecks[it.id] == true }
    val brokenRules = activeRules.filter { ruleChecks[it.id] != true }
    val compliancePct = if (activeRules.isEmpty()) {
        if (hasRiskViolation) 50 else 100
    } else {
        val base = (followedRules.size * 100) / activeRules.size
        if (hasRiskViolation) (base - 20).coerceAtLeast(0) else base
    }
    val liveVerdict = RiskMath.computeVerdict(
        followedCount = followedRules.size,
        totalEvaluated = activeRules.size,
        riskViolation = hasRiskViolation
    )

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Upload & Verify Trade") },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Screenshot Proof & AI Vision Rule / Overtrade Verification
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = tradeColors.gold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "1. Send Trade Image for Auto-Audit",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = "Upload your chart or broker order screenshot. The app inspects which rules you followed and checks for overtrading.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (localScreenshotPath != null || screenshotBase64 != null) {
                                TradeScreenshotImage(
                                    localPath = localScreenshotPath,
                                    base64 = screenshotBase64,
                                    contentDescription = "Uploaded trade screenshot",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                        .clip(RoundedCornerShape(16.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            if (screenshotError != null) {
                                Text(
                                    text = screenshotError ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tradeColors.loss
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isProcessingScreenshot && aiAuditState !is AiAuditUiState.Analyzing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("upload_screenshot_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    if (isProcessingScreenshot) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Loading Image...")
                                    } else {
                                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (localScreenshotPath == null) "Upload Trade Image"
                                            else "Change Image"
                                        )
                                    }
                                }

                                val currentPath = localScreenshotPath
                                if (currentPath != null && aiAuditState !is AiAuditUiState.Analyzing) {
                                    OutlinedButton(
                                        onClick = { onAnalyzeScreenshot(currentPath) },
                                        modifier = Modifier
                                            .height(50.dp)
                                            .testTag("reanalyze_screenshot_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Re-check image")
                                        Spacer(Modifier.width(4.dp))
                                        Text("Check")
                                    }
                                }
                            }
                        }
                    }
                }

                // AI Analysis Result / Loading / Error Card
                when (aiAuditState) {
                    is AiAuditUiState.Analyzing -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 3.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "Checking rules & overtrading...",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Scanning trade image against your ${activeRules.size} active rules and daily ${strategy.maxTradesPerDay}-trade limit.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is AiAuditUiState.Error -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = tradeColors.lossContainer.copy(alpha = 0.6f)),
                                border = BorderStroke(1.dp, tradeColors.loss.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ReportProblem,
                                            contentDescription = null,
                                            tint = tradeColors.loss
                                        )
                                        Text(
                                            text = "Image Inspection Failed",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tradeColors.onLossContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = aiAuditState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tradeColors.onLossContainer
                                    )
                                    val path = localScreenshotPath
                                    if (path != null) {
                                        OutlinedButton(onClick = { onAnalyzeScreenshot(path) }) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Retry Inspection")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is AiAuditUiState.Success -> {
                        val res = aiAuditState.result
                        item {
                            OvertradeAndSummaryCard(
                                result = res,
                                todayTradeCount = todayTradeCount,
                                maxTradesPerDay = strategy.maxTradesPerDay.toInt(),
                                currencySymbol = strategy.currencySymbol
                            )
                        }
                    }

                    is AiAuditUiState.Idle -> Unit
                }

                // 2. Trade Setup & Prices (auto-filled from image when detected, editable anytime)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "2. Trade Setup & Prices",
                                style = MaterialTheme.typography.titleMedium
                            )

                            OutlinedTextField(
                                value = symbol,
                                onValueChange = { if (it.length <= 30) symbol = it.uppercase() },
                                label = { Text("Symbol / Pair (e.g. NIFTY, BTCUSDT)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("trade_symbol_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TradeDirection.entries.forEach { dir ->
                                    FilterChip(
                                        selected = direction == dir,
                                        onClick = { direction = dir },
                                        label = { Text(dir.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("direction_${dir.name.lowercase()}")
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = entryText,
                                    onValueChange = { entryText = it },
                                    label = { Text("Entry Price") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("trade_entry_input")
                                )
                                OutlinedTextField(
                                    value = stopLossText,
                                    onValueChange = { stopLossText = it },
                                    label = { Text("Stop Loss") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("trade_sl_input")
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = targetText,
                                    onValueChange = { targetText = it },
                                    label = { Text("Target Price") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("trade_target_input")
                                )
                                OutlinedTextField(
                                    value = riskPercentText,
                                    onValueChange = { riskPercentText = it },
                                    label = { Text("Risk % Taken") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("trade_risk_pct_input")
                                )
                            }

                            Text(
                                text = "Outcome",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TradeOutcome.entries.forEach { itemOutcome ->
                                    FilterChip(
                                        selected = outcome == itemOutcome,
                                        onClick = { outcome = itemOutcome },
                                        label = { Text(itemOutcome.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (outcome != TradeOutcome.OPEN) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = exitText,
                                        onValueChange = { exitText = it },
                                        label = { Text("Exit Price") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = pnlText,
                                        onValueChange = { pnlText = it },
                                        label = { Text("P&L (${strategy.currencySymbol})") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Risk Management & Overtrade Guardrail Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            1.dp,
                            if (hasRiskViolation) tradeColors.loss.copy(alpha = 0.5f)
                            else tradeColors.profit.copy(alpha = 0.4f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = if (hasRiskViolation) tradeColors.loss else tradeColors.profit
                                )
                                Text(
                                    text = "Risk & Overtrade Guardrail",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Planned R:R  1:${String.format(Locale.US, "%.2f", plannedRR)}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.sp,
                                    color = if (rrViolation) tradeColors.caution else tradeColors.profit
                                )
                                if (suggestedUnits > 0.0) {
                                    Text(
                                        text = "Max Qty: ${String.format(Locale.US, "%.2f", suggestedUnits)}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 13.sp,
                                        color = tradeColors.info
                                    )
                                }
                            }

                            GuardrailCheckRow(
                                passed = !slMissingViolation,
                                label = if (strategy.requireStopLoss) "Mandatory Stop-Loss set" else "Stop-Loss check"
                            )
                            GuardrailCheckRow(
                                passed = !riskExceededViolation,
                                label = "Risk ${String.format(Locale.US, "%.1f", riskPctVal)}% within ${strategy.maxRiskPercent}% limit (${formatCurrency(strategy.accountCapital * (strategy.maxRiskPercent / 100.0), strategy.currencySymbol)})"
                            )
                            if (targetVal > 0.0 && stopVal > 0.0) {
                                GuardrailCheckRow(
                                    passed = !rrViolation,
                                    label = "R:R 1:${String.format(Locale.US, "%.1f", plannedRR)} vs min 1:${strategy.minRiskReward}"
                                )
                            }
                            GuardrailCheckRow(
                                passed = !overtradeDetected,
                                label = if (overtradeDetected) {
                                    "OVERTRADING: $projectedDailyTrades/${strategy.maxTradesPerDay} trades today · Loss ${String.format(Locale.US, "%.1f", todayLossPercent)}%/${strategy.maxDailyLossPercent}%"
                                } else {
                                    "No Overtrading ($projectedDailyTrades / ${strategy.maxTradesPerDay} max trades today)"
                                }
                            )
                        }
                    }
                }

                // 3. Rules Checklist Verification (with per-rule AI evidence when available)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "3. Rules Followed Check",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                VerdictBadge(
                                    verdict = liveVerdict,
                                    compliancePercent = compliancePct
                                )
                            }

                            if (activeRules.isEmpty()) {
                                Text(
                                    text = "You haven't added active rules yet. Add rules to track rule-by-rule compliance on every trade.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(onClick = onOpenRules) {
                                    Text("Go to Rules & Strategy")
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${followedRules.size} followed · ${brokenRules.size} not followed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row {
                                        TextButton(onClick = {
                                            activeRules.forEach { ruleChecks[it.id] = true }
                                        }) { Text("All Yes") }
                                        TextButton(onClick = {
                                            activeRules.forEach { ruleChecks[it.id] = false }
                                        }) { Text("Clear") }
                                    }
                                }
                            }
                        }
                    }
                }

                items(activeRules, key = { it.id }) { rule ->
                    val checked = ruleChecks[rule.id] == true
                    val aiFinding = findingsByRuleId[rule.id]
                    Surface(
                        color = if (checked) tradeColors.profitContainer.copy(alpha = 0.45f)
                        else tradeColors.lossContainer.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            if (checked) tradeColors.profit.copy(alpha = 0.35f)
                            else tradeColors.loss.copy(alpha = 0.35f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { ruleChecks[rule.id] = !checked }
                            .testTag("rule_check_${rule.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (checked) "Rule followed" else "Rule not followed",
                                tint = if (checked) tradeColors.profit else tradeColors.loss,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = rule.parsedCategory.label + if (checked) " · Followed" else " · Not Followed",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (checked) tradeColors.profit else tradeColors.loss
                                    )
                                    if (aiFinding != null) {
                                        val badgeColor = when (aiFinding.status) {
                                            RuleAuditStatus.FOLLOWED -> tradeColors.profit
                                            RuleAuditStatus.NOT_FOLLOWED -> tradeColors.loss
                                            RuleAuditStatus.UNCLEAR -> tradeColors.caution
                                        }
                                        val badgeIcon = when (aiFinding.status) {
                                            RuleAuditStatus.FOLLOWED -> Icons.Default.CheckCircle
                                            RuleAuditStatus.NOT_FOLLOWED -> Icons.Default.Cancel
                                            RuleAuditStatus.UNCLEAR -> Icons.Default.HelpOutline
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = badgeIcon,
                                                contentDescription = null,
                                                tint = badgeColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "AI: ${aiFinding.status.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = rule.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                if (aiFinding != null && aiFinding.reason.isNotBlank()) {
                                    Text(
                                        text = aiFinding.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Notes & Reflection + Submit
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { if (it.length <= 800) notes = it },
                                label = { Text("Setup Notes (optional)") },
                                placeholder = { Text("Why I entered this trade...") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = reflection,
                                onValueChange = { if (it.length <= 800) reflection = it },
                                label = { Text("Discipline Reflection (optional)") },
                                placeholder = { Text("Did I stick to my stop-loss & avoid overtrading?") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (formError != null) {
                                Text(
                                    text = formError ?: "",
                                    color = tradeColors.loss,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Button(
                                onClick = {
                                    val cleanSym = symbol.trim()
                                    if (cleanSym.isBlank()) {
                                        formError = "Please enter an instrument symbol."
                                        return@Button
                                    }
                                    if (entryVal <= 0.0) {
                                        formError = "Please enter a valid Entry Price (> 0)."
                                        return@Button
                                    }
                                    formError = null
                                    isSaving = true

                                    val rawPnl = pnlText.toDoubleOrNull() ?: 0.0
                                    val normalizedPnl = when (outcome) {
                                        TradeOutcome.LOSS -> if (rawPnl > 0) -rawPnl else rawPnl
                                        TradeOutcome.WIN -> if (rawPnl < 0) -rawPnl else rawPnl
                                        TradeOutcome.BREAKEVEN -> 0.0
                                        TradeOutcome.OPEN -> 0.0
                                    }

                                    val finalNotes = buildString {
                                        if (notes.isNotBlank()) append(notes.trim())
                                        else if (aiResult != null && aiResult.summary.isNotBlank()) {
                                            append(aiResult.summary)
                                        }
                                    }.take(800)

                                    val finalReflection = buildString {
                                        if (overtradeDetected) {
                                            append("[OVERTRADING] ")
                                            if (aiResult != null && aiResult.overtradeReason.isNotBlank()) {
                                                append(aiResult.overtradeReason)
                                            } else {
                                                append("Exceeded daily risk or max $projectedDailyTrades/${strategy.maxTradesPerDay} trades limit.")
                                            }
                                            if (reflection.isNotBlank()) append("\n")
                                        }
                                        if (reflection.isNotBlank()) append(reflection.trim())
                                    }.take(800)

                                    val entry = TradeEntry(
                                        symbol = cleanSym,
                                        direction = direction.name,
                                        entryPrice = entryVal,
                                        stopLoss = stopVal,
                                        targetPrice = targetVal,
                                        exitPrice = exitText.toDoubleOrNull() ?: 0.0,
                                        pnlAmount = normalizedPnl,
                                        riskPercent = riskPctVal.coerceIn(0.0, 100.0),
                                        plannedRR = plannedRR,
                                        outcome = outcome.name,
                                        verdict = liveVerdict.name,
                                        followedRuleIds = followedRules.map { it.id },
                                        brokenRuleIds = brokenRules.map { it.id },
                                        followedRuleTitles = followedRules.map { it.title },
                                        brokenRuleTitles = brokenRules.map { it.title },
                                        totalActiveRules = activeRules.size.toLong(),
                                        compliancePercent = compliancePct.toLong(),
                                        screenshotAttached = localScreenshotPath != null || screenshotBase64 != null,
                                        localScreenshotPath = localScreenshotPath,
                                        screenshotBase64 = screenshotBase64,
                                        notes = finalNotes,
                                        reflection = finalReflection,
                                        tradedAtMillis = System.currentTimeMillis()
                                    )
                                    onSaveTrade(entry) { ok ->
                                        isSaving = false
                                        if (ok) onNavigateBack()
                                    }
                                },
                                enabled = !isSaving && !isProcessingScreenshot,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("save_trade_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = "Save Trade & Strategy Audit",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OvertradeAndSummaryCard(
    result: com.example.model.TradeImageAuditResult,
    todayTradeCount: Int,
    maxTradesPerDay: Int,
    currencySymbol: String
) {
    val tradeColors = LocalTradeGuardColors.current
    val bg: androidx.compose.ui.graphics.Color
    val borderCol: androidx.compose.ui.graphics.Color
    val fg: androidx.compose.ui.graphics.Color
    val icon: androidx.compose.ui.graphics.vector.ImageVector
    when (result.overtradeLevel) {
        OvertradeLevel.SAFE -> {
            bg = tradeColors.profitContainer.copy(alpha = 0.55f)
            borderCol = tradeColors.profit.copy(alpha = 0.55f)
            fg = tradeColors.profit
            icon = Icons.Default.CheckCircle
        }
        OvertradeLevel.WARNING -> {
            bg = tradeColors.goldContainer.copy(alpha = 0.65f)
            borderCol = tradeColors.gold.copy(alpha = 0.6f)
            fg = tradeColors.gold
            icon = Icons.Default.Warning
        }
        OvertradeLevel.OVERTRADING -> {
            bg = tradeColors.lossContainer.copy(alpha = 0.7f)
            borderCol = tradeColors.loss.copy(alpha = 0.7f)
            fg = tradeColors.loss
            icon = Icons.Default.ReportProblem
        }
    }

    val followedCount = result.ruleFindings.count { it.status == RuleAuditStatus.FOLLOWED }
    val brokenCount = result.ruleFindings.count { it.status == RuleAuditStatus.NOT_FOLLOWED }

    Surface(
        color = bg,
        border = BorderStroke(1.dp, borderCol),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_audit_result_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg
                    )
                    Text(
                        text = result.overtradeLevel.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = fg
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${todayTradeCount + result.tradesVisibleInImage}/$maxTradesPerDay today",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (result.overtradeReason.isNotBlank()) {
                Text(
                    text = result.overtradeReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (result.summary.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Text(
                    text = result.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Followed: $followedCount",
                        style = MaterialTheme.typography.labelMedium,
                        color = tradeColors.profit,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Not Followed: $brokenCount",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (brokenCount > 0) tradeColors.loss else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
                if (result.pnlAmount != 0.0) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = formatCurrency(result.pnlAmount, currencySymbol),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (result.pnlAmount >= 0) tradeColors.profit else tradeColors.loss,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuardrailCheckRow(
    passed: Boolean,
    label: String
) {
    val tradeColors = LocalTradeGuardColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (passed) Icons.Default.CheckCircle else Icons.Default.Cancel,
            contentDescription = null,
            tint = if (passed) tradeColors.profit else tradeColors.loss,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (passed) MaterialTheme.colorScheme.onSurface else tradeColors.loss
        )
    }
}
