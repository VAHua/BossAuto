package io.github.vahuaer.bosshelper.xposed

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage

class HookMain : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName == "com.hpbr.bosszhipin") {
            XposedBridge.log("BOSS Auto: Successfully hooked BossZhipin package: ${lpparam.packageName}")
            BossHookEngine.initHook(lpparam)
        }
    }
}
