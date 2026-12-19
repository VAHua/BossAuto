# Changelog

## [1.4.4] - 2026-12-19

### 修复
- **修复 Zygisk 独立版在 Android 16 / 17（API 36 / 37）上 LSPlant 初始化失败、DEX 载荷无法加载的问题**（#2）：
  - 新版 libart 不再通过 `.dynsym` 导出 `FixupStaticTrampolines`、`GarbageCollectCache`、`GetMethodShorty` 等 LSPlant 依赖的符号
  - API 36+ 上将 `FixupStaticTrampolines`、`GarbageCollectCache` / `DoCollection`、`MoveObsoleteMethod` 等非核心同步类 hook 降级为可选：符号缺失时输出 `optional hook group [...] is unavailable on sdk_int=...` 警告并继续初始化；API 35 及以下保持原有必需语义
  - 新增 `DoCollection`（`JitCodeCache`）候选 hook，兼容新版 ART 符号改名
  - `GetMethodShorty` 符号缺失时新增 JNI 反射兜底：根据方法返回类型与参数类型生成 shorty（构造函数返回 `V`），不再中断初始化
  - 初始化失败日志补充 hook 分组名与当前 `sdk_int`，便于通过日志定位具体缺失符号

## [1.4.3] - 2026-12-18

### 新增 / 优化
- **新增 OpenCode Go 服务商预设**：
  - 默认 Base URL：`https://opencode.ai/inference/go/openai/v1`（OpenCode Go 订阅专用 OpenAI 兼容接口，实际请求 `/chat/completions`），默认模型：`deepseek-v4.1-flash`
  - 按官方 Go 订阅页面（https://opencode.ai/zh/console/go ，2026-12）预置全部 31 个模型：DeepSeek V4.1 Flash 1214 / V4 Pro、Kimi K3 / K3.1 Pro、Gemini 4 Argon、Qwen4 Max / Qwen3.8 Max / Flash / Qwen3.7 Plus、Grok 4.7、GLM-5.4 / 5.3 / 5.3-Flash、MiniMax M4 / M3.1 Flash / M3、Step 5、GPT-6 Luna / GPT-5.6 Luna、Claude Haiku 5.5、Hy4 / Hy4 flash、MiMo-V2.6-Pro / Flash、LongCat-2.5、Muse Ember 1.1、Muse Spark 1.2 / 1.3 Contributor、Beam Contributor、Iceman Contributor Free、SubQ Savant 1.4 Free
  - 使用 OpenCode Console API Key（`oc_sk_` 开头）；未订阅 Go 时可在配置页手动将 Base URL 改为按量付费地址 `https://opencode.ai/inference/openai/v1`
  - 请求自动附带自有 `User-Agent: BossAuto/1.4.3` 与稳定会话标识 `x-opencode-session: ses_...`，满足 OpenCode Go 客户端要求；同时省略部分思考模型不接受的自定义 `temperature`
- 配置页 AI 设置服务商列表文案同步补充 Gemini / OpenRouter / OpenCode Go

## [1.4.2] - 2026-12-17

### 新增 / 优化
- **仪表盘模块状态行新增运行模式检测**：
  - 根据 Hook 心跳携带的模式信息，区分显示“LSPosed 模式运行中 / Zygisk 模式运行中”及对应的已加载状态
  - 检测中或未检测到模块时保持原有提示；Zygisk 模式下额外提示可在 KernelSU WebUI 中开关 Hook
- **Zygisk 独立版新增 KSU WebUI（`standalone/module/webroot/index.html`）**：
  - 刷入 Zygisk 模块后，在 KernelSU 管理器模块详情中可直接打开 WebUI
  - 包含「首页 / 目标 / 关于」三个标签页：注入状态、已启用目标、目标安装状态、快捷重启目标应用、模块信息与设备信息
  - 提供“启用 Hook 注入”开关，实时写入 `/data/adb/modules/boss_auto_zygisk/hook_enabled`（`1` 开启 / `0` 关闭；文件不存在默认开启）
  - 原生 Zygisk 在目标应用 `preAppSpecialize` 阶段读取该开关，关闭后直接跳过 DEX 加载与 Hook 注入并卸载模块库；修改开关后重启目标应用生效
  - `tools/build_zygisk.ps1` 打包时自动将 `webroot/` 资源写入 Zygisk 模块 zip

## [1.4.1] - 2026-12-17

