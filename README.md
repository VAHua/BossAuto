<p align="center">
  <img src="design/boss_help.png" width="160" alt="BOSS Auto">
</p>

<h1 align="center">BOSS Auto</h1>

<p align="center">
  BOSS 直聘全自动投递与 AI 求职助手 · LSPosed / Zygisk / NPatch 多模式 · Miuix UI
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-brightgreen" alt="Platform">
  <img src="https://img.shields.io/badge/Framework-LSPosed%20%7C%20Zygisk%20%7C%20NPatch-8A2BE2" alt="Framework">
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF" alt="Kotlin">
  <img src="https://img.shields.io/badge/UI-Miuix%20%28HyperOS%29-3482FF" alt="Miuix">
  <img src="https://img.shields.io/badge/License-All%20Rights%20Reserved-blue" alt="License">
</p>

---

> [!CAUTION]
> **非常重要：务必使用 HMS-OSS 或类似的隐藏模块对本模块进行隐藏，防止被 BOSS 直聘官方检测到。**

> 作者：**by.酷安：苏格拉没有底寻雾启示**
> 包名：Root 版 `io.github.vahuaer.bosshelper` ｜ 免Root 版 `io.github.vahuaer.bosshelper.rootless`
> 仓库：https://github.com/VAHua/BossAuto
> Release：https://github.com/VAHua/BossAuto/releases/latest
> Xposed 仓库：https://github.com/Xposed-Modules-Repo/io.github.vahuaer.bosshelper

## ✨ 项目简介

**BOSS Auto** 是一个运行在 LSPosed / Zygisk 环境下的 BOSS 直聘辅助模块，同时支持通过 NPatch / LSPatch 免 Root 内置运行。它通过 Hook 注入 BOSS 直聘进程，自动扫描职位卡片、按规则过滤岗位、发起沟通，并通过独立的 Miuix 控制端 App 完成规则配置、AI 简历分析、聊天处理与投递数据分析。

- **控制端 App**：Miuix（HyperOS 风格）设计，包含仪表盘、配置、简历、黑名单、关于五个页面。
- **Root / 免Root 双包**：Root 版支持 LSPosed 模块和 Zygisk 独立注入；免Root 版使用独立包名，可直接作为模块嵌入目标应用，两个版本可同时安装。
- **Hook 端**：LSPosed、Zygisk 与 NPatch / LSPatch 复用同一套 `BossHookEngine`。
- **AI 能力**：内置 DeepSeek / 硅基流动 / 火山引擎 / 阿里云百炼 / 讯飞星火 / 智谱 / Kimi / MiniMax / 百度千帆 / OpenAI / Gemini / OpenRouter / OpenCode Go 等常用接口与模型预设，也支持任意 OpenAI 兼容接口。
- **双端通信**：通过 `ContentProvider` 与 127.0.0.1 回环 Socket 跨进程通信，数据统一落在 Room 数据库。

> ⚠️ 本项目仅用于学习 Android Hook 技术及提升个人求职投递效率，请遵守 BOSS 直聘用户协议与相关法律法规，使用风险自负。

## 🚀 核心功能

### 1. 精准过滤

| 功能 | 说明 |
| --- | --- |
| 岗位名称包含词 | 名称包含任意一个词才投递，留空不限制 |
| 岗位名称排除词 | 名称包含任意一个词直接跳过 |
| 岗位详情排除关键词 | 进入详情页后检测正文，命中即跳过并返回 |
| 岗位详情包含关键词 | 要求详情正文必须包含指定词（选填） |
| 公司包含词 / 排除词 | 按公司名称提前过滤，包含词需至少命中一个，排除词命中即跳过（与油猴脚本对齐） |
| 标签包含词 / 排除词 | 按岗位技能、福利、经验学历等标签提前过滤（与油猴脚本对齐） |
| 地区匹配 | 支持省份 / 城市 / 区级模糊匹配；输入省份自动匹配下辖城市 |
| 薪酬区间 | 下限、上限双输入框，自动换算 K / 万 / 日薪 |
| 招聘者活跃状态 | 在线 / 刚刚活跃 / 今日活跃 / 昨日活跃 / 3日内活跃 / 本周活跃等多选 |
| **官方经验要求** | 经验不限 / 应届生 / 1年以内 / 1-3年 / 3-5年 / 5-10年 / 10年以上 |
| **官方学历要求** | 学历不限 / 中专中技 / 高中 / 大专 / 本科 / 硕士 / 博士 |
| 公司黑名单 | 手动添加，支持一键导入常见外包公司 |
| 历史投递去重 | 自动记录已投递岗位，重复岗位不再打扰 |
| **同公司去重** | 本地缓存已投递公司，默认同一公司只投一次，可在配置页开关 |

