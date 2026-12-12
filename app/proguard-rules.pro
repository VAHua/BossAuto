# BOSS Auto ProGuard rules
# 保持 Xposed 入口类不被混淆（当前 release 未开启混淆，保留以备后续启用）
-keep class io.github.vahuaer.bosshelper.xposed.** { *; }