### 修复
- 修复 Miuix 底部弹窗（投递数据分析、保存方案、招聘者状态多选、AI 自我介绍、编辑简历、赞赏码预览等）点击“关闭 / 取消 / 完成 / 保存”、点击遮罩或按返回键无法关闭的问题
  - 原因：Miuix `SuperDialog` 通过全局 `MiuixPopupUtil` 管理弹层状态，只把 `show` 置为 `false` 并不会收起弹层
  - 现在所有弹窗统一调用 `MiuixPopupUtil.dismissDialog(show)` 关闭
- 优化返回手势 / 返回键逻辑：
  - 弹窗（投递数据分析、保存方案、招聘者状态多选、AI 自我介绍、编辑简历、赞赏码预览）打开时，返回手势优先关闭弹窗，不会触发页面返回
  - 底部导航只保留「仪表盘 + 当前二级页」两层：在配置 / 简历 / 黑名单 / 关于按返回会退出二级页回到仪表盘，在仪表盘按返回直接退出应用，不再回到上一次停留的标签页

## [1.4.0] - 2026-12-17

### 新增 / 优化
- **控制端 UI 全面重构为 Miuix（HyperOS / MIUI 风格）**：
  - 接入 Miuix 0.3.0，构建工具链升级至 Kotlin 2.0.21、Compose 编译器插件 2.0.21、Compose BOM 2024.09.03、KSP 2.0.21-1.0.28
  - 最低系统版本调整为 Android 8.0（API 26），与 README 说明一致
  - 新增统一 Miuix 组件层：页头、圆角卡片、分组卡片、胶囊 Chip、分段 Tab、主按钮 / 色调按钮 / 文字按钮、输入框、SuperSwitch 开关行、SuperCheckbox 复选行、SuperArrow 箭头行、SuperDialog 底部弹窗
  - 重做仪表盘：HyperOS 风格主控卡、模块检测状态、统计矩阵、投递分析卡片、日志筛选与日志列表
  - 重做配置页：7 个分组卡片、胶囊筛选器、模型预设 Chip、招聘者状态多选底部弹窗、保存方案弹窗
  - 重做简历页：简历卡片、AI 分析 / 生成自我介绍操作区、自我介绍与编辑底部弹窗
  - 重做黑名单页：分段 Tab 切换公司黑名单 / 已投递去重库
  - 重做关于页：作者卡片、赞赏码放大弹窗、版本更新卡、模块信息与开源致谢（新增 Miuix 致谢）
  - 状态栏 / 导航栏适配明暗主题，主题色改为 Miuix 默认蓝色，保留跟随系统深色模式
- README、关于页同步更新为 Miuix UI 说明

## [1.3.19] - 2026-12-17

### 修复
- **仪表盘模块状态改为每次进入重新检测**：此前 `hook_loaded` 标记会一直保留，即使在 LSPosed 中取消了 BOSS 直聘的作用域，仍会显示“模块已加载”
  - 每次进入仪表盘 / 从后台回到前台时，先清空历史心跳与加载标记，等待目标应用里的 Hook 重新上报一次新心跳（最多等待 5 秒）
  - 检测期间显示“正在检测模块状态...”；收到新心跳后显示“模块运行中”；5 秒内未收到新心跳则显示“未检测到模块”
  - Hook 心跳增加 `sent_at` 时间戳，控制端忽略本次检测开始前旧进程排队发出的过期心跳
  - Hook 心跳间隔由 5 秒缩短为 2.5 秒，进入目标应用后能更快完成检测

## [1.3.18] - 2026-12-17

### 修复
- 修复控制端缺少 `INTERNET` 权限导致 AI 测试连接、AI 分析、AI 回复与 GitHub 更新检测报错 `Permission denied (missing INTERNET permission?)` 的问题
- 补充 `ACCESS_NETWORK_STATE` 权限
- 允许自定义本地 HTTP 接口（如 Ollama / OneAPI）访问

