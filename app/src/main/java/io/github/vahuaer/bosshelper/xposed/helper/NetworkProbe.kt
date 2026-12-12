package io.github.vahuaer.bosshelper.xposed.helper

import android.app.AndroidAppHelper
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * L2 调研用网络探针。
 *
 * 为了适配不同 BOSS 版本（OkHttp 可能被 R8 混淆），同时 Hook 多个层：
 *   1. okhttp3.RealCall.execute / enqueue
 *   2. okhttp3.OkHttpClient.newCall
 *   3. okhttp3.internal.http.RealInterceptorChain.proceed
 *   4. okhttp3.Request$Builder.build
 *   5. java.net.URL.openConnection（兜底）
 *
 * 开启后抓取：
 *   - URL 含 chat / greet / communicate / apply / deliver / send 等关键字的请求
 *   - 发往 zhipin / bosszhipin 域名的所有 POST 请求
 *
 * 抓取结果写入 Xposed 日志，同时同步到控制端日志（类型 NET / INFO）。
 * 默认关闭，仅用于定位内部沟通接口。
 */
object NetworkProbe {

    private const val TAG = "BOSS Auto [Net]"

    private val KEYWORDS = listOf(
        "chat", "greet", "communicate", "apply", "deliver", "sendmsg", "send", "message"
    )

    private val installedHooks = mutableListOf<String>()
    private var installed = false

    private val recentLogs = HashMap<String, Long>()
    private var loggedCount = 0

    @Volatile
    var enabled: Boolean = false
        set(value) {
            val wasEnabled = field
            field = value
            if (value && !wasEnabled) {
                recentLogs.clear()
                loggedCount = 0
                report(
                    "INFO",
                    if (installedHooks.isEmpty()) {
                        "网络探针已开启，但未找到 OkHttp 类（可能被混淆或使用其他网络库）"
                    } else {
                        "网络探针已开启，已挂载：${installedHooks.joinToString()}"
                    }
                )
                report("INFO", "请在 BOSS 直聘内手动点击一次「立即沟通」，然后回到这里查看 [NET] 日志")
            }
        }

