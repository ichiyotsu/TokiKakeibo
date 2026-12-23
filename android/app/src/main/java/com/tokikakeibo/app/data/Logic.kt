package com.tokikakeibo.app.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** 纯逻辑层：余额、预算节奏、周期账单、统计。全部纯函数，便于 JVM 单元测试。 */
object KakeiboLogic {

    /** 某账户当前余额 = 初始余额 + 收入 - 支出 + 转入 - 转出。 */
    fun accountBalance(account: Account, transactions: List<Transaction>): Long {
        var balance = account.initialBalanceCents
        for (tx in transactions) {
            when (tx.type) {
                TxType.INCOME -> if (tx.accountId == account.id) balance += tx.amountCents
                TxType.EXPENSE -> if (tx.accountId == account.id) balance -= tx.amountCents
                TxType.TRANSFER -> {
                    if (tx.accountId == account.id) balance -= tx.amountCents
                    if (tx.toAccountId == account.id) balance += tx.amountCents
                }
            }
        }
        return balance
    }

    /** 净资产：各账户余额按账户币种原样相加（0.1.0 不做汇率换算，界面会标注）。 */
    fun netWorth(accounts: List<Account>, transactions: List<Transaction>): Long =
        accounts.sumOf { accountBalance(it, transactions) }

    fun transactionsInMonth(transactions: List<Transaction>, month: YearMonth): List<Transaction> =
        transactions.filter { YearMonth.from(it.dateTime) == month }

    fun monthIncome(transactions: List<Transaction>, month: YearMonth): Long =
        transactionsInMonth(transactions, month).filter { it.type == TxType.INCOME }.sumOf { it.amountCents }

    fun monthExpense(transactions: List<Transaction>, month: YearMonth): Long =
        transactionsInMonth(transactions, month).filter { it.type == TxType.EXPENSE }.sumOf { it.amountCents }

    /** 某分类在某月的支出合计。 */
    fun categoryExpense(transactions: List<Transaction>, month: YearMonth, categoryId: String): Long =
        transactionsInMonth(transactions, month)
            .filter { it.type == TxType.EXPENSE && it.categoryId == categoryId }
            .sumOf { it.amountCents }

    /** 预算周期：以 [startDay] 为每月起始日，返回包含 [date] 的周期 [起, 止)（止为下一周期起始日）。 */
    fun budgetPeriod(date: LocalDate, startDay: Int): Pair<LocalDate, LocalDate> {
        val day = startDay.coerceIn(1, 28)
        val thisMonthStart = date.withDayOfMonth(day)
        return if (date.isBefore(thisMonthStart)) {
            thisMonthStart.minusMonths(1) to thisMonthStart
        } else {
            thisMonthStart to thisMonthStart.plusMonths(1)
        }
    }

    /** 周期内支出（全部流水模式：周期内所有支出自动计入）。 */
    fun periodExpense(transactions: List<Transaction>, start: LocalDate, endExclusive: LocalDate): Long =
        transactions.filter {
            it.type == TxType.EXPENSE && !it.dateTime.toLocalDate().isBefore(start) &&
                it.dateTime.toLocalDate().isBefore(endExclusive)
        }.sumOf { it.amountCents }

    fun periodCategoryExpense(
        transactions: List<Transaction>,
        start: LocalDate,
        endExclusive: LocalDate,
        categoryId: String,
    ): Long = transactions.filter {
        it.type == TxType.EXPENSE && it.categoryId == categoryId &&
            !it.dateTime.toLocalDate().isBefore(start) && it.dateTime.toLocalDate().isBefore(endExclusive)
    }.sumOf { it.amountCents }

    /**
     * 预算节奏：按周期已流逝天数算出的「按节奏应花」金额。
     * 实际支出 > 应花 = 超节奏；实际 > 总额 = 已超支。
     */
    fun paceExpected(limitCents: Long, start: LocalDate, endExclusive: LocalDate, today: LocalDate): Long {
        val totalDays = java.time.temporal.ChronoUnit.DAYS.between(start, endExclusive).coerceAtLeast(1)
        val elapsed = java.time.temporal.ChronoUnit.DAYS.between(start, today.plusDays(1)).coerceIn(0, totalDays)
        return java.math.BigInteger.valueOf(limitCents)
            .multiply(java.math.BigInteger.valueOf(elapsed))
            .divide(java.math.BigInteger.valueOf(totalDays)).longValueExact()
    }

