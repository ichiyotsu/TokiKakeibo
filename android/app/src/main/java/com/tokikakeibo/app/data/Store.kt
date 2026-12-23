package com.tokikakeibo.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("tokikakeibo")

private val STATE_JSON = stringPreferencesKey("kakeibo_state_json")

/**
 * 本地存储：全部记账数据序列化为一份 JSON 存进 DataStore（本地优先，
 * 数据只在设备上、重启不丢）。序列化/反序列化是纯函数，可单元测试。
 */
object KakeiboJson {
    fun encode(state: KakeiboState): String {
        val root = JSONObject()
        root.put("transactions", JSONArray().apply {
            state.transactions.forEach { tx ->
                put(JSONObject().apply {
                    put("id", tx.id); put("type", tx.type.name); put("amount", tx.amountCents)
                    put("categoryId", tx.categoryId ?: JSONObject.NULL)
                    put("accountId", tx.accountId)
                    put("toAccountId", tx.toAccountId ?: JSONObject.NULL)
                    put("dateTime", tx.dateTime.toString()); put("note", tx.note)
                    put("recurringId", tx.recurringId ?: JSONObject.NULL)
                    put("goalId", tx.goalId ?: JSONObject.NULL)
                })
            }
        })
        root.put("accounts", JSONArray().apply {
            state.accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("name", a.name); put("type", a.type.name)
                    put("initial", a.initialBalanceCents); put("currency", a.currency)
                })
            }
        })
        root.put("categories", JSONArray().apply {
            state.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("expense", c.expense)
                    put("icon", c.icon); put("color", c.color)
                })
            }
        })
        root.put("budget", JSONObject().apply {
            put("total", state.budget.totalLimitCents)
            put("startDay", state.budget.periodStartDay)
            put("catLimits", JSONObject().apply { state.budget.categoryLimits.forEach { (k, v) -> put(k, v) } })
        })
        root.put("goals", JSONArray().apply {
            state.goals.forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id); put("name", g.name); put("target", g.targetCents)
                    put("saved", g.savedCents); put("note", g.note)
                })
            }
        })
        root.put("loans", JSONArray().apply {
            state.loans.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("kind", l.kind.name); put("person", l.person)
                    put("amount", l.amountCents); put("settled", l.settledCents)
                    put("date", l.date.toString()); put("note", l.note)
                })
            }
        })
        root.put("recurring", JSONArray().apply {
            state.recurring.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("name", r.name); put("type", r.type.name)
                    put("amount", r.amountCents)
                    put("categoryId", r.categoryId ?: JSONObject.NULL)
                    put("accountId", r.accountId); put("period", r.period.name)
                    put("nextDue", r.nextDue.toString()); put("note", r.note)
                })
            }
        })
        root.put("themeMode", state.themeMode.name)
        root.put("defaultCurrency", state.defaultCurrency)
        root.put("seeded", state.seeded)
        return root.toString()
    }

    fun decode(json: String): KakeiboState {
        val root = JSONObject(json)
        fun <T> arr(name: String, f: (JSONObject) -> T): List<T> {
            val a = root.optJSONArray(name) ?: return emptyList()
            return (0 until a.length()).map { f(a.getJSONObject(it)) }
        }
        fun strOrNull(o: JSONObject, k: String): String? = if (o.isNull(k)) null else o.optString(k).ifEmpty { null }
        val budgetJson = root.optJSONObject("budget") ?: JSONObject()
        val catLimits = mutableMapOf<String, Long>()
        budgetJson.optJSONObject("catLimits")?.let { obj ->
            obj.keys().forEach { k -> catLimits[k] = obj.optLong(k) }
        }
        return KakeiboState(
            transactions = arr("transactions") { o ->
                Transaction(
                    id = o.getString("id"),
                    type = TxType.valueOf(o.getString("type")),
                    amountCents = o.getLong("amount"),
                    categoryId = strOrNull(o, "categoryId"),
                    accountId = o.getString("accountId"),
                    toAccountId = strOrNull(o, "toAccountId"),
                    dateTime = LocalDateTime.parse(o.getString("dateTime")),
                    note = o.optString("note"),
                    recurringId = strOrNull(o, "recurringId"),
                    goalId = strOrNull(o, "goalId"),
                )
            },
            accounts = arr("accounts") { o ->
                Account(
                    id = o.getString("id"), name = o.getString("name"),
                    type = AccountType.valueOf(o.getString("type")),
                    initialBalanceCents = o.getLong("initial"),
                    currency = o.optString("currency", "CNY"),
                )
            },
            categories = arr("categories") { o ->
                Category(
                    id = o.getString("id"), name = o.getString("name"),
                    expense = o.getBoolean("expense"), icon = o.optString("icon", "other"),
                    color = o.optLong("color", 0xFF6750A4),
                )
            },
            budget = BudgetConfig(
                totalLimitCents = budgetJson.optLong("total"),
                periodStartDay = budgetJson.optInt("startDay", 1),
                categoryLimits = catLimits,
            ),
            goals = arr("goals") { o ->
                Goal(
                    id = o.getString("id"), name = o.getString("name"),
                    targetCents = o.getLong("target"), savedCents = o.getLong("saved"),
                    note = o.optString("note"),
                )
            },
            loans = arr("loans") { o ->
                Loan(
                    id = o.getString("id"), kind = LoanKind.valueOf(o.getString("kind")),
                    person = o.getString("person"), amountCents = o.getLong("amount"),
                    settledCents = o.getLong("settled"),
                    date = LocalDate.parse(o.getString("date")), note = o.optString("note"),
                )
            },
            recurring = arr("recurring") { o ->
                Recurring(
                    id = o.getString("id"), name = o.getString("name"),
                    type = TxType.valueOf(o.getString("type")),
                    amountCents = o.getLong("amount"),
                    categoryId = strOrNull(o, "categoryId"),
                    accountId = o.getString("accountId"),
                    period = RecurPeriod.valueOf(o.getString("period")),
                    nextDue = LocalDate.parse(o.getString("nextDue")),
                    note = o.optString("note"),
                )
            },
            themeMode = runCatching { ThemeMode.valueOf(root.optString("themeMode", "DARK")) }.getOrDefault(ThemeMode.DARK),
            defaultCurrency = root.optString("defaultCurrency", "CNY"),
            seeded = root.optBoolean("seeded", true),
        )
    }
}

