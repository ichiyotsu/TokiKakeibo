package com.tokikakeibo.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tokikakeibo.app.Overlay
import com.tokikakeibo.app.data.KakeiboLogic
import com.tokikakeibo.app.data.KakeiboState
import com.tokikakeibo.app.data.LoanKind
import com.tokikakeibo.app.data.formatMoney
import java.time.LocalDate

@Composable
fun BudgetScreen(
    state: KakeiboState,
    open: (Overlay) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val currency = state.defaultCurrency
    val today = LocalDate.now()
    val (start, end) = KakeiboLogic.budgetPeriod(today, state.budget.periodStartDay)
    val spent = KakeiboLogic.periodExpense(state.transactions, start, end)

    Column(Modifier.fillMaxWidth()) {
        // 总预算
        SectionTitle("预算（${start} 至 ${end.minusDays(1)}）", trailing = {
            IconButton(onClick = { open(Overlay.EditBudget) }) { Icon(Icons.Filled.Edit, contentDescription = "编辑预算") }
        })
        Spacer(Modifier.height(8.dp))
        Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                if (state.budget.totalLimitCents > 0) {
                    val limit = state.budget.totalLimitCents
                    val pace = KakeiboLogic.paceExpected(limit, start, end, today)
                    Text("已花 ${formatMoney(spent, currency)} / ${formatMoney(limit, currency)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (spent.toFloat() / limit).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = if (spent > limit) scheme.error else scheme.primary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            spent > limit -> "已超支 ${formatMoney(spent - limit, currency)}，请留意后续支出"
                            spent > pace -> "超过节奏：按今天应花 ${formatMoney(pace, currency)}"
                            else -> "节奏正常：按今天应花 ${formatMoney(pace, currency)}，还可花 ${formatMoney(limit - spent, currency)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (spent > pace) scheme.error else scheme.onSurfaceVariant,
                    )
                } else {
                    Text("还没有设置总预算", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { open(Overlay.EditBudget) }) { Text("设置预算") }
                }
            }
        }

        // 分类限额
        if (state.budget.categoryLimits.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            SectionTitle("分类限额")
            Spacer(Modifier.height(8.dp))
            GroupContainer {
                val entries = state.budget.categoryLimits.entries.toList()
                entries.forEachIndexed { i, (catId, limit) ->
                    if (i > 0) GroupDivider()
                    val cat = state.categories.firstOrNull { it.id == catId }
                    val catSpent = KakeiboLogic.periodCategoryExpense(state.transactions, start, end, catId)
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            "${cat?.name ?: "已删分类"}：${formatMoney(catSpent, currency)} / ${formatMoney(limit, currency)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (catSpent > limit) scheme.error else scheme.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { if (limit > 0) (catSpent.toFloat() / limit).coerceIn(0f, 1f) else 0f },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (catSpent > limit) scheme.error else Color(cat?.color ?: 0xFF6750A4),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        // 统计入口
        GroupContainer {
            GroupRow(
                icon = Icons.Filled.PieChart, title = "统计",
                description = "本月分类占比与近 6 个月收支趋势",
                onClick = { open(Overlay.Stats) },
            )
        }
        Spacer(Modifier.height(20.dp))

        // 存钱目标
        SectionTitle("存钱目标", trailing = {
            IconButton(onClick = { open(Overlay.EditGoal(null)) }) { Icon(Icons.Filled.Add, contentDescription = "新建目标") }
        })
        Spacer(Modifier.height(8.dp))
        if (state.goals.isEmpty()) {
            Text("暂无目标，点 + 新建一个存钱目标。", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        } else {
            GroupContainer {
                state.goals.forEachIndexed { i, g ->
                    if (i > 0) GroupDivider()
                    Column(Modifier.fillMaxWidth()) {
                        GroupRow(
                            icon = Icons.Filled.Flag,
                            title = g.name,
                            description = "已存 ${formatMoney(g.savedCents, currency)} / ${formatMoney(g.targetCents, currency)}",
                            onClick = { open(Overlay.EditGoal(g)) },
                        )
                        LinearProgressIndicator(
                            progress = { if (g.targetCents > 0) (g.savedCents.toFloat() / g.targetCents).coerceIn(0f, 1f) else 0f },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        // 借贷
        SectionTitle("借贷", trailing = {
            IconButton(onClick = { open(Overlay.EditLoan(null)) }) { Icon(Icons.Filled.Add, contentDescription = "新建借贷") }
        })
        Spacer(Modifier.height(8.dp))
        if (state.loans.isEmpty()) {
            Text("暂无借贷记录。", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        } else {
            GroupContainer {
                state.loans.forEachIndexed { i, l ->
                    if (i > 0) GroupDivider()
                    GroupRow(
                        icon = Icons.Filled.Handshake,
                        title = (if (l.kind == LoanKind.LENT) "借出 · " else "借入 · ") + l.person,
                        description = when {
                            l.settled -> "已结清 · ${formatMoney(l.amountCents, currency)}"
                            else -> "剩余 ${formatMoney(l.remainingCents, currency)} / 共 ${formatMoney(l.amountCents, currency)} · ${l.date}"
                        },
                        onClick = { open(Overlay.EditLoan(l)) },
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        // 周期账单 / 订阅
        SectionTitle("周期账单与订阅", trailing = {
            IconButton(onClick = { open(Overlay.EditRecurring(null)) }) { Icon(Icons.Filled.Add, contentDescription = "新建周期账单") }
        })
        Spacer(Modifier.height(8.dp))
        if (state.recurring.isEmpty()) {
            Text("暂无周期账单。房租、订阅等重复收支可在这里登记，到期打开应用时自动补记。", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        } else {
            GroupContainer {
                state.recurring.sortedBy { it.nextDue }.forEachIndexed { i, r ->
                    if (i > 0) GroupDivider()
                    GroupRow(
                        icon = Icons.Filled.EventRepeat,
                        title = r.name,
                        description = "下次到期 ${r.nextDue}" + if (r.nextDue.isBefore(today)) "（已到期）" else "",
                        trailing = { Text(formatMoney(r.amountCents, currency), style = MaterialTheme.typography.titleMedium) },
                        onClick = { open(Overlay.EditRecurring(r)) },
                    )
                }
            }
        }
    }
}