    fun install(classLoader: ClassLoader) {
        if (installed) return
        installed = true

        // OkHttp 3.x
        val realCall = findClass(classLoader, "okhttp3.RealCall")
        if (realCall != null) {
            if (hookRealCall(realCall, "okhttp3.RealCall")) {
                installedHooks.add("okhttp3.RealCall")
            }
        }
        // OkHttp 4.x
        val realCall4 = findClass(classLoader, "okhttp3.internal.connection.RealCall")
        if (realCall4 != null) {
            if (hookRealCall(realCall4, "okhttp3.internal.connection.RealCall")) {
                installedHooks.add("okhttp3.internal.connection.RealCall")
            }
        }

        val okHttpClient = findClass(classLoader, "okhttp3.OkHttpClient")
        if (okHttpClient != null) {
            val hook = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    try {
                        logRequest(param.args.firstOrNull())
                    } catch (t: Throwable) {
                        logError(t)
                    }
                }
            }
            if (hookAll(okHttpClient, "newCall", hook)) {
                installedHooks.add("okhttp3.OkHttpClient.newCall")
            }
        }

        val chain = findClass(classLoader, "okhttp3.internal.http.RealInterceptorChain")
        if (chain != null) {
            val hook = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    try {
                        logRequest(XposedHelpers.callMethod(param.thisObject, "request"))
                    } catch (t: Throwable) {
                        logError(t)
                    }
                }
            }
            if (hookAll(chain, "proceed", hook)) {
                installedHooks.add("RealInterceptorChain.proceed")
            }
        }

        val requestBuilder = findClass(classLoader, "okhttp3.Request\$Builder")
        if (requestBuilder != null) {
            val hook = object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    try {
                        logRequest(param.result)
                    } catch (t: Throwable) {
                        logError(t)
                    }
                }
            }
            if (hookAll(requestBuilder, "build", hook)) {
                installedHooks.add("Request.Builder.build")
            }
        }

        val urlClass = findClass(classLoader, "java.net.URL")
        if (urlClass != null) {
            val hook = object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    try {
                        val url = param.thisObject?.toString() ?: return
                        if (url.contains("zhipin", ignoreCase = true)) {
                            logUrlOnly(url)
                        }
                    } catch (t: Throwable) {
                        logError(t)
                    }
                }
            }
            if (hookAll(urlClass, "openConnection", hook)) {
                installedHooks.add("java.net.URL.openConnection")
            }
        }

        XposedBridge.log(
            "$TAG class check: " +
                "RealCall3=${findClass(classLoader, "okhttp3.RealCall") != null}, " +
                "RealCall4=${findClass(classLoader, "okhttp3.internal.connection.RealCall") != null}, " +
                "OkHttpClient=${findClass(classLoader, "okhttp3.OkHttpClient") != null}, " +
                "Chain=${findClass(classLoader, "okhttp3.internal.http.RealInterceptorChain") != null}, " +
                "RequestBuilder=${findClass(classLoader, "okhttp3.Request\$Builder") != null}"
        )
        XposedBridge.log("$TAG install done, hooks=${installedHooks.joinToString()}")
    }

    private fun hookRealCall(clazz: Class<*>, label: String): Boolean {
        val hook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (!enabled) return
                try {
                    logRequest(XposedHelpers.callMethod(param.thisObject, "request"))
                } catch (t: Throwable) {
                    logError(t)
                }
            }
        }
        val execute = hookAll(clazz, "execute", hook)
        val enqueue = hookAll(clazz, "enqueue", hook)
        XposedBridge.log("$TAG $label execute=$execute enqueue=$enqueue")
        return execute || enqueue
    }

    private fun findClass(classLoader: ClassLoader, name: String): Class<*>? {
        return try {
            XposedHelpers.findClass(name, classLoader)
        } catch (t: Throwable) {
            null
        }
    }

    private fun hookAll(clazz: Class<*>, methodName: String, hook: XC_MethodHook): Boolean {
        return try {
            XposedBridge.hookAllMethods(clazz, methodName, hook).isNotEmpty()
        } catch (t: Throwable) {
            false
        }
    }

    private fun logRequest(request: Any?) {
        if (request == null || !enabled) return
        val url = XposedHelpers.callMethod(request, "url")?.toString() ?: return
        if (url.isBlank()) return

        val method = (XposedHelpers.callMethod(request, "method") as? String) ?: "?"
        val host = try {
            XposedHelpers.callMethod(
                XposedHelpers.callMethod(request, "url"),
                "host"
            )?.toString() ?: ""
        } catch (t: Throwable) {
            ""
        }

        val lower = url.lowercase()
        val isKeyword = KEYWORDS.any { lower.contains(it) }
        val isZhipin = host.contains("zhipin", ignoreCase = true) ||
            host.contains("bosszhipin", ignoreCase = true)
        val isPost = method.equals("POST", true)

        if (!(isKeyword || (isZhipin && isPost))) return

        val key = "$method ${url.substringBefore('?')}"
        if (!allowLog(key)) return

        val body = bodyToString(XposedHelpers.callMethod(request, "body"))
        val line = "$method $url" + if (body.isNotEmpty()) " | $body" else ""
        report("NET", line.take(1500))
    }

    private fun logUrlOnly(url: String) {
        val key = "GET ${url.substringBefore('?')}"
        if (!allowLog(key)) return
        report("NET", "URL $url")
    }

    private fun allowLog(key: String): Boolean {
        if (loggedCount >= 120) return false
        val now = System.currentTimeMillis()
        val last = recentLogs[key] ?: 0L
        if (now - last < 2500L) return false
        recentLogs[key] = now
        loggedCount++
        return true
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
                    sb.append(name).append('=').append(value.take(160)).append('&')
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

    private fun logError(t: Throwable) {
        XposedBridge.log("$TAG log error: ${t.message}")
    }

    private fun report(type: String, message: String) {
        XposedBridge.log("$TAG $message")
        try {
            val app = AndroidAppHelper.currentApplication()
            if (app != null) {
                IpcClient.reportLogAndStat(app, type, message)
            }
        } catch (t: Throwable) {
            XposedBridge.log("$TAG forward log failed: ${t.message}")
        }
    }
}
