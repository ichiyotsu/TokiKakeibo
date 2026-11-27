package com.tokikakeibo.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tokikakeibo.app.data.KakeiboLogic
import com.tokikakeibo.app.data.KakeiboState
import com.tokikakeibo.app.data.formatMoney
import java.time.YearMonth

/** 统计页：本月支出分类环形图 + 近 6 个月收支趋势柱状图（Compose Canvas / 布局绘制，无图表库）。 */
@Composable
fun StatsScreen(state: KakeiboState, onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val currency = state.defaultCurrency
    val now = YearMonth.now()
    val byCategory = KakeiboLogic.expenseByCategory(state.transactions, now)
    val total = byCategory.sumOf { it.second }
    val trend = KakeiboLogic.monthlyTrend(state.transactions, now, 6)
    val trendMax = trend.maxOfOrNull { maxOf(it.second, it.third) } ?: 0

    EditorScaffold(title = "统计", onBack = onBack, onSave = onBack, showSave = false) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            SectionTitle("本月支出构成")
            Spacer(Modifier.height(12.dp))
            if (total == 0L) {
                Text("本月还没有支出记录。", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            } else {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(180.dp)) {
                        var startAngle = -90f
                        byCategory.forEach { (catId, amount) ->
                            val sweep = amount.toFloat() / total * 360f
                            val cat = state.categories.firstOrNull { it.id == catId }
                            drawArc(
                                color = Color(cat?.color ?: 0xFF757575),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = 28.dp.toPx()),
                            )
                            startAngle += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("本月支出", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        Text(formatMoney(total, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(16.dp))
                GroupContainer {
                    byCategory.forEachIndexed { i, (catId, amount) ->
                        if (i > 0) GroupDivider()
                        val cat = state.categories.firstOrNull { it.id == catId }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(cat?.color ?: 0xFF757575)))
                            Spacer(Modifier.width(12.dp))
                            Text(cat?.name ?: "未分类", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(
                                "${amount * 100 / total}% · ${formatMoney(amount, currency)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            SectionTitle("近 6 个月收支")
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().height(150.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                trend.forEach { (month, income, expense) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            val incomeH = if (trendMax > 0) (income.toFloat() / trendMax * 110).dp else 0.dp
                            val expenseH = if (trendMax > 0) (expense.toFloat() / trendMax * 110).dp else 0.dp
                            Box(Modifier.width(10.dp).height(incomeH.coerceAtLeast(2.dp)).background(Color(0xFF43A047)))
                            Box(Modifier.width(10.dp).height(expenseH.coerceAtLeast(2.dp)).background(scheme.error))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${month.monthValue}月", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            trend.forEach { (month, income, expense) ->
                Text(
                    "${month.year}年${month.monthValue}月：收 ${formatMoney(income, currency)} · 支 ${formatMoney(expense, currency)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
