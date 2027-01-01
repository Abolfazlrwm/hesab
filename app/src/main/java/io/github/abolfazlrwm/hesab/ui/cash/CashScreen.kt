package io.github.abolfazlrwm.hesab.ui.cash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abolfazlrwm.hesab.data.CashEntry
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.MAX_TOMAN_DIGITS
import io.github.abolfazlrwm.hesab.domain.groupedPersian
import io.github.abolfazlrwm.hesab.domain.rialToToman
import io.github.abolfazlrwm.hesab.domain.toPersianWords
import io.github.abolfazlrwm.hesab.domain.tomanDigits
import io.github.abolfazlrwm.hesab.ui.SectionTitle
import io.github.abolfazlrwm.hesab.ui.TransactionsViewModel
import io.github.abolfazlrwm.hesab.ui.icon
import java.time.LocalDate

/** Without an [id] the form is for a new entry. */
@Composable
fun CashRoute(repository: TransactionRepository, id: Long?, onDone: () -> Unit) {
    val viewModel = viewModel { TransactionsViewModel(repository) }
    if (id == null) {
        CashScreen(old = null, onBack = onDone, onSave = { viewModel.saveCash(it, old = null, onSaved = onDone) })
        return
    }
    val detail by remember(id) { viewModel.observe(id) }.collectAsStateWithLifecycle(initialValue = null)
    detail?.row?.let { old ->
        CashScreen(old, onBack = onDone, onSave = { viewModel.saveCash(it, old, onSaved = onDone) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashScreen(
    old: TransactionEntity?,
    onBack: () -> Unit,
    onSave: (CashEntry) -> Unit,
    today: LocalDate = LocalDate.now(JalaliCalendar.TEHRAN),
) {
    var isIncome by rememberSaveable { mutableStateOf(old?.isIncome == true) }
    var amount by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(amountOf(old?.amount?.rialToToman()?.toString().orEmpty()))
    }
    var category by rememberSaveable { mutableStateOf(old?.categoryEnum ?: Category.OTHER_OUT) }
    var day by rememberSaveable { mutableStateOf(old?.date?.toLocalDate() ?: today) }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    val rial = (amount.text.toLongOrNull() ?: 0) * 10

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(if (isIncome) "دریافت نقدی" else "خرج نقدی", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت") }
                },
            )
        },
        bottomBar = {
            Button(
                onClick = {
                    saving = true
                    onSave(CashEntry(rial, isIncome, category, day, note.trim()))
                },
                modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 52.dp),
                enabled = rial > 0 && !saving,
            ) { Text(if (old == null) "ثبت" else "ذخیره", style = MaterialTheme.typography.titleMedium) }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            DirectionSwitch(isIncome) {
                isIncome = it
                category = if (it) Category.OTHER_IN else Category.OTHER_OUT
            }
            AmountField(amount, focused = old == null) { amount = it }
            SectionTitle("دسته")
            CategoryChips(isIncome, category) { category = it }
            SectionTitle("روز")
            DayChips(day, today) { day = it }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                label = { Text("یادداشت") },
                placeholder = { Text("مثلاً: نان و میوه") },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DirectionSwitch(isIncome: Boolean, onChange: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        listOf("خرج" to false, "دریافت" to true).forEachIndexed { index, (label, income) ->
            SegmentedButton(
                selected = isIncome == income,
                onClick = { if (isIncome != income) onChange(income) },
                shape = SegmentedButtonDefaults.itemShape(index, count = 2),
            ) { Text(label) }
        }
    }
}

@Composable
private fun AmountField(amount: TextFieldValue, focused: Boolean, onChange: (TextFieldValue) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focused) focus.requestFocus() }
    val digits = amount.text
    OutlinedTextField(
        value = amount,
        onValueChange = { onChange(it.copy(text = tomanDigits(it.text))) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
        // Left-to-right, so that the cursor stays next to the last digit.
        textStyle = MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Right,
            textDirection = TextDirection.Ltr,
        ),
        label = { Text("مبلغ") },
        suffix = { Text("تومان") },
        visualTransformation = GroupedDigits,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
    )
    Row(
        Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            digits.toLongOrNull()?.let { "${it.toPersianWords()} تومان" } ?: "مثلاً ۱۸۰ و بعد «هزار»",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        for ((label, zeros) in listOf("هزار" to "000", "میلیون" to "000000")) {
            SuggestionChip(
                onClick = { onChange(amountOf(digits + zeros)) },
                label = { Text(label) },
                enabled = digits.isNotEmpty() && digits.length + zeros.length <= MAX_TOMAN_DIGITS,
            )
        }
    }
}

private fun amountOf(digits: String) = TextFieldValue(digits, TextRange(digits.length))

/** Shows "180000" as «۱۸۰٬۰۰۰». */
private object GroupedDigits : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val grouped = text.text.toLongOrNull()?.groupedPersian().orEmpty()
        val digitEnds = grouped.indices.filter { grouped[it].isDigit() }.map { it + 1 }
        val offsets = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = if (offset == 0) 0 else digitEnds[offset - 1]
            override fun transformedToOriginal(offset: Int): Int = digitEnds.count { it <= offset }
        }
        return TransformedText(AnnotatedString(grouped), offsets)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChips(isIncome: Boolean, selected: Category, onSelect: (Category) -> Unit) {
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (category in Category.forCash(isIncome)) {
            FilterChip(
                selected = category == selected,
                onClick = { onSelect(category) },
                label = { Text(category.fa) },
                leadingIcon = { ChipIcon(category.icon) },
            )
        }
    }
}

@Composable
private fun DayChips(day: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val yesterday = today.minusDays(1)
    val isOther = day != today && day != yesterday
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = day == today, onClick = { onPick(today) }, label = { Text("امروز") })
        FilterChip(selected = day == yesterday, onClick = { onPick(yesterday) }, label = { Text("دیروز") })
        FilterChip(
            selected = isOther,
            onClick = { picking = true },
            label = { Text(if (isOther) JalaliCalendar.fromLocalDate(day).format() else "روز دیگر") },
            leadingIcon = { ChipIcon(Icons.Outlined.CalendarMonth) },
        )
    }
    if (picking) {
        DayPickerDialog(
            selected = day,
            today = today,
            onPick = {
                picking = false
                onPick(it)
            },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun ChipIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
}