经验 / 学历过滤会从 Adapter 数据、列表卡片和详情页标签中提取 BOSS 官方展示的要求；未识别到要求标签时默认放行，避免误杀。

关键词分隔符同时支持：**中文逗号 `，`、英文逗号 `,`、顿号 `、`、分号 `;` `；`、竖线 `|`、换行**。

### 2. 简历中心

- 支持上传 **PDF / DOCX / TXT** 简历（旧版 `.doc` 请另存为 `.docx` 或 PDF）。
- 本地解析文件内容：PDF 使用 PDFBox Android，DOCX 直接解析 `word/document.xml`，TXT 自动识别 UTF-8 / GBK。
- 支持保存多份简历，每份可设置：
  - 简历名称
  - 目标岗位关键词（例如 `测试, 自动化, 测试开发`）
  - 是否默认简历
- **AI 简历分析**：一键提取核心技能、工作经验、教育背景，并生成一句话竞争力总结。
- **AI 自我介绍**：基于简历与目标岗位生成首次沟通用的个性化招呼语，可替换现有招呼语或追加到招呼语池。
- **智能匹配多份简历**：HR 需要简历时，按岗位名称与简历目标关键词 / 名称 / 核心技能打分，自动选择最匹配的一份。

### 3. AI 设置与聊天处理

支持以下服务商，均使用 OpenAI 兼容的 `/chat/completions` 接口：

