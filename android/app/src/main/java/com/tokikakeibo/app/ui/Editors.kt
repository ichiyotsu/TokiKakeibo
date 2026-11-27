package com.tokikakeibo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tokikakeibo.app.data.Account
import com.tokikakeibo.app.data.AccountType
import com.tokikakeibo.app.data.BudgetConfig
import com.tokikakeibo.app.data.Category
import com.tokikakeibo.app.data.Goal
import com.tokikakeibo.app.data.KakeiboState
import com.tokikakeibo.app.data.Loan
import com.tokikakeibo.app.data.LoanKind
import com.tokikakeibo.app.data.RecurPeriod
import com.tokikakeibo.app.data.Recurring
import com.tokikakeibo.app.data.SUPPORTED_CURRENCIES
import com.tokikakeibo.app.data.Transaction
import com.tokikakeibo.app.data.TxType
import com.tokikakeibo.app.data.newId
import com.tokikakeibo.app.data.parseAmountToCents
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

private val amountKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)
private val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)

private fun centsToText(cents: Long): String =
    if (cents == 0L) "" else "${cents / 100}.${(kotlin.math.abs(cents) % 100).toString().padStart(2, '0')}"

@Composable
private fun EditorBody(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
    ) { content() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TxEditor(
    state: KakeiboState,
    initial: Transaction?,
    onSave: (Transaction) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit,
) {
    var type by remember { mutableStateOf(initial?.type ?: TxType.EXPENSE) }
    var amount by remember { mutableStateOf(centsToText(initial?.amountCents ?: 0)) }
    var categoryId by remember {
        mutableStateOf(initial?.categoryId ?: state.categories.firstOrNull { it.expense }?.id)
    }
    var accountId by remember { mutableStateOf(initial?.accountId ?: state.accounts.firstOrNull()?.id ?: "") }
    var toAccountId by remember { mutableStateOf(initial?.toAccountId ?: state.accounts.getOrNull(1)?.id ?: state.accounts.firstOrNull()?.id ?: "") }
    var date by remember { mutableStateOf(initial?.dateTime?.toLocalDate() ?: LocalDate.now()) }
    var hour by remember { mutableStateOf((initial?.dateTime?.hour ?: LocalTime.now().hour).toString().padStart(2, '0')) }
    var minute by remember { mutableStateOf((initial?.dateTime?.minute ?: 0).toString().padStart(2, '0')) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    val amountCents = parseAmountToCents(amount)
    val valid = amountCents != null && amountCents > 0 && accountId.isNotEmpty() &&
        (type == TxType.TRANSFER || categoryId != null) &&
        (type != TxType.TRANSFER || (toAccountId.isNotEmpty() && toAccountId != accountId))

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } },
        ) { DatePicker(state = pickerState) }
    }

    EditorScaffold(
        title = if (initial == null) "记一笔" else "编辑流水",
        onBack = onBack,
        saveEnabled = valid,
        onSave = {
            val h = hour.toIntOrNull()?.coerceIn(0, 23) ?: 0
            val m = minute.toIntOrNull()?.coerceIn(0, 59) ?: 0
            onSave(
                Transaction(
                    id = initial?.id ?: newId(),
                    type = type,
                    amountCents = amountCents!!,
                    categoryId = if (type == TxType.TRANSFER) null else categoryId,
                    accountId = accountId,
                    toAccountId = if (type == TxType.TRANSFER) toAccountId else null,
                    dateTime = LocalDateTime.of(date, LocalTime.of(h, m)),
                    note = note.trim(),
                    recurringId = initial?.recurringId,
                    goalId = initial?.goalId,
                ),
            )
        },
    ) {
        EditorBody {
            ChipSelector(
                label = "类型",
                options = listOf(TxType.EXPENSE, TxType.INCOME, TxType.TRANSFER),
                selected = type,
                labelOf = { when (it) { TxType.EXPENSE -> "支出"; TxType.INCOME -> "收入"; TxType.TRANSFER -> "转账" } },
                onSelect = { newType ->
                    type = newType
                    if (newType != TxType.TRANSFER) {
                        val wantExpense = newType == TxType.EXPENSE
                        if (state.categories.none { it.id == categoryId && it.expense == wantExpense }) {
                            categoryId = state.categories.firstOrNull { it.expense == wantExpense }?.id
                        }
                    }
                },
            )
            LabeledField("金额", amount, { amount = it }, placeholder = "0.00", keyboardOptions = amountKeyboard)
            if (type != TxType.TRANSFER) {
                ChipSelector(
                    label = "分类",
                    options = state.categories.filter { it.expense == (type == TxType.EXPENSE) },
                    selected = state.categories.firstOrNull { it.id == categoryId },
                    labelOf = { it.name },
                    onSelect = { categoryId = it.id },
                )
            }
            ChipSelector(
                label = if (type == TxType.TRANSFER) "转出账户" else "账户",
                options = state.accounts,
                selected = state.accounts.firstOrNull { it.id == accountId },
                labelOf = { it.name },
                onSelect = { accountId = it.id },
            )
            if (type == TxType.TRANSFER) {
                ChipSelector(
                    label = "转入账户",
                    options = state.accounts.filter { it.id != accountId },
                    selected = state.accounts.firstOrNull { it.id == toAccountId },
                    labelOf = { it.name },
                    onSelect = { toAccountId = it.id },
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("日期", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { showDatePicker = true }) { Text(date.toString()) }
                }
                Column(Modifier.weight(1f)) {
                    LabeledField("时（0–23）", hour, { hour = it }, keyboardOptions = numberKeyboard)
                }
                Column(Modifier.weight(1f)) {
                    LabeledField("分（0–59）", minute, { minute = it }, keyboardOptions = numberKeyboard)
                }
            }
            LabeledField("备注", note, { note = it }, placeholder = "可选")
            if (onDelete != null) {
                Spacer(Modifier.height(8.dp))
                DeleteButton(onDelete)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun AccountEditor(
    initial: Account?,
    defaultCurrency: String,
    onSave: (Account) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: AccountType.CASH) }
    var initialBalance by remember { mutableStateOf(centsToText(initial?.initialBalanceCents ?: 0)) }
    var currency by remember { mutableStateOf(initial?.currency ?: defaultCurrency) }
    val parsed = if (initialBalance.isBlank()) 0L else parseAmountToCents(initialBalance)
    EditorScaffold(
        title = if (initial == null) "新建账户" else "编辑账户",
        onBack = onBack,
        saveEnabled = name.isNotBlank() && parsed != null,
        onSave = {
            onSave(
                Account(
                    id = initial?.id ?: newId(), name = name.trim(), type = type,
                    initialBalanceCents = parsed ?: 0, currency = currency,
                ),
            )
        },
    ) {
        EditorBody {
            LabeledField("名称", name, { name = it }, placeholder = "如 招商银行卡")
            ChipSelector(
                label = "类型", options = AccountType.entries, selected = type,
                labelOf = { when (it) { AccountType.CASH -> "现金"; AccountType.BANK -> "银行"; AccountType.CARD -> "信用卡"; AccountType.CUSTOM -> "自定义" } },
                onSelect = { type = it },
            )
            ChipSelector("币种", SUPPORTED_CURRENCIES, currency, { it }, { currency = it })
            LabeledField("初始余额", initialBalance, { initialBalance = it }, placeholder = "0.00", keyboardOptions = amountKeyboard)
            if (onDelete != null) DeleteButton(onDelete)
            Spacer(Modifier.height(32.dp))
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CategoryEditor(
    initial: Category?,
    onSave: (Category) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var expense by remember { mutableStateOf(initial?.expense ?: true) }
    var icon by remember { mutableStateOf(initial?.icon ?: "other") }
    var color by remember { mutableStateOf(initial?.color ?: CATEGORY_COLORS.first()) }
    EditorScaffold(
        title = if (initial == null) "新建分类" else "编辑分类",
        onBack = onBack,
        saveEnabled = name.isNotBlank(),
        onSave = { onSave(Category(id = initial?.id ?: newId(), name = name.trim(), expense = expense, icon = icon, color = color)) },
    ) {
        EditorBody {
            LabeledField("名称", name, { name = it }, placeholder = "如 宠物")
            ChipSelector("收支", listOf(true, false), expense, { if (it) "支出" else "收入" }, { expense = it })
            Column(Modifier.fillMaxWidth()) {
                Text("图标", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryIcons.keys.forEach { key ->
                        FilterChip(selected = icon == key, onClick = { icon = key }, label = { Text(key) })
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            Column(Modifier.fillMaxWidth()) {
                Text("颜色", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CATEGORY_COLORS.forEach { c ->
                        Box(
                            Modifier.size(if (color == c) 36.dp else 30.dp).clip(CircleShape)
                                .background(Color(c)).clickable { color = c },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            if (onDelete != null) DeleteButton(onDelete)
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun BudgetEditor(
    state: KakeiboState,
    onSave: (BudgetConfig) -> Unit,
    onBack: () -> Unit,
) {
    var total by remember { mutableStateOf(centsToText(state.budget.totalLimitCents)) }
    var startDay by remember { mutableStateOf(state.budget.periodStartDay.toString()) }
    val limitTexts = remember {
        mutableMapOf<String, String>().apply {
            state.categories.filter { it.expense }.forEach { c ->
                state.budget.categoryLimits[c.id]?.let { put(c.id, centsToText(it)) }
            }
        }
    }
    val totalCents = if (total.isBlank()) 0L else parseAmountToCents(total)
    val day = startDay.toIntOrNull()
    EditorScaffold(
        title = "预算设置",
        onBack = onBack,
        saveEnabled = totalCents != null && day != null && day in 1..28,
        onSave = {
            val limits = mutableMapOf<String, Long>()
            limitTexts.forEach { (id, text) ->
                if (text.isNotBlank()) parseAmountToCents(text)?.let { if (it > 0) limits[id] = it }
            }
            onSave(BudgetConfig(totalLimitCents = totalCents ?: 0, periodStartDay = day!!, categoryLimits = limits))
        },
    ) {
        EditorBody {
            LabeledField("每月总预算", total, { total = it }, placeholder = "0.00", keyboardOptions = amountKeyboard)
            LabeledField("周期起始日（1–28，如发薪日）", startDay, { startDay = it }, keyboardOptions = numberKeyboard)
            Text("分类限额（留空 = 不限）", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            state.categories.filter { it.expense }.forEach { c ->
                var text by remember(c.id) { mutableStateOf(limitTexts[c.id] ?: "") }
                LabeledField(c.name, text, { text = it; limitTexts[c.id] = it }, placeholder = "不限", keyboardOptions = amountKeyboard)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun GoalEditor(
    initial: Goal?,
    onSave: (Goal) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var target by remember { mutableStateOf(centsToText(initial?.targetCents ?: 0)) }
    var deposit by remember { mutableStateOf("") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    val targetCents = parseAmountToCents(target)
    val depositCents = if (deposit.isBlank()) 0L else parseAmountToCents(deposit)
    EditorScaffold(
        title = if (initial == null) "新建目标" else "编辑目标",
        onBack = onBack,
        saveEnabled = name.isNotBlank() && targetCents != null && targetCents > 0 && depositCents != null,
        onSave = {
            onSave(
                Goal(
                    id = initial?.id ?: newId(), name = name.trim(),
                    targetCents = targetCents!!,
                    savedCents = (initial?.savedCents ?: 0) + (depositCents ?: 0),
                    note = note.trim(),
                ),
            )
        },
    ) {
        EditorBody {
            LabeledField("名称", name, { name = it }, placeholder = "如 旅行基金")
            LabeledField("目标金额", target, { target = it }, placeholder = "0.00", keyboardOptions = amountKeyboard)
            if (initial != null) {
                LabeledField("本次存入（计入已存金额）", deposit, { deposit = it }, placeholder = "0.00", keyboardOptions = amountKeyboard)
            }
            LabeledField("备注", note, { note = it }, placeholder = "可选")
            if (onDelete != null) DeleteButton(onDelete)
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun LoanEditor(
    initial: Loan?,
    onSave: (Loan) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit,
) {
    var kind by remember { mutableStateOf(initial?.kind ?: LoanKind.LENT) }
    var person by remember { mutableStateOf(initial?.person ?: "") }
    var amount by remember { mutableStateOf(centsToText(initial?.amountCents ?: 0)) }
    var repay by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf((initial?.date ?: LocalDate.now()).toString()) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    val amountCents = parseAmountToCents(amount)
    val repayCents = if (repay.isBlank()) 0L else parseAmountToCents(repay)
    val date = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
    EditorScaffold(
        title = if (initial == null) "新建借贷" else "编辑借贷",
        onBack = onBack,
        saveEnabled = person.isNotBlank() && amountCents != null && amountCents > 0 && repayCents != null && date != null,
        onSave = {
            onSave(
                Loan(
                    id = initial?.id ?: newId(), kind = kind, person = person.trim(),
                    amountCents = amountCents!!,
                    settledCents = ((initial?.settledCents ?: 0) + (repayCents ?: 0)).coerceAtMost(amountCents),
                    date = date!!, note = note.trim(),
                ),
            )
        },
    ) {
        EditorBody {
            ChipSelector("方向", LoanKind.entries, kind, { if (it == LoanKind.LENT) "借出" else "借入" }, { kind = it })
            LabeledField("对方", person, { person = it }, placeholder = "姓名")
            LabeledField("总金额", amount, { amount = it }, placeholder = "0.00", keyboardOptions = amountKeyboard)
            if (initial != null) {
                LabeledField("本次还款 / 收回", repay, { repay = it }, placeholder = "0.00", keyboardOptions = amountKeyboard)
            }
            LabeledField("日期（yyyy-MM-dd）", dateText, { dateText = it })
            LabeledField("备注", note, { note = it }, placeholder = "可选")
            if (onDelete != null) DeleteButton(onDelete)
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun RecurringEditor(
    state: KakeiboState,
    initial: Recurring?,
    onSave: (Recurring) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: TxType.EXPENSE) }
    var amount by remember { mutableStateOf(centsToText(initial?.amountCents ?: 0)) }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: state.categories.firstOrNull { it.expense }?.id) }
    var accountId by remember { mutableStateOf(initial?.accountId ?: state.accounts.firstOrNull()?.id ?: "") }
    var period by remember { mutableStateOf(initial?.period ?: RecurPeriod.MONTHLY) }
    var dueText by remember { mutableStateOf((initial?.nextDue ?: LocalDate.now()).toString()) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    val amountCents = parseAmountToCents(amount)
    val due = runCatching { LocalDate.parse(dueText.trim()) }.getOrNull()
    EditorScaffold(
        title = if (initial == null) "新建周期账单" else "编辑周期账单",
        onBack = onBack,
        saveEnabled = name.isNotBlank() && amountCents != null && amountCents > 0 && categoryId != null && accountId.isNotEmpty() && due != null,
        onSave = {
            onSave(
                Recurring(
                    id = initial?.id ?: newId(), name = name.trim(), type = type,
                    amountCents = amountCents!!, categoryId = categoryId, accountId = accountId,
                    period = period, nextDue = due!!, note = note.trim(),
                ),
            )
        },
    ) {
        EditorBody {
            LabeledField("名称", name, { name = it }, placeholder = "如 房租 / 视频会员")
            ChipSelector(
                label = "类型", options = listOf(TxType.EXPENSE, TxType.INCOME), selected = type,
                labelOf = { if (it == TxType.EXPENSE) "支出" else "收入" },
                onSelect = { newType ->
                    type = newType
                    val wantExpense = newType == TxType.EXPENSE
                    if (state.categories.none { it.id == categoryId && it.expense == wantExpense }) {
                        categoryId = state.categories.firstOrNull { it.expense == wantExpense }?.id
                    }
                },
            )
            LabeledField("金额", amount, { amount = it }, placeholder = "0.00", keyboardOptions = amountKeyboard)
            ChipSelector(
                label = "分类",
                options = state.categories.filter { it.expense == (type == TxType.EXPENSE) },
                selected = state.categories.firstOrNull { it.id == categoryId },
                labelOf = { it.name },
                onSelect = { categoryId = it.id },
            )
            ChipSelector(
                label = "账户", options = state.accounts,
                selected = state.accounts.firstOrNull { it.id == accountId },
                labelOf = { it.name },
                onSelect = { accountId = it.id },
            )
            ChipSelector(
                label = "周期", options = RecurPeriod.entries, selected = period,
                labelOf = { when (it) { RecurPeriod.DAILY -> "每天"; RecurPeriod.WEEKLY -> "每周"; RecurPeriod.MONTHLY -> "每月"; RecurPeriod.YEARLY -> "每年" } },
                onSelect = { period = it },
            )
            LabeledField("下次到期（yyyy-MM-dd）", dueText, { dueText = it })
            LabeledField("备注", note, { note = it }, placeholder = "可选")
            if (onDelete != null) DeleteButton(onDelete)
            Spacer(Modifier.height(32.dp))
        }
    }
}
