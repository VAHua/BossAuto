package io.github.vahuaer.bosshelper.standalone

import de.robv.android.xposed.XposedBridge
import io.github.vahuaer.bosshelper.xposed.BossHookEngine
import io.github.vahuaer.bosshelper.xposed.HookRuntime
import io.github.vahuaer.bosshelper.xposed.helper.F1ListRefresher
import io.github.vahuaer.bosshelper.xposed.helper.NetworkProbe

/**
 * Zygisk 独立版入口：由 native 在目标进程加载 DEX 后调用。
 */
object StandaloneEntry {
    @JvmStatic
    fun init(classLoader: ClassLoader, packageName: String) {
        XposedBridge.log("BOSS Auto Standalone: init for $packageName")
        if (packageName != "com.hpbr.bosszhipin") return
        NetworkProbe.install(classLoader)
        F1ListRefresher.install(classLoader)
        BossHookEngine.initHook(classLoader, packageName, HookRuntime.MODE_ZYGISK)
    }
}
