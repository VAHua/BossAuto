package io.github.vahuaer.bosshelper.xposed.helper

import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * L2 调研用网络探针（稳定版）。
 *
 * 仅 Hook 已知网络库类，不 Hook ClassLoader，避免影响 BOSS 启动。
 *
 * 支持：
 *   - okhttp3.RealCall.execute / enqueue（OkHttp 3.x）
 *   - okhttp3.internal.connection.RealCall.execute / enqueue（OkHttp 4.x）
 *   - okhttp3.OkHttpClient.newCall
 *   - okhttp3.internal.http.RealInterceptorChain.proceed
 *   - java.net.URL.openConnection（兜底）
 *
 * 抓取范围：URL 含沟通关键字，或发往 zhipin 域名的 POST；自动过滤统计上报域名。
 */
object NetworkProbe {

    private const val TAG = "BOSS Auto [Net]"

    private val KEYWORDS = listOf(
        "chat", "greet", "communicate", "apply", "deliver", "sendmsg", "send", "message", "friend"
    )

    private val ANALYTICS_HOSTS = listOf(
        "shumeng", "umeng", "daa/report", "bugly", "sentry", "firebase", "monitor", "analytics"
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
                        "网络探针已开启，但未找到已知网络类（该版本可能混淆了 OkHttp 或使用其他网络栈）"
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
        if (realCall != null && hookRealCall(realCall, "okhttp3.RealCall")) {
            installedHooks.add("okhttp3.RealCall")
        }

        // OkHttp 4.x
        val realCall4 = findClass(classLoader, "okhttp3.internal.connection.RealCall")
        if (realCall4 != null && hookRealCall(realCall4, "okhttp3.internal.connection.RealCall")) {
            installedHooks.add("okhttp3.internal.connection.RealCall")
        }

        // OkHttpClient.newCall
        val okHttpClient = findClass(classLoader, "okhttp3.OkHttpClient")
        if (okHttpClient != null) {
            val hook = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    logRequest(param.args.firstOrNull())
                }
            }
            if (hookAll(okHttpClient, "newCall", hook)) {
                installedHooks.add("okhttp3.OkHttpClient.newCall")
            }
        }

        // BOSS 14.210 混淆版：okhttp3.f0 = OkHttpClient，newCall 被重命名为 b(Request)
        val obfClient = findClass(classLoader, "okhttp3.f0")
        if (obfClient != null) {
            val hook = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    if (param.args.size == 1) {
                        logRequest(param.args[0])
                    }
                }
            }
            if (hookAll(obfClient, "b", hook)) {
                installedHooks.add("okhttp3.f0.b (OkHttpClient.newCall)")
            }
        }

        // InterceptorChain.proceed
        val chain = findClass(classLoader, "okhttp3.internal.http.RealInterceptorChain")
        if (chain != null) {
            val hook = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    try {
                        logRequest(XposedHelpers.callMethod(param.thisObject, "request"))
                    } catch (t: Throwable) {
                        // ignore
                    }
                }
            }
            if (hookAll(chain, "proceed", hook)) {
                installedHooks.add("RealInterceptorChain.proceed")
            }
        }

        // URLConnection 兜底
        val urlClass = findClass(classLoader, "java.net.URL")
        if (urlClass != null) {
            val hook = object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    try {
                        val url = param.thisObject?.toString() ?: return
                        if (isAnalytics(url)) return
                        if (url.contains("zhipin", ignoreCase = true)) {
                            logUrlOnly(url)
                        }
                    } catch (t: Throwable) {
                        // ignore
                    }
                }
            }
            if (hookAll(urlClass, "openConnection", hook)) {
                installedHooks.add("java.net.URL.openConnection")
            }
        }

        XposedBridge.log("$TAG install done, hooks=${installedHooks.joinToString()}")
    }

    private fun hookRealCall(clazz: Class<*>, label: String): Boolean {
        val hook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (!enabled) return
                try {
                    logRequest(XposedHelpers.callMethod(param.thisObject, "request"))
                } catch (t: Throwable) {
                    // ignore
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
        val url = requestUrl(request) ?: return
        if (isAnalytics(url)) return

        val method = requestMethod(request)
        val host = parseHost(url)
        val lower = url.lowercase()
        val isKeyword = KEYWORDS.any { lower.contains(it) }
        val isZhipin = host.contains("zhipin", ignoreCase = true) ||
            host.contains("bosszhipin", ignoreCase = true)
        val isPost = method.equals("POST", true)

        if (!(isKeyword || (isZhipin && isPost))) return
        if (!allowLog("$method ${url.substringBefore('?')}")) return

        val body = bodyToString(requestBody(request))
        val line = "$method $url" + if (body.isNotEmpty()) " | $body" else ""
        report("NET", line.take(1500))
    }

    private fun requestUrl(request: Any?): String? {
        if (request == null) return null
        // 未混淆: url()；BOSS 14.210 混淆: k()
        for (name in listOf("url", "k")) {
            try {
                val url = XposedHelpers.callMethod(request, name)
                if (url != null) {
                    val text = url.toString()
                    if (text.startsWith("http")) return text
                }
            } catch (t: Throwable) {
                // ignore
            }
        }
        return try {
            Regex("https?://[^\\s\"'<>]+").find(request.toString())?.value
        } catch (t: Throwable) {
            null
        }
    }

    private fun requestMethod(request: Any?): String {
        if (request == null) return "?"
        // 未混淆: method()；BOSS 14.210 混淆: g()
        for (name in listOf("method", "g")) {
            try {
                val value = XposedHelpers.callMethod(request, name) as? String
                if (!value.isNullOrBlank()) return value
            } catch (t: Throwable) {
                // ignore
            }
        }
        return "?"
    }

    private fun requestBody(request: Any?): Any? {
        if (request == null) return null
        // 未混淆: body()；BOSS 14.210 混淆: a()
        for (name in listOf("body", "a")) {
            try {
                val value = XposedHelpers.callMethod(request, name)
                if (value != null) return value
            } catch (t: Throwable) {
                // ignore
            }
        }
        return null
    }

    private fun parseHost(url: String): String {
        return try {
            val withoutScheme = url.substringAfter("://", url)
            withoutScheme.substringBefore('/').substringBefore('?')
        } catch (t: Throwable) {
            ""
        }
    }

    private fun isAnalytics(url: String): Boolean {
        val lower = url.lowercase()
        return ANALYTICS_HOSTS.any { lower.contains(it) }
    }

    private fun logUrlOnly(url: String) {
        if (isAnalytics(url)) return
        val key = "GET ${url.substringBefore('?')}"
        if (!allowLog(key)) return
        report("NET", "URL $url")
    }

    private fun allowLog(key: String): Boolean {
        if (loggedCount >= 150) return false
        val now = System.currentTimeMillis()
        val last = recentLogs[key] ?: 0L
        if (now - last < 2000L) return false
        recentLogs[key] = now
        loggedCount++
        return true
    }

    private fun bodyToString(body: Any?): String {
        if (body == null) return ""
        return try {
            val methods = body.javaClass.methods.map { it.name }.toHashSet()
            when {
                // FormBody / 混淆后的 FormBody：size() + name(int) + value(int)
                "size" in methods && "name" in methods && "value" in methods -> {
                    val size = XposedHelpers.callMethod(body, "size") as? Int ?: 0
                    val sb = StringBuilder()
                    for (i in 0 until size.coerceAtMost(40)) {
                        val name = XposedHelpers.callMethod(body, "name", i) as? String ?: ""
                        val value = XposedHelpers.callMethod(body, "value", i) as? String ?: ""
                        sb.append(name).append('=').append(value.take(160)).append('&')
                    }
                    sb.toString().trimEnd('&')
                }

                body.javaClass.name.contains("MultipartBody") || "parts" in methods -> "[multipart]"
                else -> body.toString().take(300)
            }
        } catch (t: Throwable) {
            ""
        }
    }

    private fun currentApplication(): android.app.Application? {
        return try {
            val activityThread = Class.forName("android.app.ActivityThread")
            activityThread.getMethod("currentApplication").invoke(null) as? android.app.Application
        } catch (t: Throwable) {
            null
        }
    }

    private fun report(type: String, message: String) {
        XposedBridge.log("$TAG $message")
        try {
            val app = currentApplication()
            if (app != null) {
                IpcClient.reportLogAndStatAsync(app, type, message)
            }
        } catch (t: Throwable) {
            XposedBridge.log("$TAG forward log failed: ${t.message}")
        }
    }
}
