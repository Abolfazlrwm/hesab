package io.github.abolfazlrwm.hesab.ui.entry

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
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
import io.github.abolfazlrwm.hesab.data.Category
import io.github.abolfazlrwm.hesab.data.ManualEntry
import io.github.abolfazlrwm.hesab.data.PaymentMethod
import io.github.abolfazlrwm.hesab.data.TransactionEntity
import io.github.abolfazlrwm.hesab.data.TransactionRepository
import io.github.abolfazlrwm.hesab.domain.JalaliCalendar
import io.github.abolfazlrwm.hesab.domain.MAX_TOMAN_DIGITS
import io.github.abolfazlrwm.hesab.domain.Withdrawal
import io.github.abolfazlrwm.hesab.domain.formatToman
import io.github.abolfazlrwm.hesab.domain.groupedPersian
import io.github.abolfazlrwm.hesab.domain.lastBefore
import io.github.abolfazlrwm.hesab.domain.rialToToman
import io.github.abolfazlrwm.hesab.domain.toPersianWords
import io.github.abolfazlrwm.hesab.domain.tomanDigits
import io.github.abolfazlrwm.hesab.ui.AppSwitch
import io.github.abolfazlrwm.hesab.ui.EntrySuggestions
import io.github.abolfazlrwm.hesab.ui.SectionTitle
import io.github.abolfazlrwm.hesab.ui.TransactionsViewModel
import io.github.abolfazlrwm.hesab.ui.hideable
import io.github.abolfazlrwm.hesab.ui.icon
import io.github.abolfazlrwm.hesab.ui.rememberReceivesSms
import java.time.LocalDate

/** The form for a new entry, paid [from] a withdrawal if the user came from there. */
@Composable
fun NewEntryRoute(repository: TransactionRepository, from: Long?, onDone: () -> Unit) {
    val viewModel = viewModel { TransactionsViewModel(repository) }
    EntryForm(viewModel, old = null, from, onDone)
}

@Composable
fun EditEntryRoute(repository: TransactionRepository, id: Long, onDone: () -> Unit) {
    val viewModel = viewModel { TransactionsViewModel(repository) }
    val detail by remember(id) { viewModel.observe(id) }.collectAsStateWithLifecycle(initialValue = null)
    detail?.let { EntryForm(viewModel, old = it.row, from = it.withdrawal?.id, onDone) }
}