class KakeiboStore(private val context: Context) {
    private val store get() = context.dataStore

    /** 首次启动（无存档）时给出预置账户与分类。损坏的存档回退到默认状态而不是崩溃。 */
    val state: Flow<KakeiboState> = store.data.map { prefs ->
        val json = prefs[STATE_JSON]
        if (json.isNullOrEmpty()) defaultState()
        else runCatching { KakeiboJson.decode(json) }.getOrDefault(defaultState())
    }

    suspend fun save(state: KakeiboState) {
        store.edit { it[STATE_JSON] = KakeiboJson.encode(state) }
    }
}

/** 流水导出 CSV（原创表头）。纯函数，可测。 */
object CsvExport {
    fun transactionsCsv(
        state: KakeiboState,
        categoryName: (String?) -> String,
        accountName: (String?) -> String,
    ): String {
        fun esc(s: String): String = if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
        val sb = StringBuilder("日期,类型,金额,分类,账户,转入账户,备注\n")
        state.transactions.sortedBy { it.dateTime }.forEach { tx ->
            val type = when (tx.type) { TxType.EXPENSE -> "支出"; TxType.INCOME -> "收入"; TxType.TRANSFER -> "转账" }
            val amount = "${tx.amountCents / 100}.${(kotlin.math.abs(tx.amountCents) % 100).toString().padStart(2, '0')}"
            sb.append(
                listOf(
                    tx.dateTime.toString().replace('T', ' '), type, amount,
                    esc(categoryName(tx.categoryId)), esc(accountName(tx.accountId)),
                    esc(accountName(tx.toAccountId)), esc(tx.note),
                ).joinToString(","),
            ).append('\n')
        }
        return sb.toString()
    }
}

/** Versioned, device-local backup, independent of the CSV transaction export. */
object LocalBackup {
    fun encode(state: KakeiboState): String = JSONObject().apply {
        put("format", "TokiKakeibo-backup")
        put("version", 1)
        put("state", JSONObject(KakeiboJson.encode(state)))
    }.toString(2)

    fun decode(text: String): KakeiboState {
        val root = JSONObject(text)
        require(root.getString("format") == "TokiKakeibo-backup" && root.getInt("version") == 1)
        val state = root.getJSONObject("state")
        listOf("transactions", "accounts", "categories", "goals", "loans", "recurring").forEach { state.getJSONArray(it) }
        state.getJSONObject("budget")
        val decoded = KakeiboJson.decode(state.toString())
        require(decoded.seeded)
        require(decoded.accounts.map { it.id }.distinct().size == decoded.accounts.size)
        require(decoded.categories.map { it.id }.distinct().size == decoded.categories.size)
        require(decoded.transactions.map { it.id }.distinct().size == decoded.transactions.size)
        require(decoded.goals.map { it.id }.distinct().size == decoded.goals.size)
        require(decoded.loans.map { it.id }.distinct().size == decoded.loans.size)
        require(decoded.recurring.map { it.id }.distinct().size == decoded.recurring.size)
        val accountIds = decoded.accounts.map { it.id }.toSet()
        require(decoded.transactions.all { it.amountCents > 0 && it.accountId in accountIds &&
            (it.type != TxType.TRANSFER || (it.toAccountId != null && it.toAccountId in accountIds && it.toAccountId != it.accountId)) })
        require(decoded.accounts.all { it.currency in SUPPORTED_CURRENCIES })
        require(decoded.recurring.all { it.amountCents > 0 && it.type != TxType.TRANSFER && it.accountId in accountIds })
        require(decoded.goals.all { it.targetCents > 0 && it.savedCents >= 0 })
        require(decoded.loans.all { it.amountCents > 0 && it.settledCents in 0..it.amountCents })
        require(decoded.defaultCurrency in SUPPORTED_CURRENCIES)
        require(decoded.budget.periodStartDay in 1..28)
        require(decoded.budget.totalLimitCents >= 0 && decoded.budget.categoryLimits.values.all { it >= 0 })
        return decoded
    }
}
