package com.tokikakeibo.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tokikakeibo.app.Overlay
import com.tokikakeibo.app.data.KakeiboLogic
import com.tokikakeibo.app.data.KakeiboState
import com.tokikakeibo.app.data.formatMoney
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun HomeScreen(
    state: KakeiboState,
    open: (Overlay) -> Unit,
    goBudget: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val currency = state.defaultCurrency
    val now = YearMonth.now()
    val today = LocalDate.now()
    val income = KakeiboLogic.monthIncome(state.transactions, now)
    val expense = KakeiboLogic.monthExpense(state.transactions, now)
    val netWorth = KakeiboLogic.netWorth(state.accounts, state.transactions)
    val multiCurrency = state.accounts.map { it.currency }.distinct().size > 1

    Column(Modifier.fillMaxWidth()) {
        // 净资产卡
        Surface(shape = RoundedCornerShape(28.dp), color = scheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("净资产", style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer)
                Text(
                    formatMoney(netWorth, currency),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onPrimaryContainer,
                )
                if (multiCurrency) {
                    Text(
                        "含多币种账户，按原币种简单相加（0.1.0 暂不换算）",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("本月收入", style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer)
                        Text(formatMoney(income, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("本月支出", style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer)
                        Text(formatMoney(expense, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("本月结余", style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer)
                        Text(formatMoney(income - expense, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        // 预算进度卡
        SectionTitle("本月预算")
        Spacer(Modifier.height(8.dp))
        val (periodStart, periodEnd) = KakeiboLogic.budgetPeriod(today, state.budget.periodStartDay)
        val spent = KakeiboLogic.periodExpense(state.transactions, periodStart, periodEnd)
        Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                if (state.budget.totalLimitCents > 0) {
                    val limit = state.budget.totalLimitCents
                    val pace = KakeiboLogic.paceExpected(limit, periodStart, periodEnd, today)
                    Text(
                        "已花 ${formatMoney(spent, currency)} / ${formatMoney(limit, currency)}",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (spent.toFloat() / limit).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = if (spent > limit) scheme.error else scheme.primary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            spent > limit -> "已超支 ${formatMoney(spent - limit, currency)}"
                            spent > pace -> "花得比节奏快（按节奏应花 ${formatMoney(pace, currency)}）"
                            else -> "节奏正常（按节奏应花 ${formatMoney(pace, currency)}）"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (spent > pace) scheme.error else scheme.onSurfaceVariant,
                    )
                    TextButton(onClick = goBudget) { Text("查看预算明细") }
                } else {
                    Text("还没有设置预算", style = MaterialTheme.typography.titleMedium)
                    Text("设置月度总预算后，这里会显示进度和花费节奏。", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { open(Overlay.EditBudget) }) { Text("设置预算") }
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        // 即将到期
        val upcoming = state.recurring.sortedBy { it.nextDue }.take(3)
        if (upcoming.isNotEmpty()) {
            SectionTitle("即将到期")
            Spacer(Modifier.height(8.dp))
            GroupContainer {
                upcoming.forEachIndexed { i, r ->
                    if (i > 0) GroupDivider()
                    GroupRow(
                        icon = Icons.Filled.EventRepeat,
                        title = r.name,
                        description = "下次 ${r.nextDue}" + if (r.nextDue.isBefore(today)) "（已到期，打开应用时会自动补记）" else "",
                        trailing = { Text(formatMoney(r.amountCents, currency), style = MaterialTheme.typography.titleMedium) },
                        onClick = { open(Overlay.EditRecurring(r)) },
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        // 统计入口
        GroupContainer {
            GroupRow(
                icon = Icons.Filled.PieChart,
                title = "统计",
                description = "本月分类占比与近 6 个月收支趋势",
                onClick = { open(Overlay.Stats) },
            )
        }
        Spacer(Modifier.height(20.dp))

        // 最近流水
        SectionTitle("最近流水")
        Spacer(Modifier.height(8.dp))
        val recent = state.transactions.sortedByDescending { it.dateTime }.take(5)
        if (recent.isEmpty()) {
            Text("还没有流水，点中间的 + 记第一笔吧。", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        } else {
            GroupContainer {
                recent.forEachIndexed { i, tx ->
                    if (i > 0) GroupDivider()
                    val cat = state.categories.firstOrNull { it.id == tx.categoryId }
                    val acc = state.accounts.firstOrNull { it.id == tx.accountId }
                    TxRow(
                        tx = tx, category = cat,
                        accountName = acc?.name ?: "",
                        currency = acc?.currency ?: currency,
                        onClick = { open(Overlay.EditTx(tx)) },
                    )
                }
            }
        }
    }
}
