# TokiKakeibo

Toki 系列记账应用（Android 先行）。本地优先：所有账目数据只保存在设备上，不经过任何服务器。

## 功能参考与原创说明

功能模型参考开源记账应用 **Cashew**（jameskokoska/Cashew）的产品形态：预算、存钱目标、借贷、周期账单/订阅、多账户与多币种、分类统计等。Cashew 采用 GPL-3.0 许可证，本项目**只参考其功能与交互思路，全部代码、文案与资源均为原创实现**，不包含 Cashew 的任何代码或素材。

## 设计

界面按 **Codesign Beta** 共享语义规范与 Android 原生 Material 3 Expressive 实现：

- Material 3 Expressive + TokiUI 语义色板（`android/tokiui/` 为 TokiUI 快照，色值只从 token JSON 读取）
- 原生 Scaffold、TopAppBar、NavigationBar 与独立「记一笔」FAB，遵循系统窗口安全区域，无装饰性玻璃
- 原生 ListItem / IconButton / AlertDialog，保留分组间距、图标与语义色
- 页边距 24dp，圆角阶梯 4 / 8 / 12 / 16 / 28dp
- 字体 Inter + Noto Sans SC（内置），根节点提供 LocalContentColor
- 默认深色，可切换浅色 / 跟随系统
- 大列表采用 Gboard 设置式分组列表（组内共用容器 + 细分隔线，行 = 图标 + 标题 + 描述）

## 0.1.0 功能

- **流水**：收入 / 支出 / 转账，金额、分类、账户、日期时间、备注齐全；增删改；按日分组列表（每日收支小计）；搜索与按类型 / 分类 / 账户 / 时间筛选
- **账户**：现金 / 银行 / 信用卡 / 自定义，初始余额与币种（CNY / USD / JPY / EUR / HKD）；余额由流水实时计算，首页显示净资产
- **分类**：预置支出 9 类（餐饮、交通、购物、居住、娱乐、医疗、教育、通讯、其他）与收入 4 类（工资、奖金、理财、其他），带图标与颜色；可新建 / 编辑 / 删除自定义分类
- **预算**：月度总预算 + 分类限额，可自定义周期起始日（如发薪日）；进度条带花费节奏提示（按已流逝天数应花金额 vs 实际），超支与超节奏警告；全部流水自动计入（Cashew 的 All-transactions 模式）
- **存钱目标**：目标金额与存入记录，进度展示
- **借贷**：借出 / 借入、对方、总额、已结清金额，支持部分还款与结清标记
- **周期账单与订阅**：每天 / 每周 / 每月 / 每年重复，到期日在应用打开时自动补记为流水并推进下次到期日
- **统计**：本月支出分类环形图 + 近 6 个月收支趋势
- **首页总览**：净资产、本月收入 / 支出 / 结余、预算进度、即将到期账单、最近流水
- **我的**：账户与分类管理、主题与默认币种设置、流水 CSV 导出（系统文件选择器保存）、关于页（版本与更新检查占位，正式版将读取 GitHub Releases `ichiyotsu/TokiKakeibo`）

- **本地完整备份**：通过系统文件选择器导出带版本号的 JSON；导入前验证格式、展示账本数量并确认替换。文件包含个人财务数据，请自行保存至可信位置。
- 金额输入精确到分，拒绝无效小数、非有限值和超出整数存储范围的金额。

## 路线图

- 多币种自动汇率换算（当前多币种账户按原币种简单相加，界面有标注）
- Google Drive 备份与多设备同步（数据存用户自己的 Drive）
- CSV 导入
- 生物识别锁（0.1.0 未实现，不做假开关）
- 桌面小部件
- 通知栏自动记账（读取支付通知）

## 构建

```bash
cd android
./gradlew assembleDebug   # 调试包
./gradlew testDebugUnitTest
```

发布签名通过环境变量注入（`TOKIKAKEIBO_KEYSTORE` / `TOKIKAKEIBO_STORE_PASSWORD` / `TOKIKAKEIBO_KEY_ALIAS` / `TOKIKAKEIBO_KEY_PASSWORD`），未设置时回退调试签名；签名文件不进仓库。

版本：Android 0.1.0（versionCode 1），minSdk 36 / targetSdk 36 / compileSdk 37，包名 `com.tokikakeibo.app`。
