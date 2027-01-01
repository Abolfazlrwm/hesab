package io.github.abolfazlrwm.hesab.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.abolfazlrwm.hesab.domain.ChartUnit
import io.github.abolfazlrwm.hesab.domain.Comparison
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.MonthTotal
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.ui.theme.ExpenseRed
import io.github.abolfazlrwm.hesab.ui.theme.IncomeGreen

// Wide enough for «اردیبهشت».
private val COLUMN_WIDTH = 52.dp

/** How a month compares with the one before it, and a chart of the months around it. */
@Composable
fun TrendCard(
    totals: List<MonthTotal>,
    month: JalaliMonth,
    comparison: Comparison?,
    onPick: (JalaliMonth) -> Unit,
    isIncome: Boolean = false,
) {
    // In the month a ledger begins there is nothing to compare yet.
    if (totals.size < 2 || totals.all { it.total == 0L }) return
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (comparison != null) ComparisonText(comparison, isIncome)
            MonthChart(totals, month, isIncome, onPick)
        }
    }
}

/** An arrow that rises or falls with the amount, in the color of what that means for the user. */
@Composable
fun TrendIcon(comparison: Comparison, modifier: Modifier = Modifier, isIncome: Boolean = false) {
    val (icon, color) = when {
        comparison.total > comparison.totalBefore ->
            Icons.AutoMirrored.Outlined.TrendingUp to if (isIncome) IncomeGreen else ExpenseRed
        comparison.total < comparison.totalBefore ->
            Icons.AutoMirrored.Outlined.TrendingDown to if (isIncome) ExpenseRed else IncomeGreen
        else -> Icons.AutoMirrored.Outlined.TrendingFlat to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Icon(icon, contentDescription = null, modifier = modifier, tint = color)
}

@Composable
private fun ComparisonText(comparison: Comparison, isIncome: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TrendIcon(comparison, isIncome = isIncome)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(comparisonFa(comparison), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                comparedWithFa(comparison, isIncome),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MonthChart(totals: List<MonthTotal>, month: JalaliMonth, isIncome: Boolean, onPick: (JalaliMonth) -> Unit) {
    BoxWithConstraints {
        val room = (maxWidth / (COLUMN_WIDTH * LocalDensity.current.fontScale)).toInt().coerceAtLeast(2)
        // A narrow screen leaves out the oldest months, but never the one that the text compares with.
        val compared = totals.indexOfFirst { it.month == month } - 1
        val visible = totals.drop(minOf(totals.size - room, compared).coerceAtLeast(0)).take(room)
        val highest = visible.maxOf { it.total }
        val unit = ChartUnit.of(highest)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${if (isIncome) "واریز" else "خرج"} هر ماه به ${unit.fa}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row {
                for (item in visible) {
                    MonthBar(
                        month = item.month.name,
                        amount = unit.format(item.total),
                        share = if (highest > 0) item.total.toFloat() / highest else 0f,
                        selected = item.month == month,
                        color = if (isIncome) IncomeGreen else ExpenseRed,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .selectable(item.month == month, role = Role.Tab) { onPick(item.month) }
                            .clearAndSetSemantics { contentDescription = "${item.month.format()}: ${formatToman(item.total)}" },
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthBar(month: String, amount: String, share: Float, selected: Boolean, color: Color, modifier: Modifier) {
    val height by animateFloatAsState(if (share > 0f) share.coerceAtLeast(0.04f) else 0f, label = "height")
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val textColor = if (selected) MaterialTheme.colorScheme.onSurface else muted
    val weight = if (selected) FontWeight.Bold else FontWeight.Normal
    Column(
        modifier.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(amount, style = MaterialTheme.typography.labelMedium, fontWeight = weight, color = textColor)
        Bar(height, if (selected) color else muted.copy(alpha = 0.5f))
        Text(month, style = MaterialTheme.typography.labelSmall, fontWeight = weight, color = textColor, softWrap = false)
    }
}

@Composable
private fun Bar(share: Float, color: Color) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.size(width = 28.dp, height = 96.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, shape),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(share).background(color, shape))
    }
}
