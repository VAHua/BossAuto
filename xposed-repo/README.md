# BOSS Auto

BOSS 直聘全自动投递简历的 LSPosed / Xposed 模块，控制端采用 Material 3 设计。

- 作者：**by.酷安：苏格拉没有底寻雾启示**
- 源码：https://github.com/VAHua/BossAuto
- 作用域：`com.hpbr.bosszhipin`
- 环境：Android 8.0+ / LSPosed（或 Xposed）/ BOSS 直聘

## 功能

- 岗位名称包含词、排除词，岗位详情包含/排除关键词
- 地区模糊匹配（输入省份自动匹配下辖城市）、薪酬区间（上下限，支持单边留空）
- 招聘者活跃状态多选过滤：在线 / 今日活跃 / 3日内活跃 / 本周活跃等
- 公司黑名单、历史投递去重、多套求职方案
- L2 后端直投：直接调用 BOSS 内部加好友链路，无需进入聊天页
- 自定义招呼语：随直投请求发送，作为聊天首条消息
- 先预加载列表到底部再回到顶部，自动下滑加载更多
- BOSS 内可拖拽、可最小化的 Material 3 悬浮控制窗，一键启停
- 实时日志、扫描/匹配/成功/跳过/失败仪表盘
- 后台/锁屏持续运行；随机延迟防风控；每日 150 次上限 + 官方上限提示自动停机

## 安装

1. 安装 APK
2. LSPosed 中启用模块并勾选作用域 **BOSS 直聘**
3. 强制停止 BOSS 直聘
4. 打开 BOSS Auto 配置规则并保存
5. 打开 BOSS 直聘职位列表页，悬浮窗点「开始自动投递」

## 温馨提示

本模块仅用于提升个人求职投递效率，请遵守 BOSS 直聘用户协议，自动化操作存在账号风控风险，请合理设置延迟与每日上限，使用风险自负。本项目与 BOSS 直聘官方无任何关联。

## 安全建议

- 设备或账号已被平台限制时，本模块无法解除限制，请通过官方渠道申诉。
- 每日建议 20-40 次，间隔 4-9 秒，并开启随机长休息与运行时段。
- 多条招呼语可用单独一行 `---` 分隔，随机轮换。
- 不需要时关闭悬浮窗；LSPosed 中配合隐藏 / DenyList / Shamiko 使用。

## 支持作者

如果这个项目对你有帮助，欢迎请作者喝杯咖啡。应用内「关于」页已内置微信与支付宝赞赏码。

## 开源致谢

- Xposed Framework / XposedBridge API（rovo89 及社区，Apache-2.0）
- LSPosed（LSPosed Developers，GPL-3.0）
- AndroidX / Jetpack Compose / Material Components（Google，Apache-2.0）
- Room、Kotlin、Kotlin Coroutines（Google / JetBrains，Apache-2.0）

本项目以 GPL-3.0 开源。
