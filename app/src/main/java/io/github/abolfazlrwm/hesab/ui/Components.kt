package io.github.abolfazlrwm.hesab.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.domain.BudgetProgress
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.JalaliMonth
import io.github.abolfazlrwm.hesab.domain.formatSignedToman
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.domain.toPersianDigits
import io.github.abolfazlrwm.hesab.ui.theme.ExpenseRed
import io.github.abolfazlrwm.hesab.ui.theme.IncomeGreen
import java.time.Instant

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp),
    ) { content() }
}

/** The state of a row that is toggled as a whole. */
@Composable
fun AppSwitch(checked: Boolean, enabled: Boolean = true) {
    Switch(
        checked = checked,
        onCheckedChange = null,
        enabled = enabled,
        // The default outline is too faint to tell a switch that is off from a disabled one.
        colors = SwitchDefaults.colors(
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

/** Steps through months. The older one is on the right, like in a Persian calendar. */
@Composable
fun MonthSwitcher(
    month: JalaliMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    hasNext: Boolean = true,
    onChoose: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // These icons are named for left-to-right text and turn around by themselves.
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "ماه قبل")
        }
        if (onChoose == null) {
            Text(month.format(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        } else {
            TextButton(
                onClick = onChoose,
                modifier = Modifier.semantics { contentDescription = "انتخاب ماه و سال: ${month.format()}" },
            ) {
                Text(month.format(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
            }
        }
        IconButton(onClick = onNext, enabled = hasNext) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "ماه بعد")
        }
    }
}

/** Room below a list, so that its last row isn't covered by [AddEntryButton]. */
val ADD_BUTTON_SPACE = 88.dp

/** Opens the form for an entry. Once [list] is scrolled, only the icon stays. */
@Composable
fun AddEntryButton(list: LazyListState, onClick: () -> Unit) {
    val atTop by remember(list) { derivedStateOf { list.firstVisibleItemIndex == 0 } }
    ExtendedFloatingActionButton(
        text = { Text("ثبت خرج") },
        // Screen readers only get this one. The button hides its text from them.
        icon = { Icon(Icons.Outlined.Add, contentDescription = "ثبت خرج") },
        onClick = onClick,
        expanded = atTop,
        // The default color is the one of the balance cards below it.
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    )
}

fun clockOf(millis: Long): String {
    val time = Instant.ofEpochMilli(millis).atZone(JalaliCalendar.TEHRAN).toLocalTime()
    return "%02d:%02d".format(time.hour, time.minute).toPersianDigits()
}

/** One row of the ledger: category icon, description, signed amount. */
@Composable
fun TransactionRow(row: TransactionEntity, onClick: () -> Unit) {
    val category = row.categoryEnum
    val isBalance = !row.isTransaction
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isBalance) Icons.Outlined.AccountBalance else category.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (isBalance) "اعلام موجودی" else category.fa,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // For these the app only knows when they were typed in.
            val time = if (row.isManual) null else clockOf(row.timestamp)
            val note = row.note.replace('\n', ' ').ifEmpty { null }
            Text(
                text = listOfNotNull(note, row.sourceFa, row.date.format(withYear = false), time).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        val amount = if (isBalance) row.balance else row.amount
        Text(
            text = when {
                amount == null -> "—"
                isBalance -> formatToman(amount)
                else -> formatSignedToman(amount, row.isIncome)
            },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = when {
                isBalance || category.isOwnTransfer -> MaterialTheme.colorScheme.onSurfaceVariant
                row.isIncome -> IncomeGreen
                else -> ExpenseRed
            },
        )
    }
}

/** What is left of a monthly budget, or how far over it is. */
@Composable
fun BudgetMeter(budget: BudgetProgress, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ShareBar(budget.share, if (budget.isOver) ExpenseRed else MaterialTheme.colorScheme.primary)
        BudgetText(budget)
    }
}

@Composable
fun BudgetText(budget: BudgetProgress) {
    Text(
        budgetFa(budget),
        style = MaterialTheme.typography.bodySmall,
        color = if (budget.isOver) ExpenseRed else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Horizontal share bar used in reports and budgets. */
@Composable
fun ShareBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Box(
            Modifier
                .fillMaxWidth(if (fraction > 0f) fraction.coerceIn(0.02f, 1f) else 0f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color),
        )
    }
}

@Composable
fun EmptyState(icon: ImageVector? = null, title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
