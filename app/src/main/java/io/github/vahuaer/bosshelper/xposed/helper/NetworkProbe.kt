package io.github.vahuaer.bosshelper.xposed.helper

import android.app.AndroidAppHelper
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * L2 调研用网络探针：
 * Hook OkHttp 的 RealCall，把与「沟通/投递」相关的请求 URL 与表单参数写入日志，
 * 用于定位 BOSS 内部的沟通接口。默认关闭，仅在需要分析接口时开启。
 *
 * 注意：日志可能包含岗位 ID 等参数，请勿公开分享含个人信息的日志。
 */
object NetworkProbe {

    private const val TAG = "BOSS Auto [Net]"

    private val KEYWORDS = listOf(
        "chat", "greet", "communicate", "apply", "deliver", "sendmsg", "send"
    )

    @Volatile
    var enabled: Boolean = false

    fun install(classLoader: ClassLoader) {
        try {
            val realCall = XposedHelpers.findClass("okhttp3.RealCall", classLoader)
            val hook = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    try {
                        logCall(param.thisObject)
                    } catch (t: Throwable) {
                        XposedBridge.log("$TAG log error: ${t.message}")
                    }
                }
            }
            XposedBridge.hookAllMethods(realCall, "execute", hook)
            XposedBridge.hookAllMethods(realCall, "enqueue", hook)
            XposedBridge.log("$TAG installed on ${realCall.name}")
        } catch (t: Throwable) {
            XposedBridge.log("$TAG install failed: ${t.message}")
        }
    }

    private fun logCall(call: Any) {
        val request = XposedHelpers.callMethod(call, "request") ?: return
        val url = XposedHelpers.callMethod(request, "url")?.toString() ?: return
        val lower = url.lowercase()
        if (KEYWORDS.none { lower.contains(it) }) return

        val method = XposedHelpers.callMethod(request, "method") as? String ?: "?"
        val body = bodyToString(XposedHelpers.callMethod(request, "body"))
        val line = "$method $url" + if (body.isNotEmpty()) " | $body" else ""

        XposedBridge.log("$TAG $line")

        // 同步到控制端日志，方便直接复制
        try {
            val app = AndroidAppHelper.currentApplication()
            if (app != null) {
                IpcClient.reportLogAndStat(
                    context = app,
                    type = "NET",
                    message = line.take(1500)
                )
            }
        } catch (t: Throwable) {
            XposedBridge.log("$TAG forward log failed: ${t.message}")
        }
    }

    private fun bodyToString(body: Any?): String {
        if (body == null) return ""
        return try {
            val className = body.javaClass.name
            if (className.contains("FormBody")) {
                val size = XposedHelpers.callMethod(body, "size") as? Int ?: 0
                val sb = StringBuilder()
                for (i in 0 until size.coerceAtMost(40)) {
                    val name = XposedHelpers.callMethod(body, "name", i) as? String ?: ""
                    val value = XposedHelpers.callMethod(body, "value", i) as? String ?: ""
                    sb.append(name).append('=').append(value.take(150)).append('&')
                }
                sb.toString().trimEnd('&')
            } else if (className.contains("MultipartBody")) {
                "[multipart]"
            } else {
                body.toString().take(300)
            }
        } catch (t: Throwable) {
            ""
        }
    }
}
