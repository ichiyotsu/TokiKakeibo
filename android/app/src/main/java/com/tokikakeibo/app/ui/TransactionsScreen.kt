package com.tokikakeibo.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tokikakeibo.app.Overlay
import com.tokikakeibo.app.data.KakeiboLogic
import com.tokikakeibo.app.data.KakeiboState
import com.tokikakeibo.app.data.TxType
import com.tokikakeibo.app.data.formatMoney
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private enum class DatePreset { ALL, THIS_MONTH, LAST_MONTH }

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(
    state: KakeiboState,
    open: (Overlay) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var type by remember { mutableStateOf<TxType?>(null) }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var accountId by remember { mutableStateOf<String?>(null) }
    var preset by remember { mutableStateOf(DatePreset.ALL) }

    val (from, to) = when (preset) {
        DatePreset.ALL -> null to null
        DatePreset.THIS_MONTH -> YearMonth.now().atDay(1) to YearMonth.now().atEndOfMonth()
        DatePreset.LAST_MONTH -> YearMonth.now().minusMonths(1).atDay(1) to YearMonth.now().minusMonths(1).atEndOfMonth()
    }
    val filtered = KakeiboLogic.filterTransactions(
        transactions = state.transactions,
        query = query, type = type, categoryId = categoryId, accountId = accountId,
        from = from, to = to,
        categoryName = { id -> state.categories.firstOrNull { it.id == id }?.name ?: "" },
        accountName = { id -> state.accounts.firstOrNull { it.id == id }?.name ?: "" },
    )
    val grouped = filtered.groupBy { it.dateTime.toLocalDate() }.toSortedMap(compareByDescending<LocalDate> { it })

    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("搜索备注 / 分类 / 账户") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = type == null, onClick = { type = null }, label = { Text("全部") })
            FilterChip(selected = type == TxType.EXPENSE, onClick = { type = TxType.EXPENSE }, label = { Text("支出") })
            FilterChip(selected = type == TxType.INCOME, onClick = { type = TxType.INCOME }, label = { Text("收入") })
            FilterChip(selected = type == TxType.TRANSFER, onClick = { type = TxType.TRANSFER }, label = { Text("转账") })
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = preset == DatePreset.ALL, onClick = { preset = DatePreset.ALL }, label = { Text("全部时间") })
            FilterChip(selected = preset == DatePreset.THIS_MONTH, onClick = { preset = DatePreset.THIS_MONTH }, label = { Text("本月") })
            FilterChip(selected = preset == DatePreset.LAST_MONTH, onClick = { preset = DatePreset.LAST_MONTH }, label = { Text("上月") })
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = categoryId == null, onClick = { categoryId = null }, label = { Text("全部分类") })
            state.categories.forEach { c ->
                FilterChip(selected = categoryId == c.id, onClick = { categoryId = c.id }, label = { Text(c.name) })
            }
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = accountId == null, onClick = { accountId = null }, label = { Text("全部账户") })
            state.accounts.forEach { a ->
                FilterChip(selected = accountId == a.id, onClick = { accountId = a.id }, label = { Text(a.name) })
            }
        }
        Spacer(Modifier.height(16.dp))

        if (filtered.isEmpty()) {
            Text("没有符合条件的流水。", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        grouped.forEach { (date, dayTxs) ->
            val dayExpense = dayTxs.filter { it.type == TxType.EXPENSE }.sumOf { it.amountCents }
            val dayIncome = dayTxs.filter { it.type == TxType.INCOME }.sumOf { it.amountCents }
            Row2Header(date, dayExpense, dayIncome, state.defaultCurrency)
            GroupContainer {
                dayTxs.sortedByDescending { it.dateTime }.forEachIndexed { i, tx ->
                    if (i > 0) GroupDivider()
                    val cat = state.categories.firstOrNull { it.id == tx.categoryId }
                    val acc = state.accounts.firstOrNull { it.id == tx.accountId }
                    TxRow(
                        tx = tx, category = cat,
                        accountName = acc?.name ?: "",
                        currency = acc?.currency ?: state.defaultCurrency,
                        onClick = { open(Overlay.EditTx(tx)) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "共 ${filtered.size} 笔",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun Row2Header(date: LocalDate, expense: Long, income: Long, currency: String) {
    val week = when (date.dayOfWeek.value) {
        1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"; 5 -> "周五"; 6 -> "周六"; else -> "周日"
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(
            date.format(DateTimeFormatter.ofPattern("M月d日")) + " " + week,
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        )
        Text(
            "支 ${formatMoney(expense, currency)} · 收 ${formatMoney(income, currency)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
