package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.RiskStrategy
import com.example.model.RuleCategory
import com.example.model.TradingRule
import com.example.model.UiState
import com.example.ui.components.formatCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTradeGuardColors

@Composable
fun RulesStrategyScreen(
    strategyState: UiState<RiskStrategy>,
    rulesState: UiState<List<TradingRule>>,
    onSaveStrategy: (RiskStrategy) -> Unit,
    onAddRule: (String, RuleCategory) -> Unit,
    onUpdateRule: (String, String, RuleCategory) -> Unit,
    onToggleRule: (String, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit,
    onSeedStarterRules: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<RuleCategory?>(null) }
    var showEditStrategyDialog by remember { mutableStateOf(false) }
    var showRuleDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<TradingRule?>(null) }

    val strategy = (strategyState as? UiState.Success)?.data ?: RiskStrategy()
    val tradeColors = LocalTradeGuardColors.current

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                RiskStrategyOverviewCard(
                    strategy = strategy,
                    onEditClick = { showEditStrategyDialog = true }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "My Trading Rules",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Checked on every trade before & after execution",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            editingRule = null
                            showRuleDialog = true
                        },
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("add_rule_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Rule")
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                    items(RuleCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            when (rulesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(
                            text = rulesState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                is UiState.Success -> {
                    val allRules = rulesState.data
                    val filtered = if (selectedCategory == null) allRules
                    else allRules.filter { it.parsedCategory == selectedCategory }

                    if (allRules.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "No trading rules written yet",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Write your own rules (e.g., wait for candle close, max 1% risk, hard stop loss) or load our pro starter checklist and customize it.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = onSeedStarterRules,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("seed_rules_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = tradeColors.profit,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Load 5 Starter Risk & Entry Rules")
                                    }
                                }
                            }
                        }
                    } else if (filtered.isEmpty()) {
                        item {
                            Text(
                                text = "No rules in ${selectedCategory?.label ?: "this category"}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { rule ->
                            RuleItemCard(
                                rule = rule,
                                onToggle = { active -> onToggleRule(rule.id, active) },
                                onEdit = {
                                    editingRule = rule
                                    showRuleDialog = true
                                },
                                onDelete = { onDeleteRule(rule.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditStrategyDialog) {
        EditStrategyDialog(
            initial = strategy,
            onDismiss = { showEditStrategyDialog = false },
            onSave = { updated ->
                onSaveStrategy(updated)
                showEditStrategyDialog = false
            }
        )
    }

    if (showRuleDialog) {
        AddOrEditRuleDialog(
            existing = editingRule,
            onDismiss = { showRuleDialog = false },
            onConfirm = { title, category ->
                val current = editingRule
                if (current == null) {
                    onAddRule(title, category)
                } else {
                    onUpdateRule(current.id, title, category)
                }
                showRuleDialog = false
            }
        )
    }
}

@Composable
private fun RiskStrategyOverviewCard(
    strategy: RiskStrategy,
    onEditClick: () -> Unit
) {
    val tradeColors = LocalTradeGuardColors.current
    val maxRiskAmount = strategy.accountCapital * (strategy.maxRiskPercent / 100.0)

    Surface(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, tradeColors.heroBorder),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(tradeColors.heroStart, tradeColors.heroMid, tradeColors.heroEnd)
                    )
                )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = tradeColors.goldContainer,
                            border = BorderStroke(1.dp, tradeColors.gold.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = tradeColors.gold
                                )
                            }
                        }
                    Column {
                        Text(
                            text = strategy.strategyName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Capital ${formatCurrency(strategy.accountCapital, strategy.currencySymbol)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = tradeColors.info
                        )
                    }
                }
                OutlinedButton(
                    onClick = onEditClick,
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("edit_strategy_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StrategyChipMetric(
                    label = "Max Risk / Trade",
                    value = "${strategy.maxRiskPercent}% (${formatCurrency(maxRiskAmount, strategy.currencySymbol)})",
                    modifier = Modifier.weight(1f)
                )
                StrategyChipMetric(
                    label = "Min R:R Ratio",
                    value = "1 : ${strategy.minRiskReward}",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StrategyChipMetric(
                    label = "Daily Loss Cap",
                    value = "${strategy.maxDailyLossPercent}%",
                    modifier = Modifier.weight(1f)
                )
                StrategyChipMetric(
                    label = "Max Trades / Day",
                    value = "${strategy.maxTradesPerDay} · ${if (strategy.requireStopLoss) "SL Mandatory" else "SL Optional"}",
                    modifier = Modifier.weight(1f)
                )
            }

            if (strategy.notes.isNotBlank()) {
                Text(
                    text = strategy.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            }
        }
    }
}

