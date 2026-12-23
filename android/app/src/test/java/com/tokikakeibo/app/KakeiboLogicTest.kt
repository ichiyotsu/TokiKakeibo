package com.tokikakeibo.app

import com.tokikakeibo.app.data.Account
import com.tokikakeibo.app.data.BudgetConfig
import com.tokikakeibo.app.data.Goal
import com.tokikakeibo.app.data.LocalBackup
import com.tokikakeibo.app.data.defaultState
import com.tokikakeibo.app.data.KakeiboJson
import com.tokikakeibo.app.data.KakeiboLogic
import com.tokikakeibo.app.data.KakeiboState
import com.tokikakeibo.app.data.Loan
import com.tokikakeibo.app.data.LoanKind
import com.tokikakeibo.app.data.RecurPeriod
import com.tokikakeibo.app.data.Recurring
import com.tokikakeibo.app.data.Transaction
import com.tokikakeibo.app.data.TxType
import com.tokikakeibo.app.data.formatMoney
import com.tokikakeibo.app.data.parseAmountToCents
import com.tokikakeibo.app.data.presetCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class KakeiboLogicTest {

    private val cash = Account(id = "a1", name = "现金", initialBalanceCents = 100_00)
    private val bank = Account(id = "a2", name = "银行卡", initialBalanceCents = 0)

    private fun tx(
        type: TxType,
        amount: Long,
        accountId: String = "a1",
        toAccountId: String? = null,
        categoryId: String? = "cat_food",
        date: LocalDate = LocalDate.of(2026, 11, 10),
        note: String = "",
    ) = Transaction(
        id = "tx-${type}-$amount-$date-$note",
        type = type, amountCents = amount, accountId = accountId,
        toAccountId = toAccountId, categoryId = categoryId,
        dateTime = LocalDateTime.of(date, java.time.LocalTime.of(12, 0)), note = note,
    )

    @Test
    fun balanceIncludesIncomeExpenseAndTransfers() {
        val txs = listOf(
            tx(TxType.INCOME, 500_00, categoryId = "cat_salary"),
            tx(TxType.EXPENSE, 120_00),
            tx(TxType.TRANSFER, 200_00, accountId = "a1", toAccountId = "a2", categoryId = null),
        )
        // 100 + 500 - 120 - 200 = 280 元
        assertEquals(280_00L, KakeiboLogic.accountBalance(cash, txs))
        assertEquals(200_00L, KakeiboLogic.accountBalance(bank, txs))
        assertEquals(480_00L, KakeiboLogic.netWorth(listOf(cash, bank), txs))
    }

    @Test
    fun budgetPeriodRespectsStartDay() {
        // 起始日 15 号：11 月 10 日属于 10/15–11/15 周期
        val (s1, e1) = KakeiboLogic.budgetPeriod(LocalDate.of(2026, 11, 10), 15)
        assertEquals(LocalDate.of(2026, 10, 15), s1)
        assertEquals(LocalDate.of(2026, 11, 15), e1)
        // 11 月 20 日属于 11/15–12/15 周期
        val (s2, e2) = KakeiboLogic.budgetPeriod(LocalDate.of(2026, 11, 20), 15)
        assertEquals(LocalDate.of(2026, 11, 15), s2)
        assertEquals(LocalDate.of(2026, 12, 15), e2)
        // 起始日 1 号就是自然月
        val (s3, e3) = KakeiboLogic.budgetPeriod(LocalDate.of(2026, 11, 10), 1)
        assertEquals(LocalDate.of(2026, 11, 1), s3)
        assertEquals(LocalDate.of(2026, 12, 1), e3)
    }

    @Test
    fun paceExpectedIsProportionalToElapsedDays() {
        val start = LocalDate.of(2026, 11, 1)
        val end = LocalDate.of(2026, 12, 1) // 30 天
        // 第 1 天结束（11/1 当天）应花 1/30
        assertEquals(100_00L / 30, KakeiboLogic.paceExpected(100_00, start, end, LocalDate.of(2026, 11, 1)))
        // 周期中点（11/15，含当天共 15 天）应花一半
        assertEquals(50_00L, KakeiboLogic.paceExpected(100_00, start, end, LocalDate.of(2026, 11, 15)))
        // 周期外夹紧
        assertEquals(0L, KakeiboLogic.paceExpected(100_00, start, end, LocalDate.of(2026, 10, 1)))
        assertEquals(100_00L, KakeiboLogic.paceExpected(100_00, start, end, LocalDate.of(2026, 12, 5)))
    }

    @Test
    fun periodExpenseCountsOnlyInsidePeriod() {
        val txs = listOf(
            tx(TxType.EXPENSE, 10_00, date = LocalDate.of(2026, 10, 31)),
            tx(TxType.EXPENSE, 20_00, date = LocalDate.of(2026, 11, 1)),
            tx(TxType.EXPENSE, 30_00, date = LocalDate.of(2026, 11, 30)),
            tx(TxType.EXPENSE, 40_00, date = LocalDate.of(2026, 12, 1)),
            tx(TxType.INCOME, 99_00, date = LocalDate.of(2026, 11, 15), categoryId = "cat_salary"),
        )
        assertEquals(
            50_00L,
            KakeiboLogic.periodExpense(txs, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1)),
        )
        assertEquals(50_00L, KakeiboLogic.categoryExpense(txs, YearMonth.of(2026, 11), "cat_food"))
    }

    @Test
    fun nextDueDateAdvancesByPeriod() {
        val base = LocalDate.of(2026, 1, 31)
        assertEquals(LocalDate.of(2026, 2, 1), KakeiboLogic.nextDueDate(base, RecurPeriod.DAILY))
        assertEquals(LocalDate.of(2026, 2, 7), KakeiboLogic.nextDueDate(base, RecurPeriod.WEEKLY))
        assertEquals(LocalDate.of(2026, 2, 28), KakeiboLogic.nextDueDate(base, RecurPeriod.MONTHLY))
        assertEquals(LocalDate.of(2027, 1, 31), KakeiboLogic.nextDueDate(base, RecurPeriod.YEARLY))
    }

    @Test
    fun generateDueRecurringPostsAndAdvances() {
        val item = Recurring(
            id = "r1", name = "房租", type = TxType.EXPENSE, amountCents = 2000_00,
            categoryId = "cat_housing", accountId = "a1", period = RecurPeriod.MONTHLY,
            nextDue = LocalDate.of(2026, 9, 1),
        )
        val state = KakeiboState(accounts = listOf(cash), recurring = listOf(item))
        val out = KakeiboLogic.generateDueRecurring(state, LocalDate.of(2026, 11, 15))
        // 9/1、10/1、11/1 三期到期
        assertEquals(3, out.transactions.size)
        assertTrue(out.transactions.all { it.recurringId == "r1" })
        assertEquals(LocalDate.of(2026, 12, 1), out.recurring.single().nextDue)
        // 没有到期项时返回原对象
        val future = state.copy(recurring = listOf(item.copy(nextDue = LocalDate.of(2027, 1, 1))))
        assertTrue(KakeiboLogic.generateDueRecurring(future, LocalDate.of(2026, 11, 15)) === future)
    }

    @Test
    fun filterTransactionsCombinesConditions() {
        val txs = listOf(
            tx(TxType.EXPENSE, 10_00, note = "午餐拉面", date = LocalDate.of(2026, 11, 3)),
            tx(TxType.EXPENSE, 20_00, note = "地铁", categoryId = "cat_transport", date = LocalDate.of(2026, 11, 4)),
            tx(TxType.INCOME, 30_00, note = "工资", categoryId = "cat_salary", date = LocalDate.of(2026, 10, 4)),
        )
        val byQuery = KakeiboLogic.filterTransactions(
            txs, "拉面", null, null, null, null, null, { "" }, { "" },
        )
        assertEquals(1, byQuery.size)
        val novemberExpenses = KakeiboLogic.filterTransactions(
            txs, "", TxType.EXPENSE, null, null,
            LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), { "" }, { "" },
        )
        assertEquals(2, novemberExpenses.size)
    }

    @Test
    fun monthlyTrendAndCategoryBreakdown() {
        val txs = listOf(
            tx(TxType.EXPENSE, 10_00, date = LocalDate.of(2026, 11, 2)),
            tx(TxType.EXPENSE, 30_00, date = LocalDate.of(2026, 11, 3), categoryId = "cat_transport"),
            tx(TxType.INCOME, 100_00, date = LocalDate.of(2026, 10, 2), categoryId = "cat_salary"),
        )
        val trend = KakeiboLogic.monthlyTrend(txs, YearMonth.of(2026, 11), 2)
        assertEquals(YearMonth.of(2026, 10), trend[0].first)
        assertEquals(100_00L, trend[0].second)
        assertEquals(40_00L, trend[1].third)
        val breakdown = KakeiboLogic.expenseByCategory(txs, YearMonth.of(2026, 11))
        assertEquals("cat_transport", breakdown.first().first)
        assertEquals(30_00L, breakdown.first().second)
    }

    @Test
    fun loanRemainingAndSettled() {
        val loan = Loan(kind = LoanKind.LENT, person = "小明", amountCents = 100_00, settledCents = 40_00)
        assertEquals(60_00L, loan.remainingCents)
        assertFalse(loan.settled)
        assertTrue(loan.copy(settledCents = 100_00).settled)
    }

    @Test
    fun moneyParsingAndFormatting() {
        assertEquals(123_45L, parseAmountToCents("123.45"))
        assertEquals(100_00L, parseAmountToCents("¥100"))
        assertEquals(null, parseAmountToCents("abc"))
        assertEquals(null, parseAmountToCents("-5"))
        assertTrue(formatMoney(123_45, "CNY").contains("123.45"))
        assertTrue(formatMoney(-50_00, "USD").startsWith("-"))
    }

    @Test
    fun jsonRoundTripPreservesState() {
        val state = KakeiboState(
            transactions = listOf(tx(TxType.EXPENSE, 12_34, note = "测试,带逗号")),
            accounts = listOf(cash, bank),
            categories = presetCategories(),
            budget = BudgetConfig(totalLimitCents = 3000_00, periodStartDay = 15, categoryLimits = mapOf("cat_food" to 800_00)),
            goals = listOf(Goal(id = "g1", name = "旅行", targetCents = 5000_00, savedCents = 100_00)),
            loans = listOf(Loan(id = "l1", kind = LoanKind.BORROWED, person = "小红", amountCents = 200_00, settledCents = 50_00, date = LocalDate.of(2026, 11, 1))),
            recurring = listOf(
                Recurring(id = "r1", name = "会员", type = TxType.EXPENSE, amountCents = 15_00, categoryId = "cat_fun", accountId = "a1", period = RecurPeriod.MONTHLY, nextDue = LocalDate.of(2026, 12, 1)),
            ),
            seeded = true,
        )
        val restored = KakeiboJson.decode(KakeiboJson.encode(state))
        assertEquals(state, restored)
    }
    @Test
    fun localBackupRoundTripAndRejectsInvalidFiles() {
        val state = defaultState().copy(accounts = listOf(cash), transactions = listOf(tx(TxType.EXPENSE, 125)))
        assertEquals(state, LocalBackup.decode(LocalBackup.encode(state)))
        assertTrue(runCatching { LocalBackup.decode("{}") }.isFailure)
        assertTrue(runCatching { LocalBackup.decode(LocalBackup.encode(state).replace("\"version\": 1", "\"version\": 2")) }.isFailure)
    }

    @Test
    fun amountInputUsesExactCents() {
        assertEquals(101L, parseAmountToCents("1.01"))
        assertEquals(null, parseAmountToCents("1.001"))
        assertEquals(null, parseAmountToCents("NaN"))
        assertEquals(null, parseAmountToCents("Infinity"))
        assertEquals(null, parseAmountToCents("92233720368547758.08"))
    }
    @Test
    fun budgetPaceDoesNotOverflowOnLargeAmount() {
        val start = LocalDate.of(2026, 11, 1)
        val end = start.plusMonths(1)
        assertEquals(Long.MAX_VALUE, KakeiboLogic.paceExpected(Long.MAX_VALUE, start, end, end))
        assertTrue(formatMoney(Long.MIN_VALUE, "USD").endsWith(".08"))
    }

    @Test
    fun orphanRecurringDoesNotGenerateTransactions() {
        val missing = Recurring(accountId = "deleted-account", amountCents = 100, nextDue = LocalDate.of(2026, 11, 1))
        val state = defaultState().copy(recurring = listOf(missing))
        assertTrue(KakeiboLogic.generateDueRecurring(state, LocalDate.of(2026, 11, 2)) === state)
    }

    @Test
    fun backupRejectsInvalidTransferAndOrphanAccount() {
        val state = defaultState().copy(accounts = listOf(cash))
        assertTrue(runCatching { LocalBackup.decode(LocalBackup.encode(state.copy(transactions = listOf(tx(TxType.EXPENSE, 100, accountId = "missing"))))) }.isFailure)
        assertTrue(runCatching { LocalBackup.decode(LocalBackup.encode(state.copy(transactions = listOf(tx(TxType.TRANSFER, 100, toAccountId = "a1"))))) }.isFailure)
    }
}
