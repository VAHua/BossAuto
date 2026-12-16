package io.github.vahuaer.bosshelper.xposed

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage
import io.github.vahuaer.bosshelper.xposed.helper.F1ListRefresher
import io.github.vahuaer.bosshelper.xposed.helper.NetworkProbe

class HookMain : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName == "com.hpbr.bosszhipin") {
            XposedBridge.log("BOSS Auto: Successfully hooked BossZhipin package: ${lpparam.packageName}")
            NetworkProbe.install(lpparam.classLoader)
            F1ListRefresher.install(lpparam.classLoader)
            BossHookEngine.initHook(lpparam.classLoader, lpparam.packageName, HookRuntime.MODE_LSPOSED)
        }
    }
}
