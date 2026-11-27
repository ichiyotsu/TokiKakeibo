package com.tokikakeibo.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tokikakeibo.app.data.Account
import com.tokikakeibo.app.data.BudgetConfig
import com.tokikakeibo.app.data.Category
import com.tokikakeibo.app.data.Goal
import com.tokikakeibo.app.data.KakeiboLogic
import com.tokikakeibo.app.data.KakeiboState
import com.tokikakeibo.app.data.KakeiboStore
import com.tokikakeibo.app.data.Loan
import com.tokikakeibo.app.data.Recurring
import com.tokikakeibo.app.data.Transaction
import com.tokikakeibo.app.ui.AccountEditor
import com.tokikakeibo.app.ui.AccountsScreen
import com.tokikakeibo.app.ui.AboutScreen
import com.tokikakeibo.app.ui.BudgetEditor
import com.tokikakeibo.app.ui.BudgetScreen
import com.tokikakeibo.app.ui.CategoriesScreen
import com.tokikakeibo.app.ui.CategoryEditor
import com.tokikakeibo.app.ui.GoalEditor
import com.tokikakeibo.app.ui.HomeScreen
import com.tokikakeibo.app.ui.LoanEditor
import com.tokikakeibo.app.ui.MineScreen
import com.tokikakeibo.app.ui.RecurringEditor
import com.tokikakeibo.app.ui.StatsScreen
import com.tokikakeibo.app.ui.TransactionsScreen
import com.tokikakeibo.app.ui.TxEditor
import com.tokikakeibo.app.ui.theme.BottomTab
import com.tokikakeibo.app.ui.theme.GlassBottomBar
import com.tokikakeibo.app.ui.theme.TokiKakeiboTheme
import com.tokikakeibo.app.ui.theme.tokiGlassSurface
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 覆盖层页面（编辑器与二级页）。 */
sealed interface Overlay {
    data object None : Overlay
    data class EditTx(val tx: Transaction?) : Overlay
    data class EditAccount(val account: Account?) : Overlay
    data class EditCategory(val category: Category?) : Overlay
    data object EditBudget : Overlay
    data class EditGoal(val goal: Goal?) : Overlay
    data class EditLoan(val loan: Loan?) : Overlay
    data class EditRecurring(val recurring: Recurring?) : Overlay
    data object Stats : Overlay
    data object Accounts : Overlay
    data object Categories : Overlay
    data object About : Overlay
}

@Composable
fun TokiKakeiboApp() {
    val context = LocalContext.current
    val store = remember { KakeiboStore(context) }
    val loaded by store.state.collectAsState(initial = null)
    val scope = rememberCoroutineScope()

    val state = loaded
    if (state == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("加载中…") }
        return
    }

    // 打开应用时补记已到期的周期账单（只执行一次）。
    var recurringChecked by remember { mutableStateOf(false) }
    LaunchedEffect(state.seeded) {
        if (!recurringChecked) {
            recurringChecked = true
            val generated = KakeiboLogic.generateDueRecurring(state, LocalDate.now())
            if (generated !== state) scope.launch { store.save(generated) }
        }
    }

    fun update(newState: KakeiboState) {
        scope.launch { store.save(newState) }
    }

    TokiKakeiboTheme(mode = state.themeMode) {
        KakeiboShell(state = state, update = ::update)
    }
}

@Composable
private fun KakeiboShell(state: KakeiboState, update: (KakeiboState) -> Unit) {
    val hazeState = remember { HazeState() }
    var tab by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<Overlay>(Overlay.None) }
    val tabs = listOf(
        BottomTab("首页", Icons.Filled.Home),
        BottomTab("流水", Icons.Filled.ReceiptLong),
        BottomTab("预算", Icons.Filled.Savings),
        BottomTab("我的", Icons.Filled.Person),
    )
    val titles = listOf("TokiKakeibo", "流水", "预算", "我的")

    Box(Modifier.fillMaxSize().hazeSource(hazeState)) {
        Column(Modifier.fillMaxSize()) {
            // 顶部玻璃标题栏（强档磨砂，仅 chrome 使用）
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp)
                    .tokiGlassSurface(hazeState, RoundedCornerShape(28.dp)),
            ) {
                Text(
                    text = titles[tab],
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                )
            }
            // 内容区：24dp 页边距
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                ) {
                    when (tab) {
                        0 -> HomeScreen(state, open = { overlay = it }, goBudget = { tab = 2 })
                        1 -> TransactionsScreen(state, open = { overlay = it })
                        2 -> BudgetScreen(state, open = { overlay = it })
                        else -> MineScreen(state, update = update, open = { overlay = it })
                    }
                    Box(Modifier.padding(bottom = 110.dp)) {}
                }
            }
        }
        // 悬浮玻璃底栏
        GlassBottomBar(
            hazeState = hazeState,
            tabs = tabs,
            selectedIndex = tab,
            onSelect = { tab = it },
            onAdd = { overlay = Overlay.EditTx(null) },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
        )

        // 覆盖层（编辑器 / 二级页）：实色背景盖住主界面
        if (overlay != Overlay.None) {
            OverlayContent(
                state = state,
                overlay = overlay,
                update = update,
                open = { overlay = it },
                close = { overlay = Overlay.None },
            )
        }
    }
}