@Composable
private fun StrategyChipMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RuleItemCard(
    rule: TradingRule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tradeColors = LocalTradeGuardColors.current
    val catColor = when (rule.parsedCategory) {
        RuleCategory.ENTRY -> tradeColors.info
        RuleCategory.RISK -> tradeColors.profit
        RuleCategory.EXIT -> tradeColors.caution
        RuleCategory.PSYCHOLOGY -> MaterialTheme.colorScheme.primary
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (rule.active) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rule_card_${rule.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = catColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = rule.parsedCategory.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = catColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit rule",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete rule",
                            tint = tradeColors.loss,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Switch(
                        checked = rule.active,
                        onCheckedChange = onToggle
                    )
                }
            }
            Text(
                text = rule.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (rule.active) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddOrEditRuleDialog(
    existing: TradingRule?,
    onDismiss: () -> Unit,
    onConfirm: (String, RuleCategory) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var category by remember { mutableStateOf(existing?.parsedCategory ?: RuleCategory.RISK) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Write Trading Rule" else "Edit Trading Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 160) title = it },
                    label = { Text("Rule statement") },
                    placeholder = { Text("e.g. Never risk >1% or enter before candle close") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_title_input")
                )
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RuleCategory.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat.label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title.trim(), category) },
                enabled = title.trim().length >= 2,
                modifier = Modifier.testTag("confirm_rule_button")
            ) {
                Text(if (existing == null) "Save Rule" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditStrategyDialog(
    initial: RiskStrategy,
    onDismiss: () -> Unit,
    onSave: (RiskStrategy) -> Unit
) {
    var name by remember { mutableStateOf(initial.strategyName) }
    var currency by remember { mutableStateOf(initial.currencySymbol) }
    var capital by remember { mutableStateOf(initial.accountCapital.toBigDecimal().stripTrailingZeros().toPlainString()) }
    var maxRisk by remember { mutableStateOf(initial.maxRiskPercent.toString()) }
    var minRR by remember { mutableStateOf(initial.minRiskReward.toString()) }
    var maxDailyLoss by remember { mutableStateOf(initial.maxDailyLossPercent.toString()) }
    var maxTrades by remember { mutableStateOf(initial.maxTradesPerDay.toString()) }
    var requireSL by remember { mutableStateOf(initial.requireStopLoss) }
    var notes by remember { mutableStateOf(initial.notes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Risk Management Strategy") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text("Strategy Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { if (it.length <= 4) currency = it },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.weight(0.35f)
                    )
                    OutlinedTextField(
                        value = capital,
                        onValueChange = { capital = it },
                        label = { Text("Account Capital") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.65f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxRisk,
                        onValueChange = { maxRisk = it },
                        label = { Text("Max Risk %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minRR,
                        onValueChange = { minRR = it },
                        label = { Text("Min R:R (e.g. 2)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxDailyLoss,
                        onValueChange = { maxDailyLoss = it },
                        label = { Text("Max Daily Loss %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxTrades,
                        onValueChange = { maxTrades = it },
                        label = { Text("Max Trades/Day") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mandatory Stop-Loss", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = requireSL, onCheckedChange = { requireSL = it })
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 600) notes = it },
                    label = { Text("Strategy Notes") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val capVal = capital.toDoubleOrNull()?.takeIf { it > 0.0 } ?: initial.accountCapital
                    val riskVal = maxRisk.toDoubleOrNull()?.coerceIn(0.1, 25.0) ?: initial.maxRiskPercent
                    val rrVal = minRR.toDoubleOrNull()?.coerceIn(0.5, 50.0) ?: initial.minRiskReward
                    val dailyVal = maxDailyLoss.toDoubleOrNull()?.coerceIn(0.1, 50.0) ?: initial.maxDailyLossPercent
                    val tradesVal = maxTrades.toLongOrNull()?.coerceIn(1L, 50L) ?: initial.maxTradesPerDay
                    onSave(
                        initial.copy(
                            strategyName = name.trim().ifBlank { initial.strategyName },
                            currencySymbol = currency.trim().ifBlank { "₹" },
                            accountCapital = capVal,
                            maxRiskPercent = riskVal,
                            minRiskReward = rrVal,
                            maxDailyLossPercent = dailyVal,
                            maxTradesPerDay = tradesVal,
                            requireStopLoss = requireSL,
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_strategy_button")
            ) {
                Text("Save Strategy")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