### 新增 / 优化
- **按 2026-12 各厂商官方文档全面更新 AI 服务商与模型预设**：
  - DeepSeek 官方：`deepseek-flash`（V4.1 Flash）、`deepseek-v4-pro`（V4 Pro），移除已停用的 `deepseek-chat` / `deepseek-reasoner`
  - 硅基流动：DeepSeek V4.1 Flash / V4 Pro、GLM-5.3 / 5.3 Flash、Kimi K3、Qwen3.8 27B、Qwen3.6 35B A3B
  - 火山方舟：豆包 Seed 2.2 Turbo、Seed 2.1 Pro / Lite、DeepSeek V4.1 Flash / V4 Pro、GLM-5.4、Kimi K3.1 Pro
  - 讯飞星火：切换至星辰 MaaS 新地址 `https://maas-api.cn-huabei-1.xf-yun.com/v2`，内置 `spark-x2.6` / `spark-x2.6-4b` / `spark-x2.6-preview`
  - 阿里云百炼：Qwen3.7 Plus / Max、Qwen3.8 Flash / Max、Qwen4 Max、DeepSeek V4.1 Flash、Kimi K3.1 Pro、GLM-5.3
  - 智谱 AI：GLM-5.4、GLM-5.3、GLM-5.3 Flash / FlashX、GLM-4.7 Flash（免费）
  - 月之暗面 Kimi：Kimi K3.1 Pro、K3.1 Pro 高速版、Kimi K3
  - MiniMax：更换国内站地址为 `https://api.minimax.cn/v1`，内置 MiniMax M3.1 Flash、M4、M4 高速版、M3、DeepSeek Flash
  - 百度千帆：文心 ERNIE 5.5 Flash Preview、DeepSeek V4.1 Flash
  - OpenAI：GPT-6.2 Sol / Astra、GPT-6.3 Astra、GPT-6.1 Terra、GPT-6 Luna
  - **新增 Google Gemini**：使用官方 OpenAI 兼容地址 `https://generativelanguage.googleapis.com/v1beta/openai/`，内置 Gemini 4 Hydrogen / Neon / Carbon、Gemini 3.8 Flash、Gemini 3.6 Flash、Gemini 3.5 Flash-Lite
  - OpenRouter：同步为当前可用的 DeepSeek V4.1 Flash、GPT-6.2 Sol / 6.3 Astra、Gemini 4 Neon、Claude Sonnet 5.5、Kimi K3.1 Pro、GLM-5.4、Qwen3.8 Flash Next
- **适配默认开启深度思考的新一代模型**：DeepSeek / 火山方舟关闭思考，Kimi / MiniMax / 智谱 / OpenAI / Gemini 降低思考强度，百炼 Qwen 关闭思考；提高 AI 输出上限；连接测试在模型仅返回思考过程时也能正确判定为连接成功

## [1.3.17] - 2026-12-16

### 新增 / 优化
- **AI 设置预设扩充**：
  - 新增 DeepSeek 官方（`deepseek-chat` / `deepseek-reasoner`）
  - 新增阿里云百炼（通义千问 + DeepSeek）
  - 新增智谱 AI（GLM-4 系列）
  - 新增月之暗面 Kimi（8K / 32K / 128K）
  - 新增 MiniMax、百度千帆、OpenAI、OpenRouter
  - 硅基流动、火山引擎、讯飞星火补充多个常用模型预设
  - 新增「预设模型」Chips，点击快速填入模型名；仍支持手动输入最新模型名或接入点 ID
  - 切换服务商时自动带出对应 Base URL 与默认模型

## [1.3.16] - 2026-12-16

### 新增
- **自动检测更新**：
  - 通过 GitHub Release API 检测最新版本：`repos/VAHua/BossAuto/releases/latest`
  - 解析 Release Tag（格式 `versionCode-versionName`），与当前应用版本比较
  - 每次打开 App 自动检查，本地缓存结果，6 小时内不重复请求
  - 仪表盘顶部在发现新版本时显示更新横幅，可直接「立即更新」
  - 关于页新增「版本更新」卡片，显示当前版本、最新版本、更新说明与「检查更新」
  - 「立即更新」优先打开 Release 中的 APK 下载链接，否则打开 Release 页面
  - 检查失败时保留上次缓存并在关于页显示错误提示

### 说明
- 更新检测仅请求 GitHub Release 信息，不会自动下载安装 APK，安装仍需用户手动确认
- 控制端 APK 与 Zygisk 独立版同步更新到 1.3.16

## [1.3.15] - 2026-12-15

### 新增
- **简历中心（新标签页）**：
  - 支持上传 PDF / DOCX / TXT 简历（PDF 使用 PDFBox Android，DOCX 本地解析 XML）
  - 支持多份简历、设置默认简历、目标岗位关键词匹配
  - AI 自动分析核心技能、工作经验、教育背景并生成总结
  - 一键基于简历生成个性化自我介绍，可替换或追加到自定义招呼语池