    /** 周期账单的下一次到期日。 */
    fun nextDueDate(from: LocalDate, period: RecurPeriod): LocalDate = when (period) {
        RecurPeriod.DAILY -> from.plusDays(1)
        RecurPeriod.WEEKLY -> from.plusWeeks(1)
        RecurPeriod.MONTHLY -> from.plusMonths(1)
        RecurPeriod.YEARLY -> from.plusYears(1)
    }

    /**
     * 应用打开时把已到期的周期账单补记为流水，并推进各自的下次到期日。
     * 返回新状态；没有到期项时返回原状态（引用相等，调用方据此决定是否保存）。
     */
    fun generateDueRecurring(state: KakeiboState, today: LocalDate): KakeiboState {
        val accountIds = state.accounts.map { it.id }.toSet()
        if (state.recurring.none { it.accountId in accountIds && !it.nextDue.isAfter(today) }) return state
        val newTxs = mutableListOf<Transaction>()
        val updated = state.recurring.map { item ->
            if (item.accountId !in accountIds) return@map item
            var due = item.nextDue
            var guard = 0
            while (!due.isAfter(today) && guard < 366) {
                newTxs += Transaction(
                    type = item.type,
                    amountCents = item.amountCents,
                    categoryId = item.categoryId,
                    accountId = item.accountId,
                    dateTime = LocalDateTime.of(due, java.time.LocalTime.of(9, 0)),
                    note = item.note.ifEmpty { item.name },
                    recurringId = item.id,
                )
                due = nextDueDate(due, item.period)
                guard++
            }
            item.copy(nextDue = due)
        }
        return state.copy(transactions = state.transactions + newTxs, recurring = updated)
    }

    /** 搜索 + 筛选：关键词匹配备注/分类名/账户名；其余条件为空表示不限。 */
    fun filterTransactions(
        transactions: List<Transaction>,
        query: String,
        type: TxType?,
        categoryId: String?,
        accountId: String?,
        from: LocalDate?,
        to: LocalDate?,
        categoryName: (String?) -> String,
        accountName: (String?) -> String,
    ): List<Transaction> {
        val q = query.trim()
        return transactions.filter { tx ->
            if (type != null && tx.type != type) return@filter false
            if (categoryId != null && tx.categoryId != categoryId) return@filter false
            if (accountId != null && tx.accountId != accountId && tx.toAccountId != accountId) return@filter false
            val date = tx.dateTime.toLocalDate()
            if (from != null && date.isBefore(from)) return@filter false
            if (to != null && date.isAfter(to)) return@filter false
            if (q.isNotEmpty()) {
                val hay = listOf(tx.note, categoryName(tx.categoryId), accountName(tx.accountId), accountName(tx.toAccountId))
                    .joinToString(" ")
                if (!hay.contains(q, ignoreCase = true)) return@filter false
            }
            true
        }.sortedByDescending { it.dateTime }
    }

    /** 最近 N 个月（含当月）的月度收入/支出，供趋势图用。旧→新排序。 */
    fun monthlyTrend(transactions: List<Transaction>, endMonth: YearMonth, months: Int): List<Triple<YearMonth, Long, Long>> =
        (months - 1 downTo 0).map { back ->
            val month = endMonth.minusMonths(back.toLong())
            Triple(month, monthIncome(transactions, month), monthExpense(transactions, month))
        }

    /** 某月支出按分类汇总（金额降序），供环形图用。 */
    fun expenseByCategory(transactions: List<Transaction>, month: YearMonth): List<Pair<String, Long>> =
        transactionsInMonth(transactions, month)
            .filter { it.type == TxType.EXPENSE && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .map { (id, list) -> id to list.sumOf { it.amountCents } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
}
