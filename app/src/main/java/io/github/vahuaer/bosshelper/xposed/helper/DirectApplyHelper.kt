package io.github.vahuaer.bosshelper.xposed.helper

import android.app.Activity
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.lang.reflect.Proxy

/**
 * L2 后端直投：直接调用 BOSS 内部的「加好友 / 发起沟通」链路。
 *
 * 原理：
 *   1. 从列表 Adapter 数据中取 bossId / jobId / securityId / expectId / lid / friendSource
 *   2. 构造 CreateFriendManager.FriendParams
 *   3. 调用 CreateFriendManager.h(params, callback)
 *   4. BOSS 内部会构造 BossCreateFriendRequest（zpjob/chat/add/friend），
 *      复用 App 自己的 Cookie / 签名 / 拦截器发起请求
 *
 * 注意：这仍然属于调用目标 App 的内部实现，随版本变化可能失效。
 */
object DirectApplyHelper {

    data class Result(val invoked: Boolean, val reason: String)

    /**
     * 直投进行中时抑制 BOSS 的页面跳转（成功后 CreateFriendManager 会跳到聊天页）。
     * 由 j3.c Hook 读取，避免后台启动 Activity 失败以及多余的页面切换。
     */
    @Volatile
    var suppressNavigation: Boolean = false

    fun apply(
        activity: Activity,
        job: AdapterDataExtractor.RawJob,
        greeting: String = "",
        onResult: (Boolean, String) -> Unit
    ): Result {
        if (job.friendId.isBlank() || job.jobId.isBlank() || job.securityId.isBlank()) {
            return Result(false, "缺少 bossId/jobId/securityId")
        }

        return try {
            suppressNavigation = true
            val classLoader = activity.classLoader
            val managerClass = XposedHelpers.findClass(
                "com.hpbr.bosszhipin.chat.CreateFriendManager",
                classLoader
            )
            val paramsClass = XposedHelpers.findClass(
                "com.hpbr.bosszhipin.chat.CreateFriendManager\$FriendParams",
                classLoader
            )
            val callbackClass = XposedHelpers.findClass(
                "com.hpbr.bosszhipin.chat.CreateFriendManager\$c",
                classLoader
            )

            val params = XposedHelpers.newInstance(paramsClass)
            callSetter(params, "setFriendId", job.friendId)
            callSetter(params, "setJobId", job.jobId)
            callSetter(params, "setSecurityId", job.securityId)
            callSetter(params, "setExpectId", job.expectId)
            callSetter(params, "setLid", job.lid)
            callSetter(params, "setFriendSource", job.friendSource)
            // 先置 0：避免服务端因“直投”标志强制发送固定默认招呼语
            callSetter(params, "setApplyJobDirectly", 0)
            if (greeting.isNotBlank()) {
                // geek 侧实际使用 GeekCreateFriendRequest.greeting，boss 侧才是 greet
                callSetter(params, "setGreeting", greeting)
                callSetter(params, "setGreet", greeting)
                XposedBridge.log(
                    "BOSS Auto [Direct] setGreeting length=${greeting.length} value=${greeting.take(80)}"
                )
            } else {
                XposedBridge.log("BOSS Auto [Direct] setGreeting skipped: greeting is blank")
            }

            val proxy = Proxy.newProxyInstance(
                classLoader,
                arrayOf(callbackClass)
            ) { _, method, args ->
                val arg = args?.firstOrNull()
                try {
                    suppressNavigation = false
                    when {
                        method.name == "a" -> onResult(true, "ok")
                        method.name == "b" -> onResult(false, describeError(arg))
                        arg != null && arg.javaClass.name.contains("ContactBean") -> onResult(true, "ok")
                        arg != null && arg.javaClass.name.contains("error") -> onResult(false, describeError(arg))
                        method.declaringClass == Any::class.java -> Unit
                        else -> Unit
                    }
                } catch (t: Throwable) {
                    XposedBridge.log("BOSS Auto [Direct] callback error: ${t.message}")
                }
                null
            }

            val manager = XposedHelpers.newInstance(managerClass, activity)
            XposedHelpers.callMethod(manager, "h", params, proxy)
            Result(true, "sent")
        } catch (t: Throwable) {
            suppressNavigation = false
            XposedBridge.log("BOSS Auto [Direct] apply failed: ${t.message}")
            Result(false, t.message ?: t.javaClass.simpleName)
        }
    }

    fun clearNavigationSuppression() {
        suppressNavigation = false
    }

    private fun callSetter(target: Any, name: String, value: Any?) {
        if (value == null) return
        if (value is String && value.isBlank()) return
        try {
            // 直接用反射 invoke，兼容 int 参数（Integer 会自动拆箱）
            val method = target.javaClass.methods.firstOrNull {
                it.name == name && it.parameterTypes.size == 1
            } ?: return
            method.isAccessible = true
            method.invoke(target, value)
        } catch (t: Throwable) {
            XposedBridge.log("BOSS Auto [Direct] $name failed: ${t.message}")
        }
    }

    private fun describeError(error: Any?): String {
        if (error == null) return "unknown"
        return try {
            error.toString().take(200)
        } catch (t: Throwable) {
            error.javaClass.simpleName
        }
    }
}
