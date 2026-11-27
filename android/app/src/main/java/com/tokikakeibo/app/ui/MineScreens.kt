package com.tokikakeibo.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tokikakeibo.app.BuildConfig
import com.tokikakeibo.app.Overlay
import com.tokikakeibo.app.data.CsvExport
import com.tokikakeibo.app.data.KakeiboLogic
import com.tokikakeibo.app.data.KakeiboState
import com.tokikakeibo.app.data.SUPPORTED_CURRENCIES
import com.tokikakeibo.app.data.ThemeMode
import com.tokikakeibo.app.data.formatMoney
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MineScreen(
    state: KakeiboState,
    update: (KakeiboState) -> Unit,
    open: (Overlay) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingCsv by remember { mutableStateOf<String?>(null) }
    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val csv = pendingCsv
        pendingCsv = null
        if (uri != null && csv != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                    }.isSuccess
                }
                Toast.makeText(context, if (ok) "CSV 已导出" else "导出失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        GroupContainer {
            GroupRow(
                icon = Icons.Filled.AccountBalanceWallet,
                title = "账户",
                description = state.accounts.joinToString(" · ") { "${it.name} ${formatMoney(KakeiboLogic.accountBalance(it, state.transactions), it.currency)}" },
                onClick = { open(Overlay.Accounts) },
            )
            GroupDivider()
            GroupRow(
                icon = Icons.Filled.Category,
                title = "分类",
                description = "支出 ${state.categories.count { it.expense }} 个 · 收入 ${state.categories.count { !it.expense }} 个，可自定义",
                onClick = { open(Overlay.Categories) },
            )
        }
        Spacer(Modifier.height(20.dp))
        SectionTitle("外观与偏好")
        Spacer(Modifier.height(8.dp))
        GroupContainer {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("主题", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ChipSelector(
                    label = "",
                    options = ThemeMode.entries,
                    selected = state.themeMode,
                    labelOf = { when (it) { ThemeMode.DARK -> "深色"; ThemeMode.LIGHT -> "浅色"; ThemeMode.SYSTEM -> "跟随系统" } },
                    onSelect = { update(state.copy(themeMode = it)) },
                )
            }
            GroupDivider()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("默认币种", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                ChipSelector(
                    label = "",
                    options = SUPPORTED_CURRENCIES,
                    selected = state.defaultCurrency,
                    labelOf = { it },
                    onSelect = { update(state.copy(defaultCurrency = it)) },
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        SectionTitle("数据")
        Spacer(Modifier.height(8.dp))
        GroupContainer {
            GroupRow(
                icon = Icons.Filled.Download,
                title = "导出 CSV",
                description = "把全部流水导出为 CSV 文件（${state.transactions.size} 笔）",
                onClick = {
                    pendingCsv = CsvExport.transactionsCsv(
                        state,
                        categoryName = { id -> state.categories.firstOrNull { it.id == id }?.name ?: "" },
                        accountName = { id -> state.accounts.firstOrNull { it.id == id }?.name ?: "" },
                    )
                    createDoc.launch("tokikakeibo-transactions.csv")
                },
            )
            GroupDivider()
            GroupRow(
                icon = Icons.Filled.Paid,
                title = "数据存储",
                description = "全部数据只保存在本机，不经过任何服务器",
            )
        }
        Spacer(Modifier.height(20.dp))
        GroupContainer {
            GroupRow(
                icon = Icons.Filled.Info,
                title = "关于 TokiKakeibo",
                description = "版本 ${BuildConfig.VERSION_NAME} · 设计基于 TokiUI / TokiMusicUI",
                onClick = { open(Overlay.About) },
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "生物识别锁、多币种自动汇率、Drive 备份在路线图中，见仓库 README。",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AccountsScreen(state: KakeiboState, open: (Overlay) -> Unit, onBack: () -> Unit) {
    EditorScaffold(title = "账户", onBack = onBack, onSave = onBack, showSave = false) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            GroupContainer {
                if (state.accounts.isEmpty()) {
                    GroupRow(icon = Icons.Filled.AccountBalanceWallet, title = "暂无账户", description = "点右上角 + 新建")
                }
                state.accounts.forEachIndexed { i, a ->
                    if (i > 0) GroupDivider()
                    GroupRow(
                        icon = Icons.Filled.AccountBalanceWallet,
                        title = a.name,
                        description = "${accountTypeLabel(a.type)} · ${a.currency} · 初始 ${formatMoney(a.initialBalanceCents, a.currency)}",
                        trailing = {
                            Text(
                                formatMoney(KakeiboLogic.accountBalance(a, state.transactions), a.currency),
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            )
                        },
                        onClick = { open(Overlay.EditAccount(a)) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = { open(Overlay.EditAccount(null)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("新建账户")
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun CategoriesScreen(state: KakeiboState, open: (Overlay) -> Unit, onBack: () -> Unit) {
    EditorScaffold(title = "分类", onBack = onBack, onSave = onBack, showSave = false) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            SectionTitle("支出分类")
            Spacer(Modifier.height(8.dp))
            GroupContainer {
                state.categories.filter { it.expense }.forEachIndexed { i, c ->
                    if (i > 0) GroupDivider()
                    GroupRow(
                        icon = CategoryIcons.icon(c.icon), title = c.name,
                        description = "支出分类",
                        onClick = { open(Overlay.EditCategory(c)) },
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            SectionTitle("收入分类")
            Spacer(Modifier.height(8.dp))
            GroupContainer {
                state.categories.filter { !it.expense }.forEachIndexed { i, c ->
                    if (i > 0) GroupDivider()
                    GroupRow(
                        icon = CategoryIcons.icon(c.icon), title = c.name,
                        description = "收入分类",
                        onClick = { open(Overlay.EditCategory(c)) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = { open(Overlay.EditCategory(null)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("新建分类")
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    EditorScaffold(title = "关于", onBack = onBack, onSave = onBack, showSave = false) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Text("TokiKakeibo", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Toki 系列记账应用。功能模型参考 Cashew（预算 / 目标 / 借贷 / 周期账单 / 多账户），代码全部原创；界面按 TokiUI 0.2.0-beta1 与 TokiMusicUI 设计。",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text("版本 ${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）", style = MaterialTheme.typography.bodyMedium)
            Text("数据全部保存在本机。", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { message = "更新检查为占位入口：正式版将读取 GitHub Releases（ichiyotsu/TokiKakeibo）比对版本。" },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("检查更新") }
            if (message != null) {
                Spacer(Modifier.height(12.dp))
                Text(message!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

private fun accountTypeLabel(type: com.tokikakeibo.app.data.AccountType): String = when (type) {
    com.tokikakeibo.app.data.AccountType.CASH -> "现金"
    com.tokikakeibo.app.data.AccountType.BANK -> "银行"
    com.tokikakeibo.app.data.AccountType.CARD -> "信用卡"
    com.tokikakeibo.app.data.AccountType.CUSTOM -> "自定义"
}
