package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.LoanCalculatorEngine
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFintechColors

@Composable
fun ExecutiveHeroCard(
    title: String,
    primaryAmountKes: Double,
    subtitle: String,
    badgeText: String,
    modifier: Modifier = Modifier,
    bottomContent: @Composable ColumnScope.() -> Unit = {}
) {
    val semantics = LocalFintechColors.current
    val gradient = Brush.linearGradient(
        colors = listOf(semantics.navyHeroStart, semantics.navyHeroEnd, MaterialTheme.colorScheme.primary)
    )
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .background(gradient)
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Surface(
                        color = semantics.cyanAccent.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = LoanCalculatorEngine.formatKes(primaryAmountKes),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 30.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
                bottomContent()
            }
        }
    }
}

@Composable
fun StatMetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusBadgeChip(status: String) {
    val semantics = LocalFintechColors.current
    val (bg, fg) = when (status.uppercase()) {
        "APPROVED", "DISBURSED", "CONFIRMED", "PAID", "SETTLED", "VERIFIED", "ACTIVE", "LOW", "RESOLVED" ->
            semantics.successContainer to semantics.success
        "UNDER_REVIEW", "PENDING", "PARTIAL", "MORE_INFO_REQUIRED", "IN_PROGRESS", "MEDIUM", "RESTRUCTURED", "STK_INITIATED" ->
            semantics.warningContainer to semantics.warning
        else ->
            semantics.dangerContainer to semantics.danger
    }
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Text(
            text = status.replace('_', ' '),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun CreditScoreGauge(
    score: Int,
    tier: String,
    modifier: Modifier = Modifier
) {
    val semantics = LocalFintechColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val progressColor = when {
        score >= 680 -> semantics.success
        score >= 600 -> MaterialTheme.colorScheme.primary
        else -> semantics.warning
    }
    val fraction = ((score - 300).coerceIn(0, 550)) / 550f

    Box(
        modifier = modifier.size(124.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                style = stroke
            )
            drawArc(
                color = progressColor,
                startAngle = 140f,
                sweepAngle = 260f * fraction,
                useCenter = false,
                style = stroke
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$tier TIER",
                style = MaterialTheme.typography.labelSmall,
                color = progressColor
            )
        }
    }
}

@Composable
fun PortfolioBarChart(
    labels: List<String>,
    disbursedValues: List<Double>,
    collectedValues: List<Double>,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val successColor = LocalFintechColors.current.success
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val maxVal = maxOf(
        1.0,
        disbursedValues.maxOrNull() ?: 1.0,
        collectedValues.maxOrNull() ?: 1.0
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(color = primaryColor, text = "Disbursed")
            LegendDot(color = successColor, text = "Collected")
        }
        Spacer(Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val count = labels.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.28f).coerceAtMost(24.dp.toPx())
            val chartH = size.height - 16.dp.toPx()

            for (g in 0..3) {
                val y = chartH * (g / 3f)
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }

            for (i in 0 until count) {
                val centerX = slotW * i + slotW / 2f
                val dRatio = ((disbursedValues.getOrNull(i) ?: 0.0) / maxVal).toFloat().coerceIn(0f, 1f)
                val cRatio = ((collectedValues.getOrNull(i) ?: 0.0) / maxVal).toFloat().coerceIn(0f, 1f)
                val dHeight = chartH * dRatio
                val cHeight = chartH * cRatio

                drawRect(
                    color = primaryColor,
                    topLeft = Offset(centerX - barW - 2.dp.toPx(), chartH - dHeight),
                    size = Size(barW, dHeight)
                )
                drawRect(
                    color = successColor,
                    topLeft = Offset(centerX + 2.dp.toPx(), chartH - cHeight),
                    size = Size(barW, cHeight)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            labels.forEach { lbl ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun PortfolioStatusDonut(
    activeCount: Int,
    overdueCount: Int,
    settledCount: Int,
    modifier: Modifier = Modifier
) {
    val semantics = LocalFintechColors.current
    val primary = MaterialTheme.colorScheme.primary
    val total = maxOf(1, activeCount + overdueCount + settledCount).toFloat()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(modifier = Modifier.size(110.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Butt)
                var startAngle = -90f
                val slices = listOf(
                    primary to (activeCount / total) * 360f,
                    semantics.danger to (overdueCount / total) * 360f,
                    semantics.success to (settledCount / total) * 360f
                )
                for ((col, sweep) in slices) {
                    if (sweep > 0f) {
                        drawArc(col, startAngle, sweep, useCenter = false, style = stroke)
                        startAngle += sweep
                    }
                }
            }
            Text(
                text = "${activeCount + overdueCount + settledCount}",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LegendDot(color = primary, text = "Active ($activeCount)")
            LegendDot(color = semantics.danger, text = "Overdue ($overdueCount)")
            LegendDot(color = semantics.success, text = "Settled ($settledCount)")
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    message: String,
    icon: ImageVector = Icons.Default.Info
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