@Composable
private fun EntryForm(viewModel: TransactionsViewModel, old: TransactionEntity?, from: Long?, onDone: () -> Unit) {
    val suggestions = remember(old) { viewModel.observeSuggestions(old) }
        .collectAsStateWithLifecycle(initialValue = null).value ?: return
    EntryScreen(
        old = old,
        suggestions = suggestions,
        from = from,
        receivesSms = rememberReceivesSms(),
        onBack = onDone,
        onSave = { viewModel.saveManual(it, old, onSaved = onDone) },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(
    old: TransactionEntity?,
    suggestions: EntrySuggestions,
    from: Long?,
    receivesSms: Boolean,
    onBack: () -> Unit,
    onSave: (ManualEntry) -> Unit,
    today: LocalDate = LocalDate.now(JalaliCalendar.TEHRAN),
) {
    var isIncome by rememberSaveable { mutableStateOf(old?.isIncome == true) }
    var amount by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(amountOf(old)) }
    var category by rememberSaveable { mutableStateOf(old?.categoryEnum ?: Category.OTHER_OUT) }
    var day by rememberSaveable { mutableStateOf(old?.date?.toLocalDate() ?: today) }
    var method by rememberSaveable { mutableStateOf(old?.paymentMethod ?: suggestions.method) }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var isWithdrawn by rememberSaveable { mutableStateOf(old == null || old.paidFrom != null) }
    var saving by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val rial = (amount.text.toLongOrNull() ?: 0) * 10
    val withdrawals = if (!isIncome && method == PaymentMethod.CASH) suggestions.withdrawals else emptyList()
    val withdrawal = withdrawals.find { it.row.id == from } ?: withdrawals.lastBefore(day)

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    val action = if (old == null) "ثبت" else "ویرایش"
                    val subject = if (isIncome) "دریافت" else "خرج"
                    Text("$action $subject", fontWeight = FontWeight.Bold)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "بازگشت") }
                },
            )
        },
        bottomBar = {
            Button(
                onClick = {
                    saving = true
                    val source = withdrawal?.row.takeIf { isWithdrawn }
                    onSave(ManualEntry(rial, isIncome, category, day, note.trim(), source, method))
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
            if (old == null && suggestions.usual.isNotEmpty()) {
                UsualEntries(suggestions.usual) {
                    isIncome = it.isIncome
                    amount = amountOf(it)
                    category = it.categoryEnum
                    method = it.paymentMethod ?: method
                    note = it.note
                    keyboard?.hide()
                }
            }
            SectionTitle("دسته")
            CategoryChips(isIncome, category) { category = it }
            SectionTitle("روز")
            DayChips(day, today) { day = it }
            // With a large font the chips move below the title.
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SectionTitle(if (isIncome) "روش دریافت" else "روش پرداخت", Modifier.align(Alignment.CenterVertically))
                MethodChips(method) { method = it }
            }
            if (withdrawal != null) WithdrawalSwitch(withdrawal, isWithdrawn) { isWithdrawn = it }
            if (receivesSms && method == PaymentMethod.CARD) {
                Text(
                    "هرچه پیامک بانک دارد خودکار ثبت می‌شود. اینجا فقط موردهای بدون پیامک را بنویسید.",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
    val keyboard = LocalSoftwareKeyboardController.current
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
                onClick = {
                    onChange(amountOf(digits + zeros))
                    // The amount is usually complete now, and the keyboard covers the categories.
                    // Clearing the focus isn't enough, because Android 8 gives it right back.
                    keyboard?.hide()
                },
                label = { Text(label) },
                enabled = digits.isNotEmpty() && digits.length + zeros.length <= MAX_TOMAN_DIGITS,
            )
        }
    }
}

private fun amountOf(digits: String) = TextFieldValue(digits, TextRange(digits.length))

private fun amountOf(row: TransactionEntity?) = amountOf(row?.amount?.rialToToman()?.toString().orEmpty())

/** Fills in the form with an entry the user makes often. Only the day stays. */
@Composable
private fun UsualEntries(rows: List<TransactionEntity>, onPick: (TransactionEntity) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("دوباره:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        for (row in rows) {
            SuggestionChip(
                onClick = { onPick(row) },
                label = { Text(hideable("${row.note.ifEmpty { row.categoryEnum.fa }} · ${formatToman(row.amount ?: 0)}")) },
                icon = { ChipIcon(row.categoryEnum.icon) },
            )
        }
    }
}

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
        for (category in Category.forManual(isIncome)) {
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
private fun MethodChips(selected: PaymentMethod, onSelect: (PaymentMethod) -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (method in PaymentMethod.entries) {
            val icon = when (method) {
                PaymentMethod.CASH -> Icons.Outlined.Payments
                PaymentMethod.CARD -> Icons.Outlined.CreditCard
            }
            FilterChip(
                selected = method == selected,
                onClick = { onSelect(method) },
                label = { Text(method.fa) },
                leadingIcon = { ChipIcon(icon) },
            )
        }
    }
}

@Composable
private fun WithdrawalSwitch(withdrawal: Withdrawal, checked: Boolean, onChange: (Boolean) -> Unit) {
    val day = withdrawal.row.date.format(withYear = false)
    ListItem(
        headlineContent = { Text("از پول خودپرداز") },
        supportingContent = {
            Text(hideable("${formatToman(withdrawal.left)} از برداشت $day مانده. این خرج از آن کم می‌شود تا دو بار حساب نشود."))
        },
        trailingContent = { AppSwitch(checked) },
        modifier = Modifier.padding(top = 8.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
    )
}

@Composable
private fun ChipIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
}
