package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.RiskMath
import com.example.model.RiskStrategy
import com.example.model.TradeDirection
import com.example.ui.components.formatCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTradeGuardColors
import java.util.Locale

@Composable
fun RiskCalculatorScreen(
    strategy: RiskStrategy,
    modifier: Modifier = Modifier
) {
    val tradeColors = LocalTradeGuardColors.current
    var capitalText by remember(strategy.accountCapital) {
        mutableStateOf(strategy.accountCapital.toBigDecimal().stripTrailingZeros().toPlainString())
    }
    var riskPctText by remember(strategy.maxRiskPercent) {
        mutableStateOf(strategy.maxRiskPercent.toString())
    }
    var direction by remember { mutableStateOf(TradeDirection.LONG) }
    var entryText by remember { mutableStateOf("1000") }
    var stopText by remember { mutableStateOf("980") }
    var targetText by remember { mutableStateOf("1050") }

    val capital = capitalText.toDoubleOrNull() ?: 0.0
    val riskPct = riskPctText.toDoubleOrNull() ?: 0.0
    val entry = entryText.toDoubleOrNull() ?: 0.0
    val stop = stopText.toDoubleOrNull() ?: 0.0
    val target = targetText.toDoubleOrNull() ?: 0.0

    val riskAmount = capital * (riskPct / 100.0)
    val qty = RiskMath.calculateRecommendedPositionUnits(capital, riskPct, entry, stop)
    val rr = RiskMath.calculatePlannedRR(direction, entry, stop, target)
    val slDistPct = RiskMath.calculateStopDistancePercent(entry, stop)
    val potentialReward = riskAmount * rr
    val passesStrategy = riskPct <= strategy.maxRiskPercent && rr >= strategy.minRiskReward && stop > 0.0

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
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(
                        1.dp,
                        if (passesStrategy) tradeColors.profit.copy(alpha = 0.5f)
                        else tradeColors.caution.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = null,
                                tint = tradeColors.info
                            )
                            Text(
                                text = "Position Size Output",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CalcOutputTile(
                                label = "Exact Qty / Units",
                                value = String.format(Locale.US, "%.2f", qty),
                                valueColor = tradeColors.info,
                                modifier = Modifier.weight(1f)
                            )
                            CalcOutputTile(
                                label = "Risk Capital",
                                value = formatCurrency(riskAmount, strategy.currencySymbol),
                                valueColor = tradeColors.loss,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CalcOutputTile(
                                label = "Planned R:R",
                                value = "1 : ${String.format(Locale.US, "%.2f", rr)}",
                                valueColor = if (rr >= strategy.minRiskReward) tradeColors.profit else tradeColors.caution,
                                modifier = Modifier.weight(1f)
                            )
                            CalcOutputTile(
                                label = "Potential Reward",
                                value = "+${formatCurrency(potentialReward, strategy.currencySymbol)}",
                                valueColor = tradeColors.profit,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            color = if (passesStrategy) tradeColors.profitContainer else tradeColors.cautionContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (passesStrategy) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (passesStrategy) tradeColors.profit else tradeColors.caution,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (passesStrategy) {
                                        "Passes your strategy! SL distance ${String.format(Locale.US, "%.2f", slDistPct)}%"
                                    } else {
                                        "Check strategy limits: Max Risk ${strategy.maxRiskPercent}%, Min R:R 1:${strategy.minRiskReward}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (passesStrategy) tradeColors.onProfitContainer else tradeColors.onCautionContainer
                                )
                            }
                        }
                    }
                }
            }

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
                        Text("Trade Parameters", style = MaterialTheme.typography.titleMedium)

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = capitalText,
                                onValueChange = { capitalText = it },
                                label = { Text("Capital (${strategy.currencySymbol})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = riskPctText,
                                onValueChange = { riskPctText = it },
                                label = { Text("Risk %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TradeDirection.entries.forEach { dir ->
                                FilterChip(
                                    selected = direction == dir,
                                    onClick = { direction = dir },
                                    label = { Text(dir.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.weight(1f)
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
                                    .testTag("calc_entry_input")
                            )
                            OutlinedTextField(
                                value = stopText,
                                onValueChange = { stopText = it },
                                label = { Text("Stop Loss") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_sl_input")
                            )
                            OutlinedTextField(
                                value = targetText,
                                onValueChange = { targetText = it },
                                label = { Text("Target") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_target_input")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcOutputTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                fontSize = 16.sp,
                color = valueColor
            )
        }
    }
}