| 服务商 | 默认 Base URL | 默认模型 | 内置模型预设 / 说明 |
| --- | --- | --- | --- |
| DeepSeek 官方 | `https://api.deepseek.com/v1` | `deepseek-flash` | DeepSeek V4.1 Flash（`deepseek-flash`）、DeepSeek V4 Pro（`deepseek-v4-pro`） |
| 硅基流动 | `https://api.siliconflow.cn/v1` | `deepseek-ai/DeepSeek-V4.1-Flash` | DeepSeek V4.1 Flash / V4 Pro、GLM-5.3 / 5.3 Flash、Kimi K3、Qwen3.8 27B、Qwen3.6 35B A3B |
| 火山引擎 | `https://ark.cn-beijing.volces.com/api/v3` | `doubao-seed-2-2-turbo-261215` | 豆包 Seed 2.2 Turbo / 2.1 Pro / 2.1 Lite、DeepSeek V4.1 Flash / V4 Pro、GLM-5.4、Kimi K3.1 Pro；也可填写方舟接入点 ID（`ep-...`） |
| 阿里云百炼 | `https://dashscope.aliyuncs.com/compatible-mode/v1` | `qwen3.7-plus` | Qwen3.7 Plus / Max、Qwen3.8 Flash / Max、Qwen4 Max、DeepSeek V4.1 Flash、Kimi K3.1 Pro、GLM-5.3 |
| 讯飞星火 | `https://maas-api.cn-huabei-1.xf-yun.com/v2` | `spark-x2.6` | Spark-X2.6、Spark-X2.6-4B、Spark-X2.6-Preview；旧版星火 1.0 接口请手动切换 |
| 智谱 AI | `https://open.bigmodel.cn/api/paas/v4` | `glm-5.3-flash` | GLM-5.4、GLM-5.3、GLM-5.3 Flash / FlashX、GLM-4.7 Flash（免费） |
| 月之暗面 Kimi | `https://api.moonshot.cn/v1` | `kimi-k3.1-pro` | Kimi K3.1 Pro、K3.1 Pro 高速版、Kimi K3 |
| MiniMax | `https://api.minimax.cn/v1` | `MiniMax-M3.1-Flash` | MiniMax M3.1 Flash、M4、M4 高速版、M3、DeepSeek Flash；国际站请改为 `https://api.minimax.io/v1` |
| 百度千帆 | `https://qianfan.baidubce.com/v2` | `ernie-5.5-flash-preview` | 文心 ERNIE 5.5 Flash Preview、DeepSeek V4.1 Flash（1214 / 旧名兼容） |
| OpenAI | `https://api.openai.com/v1` | `gpt-6.2-sol` | GPT-6.2 Sol / Astra、GPT-6.3 Astra、GPT-6.1 Terra、GPT-6 Luna |
| Google Gemini | `https://generativelanguage.googleapis.com/v1beta/openai/` | `gemini-4-hydrogen` | Gemini 4 Hydrogen / Neon / Carbon、Gemini 3.8 Flash、3.6 Flash、3.5 Flash-Lite；使用官方 OpenAI 兼容接口，需要可访问 Google 的网络环境 |
| OpenRouter | `https://openrouter.ai/api/v1` | `deepseek/deepseek-v4.1-flash-1214` | DeepSeek V4.1 Flash、GPT-6.2 Sol / 6.3 Astra、Gemini 4 Neon、Claude Sonnet 5.5、Kimi K3.1 Pro、GLM-5.4、Qwen3.8 Flash Next |
| OpenCode Go | `https://opencode.ai/inference/go/openai/v1` | `deepseek-v4.1-flash` | 按官方 Go 订阅页面（opencode.ai/zh/console/go）预置全部 31 个模型：DeepSeek V4.1 Flash 1214 / V4 Pro、Kimi K3 / K3.1 Pro、Gemini 4 Argon、Qwen4 Max / Qwen3.8 Max / Flash / Qwen3.7 Plus、Grok 4.7、GLM-5.4 / 5.3 / 5.3-Flash、MiniMax M4 / M3.1 Flash / M3、Step 5、GPT-6 Luna / GPT-5.6 Luna、Claude Haiku 5.5、Hy4 / Hy4 flash、MiMo-V2.6-Pro / Flash、LongCat-2.5、Muse Ember 1.1、Muse Spark 1.2 / 1.3 Contributor、Beam Contributor、Iceman Contributor Free、SubQ Savant 1.4 Free；请求自动附带自有 `User-Agent` 与 `x-opencode-session` 会话标识；按量付费可改 Base URL 为 `https://opencode.ai/inference/openai/v1` |
| 自定义 / 本地 | 自行填写 | 自行填写 | 任意兼容 OpenAI 的接口，如 OneAPI、NewAPI、Ollama |

配置项：Base URL、API Key、模型名称；以上预设已按 2026-12 各厂商官方文档更新（其中 OpenCode Go 预设按官方 Go 订阅页面 2026-12 列出的 31 个模型收录，标注限时 / 限地区的模型以官方控制台为准）。每个服务商都内置多个常用模型预设，可点击快速填入，也可以手动输入最新模型名或火山方舟接入点 ID；支持 **测试 AI 连接**。

AI 聊天功能（在聊天页打开时生效）：

- 读取聊天页最近消息（按左右位置区分“我 / HR”），并与本地 `chat_messages` 表合并，取最近 **20 条**。
- 结合简历 + 岗位名 + 公司名 + 最近 20 条聊天记录调用 AI。
- AI 输出结构化 JSON 判断：
  - `continue`：继续沟通，可生成并发送个性化回复
  - `hr_rejected`：HR 明确拒绝（不合适 / 已招满 / 岗位关闭等），**只记录不回复**
  - `declined`：HR 婉拒（保持联系 / 以后有机会等），**只记录不回复**
  - `interview`：约面试，记录状态并礼貌回复
  - `send_resume`：HR 要求简历，自动发送匹配的附件简历