- **AI 设置与聊天处理**：
  - 支持硅基流动 / 讯飞星火 / 火山引擎 / 任意 OpenAI 兼容接口
  - 可配置 Base URL、API Key、模型，并支持测试连接
  - AI 输出结构化判断：`continue` / `hr_rejected` / `declined` / `interview` / `send_resume`
  - 结合简历 + 岗位名 + 最近 20 条聊天记录生成个性化回复
  - 本地规则 + AI 双重识别拒绝/婉拒，拒绝只记录不回复
  - HR 提到“简历/附件”时自动点击发简历/同意，并按岗位匹配多份简历
- **官方经验/学历筛选**：
  - 配置页新增 BOSS 官方经验要求、学历要求多选 Chips
  - 列表卡片、详情页、Adapter 数据三路提取标签并过滤
- **同公司去重**：
  - 本地缓存已投递公司，默认同一公司只投递一次（可在配置页关闭）
- **投递数据分析**：
  - 新增 `delivery_records` 表记录投递与状态（已投递/已回复/已发简历/约面试/拒绝/婉拒）
  - 仪表盘新增投递分析卡片：近 7 天趋势、岗位 TOP5、地区 TOP5、状态统计
  - 点击可查看近 14 天趋势、岗位 TOP10、地区 TOP10
- **Material 3 Expressive UI 重构**：
  - 新增大圆角 Shapes、Expressive Typography、Tertiary 色彩与渐变卡片
  - 重做仪表盘主控卡、统计卡、分析卡片、配置分组卡片、简历卡片与导航栏
  - 新增 5 项底部导航：仪表盘 / 配置 / 简历 / 黑名单 / 关于

### 重构
- 新增 `IpcContract` 更多方法：`record_chat`、`ai_chat_judge`、`update_delivery_status`、`get_resumes`
- 新增 `AiService`、`AiConfigStore`、`ResumeParser`、`ResumeMatcher`、`ChatHelper`
- `BossHookEngine` 支持聊天页消息提取、AI 异步判断、自动发简历状态机
- `BossHookEngine` 支持在打招呼弹层写入自定义/AI 生成的招呼语后再发送
- `NetworkProbe` 与共享 IPC 常量继续兼容 LSPosed 与 Zygisk 双入口

### 说明
- AI 聊天处理在聊天页打开时生效（例如点击沟通后进入聊天页，或手动打开会话）；当前不会主动遍历消息列表
- 旧版 `.doc` 暂不支持，请另存为 `.docx` / PDF / TXT
- Zygisk 独立版同步包含全部新增 Hook 功能，控制端 APK 仍需安装
- 设备或账号已被平台限制时，本模块无法解除限制

## [1.3.14] - 2026-12-14

### 新增
- **Zygisk 独立版**（实验性）：
  - 新增 `standalone` 模块，使用 Zygisk + LSPlant + Dobby 在 BOSS 进程内加载 DEX 并安装 Hook
  - 不再依赖 LSPosed，可作为 Magisk / KernelSU 模块刷入
  - 自带精简 Xposed API 兼容层（`XposedBridge` / `XposedHelpers` / `XC_MethodHook`）
  - 控制端 APK 仍然负责配置、日志和统计，通过原有 ContentProvider 通信
  - 产物：`BOSS_Auto_Zygisk_v1.3.14.zip`

### 重构
- 新增 `IpcContract`，统一控制端与 Hook 端的 IPC 常量
- `NetworkProbe` 改用 `ActivityThread.currentApplication()`，移除对隐藏类 `AndroidAppHelper` 的编译依赖
- `BossHookEngine.initHook` 改为接收 `ClassLoader + packageName`，同时兼容 LSPosed 与 Zygisk 入口

### 说明
- Zygisk 版为实验性，尚未在真机验证
- 设备或账号已被平台限制时，本模块无法解除限制
- 独立版仍然可能被检测，不能保证绝对安全

## [1.3.13] - 2026-12-14

### 安全加固
- 新安装默认每日上限由 150 调整为 **30**
- 默认操作间隔由 2500-5000ms 调整为 **4000-9000ms**
- 新增「运行时段」（默认 9-23 点），时段外自动暂停投递
- 新增「随机长休息」：每 5-8 个岗位随机暂停 20-45 秒
- 新增「应用安全推荐」一键设置（每日 30 次 / 4-9 秒间隔 / 关闭悬浮窗）
- 悬浮窗默认关闭（新安装），减少 BOSS 界面内的额外 View
- 自定义招呼语支持多条：用单独一行 `---` 分隔，每次随机选择一条发送
- 关于页补充说明：设备或账号被限制时，本模块无法解除限制

