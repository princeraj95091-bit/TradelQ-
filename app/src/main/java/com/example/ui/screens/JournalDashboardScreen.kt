package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DisciplineAnalytics
import com.example.model.RiskStrategy
import com.example.model.StrategyVerdict
import com.example.model.TradeDirection
import com.example.model.TradeEntry
import com.example.model.TradeOutcome
import com.example.model.UiState
import com.example.ui.components.DisciplineGauge
import com.example.ui.components.OutcomeBadge
import com.example.ui.components.TradeScreenshotImage
import com.example.ui.components.VerdictBadge
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatPrice
import com.example.ui.components.formatTradeDate
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTradeGuardColors
import java.util.Locale

private enum class TradeFilter(val label: String) {
    ALL("All"),
    FOLLOWED("Followed"),
    VIOLATED("Rule Broken"),
    WINS("Wins"),
    LOSSES("Losses")
}

@Composable
fun JournalDashboardScreen(
    strategyState: UiState<RiskStrategy>,
    tradesState: UiState<List<TradeEntry>>,
    analytics: DisciplineAnalytics,
    activeRulesCount: Int,
    onOpenLogTrade: () -> Unit,
    onOpenRules: () -> Unit,
    onSelectTrade: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(TradeFilter.ALL) }
    val strategy = (strategyState as? UiState.Success)?.data ?: RiskStrategy()
    val tradeColors = LocalTradeGuardColors.current

    Box(modifier = modifier.fillMaxSize()) {
        when (tradesState) {
            is UiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Could not load trade journal",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = tradesState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            is UiState.Success -> {
                val trades = tradesState.data
                val filteredTrades = remember(trades, selectedFilter) {
                    when (selectedFilter) {
                        TradeFilter.ALL -> trades
                        TradeFilter.FOLLOWED -> trades.filter { it.parsedVerdict == StrategyVerdict.FOLLOWED }
                        TradeFilter.VIOLATED -> trades.filter { it.parsedVerdict == StrategyVerdict.VIOLATED }
                        TradeFilter.WINS -> trades.filter { it.parsedOutcome == TradeOutcome.WIN }
                        TradeFilter.LOSSES -> trades.filter { it.parsedOutcome == TradeOutcome.LOSS }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        RoyalNavyDisciplineHeroCard(
                            analytics = analytics,
                            strategy = strategy,
                            activeRulesCount = activeRulesCount,
                            onOpenRules = onOpenRules
                        )
                    }

                    item {
                        ScanTradeImageActionCard(
                            isOvertradingToday = analytics.isOvertradingToday,
                            onClick = onOpenLogTrade
                        )
                    }

                    if (trades.isNotEmpty()) {
                        item {
                            QuickMetricsRow(
                                analytics = analytics,
                                currencySymbol = strategy.currencySymbol
                            )
                        }

                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(TradeFilter.entries) { filter ->
                                    FilterChip(
                                        selected = selectedFilter == filter,
                                        onClick = { selectedFilter = filter },
                                        label = { Text(filter.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    if (trades.isEmpty()) {
                        item {
                            EmptyJournalCard(
                                activeRulesCount = activeRulesCount,
                                onOpenRules = onOpenRules,
                                onOpenLogTrade = onOpenLogTrade
                            )
                        }
                    } else if (filteredTrades.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No trades match the '${selectedFilter.label}' filter yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Verified Trade Logs (${filteredTrades.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = strategy.strategyName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tradeColors.gold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        items(filteredTrades, key = { it.id }) { trade ->
                            TradeJournalCard(
                                trade = trade,
                                currencySymbol = strategy.currencySymbol,
                                onClick = { onSelectTrade(trade.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoyalNavyDisciplineHeroCard(
    analytics: DisciplineAnalytics,
    strategy: RiskStrategy,
    activeRulesCount: Int,
    onOpenRules: () -> Unit
) {
    val tradeColors = LocalTradeGuardColors.current
    val dailyTradesProgress = (analytics.todayTradeCount.toFloat() / strategy.maxTradesPerDay.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val overTradeLimit = analytics.todayTradeCount > strategy.maxTradesPerDay

    Surface(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, tradeColors.heroBorder),
        shadowElevation = 8.dp,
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
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = strategy.strategyName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenRules)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Checklist,
                                contentDescription = null,
                                tint = tradeColors.info,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$activeRulesCount Rules",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DisciplineGauge(
                        scorePercent = analytics.disciplineScorePercent,
                        size = 94.dp,
                        centerTextColor = MaterialTheme.colorScheme.onSurface,
                        labelTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        trackColor = Color.White.copy(alpha = 0.14f)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Risk Management",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (analytics.totalTrades == 0) {
                                "Capital ${formatCurrency(strategy.accountCapital, strategy.currencySymbol)} · Max ${strategy.maxRiskPercent}% risk"
                            } else {
                                "${analytics.followedCount} followed · ${analytics.violatedCount} rule broken"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = tradeColors.goldContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = tradeColors.gold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${analytics.currentStreak} Disciplined Streak",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tradeColors.onGoldContainer
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Daily Risk Guardrail",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (analytics.isOvertradingToday) {
                                Surface(
                                    color = tradeColors.lossContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "OVERTRADING",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = tradeColors.loss,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${analytics.todayTradeCount}/${strategy.maxTradesPerDay} trades · Loss ${String.format(Locale.US, "%.1f", analytics.todayLossPercent)}%/${strategy.maxDailyLossPercent}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = if (overTradeLimit || analytics.isOvertradingToday) tradeColors.loss else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    LinearProgressIndicator(
                        progress = { dailyTradesProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (overTradeLimit || analytics.isOvertradingToday) tradeColors.loss else tradeColors.profit,
                        trackColor = Color.White.copy(alpha = 0.14f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanTradeImageActionCard(
    isOvertradingToday: Boolean,
    onClick: () -> Unit
) {
    val tradeColors = LocalTradeGuardColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isOvertradingToday) tradeColors.loss.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("scan_trade_image_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Send Trade Image to Check Rules",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = tradeColors.gold,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = if (isOvertradingToday) {
                        "Warning: Daily limit exceeded! Verify any new trade screenshot carefully."
                    } else {
                        "Upload chart/order image — auto-detects followed rules & overtrading."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOvertradingToday) tradeColors.loss else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun QuickMetricsRow(
    analytics: DisciplineAnalytics,
    currencySymbol: String
) {
    val tradeColors = LocalTradeGuardColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MetricMiniCard(
            label = "Net P&L",
            value = (if (analytics.netPnl > 0) "+" else "") + formatCurrency(analytics.netPnl, currencySymbol),
            valueColor = if (analytics.netPnl >= 0) tradeColors.profit else tradeColors.loss,
            modifier = Modifier.weight(1f)
        )
        MetricMiniCard(
            label = "Win Rate",
            value = "${analytics.winRatePercent}%",
            valueColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        MetricMiniCard(
            label = "Avg R:R",
            value = "1:${String.format(Locale.US, "%.1f", analytics.averageRR)}",
            valueColor = tradeColors.info,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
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
                fontSize = 15.sp,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TradeJournalCard(
    trade: TradeEntry,
    currencySymbol: String,
    onClick: () -> Unit
) {
    val tradeColors = LocalTradeGuardColors.current
    val isLong = trade.parsedDirection == TradeDirection.LONG
    val accentColor = if (isLong) tradeColors.profit else tradeColors.loss

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("trade_card_${trade.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (isLong) tradeColors.profitContainer else tradeColors.lossContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (isLong) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isLong) "LONG" else "SHORT",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                            }
                        }

                        Text(
                            text = trade.symbol,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        OutcomeBadge(
                            outcome = trade.parsedOutcome,
                            pnlAmount = trade.pnlAmount,
                            currencySymbol = currencySymbol
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Entry ${formatPrice(trade.entryPrice)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "SL ${formatPrice(trade.stopLoss)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "R:R 1:${String.format(Locale.US, "%.1f", trade.plannedRR)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = tradeColors.info
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VerdictBadge(
                            verdict = trade.parsedVerdict,
                            compliancePercent = trade.compliancePercent.toInt()
                        )
                        if (trade.reflection.contains("[OVERTRADING]")) {
                            Surface(
                                color = tradeColors.lossContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ReportProblem,
                                        contentDescription = null,
                                        tint = tradeColors.loss,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Overtrade",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = tradeColors.loss
                                    )
                                }
                            }
                        }
                        Text(
                            text = formatTradeDate(trade.tradedAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (trade.screenshotAttached) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        TradeScreenshotImage(
                            localPath = trade.localScreenshotPath,
                            base64 = trade.screenshotBase64,
                            contentDescription = "Trade screenshot for ${trade.symbol}",
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = tradeColors.profit,
                                modifier = Modifier
                                    .padding(3.dp)
                                    .size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyJournalCard(
    activeRulesCount: Int,
    onOpenRules: () -> Unit,
    onOpenLogTrade: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_journal_1797125456654),
                contentDescription = "Empty trading journal illustration",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
            Text(
                text = "Ready for your first verified trade",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = if (activeRulesCount == 0) {
                    "First, write your trading & risk management rules. Then log each trade with a screenshot to prove you followed your plan."
                } else {
                    "You have $activeRulesCount active rules ready. Take your trade, upload the screenshot, and verify your risk strategy!"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenRules,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("empty_open_rules_button")
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (activeRulesCount == 0) "Write Rules" else "View Rules")
                }
                Button(
                    onClick = onOpenLogTrade,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("empty_log_trade_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log Trade")
                }
            }
        }
    }
}