- 本地规则同时识别拒绝/婉拒话术（如“不合适”“已招满”“暂不考虑”“保持联系”等），作为 AI 之外的兜底。
- **HR 提到“简历 / 附件”** 时，自动查找并点击聊天页的「发简历 / 同意」入口，在简历选择页选择匹配简历并点击发送。
- 发送回复时会自动找到聊天输入框写入文本并点击「发送」。
- 首次沟通时，控制端会把自定义招呼语 / AI 生成的自我介绍写入打招呼面板后再发送。

> 说明：当前 AI 聊天处理在聊天页打开时运行（例如点击沟通进入聊天页，或手动打开会话），暂未主动遍历消息列表。自动回复建议开启「完成后自动返回列表」。

### 4. 自动化与防风控

- **L2 后端直投**：直接调用 BOSS 内部加好友 / 发起沟通链路，无需进入聊天页。
- **预加载列表**：先滑动到底部加载更多岗位，再回到顶部开始筛选投递。
- **后台保活**：切后台或锁屏后继续运行，配合控制端前台服务与唤醒锁。
- **随机延迟**：每次操作间隔在设定区间内随机抖动。
- **运行时段**：默认 9-23 点，时段外自动暂停投递。
- **每日开始投递时间 / 投递工作日**：可设置每天开始时间（如 09:30）和允许投递的星期（支持快速选择工作日 / 周末），到点前或非投递工作日自动等待，状态提示显示等待原因与下次开始时间。
- **随机长休息**：每 5-8 个岗位随机暂停 20-45 秒。
- **每日上限**：默认 30 次，达到后自动停机；安全推荐 20-40 次。
- **官方上限识别**：自动检测「今日沟通人数已达上限」「沟通次数已用完」等提示并停止。
- **一键安全推荐**：配置页一键应用每日 30 次 / 4-9 秒间隔 / 9-23 点运行 / 关闭悬浮窗。
- **悬浮控制窗**：注入 BOSS 界面，可拖拽、可最小化为悬浮球，实时显示统计并一键启停。

### 5. 投递数据分析

- 每次投递写入 `delivery_records`，实时记录岗位、公司、薪资、地区、时间、匹配简历与状态。
- 状态包括：已投递、已回复、已发简历、约面试、拒绝、婉拒。
- 仪表盘新增 **投递分析** 卡片：
  - 近 7 天投递趋势柱状图
  - 热门岗位 TOP5
  - 地区分布 TOP5
  - 各状态数量汇总
- 点击卡片可查看近 14 天趋势、岗位 TOP10、地区 TOP10。
- 数据全部本地存储，不上传服务器。

### 6. Miuix（HyperOS 风格）UI

- 控制端基于 Miuix 0.3.0 全面重构，视觉与交互对齐小米 HyperOS / MIUI 风格：
  - 浅灰背景 + 纯白圆角卡片，层次清爽
  - 大号标题 + 副标题页头，底部 Miuix NavigationBar 五页导航
  - 设置项使用 SuperSwitch / SuperCheckbox / SuperArrow 行式组件
  - 预设与筛选项改为胶囊式 Miuix Chip，弹窗改为底部 SuperDialog
  - 重做仪表盘主控卡、统计矩阵、投递分析、配置分组卡、简历卡、黑名单分段页与关于页
  - 蓝色主色 + 深色模式（跟随系统）
- 构建工具链同步升级至 Kotlin 2.0.21 / Compose BOM 2024.09.03，最低支持 Android 8.0（API 26）。

### 7. 自动检测更新

- 每次打开控制端自动请求 GitHub Release 最新版本：`repos/VAHua/BossAuto/releases/latest`。
- 解析 Release Tag（格式 `versionCode-versionName`）并与当前应用版本比较。
- 结果本地缓存，6 小时内不重复自动请求。
- 发现新版本时：
  - 仪表盘顶部显示 **发现新版本** 横幅，可直接点击「立即更新」
  - 关于页「版本更新」卡片显示当前版本、最新版本、更新说明