### 说明
- 已有配置不会被强制覆盖，可在「配置 → 安全与节奏」手动应用安全推荐
- 设备级封禁通常与设备指纹/环境有关，换 Zygisk 或 LSPosed 都不能保证恢复或避免再次封禁

## [1.3.12] - 2026-12-13

### 新增
- 关于页新增「支持作者」卡片：
  - 微信赞赏、支付宝赞赏两个收款码并排展示
  - 点击二维码可放大查看，方便长按识别或截图扫码
  - 新增一句感谢文案与使用提示

### 说明
- 收款码以 PNG 资源内置在 APK 中，不联网加载

## [1.3.11] - 2026-12-13

### 修复
- 自定义招呼语最终修复：真机确认 `applyJobDirectly=1` 会让服务端强制发送固定默认话术（“老板您好，我对这个职位很感兴趣…”），忽略我们传入的 `greeting`
- 直投改用 `applyJobDirectly=0` 后，服务端会直接使用请求里的自定义 `greeting`
- 移除 1.3.10 的临时诊断 Hook，日志恢复干净

### 真机验证
- 04:41 两个岗位的聊天首条消息均为自定义招呼语
- 保留 v1.3.7 的持久化与每日计数修复

## [1.3.10] - 2026-12-13

### 诊断
- 新增 `GeekFriendParams` 诊断日志：打印 `zpgeek/app/friend/add` 最终参数中的 `greeting` 长度与参数键
- 用于确认自定义招呼语是否真正进入请求体，以及服务端默认招呼语的来源

## [1.3.9] - 2026-12-13

### 修复
- 自定义招呼语字段用错：
  - geek 侧实际走 `GeekCreateFriendRequest`，招呼语字段是 `greeting`，不是 `greet`
  - 现在同时设置 `FriendParams.setGreeting(...)` 与 `setGreet(...)`
  - 去掉上一版 `lw.z` 补发逻辑，避免聊天里出现「默认招呼语 + 自定义招呼语」两条
  - 日志改为 `setGreeting length/value`

## [1.3.8] - 2026-12-13

### 修复
- 自定义招呼语未发送到聊天的问题：
  - 真机确认 `friend/add` 的 `greet` 参数不会直接发送聊天消息，UI 是在进入聊天页后由 `ChatCommon.i3()` 发送
  - 现在直投成功后直接调用 BOSS 自己的聊天发送器 `lw.z.s(contact, greeting, ...)`，把自定义招呼语作为聊天消息发出
  - 不再依赖进入聊天页，保持无界面直投

### 说明
- 日志新增 `greeting message queued via lw.z`
- 保留 v1.3.7 的招呼语持久化与每日计数修复

## [1.3.7] - 2026-12-13

### 修复
- 自定义招呼语持久化：
  - 配置保存与招呼语输入改为 `commit()` 同步落盘，避免进程被杀导致丢失
  - 直投日志新增 `setGreet length/ value`，可直接确认招呼语是否写入请求
- 每日投递计数只增不减，避免异步回写滞后导致超出每日上限
- 网络探针新增 `friend` 关键字，可抓取 `zpgeek/app/friend/add` 请求体

## [1.3.6] - 2026-12-13

### 修复
- 悬浮窗暂停/启动后，控制端仪表盘开关不同步的问题：
  - 仪表盘每秒读取一次本地运行状态，悬浮窗操作后 1 秒内同步

### 新增
- 悬浮窗最小化：
  - 标题栏新增「—」按钮，点击收起为「B」气泡
  - 点击气泡恢复完整面板
  - 气泡颜色跟随运行状态（青色运行 / 红色暂停）
  - 最小化状态在 Activity 切换后保持

## [1.3.5] - 2026-12-13

### 修复
- 修复切后台后卡在预加载阶段并反复输出「no scrollable container」的问题：
  - 后台时跳过预加载，直接处理 Adapter 中已加载岗位
  - 前台缓存 RecyclerView，后台窗口不可见时仍可读取 Adapter 数据
  - 后台无可见列表时不再每秒空转滑动，改为定时请求 BOSS 加载下一页
