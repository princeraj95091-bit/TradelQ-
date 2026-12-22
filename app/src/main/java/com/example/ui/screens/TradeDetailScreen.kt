package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.TradeEntry
import com.example.model.TradeOutcome
import com.example.ui.components.OutcomeBadge
import com.example.ui.components.TradeScreenshotImage
import com.example.ui.components.VerdictBadge
import com.example.ui.components.formatPrice
import com.example.ui.components.formatTradeDate
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTradeGuardColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradeDetailScreen(
    trade: TradeEntry?,
    currencySymbol: String,
    onNavigateBack: () -> Unit,
    onUpdateOutcome: (String, Double, Double, TradeOutcome, String) -> Unit,
    onDeleteTrade: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFullScreenshot by remember { mutableStateOf(false) }
    var showUpdateOutcomeDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val tradeColors = LocalTradeGuardColors.current

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(trade?.symbol ?: "Trade Audit") },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (trade != null) {
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete trade",
                                    tint = tradeColors.loss
                                )
                            }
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
        if (trade == null) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Trade not found", style = MaterialTheme.typography.titleMedium)
            }
            return@Scaffold
        }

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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ReportProblem,
                                                contentDescription = null,
                                                tint = tradeColors.loss,
                                                modifier = Modifier.size(13.dp)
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
                            }
                            Text(
                                text = "${trade.parsedDirection.label} · ${formatTradeDate(trade.tradedAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutcomeBadge(
                            outcome = trade.parsedOutcome,
                            pnlAmount = trade.pnlAmount,
                            currencySymbol = currencySymbol
                        )
                    }
                }

                if (trade.screenshotAttached) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(230.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                                .clickable { showFullScreenshot = true }
                        ) {
                            TradeScreenshotImage(
                                localPath = trade.localScreenshotPath,
                                base64 = trade.screenshotBase64,
                                contentDescription = "Trade screenshot proof",
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomIn,
                                        contentDescription = "Zoom screenshot",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Tap to expand",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Execution & Risk Metrics", style = MaterialTheme.typography.titleMedium)
                                OutlinedButton(
                                    onClick = { showUpdateOutcomeDialog = true },
                                    modifier = Modifier.height(38.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Update Exit")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DetailMetricBox("Entry", formatPrice(trade.entryPrice), Modifier.weight(1f))
                                DetailMetricBox("Stop Loss", formatPrice(trade.stopLoss), Modifier.weight(1f))
                                DetailMetricBox("Target", formatPrice(trade.targetPrice), Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DetailMetricBox("Exit", formatPrice(trade.exitPrice), Modifier.weight(1f))
                                DetailMetricBox(
                                    "Planned R:R",
                                    "1:${String.format(Locale.US, "%.2f", trade.plannedRR)}",
                                    Modifier.weight(1f)
                                )
                                DetailMetricBox(
                                    "Risk Taken",
                                    "${String.format(Locale.US, "%.1f", trade.riskPercent)}%",
                                    Modifier.weight(1f)
                                )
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Strategy Rules Audit", style = MaterialTheme.typography.titleMedium)
                            if (trade.followedRuleTitles.isEmpty() && trade.brokenRuleTitles.isEmpty()) {
                                Text(
                                    text = "No rules were evaluated on this trade.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                trade.followedRuleTitles.forEach { title ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Followed",
                                            tint = tradeColors.profit,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(title, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                trade.brokenRuleTitles.forEach { title ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Cancel,
                                            contentDescription = "Broken",
                                            tint = tradeColors.loss,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = tradeColors.loss
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (trade.notes.isNotBlank() || trade.reflection.isNotBlank()) {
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
                                if (trade.notes.isNotBlank()) {
                                    Text("Setup Notes", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = trade.notes,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (trade.reflection.isNotBlank()) {
                                    Text("Discipline Reflection", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = trade.reflection,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFullScreenshot && trade != null) {
        Dialog(
            onDismissRequest = { showFullScreenshot = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
            ) {
                TradeScreenshotImage(
                    localPath = trade.localScreenshotPath,
                    base64 = trade.screenshotBase64,
                    contentDescription = "Full screen trade screenshot",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    contentScale = ContentScale.Fit
                )
                IconButton(
                    onClick = { showFullScreenshot = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(20.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }

    if (showUpdateOutcomeDialog && trade != null) {
        var exitText by remember {
            mutableStateOf(if (trade.exitPrice > 0.0) trade.exitPrice.toString() else "")
        }
        var pnlText by remember {
            mutableStateOf(if (trade.pnlAmount != 0.0) trade.pnlAmount.toString() else "")
        }
        var outcome by remember { mutableStateOf(trade.parsedOutcome) }
        var reflectionText by remember { mutableStateOf(trade.reflection) }

        AlertDialog(
            onDismissRequest = { showUpdateOutcomeDialog = false },
            title = { Text("Update Trade Outcome") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TradeOutcome.entries.forEach { opt ->
                            FilterChip(
                                selected = outcome == opt,
                                onClick = { outcome = opt },
                                label = { Text(opt.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = exitText,
                        onValueChange = { exitText = it },
                        label = { Text("Exit Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pnlText,
                        onValueChange = { pnlText = it },
                        label = { Text("Net P&L ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reflectionText,
                        onValueChange = { if (it.length <= 800) reflectionText = it },
                        label = { Text("Reflection") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val rawPnl = pnlText.toDoubleOrNull() ?: 0.0
                    val normalized = when (outcome) {
                        TradeOutcome.LOSS -> if (rawPnl > 0) -rawPnl else rawPnl
                        TradeOutcome.WIN -> if (rawPnl < 0) -rawPnl else rawPnl
                        TradeOutcome.BREAKEVEN, TradeOutcome.OPEN -> 0.0
                    }
                    onUpdateOutcome(
                        trade.id,
                        exitText.toDoubleOrNull() ?: 0.0,
                        normalized,
                        outcome,
                        reflectionText.trim()
                    )
                    showUpdateOutcomeDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateOutcomeDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm && trade != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Trade Log?") },
            text = { Text("This will permanently remove ${trade.symbol} from your trade journal.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteTrade(trade.id)
                        onNavigateBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tradeColors.loss),
                    modifier = Modifier.testTag("confirm_delete_trade")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DetailMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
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
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
