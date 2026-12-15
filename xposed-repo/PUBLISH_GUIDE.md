# Xposed 模块仓库发布说明

本目录用于 **Xposed Modules Repo（modules.lsposed.org）** 的模块元数据，与主源码仓库分离。

## 一、提交收录（首次）

1. 打开 https://modules.lsposed.org/submission
2. 选择 **Submit a new package**
3. Package name 填：`io.github.vahuaer.bosshelper`
4. 提交后会自动创建 GitHub Issue
5. 等待 XposedBot 审核，通过后会自动创建仓库：
   `https://github.com/Xposed-Modules-Repo/io.github.vahuaer.bosshelper`
6. 接受邮件 / GitHub 上的协作者邀请，并确认自己有 **Admin** 权限

> ⚠️ **包名前缀校验**：官方要求 `io.github.{github用户名}` 前缀。
> 你的 GitHub 账号是 `VAHua`，而包名是 `io.github.vahuaer`。
> 有两种解决方式：
> - 创建一个名为 `vahuaer` 的 GitHub 组织/账号并把你加入（成员信息需公开）；
> - 或改用域名所有权验证（在域名根添加 TXT 记录 `lsposed-modules-repo-verification=VAHua`）。
> 否则审核可能被拒绝。

## 二、填充模块仓库

把本目录下的文件复制到 `Xposed-Modules-Repo/io.github.vahuaer.bosshelper` 仓库根目录：

- `SUMMARY`（必需）：列表页一句话简介
- `README.md`（必需）：详细说明
- `SOURCE_URL`（推荐）：源码地址

然后在仓库 **Settings / 主页齿轮** 中设置（必须用浏览器，API 没有修改 description 的权限）：

- Description：`BOSS Auto`（**必填**，为空时模块不会出现在 LSPosed 仓库列表）
- Website：`https://github.com/VAHua/BossAuto`
- Topics：`xposed`、`xposed-module`、`lsposed`、`lsposed-module`

> ⚠️ 首次收录失败的常见原因就是 Description 为空。设置完成后，索引构建通常需要 5 分钟到 3 个工作日。

## 三、发布版本

Tag 必须严格为 **`{versionCode}-{versionName}`**，当前版本是：

```
28-1.3.15
```

在 Releases 中创建该 Tag，上传 `BOSS_Auto_v1.3.15.apk`，填写更新日志后发布。
机器人会自动抓取并更新模块列表（约 3 个工作日）。

> 注意：只修改已发布 Release 的 APK 附件不会触发更新，必须新建 Release 或修改 Release 内容。