- 同步保留 v1.3.4 的异步 IPC 与控制端前台保活

## [1.3.4] - 2026-12-12

### 修复
- 修复切后台后自动化整段停摆的问题（真机定位：BOSS 主线程卡在 ContentProvider 同步调用 52 秒）
  - 所有 IPC（配置读取、日志、统计、心跳、去重记录）改为后台线程执行
  - 配置使用本地缓存，主线程不再等待控制端 App
  - 日志与统计先在本地更新，再异步上报
- 控制端新增前台保活服务 `KeepAliveService`：
  - 自动投递开启时启动，保持 ContentProvider 可响应
  - 关闭自动投递时停止
  - 通知渠道「BOSS Auto 运行状态」

### 说明
- Android 13+ 需要在控制端授予通知权限，前台服务才能正常显示通知
- 即使控制端进程被冻结，BOSS 侧也会继续使用缓存配置运行

## [1.3.3] - 2026-12-12

### 修复
- 后端直投丢失自定义招呼语的问题：
  - 从岗位卡片 `ServerJobCardBean.greeting.content` 读取 BOSS 的招呼语，并写入 `FriendParams.greet`
  - 新增「自定义招呼语」配置，填写后强制用于后端直投；留空则使用岗位卡片 / BOSS 设置
  - 直投日志会显示「招呼语=...」或「招呼语=默认」

### 说明
- 如果岗位卡片没有携带招呼语，且未填写自定义招呼语，则仍使用 BOSS 服务端默认招呼语
- 成功回调后 BOSS 仍会更新联系人状态，但不会再覆盖为空招呼语

## [1.3.2] - 2026-12-12

### 新增
- 后台自动加载下一页岗位：
  - Hook BOSS 的 F1 列表 Presenter（`f40.a`），捕获实例
  - 后台处理完已加载岗位后，自动调用其 `x0()` 触发加载下一页
  - 复用 BOSS 自己的网络栈、登录态与签名，不伪造请求
  - 日志：`后台已请求加载下一页岗位，等待列表更新...`
- 若未捕获到 Presenter，会提示回前台一次，并保留 L2 列表接口适配作为后续方案

### 兼容
- 保留 v1.3.1 的离屏处理、直投抑制跳转、L2 直投与预加载

## [1.3.1] - 2026-12-12

### 新增
- 后台/离屏处理：BOSS 切到后台后，即使 `itemView` 不可见，仍会继续处理 Adapter 中**已加载**的岗位
  - L2 后端直投不再依赖可见 View
  - 后台会提示「已进入后台/离屏模式：继续处理 Adapter 中已加载的岗位」
  - 处理完已加载岗位后提示「等待回到前台加载更多」
- 后端直投成功不再跳转聊天页：Hook `j3.c` 在直投期间抑制页面跳转，保持无界面投递

### 说明
- 要实现后台**持续加载新岗位**，仍需 L2 列表接口直连；当前版本可在切后台前预加载多屏，然后在后台批量直投这些岗位

## [1.3.0] - 2026-12-12

### 修复
- 后端直投（L2）不再被「详情排除词」默认值阻断：
  - 之前只有详情规则为空时才走 L2，现在只要开启 L2 就会执行
  - Adapter 数据里带 `postDescription / jobPreviewDesc` 时仍会做详情词校验
  - 无详情文本时跳过详情词校验，并在日志中注明
  - 极速模式关闭时，只要开启 L2 也会走 Adapter 数据路径
- 后端直投开启时会在日志中明确输出「后端直投已开启（L2）」，便于确认配置生效

### 新增
- 后台保活：任务运行期间申请 `PARTIAL_WAKE_LOCK`，降低 CPU 休眠导致停摆的概率
- 前后台状态检测：BOSS 切到后台时日志提示「列表加载 / 滑动可能被暂停」
- 切换前台后自动恢复提示

### 说明
- Android 12+ 会冻结后台应用，UI 刷新型自动化在后台无法持续加载新岗位；L2 后端直投可处理当前已加载的岗位，但持续获取新列表仍需要 L2 列表接口适配

## [1.2.9] - 2026-12-12

