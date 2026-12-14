<p align="center">
  <img src="design/boss_help.png" width="160" alt="BOSS Auto">
</p>

<h1 align="center">BOSS Auto</h1>

<p align="center">
  BOSS 直聘全自动投递简历的 LSPosed / Xposed 模块，控制端采用 Material 3 设计。
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-brightgreen" alt="Platform">
  <img src="https://img.shields.io/badge/Framework-LSPosed%20%7C%20Xposed-8A2BE2" alt="Framework">
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF" alt="Kotlin">
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-4285F4" alt="Compose">
  <img src="https://img.shields.io/badge/License-GPL--3.0-blue" alt="License">
</p>

---

> 作者：**by.酷安：苏格拉没有底寻雾启示**
> 包名：`io.github.vahuaer.bosshelper`
> 仓库：https://github.com/VAHua/BossAuto

## ✨ 项目简介

**BOSS Auto** 是一个运行在 LSPosed / Xposed 环境下的 BOSS 直聘辅助模块。它通过 Hook 注入 BOSS 直聘进程，自动扫描职位列表、打开职位详情、按规则过滤岗位并自动发起沟通，同时把扫描、投递、跳过、失败等状态实时回传给独立的 Material 3 控制端 App。

- 控制端 App：Material 3 设计，负责任务开关、规则配置、实时日志、仪表盘统计、黑名单与去重管理。
- Hook 端：注入 BOSS 直聘，负责页面识别、元素提取、过滤判断、模拟点击与下滑。
- 双端通过 `ContentProvider` 做跨进程通信，数据统一落在 Room 数据库。

> ⚠️ 本项目仅用于学习 Android Hook 技术及提升个人求职投递效率，请遵守 BOSS 直聘用户协议与相关法律法规，使用风险自负。

## 🚀 功能特性

### 精准过滤

| 功能 | 说明 |
| --- | --- |
| 岗位名称包含词 | 名称包含任意一个词才投递，留空不限制 |
| 岗位名称排除词 | 名称包含任意一个词直接跳过 |
| 岗位详情排除关键词 | 进入详情页后检测正文，命中即跳过并返回 |
| 岗位详情包含关键词 | 要求详情正文必须包含指定词（选填） |
| 地区匹配 | 支持省份 / 城市 / 区级模糊匹配；输入省份会自动匹配下辖城市（如「四川」匹配「成都」） |
| 薪酬区间 | 下限、上限双输入框，单边留空即单边不限，自动换算 K / 万 / 日薪 |
| 公司黑名单 | 手动添加，支持一键导入常见外包公司 |
| 历史投递去重 | 自动记录已投递岗位，重复岗位不再打扰 |

关键词分隔符同时支持：**中文逗号 `，`、英文逗号 `,`、顿号 `、`、分号 `;` `；`、竖线 `|`、换行**。

### 自动化与防风控

- **L2 后端直投**：直接调用 BOSS 内部的加好友 / 发起沟通链路，无需进入聊天页，后台也能完成投递。
- **自定义招呼语**：在配置页填写后随直投请求发送，作为聊天首条消息；留空则使用岗位默认招呼语。
- **预加载列表**：先滑动到底部加载更多岗位，再回到顶部开始筛选投递，减少重复滚动。
- **智能下滑**：多策略滚动（直接滚动 / 平滑滚动 / 真实手势注入），自动加载下一页岗位。
- **随机延迟**：每次操作间隔在设定区间内随机抖动，模拟真人浏览。
- **每日上限**：默认 150 次（与 BOSS 官方上限一致），达到后自动停机。
- **官方上限识别**：自动检测「今日沟通人数已达上限」「沟通次数已用完」等提示，命中后立即停止任务。
- **后台保活**：切后台或锁屏后继续运行，配合控制端前台服务与唤醒锁。
- **打招呼弹层处理**：自动识别带输入框的打招呼面板并点击「发送」。

### 控制端（Material 3）

- 仪表盘：扫描 / 匹配 / 成功 / 跳过 / 失败五项统计、今日投递进度、实时日志（按级别筛选、一键复制导出、清空）。
- 配置页：全部规则可视化编辑、实时生效、支持保存与一键切换多套求职方案。
- 黑名单页：公司黑名单管理 + 历史投递去重库查看与清理。
- 关于页：版本信息、功能概览、开源致谢与使用声明。
- **BOSS 内悬浮控制窗**：注入 BOSS 直聘界面，可拖拽、可最小化为悬浮球，实时显示统计并一键开始 / 暂停，无需系统悬浮窗权限。

## 📱 环境要求

- Android 8.0（API 26）及以上（模块最低支持 API 24）
- 已安装并激活 **LSPosed**（推荐）或原版 Xposed
- 已安装 **BOSS 直聘**（`com.hpbr.bosszhipin`）

## 📦 安装与使用

1. 下载并安装 `BOSS Auto` APK。
2. 打开 **LSPosed** → 模块 → 启用 **BOSS Auto**。
3. 在作用域中勾选 **BOSS 直聘（com.hpbr.bosszhipin）**。
4. **强制停止 BOSS 直聘**（必须，确保模块重新加载）。
5. 打开 **BOSS Auto** → 「配置」页填写筛选规则 → 点击「保存并实时生效配置」。
6. 打开 BOSS 直聘，进入职位列表页。
7. 在悬浮窗点击「开始自动投递」即可。

