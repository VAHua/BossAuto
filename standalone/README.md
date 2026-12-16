# BOSS Auto Zygisk 独立版

> [!CAUTION]
> **非常重要：务必使用 HMS-OSS 或类似的隐藏模块对本模块进行隐藏，防止被 BOSS 直聘官方检测到。**

这是 BOSS Auto 的 Zygisk 独立注入版本，不依赖 LSPosed。  
它使用 **Zygisk + LSPlant + Dobby**，在 BOSS 直聘进程启动时加载 `classes.dex` 并安装 Hook。

> 控制端 APK 仍然需要安装，用于配置规则、上传简历、AI 设置、查看日志和统计数据。  
> Hook 端通过原有的 `ContentProvider` 与控制端通信。
>
> ⚠️ **不要同时启用 LSPosed 版和 Zygisk 版**，否则 BOSS 会被重复 Hook。使用 Zygisk 版时，请在 LSPosed 中停用 BOSS Auto 对 BOSS 直聘的作用域。

## 产物

构建后得到：

```
dist/BOSS_Auto_Zygisk_v<version>.zip
```

Zip 结构：

```
module.prop
classes.dex
zygisk/arm64-v8a.so
zygisk/armeabi-v7a.so
```

## 安装

1. 确保 Magisk / KernelSU 已启用 Zygisk（或使用 Zygisk Next / NeoZygisk）。
2. 在 Magisk / KernelSU 中刷入 `BOSS_Auto_Zygisk_v<version>.zip`。
3. 重启手机。
4. 安装控制端 APK（`BOSS_Auto_v<version>.apk`）。
5. 强制停止 BOSS 直聘。
6. 打开 BOSS 直聘，进入职位列表页，在悬浮窗或控制端点击开始。

## 功能

Zygisk 版与 LSPosed 版共用同一套 Hook 逻辑，控制端功能完全一致：

- 简历中心：PDF / DOCX / TXT 上传、AI 核心技能 / 工作经验 / 教育背景分析、个性化自我介绍生成
- AI 设置：硅基流动 / 讯飞星火 / 火山引擎 / 任意 OpenAI 兼容接口
- AI 聊天处理：最近 20 条聊天记录判断继续沟通 / 拒绝 / 婉拒 / 约面试 / 发简历
- 拒绝与婉拒只记录不回复，HR 提到简历自动发附件简历并匹配多份简历
- BOSS 官方经验 / 学历要求过滤、同公司本地去重
- 投递趋势、岗位分布、地区分布可视化分析
- Miuix 控制端 UI
- 自动检测 GitHub Release 新版本并在仪表盘 / 关于页提示

## 构建

```powershell
powershell -ExecutionPolicy Bypass -File tools/build_zygisk.ps1
```

首次构建需要：

- Android NDK `25.1.8937393`
- CMake `3.22.1`
- JDK 17 或 21

## 日志

```bash
adb logcat -s BossAutoZygisk BossAutoStandalone
```

关键日志：

- `Target app: com.hpbr.bosszhipin`
- `LSPlant initialization ...`
- `XposedBridge natives registered`
- `StandaloneEntry.init executed`
- `BOSS Auto: Initializing Hook Engine for com.hpbr.bosszhipin`

## 说明

- 独立版与 LSPosed 版共用同一套 Hook 逻辑，代码位于 `app/src/main/java/io/github/vahuaer/bosshelper/xposed`。
- `standalone/src/main/java/de/robv/android/xposed` 是精简的 Xposed API 兼容层。
- `standalone/src/main/java/io/github/vahuaer/bosshelper/data/ConfigRepository.kt` 与 `ipc/IpcContract.kt` 是共享代码的副本，修改主工程时请同步。
- 设备或账号已被平台限制时，本模块无法解除限制；请通过官方渠道申诉。
- Zygisk、LSPlant、inline hook 和 DEX 注入仍然可能被检测，不能保证绝对安全。