### 新增
- **L2 后端直投（实验）**：跳过详情页与点击，直接调用 BOSS 内部「加好友 / 发起沟通」链路
  - 从列表 Adapter 读取 `bossId / jobId / securityId / expectId / lid / friendSource`
  - 构造 `CreateFriendManager.FriendParams`，调用 `CreateFriendManager.h(...)`
  - 由 BOSS 自己构造 `BossCreateFriendRequest`（`zpjob/chat/add/friend`），复用 App 的 Cookie / 签名 / 拦截器
  - 成功/失败通过回调统计，失败自动回退 UI 模式
  - 已沟通过的岗位（`hasChat` / 「继续沟通」）自动跳过
  - 默认关闭，可在配置页「安全与节奏」中开启

### 说明
- 后端直投仍属于调用目标 App 内部实现，随 BOSS 版本变化可能失效
- 开启后不再需要打开详情页，单均耗时可降到 1~3 秒

## [1.2.8] - 2026-12-12

### 紧急修复
- 回滚 v1.2.7 引入的全局 `ClassLoader.loadClass` Hook。该 Hook 会在 BOSS 启动阶段造成类加载递归/卡死，导致 BOSS 直聘无法打开。
- 网络探针恢复为稳定模式：仅 Hook 已知网络类（OkHttp 3.x/4.x、OkHttpClient、InterceptorChain、URLConnection），不再做全局类扫描。
- 保留统计域名过滤与探针状态日志。

> 如果你已经安装 v1.2.7 且 BOSS 打不开：先在 LSPosed 中停用 BOSS Auto（或取消 BOSS 直聘作用域），安装 v1.2.8 后再重新启用。

## [1.2.7] - 2026-12-12

### 修复
- 网络探针无法识别被混淆 OkHttp 的问题：
  - 新增按方法签名自动识别网络类（`execute/enqueue/request`、`newCall`、`proceed`），不再依赖 `okhttp3.*` 类名
  - 记录所有已加载类，开启探针后后台扫描并 Hook 命中类
  - 自动过滤 `shumeng/umeng/bugly/sentry` 等统计上报域名，减少噪音
  - 抓取结果与命中类名写入控制端日志，便于确认

## [1.2.6] - 2026-12-12

### 修复
- 网络探针抓不到日志的问题：
  - 同时 Hook `RealCall.execute/enqueue`、`OkHttpClient.newCall`、`RealInterceptorChain.proceed`、`Request.Builder.build`、`java.net.URL.openConnection` 多个层级
  - 抓取范围放宽为「URL 含关键字」或「发往 zhipin 域名的所有 POST 请求」
  - 探针开启时立即在日志输出安装结果（已挂载哪些 Hook / 是否未找到 OkHttp）
  - 增加去重节流，避免刷屏
- 极速模式、网络探针、自动返回三个开关改为**即时保存**，不需要再点保存按钮

### 说明
- 如果日志提示「未找到 OkHttp 类」，说明该 BOSS 版本对网络库做了混淆或使用了其他网络栈，需要按版本进一步适配

## [1.2.5] - 2026-12-12

### 新增
- 岗位预加载：启动任务后先把列表一路滚动到底部，等加载更多稳定后再回到顶部，从顶部开始筛选投递
  - 最多预加载 30 屏，避免无限加载
  - 预加载期间不投递，只滚动加载
  - 每次从暂停切换为运行时重新执行一次预加载
- 新增「网络请求探针（L2 调试）」开关：可记录与沟通相关的 OkHttp 请求 URL 与表单参数，用于后续定位 BOSS 内部沟通接口
  - 默认关闭
  - 记录结果同时写入 Xposed 日志和控制端日志（类型 NET）

### 修复
- 修正作者名称：苏格拉没有底寻雾启事 → **苏格拉没有底寻雾启示**

## [1.2.4] - 2026-12-12

### 新增
- L1.5 极速模式（默认开启）：
  - 直接读取 RecyclerView Adapter 数据源获取岗位名称、薪资、公司、地区、招聘者状态，不再逐条遍历 TextView；
  - 未配置「详情关键词」规则时，直接点击卡片内的「沟通」按钮，跳过详情页；
  - 单次循环批量预筛当前屏所有职位，配合 0.7~1.1 秒快速循环；
  - 读取不到 Adapter 数据时自动回退到原有 UI 文本解析，保证可用性。
- 配置页「安全与节奏」新增极速模式开关，可随时关闭回退到保守模式。

### 说明
- 极速模式会优先使用 Adapter 字段；若某些 BOSS 版本字段名不同，日志会输出 `BOSS Auto [Fast] adapter=...` 便于适配。