> 建议首次使用时把随机间隔设置得大一些（例如 3000–6000 ms），并先观察日志确认过滤规则符合预期。

## 🧩 Zygisk 独立版（实验性）

除了 LSPosed 模块，本仓库还提供 **Zygisk 独立版**：不需要 LSPosed，直接通过 Magisk / KernelSU 刷入。

- 原理：Zygisk + LSPlant + Dobby，在 BOSS 进程内加载 `classes.dex` 并安装 Hook
- 产物：`BOSS_Auto_Zygisk_v<version>.zip`
- 控制端 APK 仍需安装，用于配置、日志和统计
- 构建：`powershell -ExecutionPolicy Bypass -File tools/build_zygisk.ps1`
- 详细说明：[standalone/README.md](standalone/README.md)

> Zygisk 版为实验性功能，尚未经过完整真机验证；Zygisk / inline hook / DEX 注入仍然可能被检测。  
> **不要同时启用 LSPosed 版和 Zygisk 版**，否则 BOSS 会被重复 Hook。

## 🔧 构建

```bash
git clone https://github.com/VAHua/BossAuto.git
cd BossAuto
./gradlew assembleRelease
```

产物路径：`app/build/outputs/apk/release/app-release.apk`

- JDK：17 或 21（推荐 Android Studio 内置 JBR）
- Android SDK：compileSdk 34
- 若需要在本地生成签名版 Release，在项目根目录创建 `keystore.properties`：

```properties
storeFile=keystore/your.jks
storePassword=******
keyAlias=your_alias
keyPassword=******
```

未提供签名配置时会自动回退为 debug 签名（便于 CI 构建）。

## 🏗️ 项目结构

```
app/src/main/java/io/github/vahuaer/bosshelper/
├── BossApplication.kt
├── data/                 # Room 数据库、实体、DAO、配置仓库
├── ipc/                  # ContentProvider 跨进程通信
├── ui/                   # Material 3 控制端（Compose）
│   ├── MainActivity.kt
│   ├── screens/          # 仪表盘 / 配置 / 黑名单 / 关于
│   └── theme/
└── xposed/               # Hook 注入端
    ├── HookMain.kt       # LSPosed 入口
    ├── BossHookEngine.kt # 页面状态机与自动化引擎
    └── helper/           # 过滤引擎 / 滚动 / 悬浮窗 / IPC 客户端 / 防风控
```

## ❤️ 支持作者

如果这个项目对你有帮助，欢迎请作者喝杯咖啡。应用内「关于」页已内置微信与支付宝赞赏码，点击即可放大扫码。

## 🙏 开源致谢

本项目站在这些优秀开源项目的肩膀上，向所有原作者与社区贡献者致敬：

- **Xposed Framework / XposedBridge API** —— 作者 [rovo89](https://github.com/rovo89) 及社区贡献者，Apache License 2.0。为本模块提供 Hook 基础 API。
- **LSPosed** —— [LSPosed Developers](https://github.com/LSPosed/LSPosed)，GPL-3.0。现代 Xposed 框架实现与模块加载环境。
- **AndroidX / Jetpack Compose / Material Components for Android** —— Google，Apache License 2.0。控制端界面与 Material 3 设计体系。
- **Room Persistence Library** —— Google，Apache License 2.0。本地日志、统计、黑名单与去重数据存储。
- **Kotlin / Kotlin Coroutines** —— JetBrains，Apache License 2.0。
- 图标设计：作者 **苏格拉没有底寻雾启示** 原创设计。

## 🛡️ 安全使用建议

- **设备或账号已被平台限制时，本模块无法解除限制**，请通过 BOSS 官方渠道申诉，不要在同一设备上反复尝试。
- 每日投递建议控制在 **20-40 次**，不要长期跑满官方上限。
- 操作间隔建议 **4-9 秒**，并开启「随机长休息」与「运行时段」（如 9-23 点）。
- 自定义招呼语建议准备多条，用单独一行 `---` 分隔，每次随机选择。
- 不需要悬浮窗时建议关闭，减少 BOSS 界面内的额外 View。
- 在 LSPosed 中尽量使用隐藏 / DenyList，并配合 Shamiko、Zygisk Next 等环境；不要给 BOSS 授予无关权限。
- 自动化操作存在账号与设备风控风险，请自行评估并遵守平台规则。

## ⚠️ 免责声明

1. 本模块仅用于个人学习与求职效率提升，不得用于商业用途或恶意刷量。
2. 自动化操作可能触发 BOSS 直聘账号风控，请合理设置随机延迟与每日上限。
3. 本项目与 BOSS 直聘官方无任何关联，因使用本模块产生的一切后果由使用者自行承担。
4. 请遵守所在地区法律法规及目标应用的用户协议。

## 📄 License

本项目基于 **GNU General Public License v3.0** 开源，详见 [LICENSE](LICENSE)。