- 「立即更新」在应用内直接下载 Release 中的 APK，显示下载进度，按资产大小与 GitHub Release 的 SHA-256 digest 校验完整性；下载完成后通过 FileProvider 拉起系统安装界面（首次需允许「安装未知应用」），已验证的缓存包会复用避免重复下载；未提供 APK 地址时回退打开 Release 页面。
- Root 版与免Root 版共用同一个 Release，自动按资产文件名匹配对应安装包（`BOSS_Auto_v*` / `BOSS_Auto_Rootless_v*`），避免下载错包。
- 支持在关于页手动「检查更新」，失败时保留上次缓存并显示错误提示。

### 8. 新手向导、帮助中心、诊断中心与备份恢复

- **首次启动向导**：首次启动自动显示 4 步向导（欢迎与使用须知、权限与保活、LSPosed / Zygisk / 免Root 注入方式、示例流程），完成后可随时在「关于 → 新手向导」重新打开。
- **权限与保活引导**：实时检测悬浮窗权限、通知权限（Android 13+ 支持运行时申请）、电池优化白名单与目标应用安装状态，一键前往系统设置，返回后自动刷新。
- **内置帮助中心**：分为「权限 / 上手 / 刷入 / 排障」四个标签页，提供 LSPosed、Zygisk 与 NPatch / LSPatch 免Root 刷入步骤、KernelSU WebUI 开关路径、隐藏模块提醒、示例流程与常见问题 FAQ。
- **诊断中心**：展示应用 / 系统环境、目标应用版本、权限状态、模块心跳与运行模式（LSPosed / Zygisk / LSPatch / NPatch）、AI 服务商 / 模型（不显示 API Key）与本地数据数量；支持重新探测模块、测试 AI 连接、查看最近日志，并可一键复制或分享已脱敏的诊断报告（包含最近 100 条日志，自动遮蔽 Key / Token）。
- **配置与数据备份 / 恢复**：支持导出 / 导入 JSON 备份，覆盖用户配置、AI 配置（可选包含 API Key）、简历、公司黑名单、历史去重库、求职配置方案、投递记录、聊天记录、统计与日志；导入前显示备份摘要并二次确认，采用数据库事务写入，导入不含 API Key 的备份时保留当前 Key；备份 JSON 与同系列油猴脚本（v2.9.8.0）的配置导出格式互通（schema 1），可互相导入

### 9. 与油猴脚本对齐（智能排序、断点续投、风控分级、人工接管）

- **公司与标签筛选**：新增公司包含词 / 公司排除词、标签包含词 / 标签排除词，在点击岗位前提前过滤
- **HR 在线优先与匹配度排序**：同一地区内优先 HR 当前在线的岗位，再按职位名包含词、简历技能 / 求职意向、福利标签、HR 活跃度与薪资计算匹配分从高到低处理；支持按目标地区填写顺序分组排序
- **断点续投**：扫描处理过的岗位自动持久化保存，停止或重启目标应用后不重复处理；配置页提供「重置断点进度」
- **风控提示分级**：临时「操作频繁 / 请求频繁 / 休息一会再试」进入约 5 分钟冷却并自动继续；每日上限自动停止并保留断点；验证码 / 安全验证 / 账号安全风控提示立即暂停并等待人工处理后重新开启；每日上限设为 0 表示不限制
- **关键消息提醒与人工接管**：聊天页识别 HR 的面试 / 到岗 / 联系方式 / 录用 / 薪资等关键内容（以及 AI 判断约面试），记录提醒并按设置自动转人工接管、暂停该会话自动回复；可在「诊断中心 → 人工接管会话」恢复自动回复；配置页可关闭「关键消息自动转人工接管」
- **日志分享**：仪表盘实时投递日志支持一键复制或调用系统分享导出为文本
- **AI 服务商对齐**：油猴脚本新增 MiniMax、OpenRouter 预设；两端服务商 ID 在备份互通时自动映射（通义千问 ↔ 阿里云百炼、Kimi ↔ 月之暗面、讯飞星火 ↔ 讯飞、百度千帆 ↔ 千帆）

