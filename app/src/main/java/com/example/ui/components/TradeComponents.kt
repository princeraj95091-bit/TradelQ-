package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.ScreenshotStorage
import com.example.model.StrategyVerdict
import com.example.model.TradeOutcome
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTradeGuardColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun TradeScreenshotImage(
    localPath: String?,
    base64: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val localFile = remember(localPath) {
        localPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }
    val decodedBitmap = remember(base64, localFile) {
        if (localFile == null) ScreenshotStorage.decodeBase64ToImageBitmap(base64) else null
    }

    when {
        localFile != null -> {
            AsyncImage(
                model = localFile,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale
            )
        }
        decodedBitmap != null -> {
            Image(
                bitmap = decodedBitmap,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale
            )
        }
        else -> {
            Box(
                modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ImageNotSupported,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
fun VerdictBadge(
    verdict: StrategyVerdict,
    compliancePercent: Int,
    modifier: Modifier = Modifier
) {
    val tradeColors = LocalTradeGuardColors.current
    val (bg, fg, icon, label) = when (verdict) {
        StrategyVerdict.FOLLOWED -> Quad(
            tradeColors.profitContainer,
            tradeColors.profit,
            Icons.Default.CheckCircle,
            "Followed · $compliancePercent%"
        )
        StrategyVerdict.PARTIAL -> Quad(
            tradeColors.cautionContainer,
            tradeColors.caution,
            Icons.Default.Warning,
            "Partial · $compliancePercent%"
        )
        StrategyVerdict.VIOLATED -> Quad(
            tradeColors.lossContainer,
            tradeColors.loss,
            Icons.Default.ReportProblem,
            "Rule Broken · $compliancePercent%"
        )
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}

@Composable
fun OutcomeBadge(
    outcome: TradeOutcome,
    pnlAmount: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val tradeColors = LocalTradeGuardColors.current
    val (bg, fg, text) = when (outcome) {
        TradeOutcome.WIN -> Triple(
            tradeColors.profitContainer,
            tradeColors.profit,
            "+${formatCurrency(abs(pnlAmount), currencySymbol)}"
        )
        TradeOutcome.LOSS -> Triple(
            tradeColors.lossContainer,
            tradeColors.loss,
            "-${formatCurrency(abs(pnlAmount), currencySymbol)}"
        )
        TradeOutcome.BREAKEVEN -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            formatCurrency(0.0, currencySymbol)
        )
        TradeOutcome.OPEN -> Triple(
            tradeColors.infoContainer,
            tradeColors.info,
            "OPEN"
        )
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun DisciplineGauge(
    scorePercent: Int,
    size: Dp = 88.dp,
    centerTextColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    labelTextColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trackColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier: Modifier = Modifier
) {
    val tradeColors = LocalTradeGuardColors.current
    val clamped = scorePercent.coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = (clamped / 100f) * 360f,
        animationSpec = tween(durationMillis = 650),
        label = "discipline_gauge"
    )
    val arcColor = when {
        clamped >= 80 -> tradeColors.profit
        clamped >= 50 -> tradeColors.caution
        else -> tradeColors.loss
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 9.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = arcColor,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped%",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = centerTextColor
            )
            Text(
                text = "SCORE",
                style = MaterialTheme.typography.labelSmall,
                color = labelTextColor,
                fontSize = 9.sp
            )
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

fun formatCurrency(amount: Double, symbol: String): String {
    val sign = if (amount < 0) "-" else ""
    val absVal = abs(amount)
    val formatted = if (absVal >= 1000.0 && absVal % 1.0 == 0.0) {
        String.format(Locale.US, "%,.0f", absVal)
    } else if (absVal % 1.0 == 0.0) {
        String.format(Locale.US, "%.0f", absVal)
    } else {
        String.format(Locale.US, "%,.2f", absVal)
    }
    return "$sign$symbol$formatted"
}

fun formatPrice(price: Double): String {
    return if (price == 0.0) "—"
    else if (price >= 100.0) String.format(Locale.US, "%.2f", price)
    else String.format(Locale.US, "%.4f", price).trimEnd('0').trimEnd('.')
}

fun formatTradeDate(millis: Long): String {
    val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    return fmt.format(Date(millis))
}