@Composable
private fun OverlayContent(
    state: KakeiboState,
    overlay: Overlay,
    update: (KakeiboState) -> Unit,
    open: (Overlay) -> Unit,
    close: () -> Unit,
) {
    // 覆盖层背景：用主题背景色铺满，避免下层透出
    Box(
        Modifier
            .fillMaxSize()
            .backgroundAsSurface(),
    ) {
        when (overlay) {
            is Overlay.EditTx -> TxEditor(
                state = state,
                initial = overlay.tx,
                onSave = { tx ->
                    val list = if (state.transactions.any { it.id == tx.id }) {
                        state.transactions.map { if (it.id == tx.id) tx else it }
                    } else {
                        state.transactions + tx
                    }
                    update(state.copy(transactions = list)); close()
                },
                onDelete = overlay.tx?.let { existing ->
                    {
                        update(state.copy(transactions = state.transactions.filter { it.id != existing.id })); close()
                    }
                },
                onBack = close,
            )
            is Overlay.EditAccount -> AccountEditor(
                initial = overlay.account,
                defaultCurrency = state.defaultCurrency,
                onSave = { a ->
                    val list = if (state.accounts.any { it.id == a.id }) {
                        state.accounts.map { if (it.id == a.id) a else it }
                    } else {
                        state.accounts + a
                    }
                    update(state.copy(accounts = list)); open(Overlay.Accounts)
                },
                onDelete = overlay.account?.let { existing ->
                    {
                        update(
                            state.copy(
                                accounts = state.accounts.filter { it.id != existing.id },
                                transactions = state.transactions.filter { it.accountId != existing.id && it.toAccountId != existing.id },
                            ),
                        ); open(Overlay.Accounts)
                    }
                },
                onBack = { open(Overlay.Accounts) },
            )
            is Overlay.EditCategory -> CategoryEditor(
                initial = overlay.category,
                onSave = { c ->
                    val list = if (state.categories.any { it.id == c.id }) {
                        state.categories.map { if (it.id == c.id) c else it }
                    } else {
                        state.categories + c
                    }
                    update(state.copy(categories = list)); open(Overlay.Categories)
                },
                onDelete = overlay.category?.let { existing ->
                    {
                        update(
                            state.copy(
                                categories = state.categories.filter { it.id != existing.id },
                                budget = state.budget.copy(categoryLimits = state.budget.categoryLimits - existing.id),
                            ),
                        ); open(Overlay.Categories)
                    }
                },
                onBack = { open(Overlay.Categories) },
            )
            Overlay.EditBudget -> BudgetEditor(
                state = state,
                onSave = { budget: BudgetConfig -> update(state.copy(budget = budget)); close() },
                onBack = close,
            )
            is Overlay.EditGoal -> GoalEditor(
                initial = overlay.goal,
                onSave = { g: Goal ->
                    val list = if (state.goals.any { it.id == g.id }) {
                        state.goals.map { if (it.id == g.id) g else it }
                    } else {
                        state.goals + g
                    }
                    update(state.copy(goals = list)); close()
                },
                onDelete = overlay.goal?.let { existing ->
                    { update(state.copy(goals = state.goals.filter { it.id != existing.id })); close() }
                },
                onBack = close,
            )
            is Overlay.EditLoan -> LoanEditor(
                initial = overlay.loan,
                onSave = { l: Loan ->
                    val list = if (state.loans.any { it.id == l.id }) {
                        state.loans.map { if (it.id == l.id) l else it }
                    } else {
                        state.loans + l
                    }
                    update(state.copy(loans = list)); close()
                },
                onDelete = overlay.loan?.let { existing ->
                    { update(state.copy(loans = state.loans.filter { it.id != existing.id })); close() }
                },
                onBack = close,
            )
            is Overlay.EditRecurring -> RecurringEditor(
                state = state,
                initial = overlay.recurring,
                onSave = { r: Recurring ->
                    val list = if (state.recurring.any { it.id == r.id }) {
                        state.recurring.map { if (it.id == r.id) r else it }
                    } else {
                        state.recurring + r
                    }
                    update(state.copy(recurring = list)); close()
                },
                onDelete = overlay.recurring?.let { existing ->
                    { update(state.copy(recurring = state.recurring.filter { it.id != existing.id })); close() }
                },
                onBack = close,
            )
            Overlay.Stats -> StatsScreen(state, onBack = close)
            Overlay.Accounts -> AccountsScreen(state, open = open, onBack = close)
            Overlay.Categories -> CategoriesScreen(state, open = open, onBack = close)
            Overlay.About -> AboutScreen(onBack = close)
            Overlay.None -> Unit
        }
    }
}

/** 覆盖层不透明背景。 */
@Composable
private fun Modifier.backgroundAsSurface(): Modifier {
    val bg = MaterialTheme.colorScheme.background
    return this.background(bg)
}