## 📱 环境要求

- Android 8.0（API 26）及以上（控制端最低 API 24）
- **LSPosed 模式**：LSPosed 或原版 Xposed
- **Zygisk 模式**：Magisk / KernelSU + Zygisk（或 Zygisk Next / NeoZygisk）
- **免Root 模式（实验性）**：NPatch（推荐）、LSPatch，需要 Android 9+
- BOSS 直聘（`com.hpbr.bosszhipin`）
- 使用 AI 功能需要网络与对应的 API Key

## 📦 安装与使用

| 版本 | Release 安装包 | 包名 | 适用方式 |
| --- | --- | --- | --- |
| **Root 版** | `BOSS_Auto_v1.6.12.apk` | `io.github.vahuaer.bosshelper` | LSPosed / Zygisk |
| **免Root 版** | `BOSS_Auto_Rootless_v1.6.12.apk` | `io.github.vahuaer.bosshelper.rootless` | NPatch / LSPatch 内置 |
| **Zygisk 模块** | `BOSS_Auto_Zygisk_v1.6.10.zip` | - | Root 版配合 Magisk / KernelSU + Zygisk |

> 两个版本的包名、Provider Authority 与回环通信端口完全独立，可在同一台手机上同时安装、数据互不干扰。

### LSPosed 模式（Root 版）

1. 下载并安装 Root 版 `BOSS_Auto_v1.6.12.apk`。
2. 打开 LSPosed → 模块 → 启用 **BOSS Auto**。
3. 作用域勾选 **BOSS 直聘（com.hpbr.bosszhipin）**。
4. 强制停止 BOSS 直聘。
5. 打开 BOSS Auto → 配置页填写规则 → 点击「保存并实时生效」。
6. 按需在「简历」页上传简历、AI 分析并生成自我介绍；在「配置 → AI 设置」填写接口与 Key。
7. 打开 BOSS 直聘，进入职位列表页，在悬浮窗点击开始。

### Zygisk 独立模式（Root 版）

1. 确保 Magisk / KernelSU 已启用 Zygisk。
2. 刷入 `BOSS_Auto_Zygisk_v1.6.10.zip`，重启手机。
3. 安装 Root 版控制端 APK `BOSS_Auto_v1.6.12.apk`。
4. **在 LSPosed 中停用 BOSS Auto 对 BOSS 直聘的作用域**，避免重复 Hook。
5. 强制停止 BOSS 直聘，再打开。

> ⚠️ 同一目标应用只选择一种注入方式，不要同时启用 LSPosed 版、Zygisk 版与免Root 版，否则 BOSS 会被重复 Hook。

### NPatch / LSPatch 免Root 内置模式（实验性）

1. 先正常安装**免Root 版**控制端 APK `BOSS_Auto_Rootless_v1.6.12.apk`（包名 `io.github.vahuaer.bosshelper.rootless`，用于配置、简历、AI 设置与数据统计，需保持安装）。
2. 使用 **NPatch**（推荐 Local 模式）或 **LSPatch** 对 `BOSS 直聘`（`com.hpbr.bosszhipin`）进行本地/内置打包，并嵌入**同一个 Rootless APK** `BOSS_Auto_Rootless_v1.6.12.apk` 作为模块；目标应用为 Split APK 时需同时传入 base 与全部 split。
3. 不要修改目标应用包名；若目标应用存在签名校验，可在 NPatch 中适当提高签名绕过等级（建议从默认 High 开始测试）。
4. 安装处理后的 BOSS 直聘（与已安装的原版签名不同，需先卸载原版并注意备份数据），打开免Root 版控制端后进入 BOSS 直聘；仪表盘显示「LSPatch / NPatch 模式」与心跳即注入成功。
5. 免Root 版自动更新会下载 `BOSS_Auto_Rootless_v*.apk`，Root 版会下载 `BOSS_Auto_v*.apk`，两者互不影响；使用 NPatch 集成模式 / LSPatch 内置模式时，模块更新后需重新打包目标应用，Local 模式只需在管理器中更新模块。

