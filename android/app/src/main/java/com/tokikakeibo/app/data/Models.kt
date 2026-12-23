package com.tokikakeibo.app.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/** 金额一律以「分」（最小货币单位整数）存储，避免浮点误差。 */
fun newId(): String = UUID.randomUUID().toString()

enum class TxType { EXPENSE, INCOME, TRANSFER }

enum class AccountType { CASH, BANK, CARD, CUSTOM }

enum class RecurPeriod { DAILY, WEEKLY, MONTHLY, YEARLY }

enum class LoanKind { LENT, BORROWED }

enum class ThemeMode { DARK, LIGHT, SYSTEM }

/** 一笔流水。转账时 [accountId] 是转出账户、[toAccountId] 是转入账户，[categoryId] 为空。 */
data class Transaction(
    val id: String = newId(),
    val type: TxType = TxType.EXPENSE,
    val amountCents: Long = 0,
    val categoryId: String? = null,
    val accountId: String = "",
    val toAccountId: String? = null,
    val dateTime: LocalDateTime = LocalDateTime.now(),
    val note: String = "",
    /** 由周期账单自动生成时记录来源周期条目 id，普通流水为 null。 */
    val recurringId: String? = null,
    /** 存钱目标的存入记录（与目标 id 关联），普通流水为 null。 */
    val goalId: String? = null,
)

data class Account(
    val id: String = newId(),
    val name: String = "",
    val type: AccountType = AccountType.CASH,
    val initialBalanceCents: Long = 0,
    val currency: String = "CNY",
)

data class Category(
    val id: String = newId(),
    val name: String = "",
    /** true = 支出分类，false = 收入分类。 */
    val expense: Boolean = true,
    /** 图标键，见 ui.CategoryIcons。 */
    val icon: String = "other",
    /** ARGB 颜色值。 */
    val color: Long = 0xFF6750A4,
)

/**
 * 预算设置（Cashew 式「全部流水」模式：当月所有支出自动计入）。
 * [periodStartDay] 为每月周期起始日（1–28），如发薪日。
 */
data class BudgetConfig(
    val totalLimitCents: Long = 0,
    val periodStartDay: Int = 1,
    val categoryLimits: Map<String, Long> = emptyMap(),
)

data class Goal(
    val id: String = newId(),
    val name: String = "",
    val targetCents: Long = 0,
    val savedCents: Long = 0,
    val note: String = "",
)

data class Loan(
    val id: String = newId(),
    val kind: LoanKind = LoanKind.LENT,
    val person: String = "",
    val amountCents: Long = 0,
    val settledCents: Long = 0,
    val date: LocalDate = LocalDate.now(),
    val note: String = "",
) {
    val settled: Boolean get() = settledCents >= amountCents && amountCents > 0
    val remainingCents: Long get() = (amountCents - settledCents).coerceAtLeast(0)
}

data class Recurring(
    val id: String = newId(),
    val name: String = "",
    val type: TxType = TxType.EXPENSE,
    val amountCents: Long = 0,
    val categoryId: String? = null,
    val accountId: String = "",
    val period: RecurPeriod = RecurPeriod.MONTHLY,
    val nextDue: LocalDate = LocalDate.now(),
    val note: String = "",
)

/** 全部本地数据的聚合状态，整体序列化进 DataStore（本地优先，数据只在设备上）。 */
data class KakeiboState(
    val transactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val budget: BudgetConfig = BudgetConfig(),
    val goals: List<Goal> = emptyList(),
    val loans: List<Loan> = emptyList(),
    val recurring: List<Recurring> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultCurrency: String = "CNY",
    val seeded: Boolean = false,
)

val SUPPORTED_CURRENCIES = listOf("CNY", "USD", "JPY", "EUR", "HKD")

fun currencySymbol(code: String): String = when (code) {
    "CNY" -> "¥"
    "USD" -> "$"
    "JPY" -> "¥"
    "EUR" -> "€"
    "HKD" -> "HK$"
    else -> "$code "
}

/** 把分格式化为带符号货币字符串，如 ¥1,234.56。纯函数，可测。 */
fun formatMoney(cents: Long, currency: String = "CNY"): String {
    val sign = if (cents < 0) "-" else ""
    val abs = java.math.BigInteger.valueOf(cents).abs()
    val whole = String.format("%,d", abs.divide(java.math.BigInteger.valueOf(100)))
    val frac = abs.remainder(java.math.BigInteger.valueOf(100)).toString().padStart(2, '0')
    return "$sign${currencySymbol(currency)}$whole.$frac"
}

/** 把用户输入的金额文本（元）解析为分；非法输入返回 null。 */
fun parseAmountToCents(text: String): Long? {
    val cleaned = text.trim().replace(",", "").replace("¥", "").replace("$", "")
    if (cleaned.isEmpty()) return null
    if (!cleaned.matches(Regex("[0-9]+(\\.[0-9]{1,2})?"))) return null
    return runCatching { cleaned.toBigDecimal().movePointRight(2).longValueExact() }.getOrNull()
}

/** 预置分类（原创命名与配色，功能分类参考常见记账应用与 Cashew 的分类模型）。 */
fun presetCategories(): List<Category> = listOf(
    // 支出
    Category(id = "cat_food", name = "餐饮", expense = true, icon = "food", color = 0xFFEF6C00),
    Category(id = "cat_transport", name = "交通", expense = true, icon = "transport", color = 0xFF1E88E5),
    Category(id = "cat_shopping", name = "购物", expense = true, icon = "shopping", color = 0xFF8E24AA),
    Category(id = "cat_housing", name = "居住", expense = true, icon = "housing", color = 0xFF00897B),
    Category(id = "cat_fun", name = "娱乐", expense = true, icon = "fun", color = 0xFFD81B60),
    Category(id = "cat_medical", name = "医疗", expense = true, icon = "medical", color = 0xFFE53935),
    Category(id = "cat_education", name = "教育", expense = true, icon = "education", color = 0xFF3949AB),
    Category(id = "cat_telecom", name = "通讯", expense = true, icon = "telecom", color = 0xFF00ACC1),
    Category(id = "cat_other_out", name = "其他", expense = true, icon = "other", color = 0xFF757575),
    // 收入
    Category(id = "cat_salary", name = "工资", expense = false, icon = "salary", color = 0xFF43A047),
    Category(id = "cat_bonus", name = "奖金", expense = false, icon = "bonus", color = 0xFFFB8C00),
    Category(id = "cat_invest", name = "理财", expense = false, icon = "invest", color = 0xFF00897B),
    Category(id = "cat_other_in", name = "其他", expense = false, icon = "other", color = 0xFF757575),
)

fun defaultState(): KakeiboState = KakeiboState(
    accounts = listOf(Account(id = "acc_cash", name = "现金", type = AccountType.CASH, currency = "CNY")),
    categories = presetCategories(),
    seeded = true,
)
