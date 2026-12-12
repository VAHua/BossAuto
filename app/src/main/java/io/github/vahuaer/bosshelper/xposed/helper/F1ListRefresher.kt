package io.github.vahuaer.bosshelper.xposed.helper

import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.lang.ref.WeakReference

/**
 * 后台加载更多岗位：
 * BOSS 的 F1 推荐流由 f40.a（Presenter）负责分页加载，x0() 即「加载下一页」。
 *
 * 这里只捕获 Presenter 实例，并在后台调用它自己的 x0()，
 * 让 BOSS 用自身的网络栈、登录态和签名继续拉取下一页，
 * 新岗位会进入 Adapter，随后由 L2 直投处理。
 */
object F1ListRefresher {

    private const val TAG = "BOSS Auto [BgLoad]"

    private var presenterRef: WeakReference<Any>? = null
    private var installed = false

    fun install(classLoader: ClassLoader) {
        if (installed) return
        installed = true

        // 混淆后的 F1 Presenter
        val presenterClass = findClass(classLoader, "f40.a") ?: run {
            XposedBridge.log("$TAG f40.a not found")
            return
        }

        try {
            XposedBridge.hookAllConstructors(presenterClass, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    presenterRef = WeakReference(param.thisObject)
                    XposedBridge.log("$TAG captured presenter: ${param.thisObject.javaClass.name}")
                }
            })
            installed = true
        } catch (t: Throwable) {
            XposedBridge.log("$TAG hook constructor failed: ${t.message}")
        }

        // 首次加载 / 加载更多时也刷新引用，兜底
        for (methodName in listOf("x0", "C0", "C")) {
            try {
                val unhooks = XposedBridge.hookAllMethods(
                    presenterClass,
                    methodName,
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            presenterRef = WeakReference(param.thisObject)
                        }
                    }
                )
                if (unhooks.isNotEmpty()) {
                    XposedBridge.log("$TAG hook $methodName ok")
                }
            } catch (t: Throwable) {
                XposedBridge.log("$TAG hook $methodName failed: ${t.message}")
            }
        }
    }

    fun triggerLoadMore(): Boolean {
        val presenter = presenterRef?.get() ?: return false
        return try {
            XposedHelpers.callMethod(presenter, "x0")
            XposedBridge.log("$TAG x0() invoked on ${presenter.javaClass.name}")
            true
        } catch (t: Throwable) {
            XposedBridge.log("$TAG x0() failed: ${t.message}")
            false
        }
    }

    private fun findClass(classLoader: ClassLoader, name: String): Class<*>? {
        return try {
            XposedHelpers.findClass(name, classLoader)
        } catch (t: Throwable) {
            null
        }
    }
}