## [1.2.3] - 2026-12-12

### 新增
- 控制端新增模块心跳检测：Hook 端每 5 秒上报一次心跳，仪表盘实时显示
  - 绿色：模块运行中（含心跳时间）
  - 黄色：模块已加载，但尚未进入 BOSS 直聘
  - 红色：未检测到模块，提示检查 LSPosed 作用域
- 仪表盘新增「为 BOSS 直聘开启后台保活」入口，一键跳转电池优化白名单设置。

### 说明
- 关于「后端直投」：本版本仍采用页面自动化，后台 API 直连涉及各版本内部接口与签名，稳定性和风控风险较高，后续将按版本单独适配。

## [1.2.2] - 2026-12-12

### 修复
- 修复岗位卡片元素解析错误：招聘者信息（如「崔雨萌 · 招聘者」）被误识别为地区，导致所有岗位被地区过滤跳过。
  - 新增招聘者文本识别与排除；
  - 地区识别改为必须命中城市 / 省份 / 区县特征，且排除公司名与福利标签；
  - 地区兜底不再拼接整张卡片文本，无法识别时留空并放行；
  - 过滤引擎层增加地区兜底清洗，即使上游传入招聘者文本也不会误杀。

### 新增
- 新增「招聘者活跃状态」多选过滤：支持在线、刚刚活跃、今日活跃、昨日活跃、3日内活跃、本周活跃、2周内活跃、1月/2月/3月内活跃、半年前活跃、离线。
- 未识别到招聘者状态时默认放行，避免误杀。
- 配置页新增招聘者状态下拉多选组件，求职方案同步保存该配置。

## [1.2.1] - 2026-12-12

### 修复
- 修复列表扫描下拉过轻、过慢、到底无法触发加载更多的问题：
  - 单次滚动步长提升到约 0.92 屏，并校验滚动偏移量；
  - 触底后使用 fling 惯性 + 两次高速上滑手势强制触发「加载更多」；
  - 列表扫描阶段采用 0.7~1.1 秒的快速循环，扫描速度显著提升。
- 修复「关于」页面闪退：改用位图资源展示图标，避免 painterResource 直接加载 adaptive-icon XML 导致崩溃。
- 修复地区匹配不完整：输入省份（如「四川」）现在可自动匹配下辖城市（如「成都」），覆盖全国 31 个省级行政区的地级市。

### 优化
- 配置页面视觉重构：分区卡片、编号徽标、层级化标题与说明、圆角输入框，信息层级更清晰。

## [1.2.0] - 2026-12-12

### 新增
- 全新应用图标，由作者原创设计，提供自适应图标与各密度圆角/圆形图标。
- 新增「关于」页面：作者信息、模块信息、功能概览、开源致谢与使用声明。
- 每日投递上限默认值调整为 150，与 BOSS 直聘官方上限一致。

### 修复
- 修复职位列表页扫描后不自动下滑的问题：
  - 重写滚动逻辑，先定位面积最大的可垂直滚动容器；
  - 依次尝试 `scrollBy`、`smoothScrollBy`、真实手势注入三种策略，并验证滚动偏移量是否真正变化；
  - 未识别到岗位卡片时也会尝试下滑，避免卡在当前屏。
- 修复关键词分隔符只识别部分逗号的问题：现同时支持中英文逗号、顿号、分号、竖线与换行。

### 优化
- 新增 BOSS 官方每日上限检测：精确文案 + 模糊规则双重匹配，命中后自动停机并提示。
- 优化打招呼流程：自动识别带输入框的打招呼面板并点击发送，随后返回列表。
- 上限提示与停机日志只记录一次，避免日志刷屏。

## [1.1.0] - 2026-12-12

### 新增
- 完整的 Hook 自动化引擎：职位列表扫描、详情页过滤、自动沟通、自动返回、自动下滑。
- ContentProvider 跨进程通信，控制端与 Hook 端状态实时同步。
- BOSS 内 Material 3 悬浮控制窗，可拖拽、一键启停、实时统计。
- 多套求职配置方案保存与切换。
- 公司黑名单管理与常见外包公司一键导入。
- 历史投递去重库。

### 修复
- 修复 `xposed_init` 入口类名错误导致模块不生效的问题。

## [1.0.0] - 2026-12-11

### 新增
- 项目初始化：Material 3 控制端、Room 数据库、过滤引擎、基础 Hook 入口。