> LSPatch / NPatch 为第三方免 Root 方案，需要 Android 9+；目标应用每次更新后都需要重新打包；加固或强签名校验的应用可能无法 Patch 或运行异常；请使用备用账号测试并自行评估风险。

## 🧩 Zygisk 独立版说明

- 原理：Zygisk + LSPlant + Dobby，在 BOSS 进程内加载 `classes.dex` 并安装 Hook。
- 自带精简 Xposed API 兼容层（`XposedBridge` / `XposedHelpers` / `XC_MethodHook`）。
- **KSU WebUI 开关**：KernelSU 管理器 → 本模块 → WebUI，提供「首页 / 目标 / 关于」页面，可查看注入状态、开启 / 关闭 Hook 注入、重启 BOSS 直聘；开关保存在 `/data/adb/modules/boss_auto_zygisk/hook_enabled`，关闭后目标应用重启即不再注入。
- **模式检测**：仪表盘模块状态行会显示当前为 `LSPosed 模式` 还是 `Zygisk 模式`（含心跳时间）；Zygisk 模式下会提示可在 KernelSU WebUI 中开关 Hook。
- **Android 16 / 17 兼容**：API 36 / 37 的 libart 不再导出部分 LSPlant 同步类符号时自动降级为可选 hook，`GetMethodShorty` 缺失时使用 JNI 反射兜底，避免 Zygisk 注入中断。
- 控制端 APK 仍需安装，用于配置、简历、AI 设置与数据统计。
- 发布包：Release 中同时提供 Root 版控制端 APK、免Root 版控制端 APK 与 Zygisk 模块压缩包。

> Zygisk 版为实验性功能，尚未经过完整真机验证；Zygisk / inline hook / DEX 注入仍然可能被检测。

## 🔐 源码保护与安全说明

- GitHub 仓库仅用于发布安装包、Zygisk 模块与更新日志，不提供可读源码。
- Release 安装包已启用 R8 代码压缩、标识符重命名、资源裁剪与优化等混淆保护，降低被反编译、篡改或二次打包的风险。
- 请仅从本仓库 Releases 下载安装包，并核对 Release 提供的 SHA-256 摘要；不要使用来源不明的二次修改版本。
- 本项目源码由作者私有保存，不公开分发。

## 🔗 相关项目

