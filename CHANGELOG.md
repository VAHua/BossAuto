# Changelog

## [1.6.9] - 2026-12-23

### 更新内容
- 新增：同时提供 Root 版（LSPosed / Zygisk）与免Root 版（NPatch / LSPatch 内置）两个独立安装包：`BOSS_Auto_v1.6.9.apk` 与 `BOSS_Auto_Rootless_v1.6.9.apk`
- 新增：免Root 版使用独立包名 `io.github.vahuaer.bosshelper.rootless`、独立 Provider Authority 与回环端口（46341-46348），可与 Root 版同时安装、互不冲突
- 改进：Root 版与免Root 版自动更新分别匹配对应的 Release APK 资产，避免下载错包
- 改进：新手向导与帮助中心新增 NPatch / LSPatch 免Root 模式说明，并区分 Root / 免Root 安装步骤
- 优化：Root 版保留完整 LSPosed / Zygisk 能力，免Root 版可直接作为模块嵌入目标应用

## [1.6.8] - 2026-12-23

### 更新内容
- 新增：适配 LSPatch / NPatch 等免 Root 内置模块方案，可将模块嵌入目标应用 APK 使用
- 新增：Hook 入口增加主进程过滤，避免 LSPatch / NPatch 在子进程重复初始化
- 改进：自动识别 LSPosed / Zygisk / LSPatch / NPatch 运行模式并在控制端仪表盘与诊断中心显示