- **智联招聘版 Android 插件（智联 Auto）**：[GitHub](https://github.com/VAHua/ZhilianAuto) ｜ [最新 Release](https://github.com/VAHua/ZhilianAuto/releases/latest) ｜ [Xposed 仓库](https://github.com/Xposed-Modules-Repo/io.github.vahuaer.zhilianhelper)

## 🔗 友情链接

- **BOSS海投助手（浏览器脚本）**：[Greasy Fork](https://greasyfork.org/zh-CN/scripts/611004-ai-boss%E6%B5%B7%E6%8A%95%E5%8A%A9%E6%89%8B) ｜ [ScriptCat](https://scriptcat.org/zh-CN/script-show-page/9655) ｜ [GitHub](https://github.com/VAHua/boss-haitou)
- **智联海投助手（浏览器脚本）**：[Greasy Fork](https://greasyfork.org/zh-CN/scripts/611163-ai-%E6%99%BA%E8%81%94%E6%B5%B7%E6%8A%95%E5%8A%A9%E6%89%8B) ｜ [ScriptCat](https://scriptcat.org/zh-CN/script-show-page/9670) ｜ [GitHub](https://github.com/VAHua/zhilian-haitou)
- **猎聘海投助手（浏览器脚本）**：[Greasy Fork](https://greasyfork.org/zh-CN/scripts/613712-ai-%E7%8C%8E%E8%81%98%E6%B5%B7%E6%8A%95%E5%8A%A9%E6%89%8B) ｜ [ScriptCat](https://scriptcat.org/zh-CN/script-show-page/9923) ｜ [GitHub](https://github.com/VAHua/liepin-haitou)
- **前程无忧51job海投助手（浏览器脚本）**：[Greasy Fork](https://greasyfork.org/zh-CN/scripts/613832-ai-%E5%89%8D%E7%A8%8B%E6%97%A0%E5%BF%A751job%E6%B5%B7%E6%8A%95%E5%8A%A9%E6%89%8B) ｜ [ScriptCat](https://scriptcat.org/zh-CN/script-show-page/9935) ｜ [GitHub](https://github.com/VAHua/51job-haitou)
- **鱼泡招聘海投助手（浏览器脚本）**：[Greasy Fork](https://greasyfork.org/zh-CN/scripts/613833-ai-%E9%B1%BC%E6%B3%A1%E6%8B%9B%E8%81%98%E6%B5%B7%E6%8A%95%E5%8A%A9%E6%89%8B) ｜ [ScriptCat](https://scriptcat.org/zh-CN/script-show-page/9936) ｜ [GitHub](https://github.com/VAHua/yupao-haitou)

## ❤️ 支持作者

如果这个项目对你有帮助，欢迎请作者喝杯咖啡。应用内「关于」页已内置微信与支付宝赞赏码，点击即可放大扫码。

## 🛡️ 安全使用建议

- **设备或账号已被平台限制时，本模块无法解除限制**，请通过 BOSS 官方渠道申诉，不要在同一设备上反复尝试。
- 每日投递建议控制在 **20-40 次**，不要长期跑满官方上限。
- 操作间隔建议 **4-9 秒**，并开启「随机长休息」与「运行时段」。
- 自定义招呼语建议准备多条，用单独一行 `---` 分隔，每次随机选择。
- 不需要悬浮窗时建议关闭，减少 BOSS 界面内的额外 View。
- 在 LSPosed 中尽量使用隐藏 / DenyList，并配合 Shamiko、Zygisk Next 等环境。
- 自动化操作存在账号与设备风控风险，请自行评估并遵守平台规则。

## ⚠️ 免责声明

1. 本模块仅用于个人学习与求职效率提升，不得用于商业用途或恶意刷量。
2. 自动化操作可能触发 BOSS 直聘账号风控，请合理设置随机延迟与每日上限。
3. AI 生成内容可能存在错误，发送前请自行评估；因 AI 回复产生的一切后果由使用者自行承担。
4. 本项目与 BOSS 直聘官方无任何关联，因使用本模块产生的一切后果由使用者自行承担。
5. 请遵守所在地区法律法规及目标应用的用户协议。

## 🙏 技术致谢

- **Xposed Framework / XposedBridge API** —— rovo89 及社区贡献者，Apache License 2.0。
- **LSPosed / LSPlant** —— LSPosed Developers，GPL-3.0 / LGPL-3.0。
- **Dobby** —— LSPosed / jmpews，Apache License 2.0。
- **Miuix** —— YuKongA 及贡献者，Apache License 2.0（HyperOS 风格 Compose UI 组件库）。
- **AndroidX / Jetpack Compose / Material Components** —— Google，Apache License 2.0。
- **Apache PDFBox Android** —— Tom Roush，Apache License 2.0。
- **Room / Kotlin / Kotlin Coroutines** —— Google / JetBrains，Apache License 2.0。
- 图标与界面设计：作者 **苏格拉没有底寻雾启示** 原创设计。

## 📄 License

本项目为作者私有发布项目，版权归作者所有，详见 [LICENSE](LICENSE)。未经作者明确授权，任何个人或组织不得修改、反编译、反混淆、二次分发、转售或用于商业用途。安装包内置的第三方开源组件仍遵循其各自许可证（见「技术致谢」）。
