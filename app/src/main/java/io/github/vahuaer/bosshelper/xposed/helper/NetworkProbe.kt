package io.github.vahuaer.bosshelper.xposed.helper

import android.app.AndroidAppHelper
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.util.Collections

/**
 * L2 调研用网络探针。
 *
 * 由于 BOSS 部分版本会混淆 OkHttp，这里不再只依赖 `okhttp3.*` 类名：
 *   1. 已知类名 Hook（未混淆时最快）
 *   2. 通过方法签名自动识别被混淆的网络类：
 *      - execute() + enqueue() + request()  -> Call 类
 *      - newCall(Request)                    -> Client 类
 *      - proceed(...) + request()            -> InterceptorChain 类
 *   3. URL.openConnection 兜底
 *
 * 抓取范围：URL 含沟通关键字，或发往 zhipin 域名的 POST；自动过滤统计上报域名。
 */
object NetworkProbe {

    private const val TAG = "BOSS Auto [Net]"

    private val KEYWORDS = listOf(
        "chat", "greet", "communicate", "apply", "deliver", "sendmsg", "send", "message"
    )

    private val ANALYTICS_HOSTS = listOf(
        "shumeng", "umeng", "daa/report", "bugly", "sentry", "firebase", "monitor", "analytics"
    )

    private val installedHooks = mutableListOf<String>()
    private var installed = false

    private val recentLogs = HashMap<String, Long>()
    private var loggedCount = 0

    private val loadedClasses: MutableSet<Class<*>> =
        Collections.synchronizedSet(HashSet<Class<*>>())
    private val inspectedClasses: MutableSet<Class<*>> =
        Collections.synchronizedSet(HashSet<Class<*>>())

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
                        "网络探针已开启：未找到已知 OkHttp 类，正在按方法签名扫描网络类..."
                    } else {
                        "网络探针已开启，已挂载：${installedHooks.joinToString()}"
                    }
                )
                report("INFO", "请在 BOSS 直聘内手动点击一次「立即沟通」，然后回到这里查看 [NET] 日志")
                Thread {
                    try {
                        scanStoredClasses()
                    } catch (t: Throwable) {
                        report("INFO", "网络类扫描失败：${t.message}")
                    }
                }.start()
            }
        }

    fun install(classLoader: ClassLoader) {
        if (installed) return
        installed = true

        // 记录所有加载过的类，供开启探针后按方法签名扫描
        try {
            val hook = object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val clazz = param.result as? Class<*> ?: return
                    registerClass(clazz)
                }
            }
            XposedBridge.hookAllMethods(ClassLoader::class.java, "loadClass", hook)
            installedHooks.add("ClassLoader.loadClass(签名扫描)")
        } catch (t: Throwable) {
            XposedBridge.log("$TAG class loader hook failed: ${t.message}")
        }

        // 已知类名（未混淆时）
        val realCall = findClass(classLoader, "okhttp3.RealCall")
        if (realCall != null && hookRealCall(realCall, "okhttp3.RealCall")) {
            installedHooks.add("okhttp3.RealCall")
        }
        val realCall4 = findClass(classLoader, "okhttp3.internal.connection.RealCall")
        if (realCall4 != null && hookRealCall(realCall4, "okhttp3.internal.connection.RealCall")) {
            installedHooks.add("okhttp3.internal.connection.RealCall")
        }
        val okHttpClient = findClass(classLoader, "okhttp3.OkHttpClient")
        if (okHttpClient != null && hookAll(okHttpClient, "newCall", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    logRequest(param.args.firstOrNull())
                }
            })
        ) {
            installedHooks.add("okhttp3.OkHttpClient.newCall")
        }
        val chain = findClass(classLoader, "okhttp3.internal.http.RealInterceptorChain")
        if (chain != null && hookAll(chain, "proceed", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    try {
                        logRequest(XposedHelpers.callMethod(param.thisObject, "request"))
                    } catch (t: Throwable) {
                        // ignore
                    }
                }
            })
        ) {
            installedHooks.add("RealInterceptorChain.proceed")
        }

        // URLConnection 兜底（过滤统计域名）
        val urlClass = findClass(classLoader, "java.net.URL")
        if (urlClass != null && hookAll(urlClass, "openConnection", object : XC_MethodHook() {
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
            })
        ) {
            installedHooks.add("java.net.URL.openConnection")
        }

        XposedBridge.log("$TAG install done, hooks=${installedHooks.joinToString()}")
    }

    private fun registerClass(clazz: Class<*>) {
        val name = clazz.name
        if (name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("android.") ||
            name.startsWith("kotlin.") || name.startsWith("androidx.") || name.startsWith("com.android.") ||
            name.startsWith("dalvik.") || name.startsWith("libcore.")
        ) {
            return
        }
        if (loadedClasses.size > 30000) return
        loadedClasses.add(clazz)
        if (enabled) {
            inspectClass(clazz)
        }
    }

    private fun scanStoredClasses() {
        val snapshot = synchronized(loadedClasses) { loadedClasses.toList() }
        var hooked = 0
        for (clazz in snapshot) {
            if (inspectClass(clazz)) hooked++
        }
        report(
            "INFO",
            "网络类扫描完成：检查 ${snapshot.size} 个类，命中 $hooked 个网络调用类"
        )
    }

    private fun inspectClass(clazz: Class<*>): Boolean {
        if (!inspectedClasses.add(clazz)) return false
        return try {
            val methods = clazz.declaredMethods
            if (methods.size > 400) return false
            val names = methods.mapTo(HashSet()) { it.name }
            var hooked = false

            if ("execute" in names && "enqueue" in names && "request" in names) {
                hookGenericRequest(clazz, "execute")
                hookGenericRequest(clazz, "enqueue")
                report("INFO", "探针命中 Call 类：${clazz.name}")
                hooked = true
            }
            if ("newCall" in names) {
                hookGenericClient(clazz)
                report("INFO", "探针命中 Client 类：${clazz.name}")
                hooked = true
            }
            if ("proceed" in names && "request" in names) {
                hookGenericRequest(clazz, "proceed")
                report("INFO", "探针命中 Chain 类：${clazz.name}")
                hooked = true
            }
            hooked
        } catch (t: Throwable) {
            false
        }
    }

    private fun hookGenericRequest(clazz: Class<*>, methodName: String) {
        try {
            XposedBridge.hookAllMethods(clazz, methodName, object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    try {
                        logRequest(XposedHelpers.callMethod(param.thisObject, "request"))
                    } catch (t: Throwable) {
                        // ignore
                    }
                }
            })
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun hookGenericClient(clazz: Class<*>) {
        try {
            XposedBridge.hookAllMethods(clazz, "newCall", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!enabled) return
                    logRequest(param.args.firstOrNull())
                }
            })
        } catch (t: Throwable) {
            // ignore
        }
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

        val method = try {
            (XposedHelpers.callMethod(request, "method") as? String) ?: "?"
        } catch (t: Throwable) {
            "?"
        }
        val host = parseHost(url)
        val lower = url.lowercase()
        val isKeyword = KEYWORDS.any { lower.contains(it) }
        val isZhipin = host.contains("zhipin", ignoreCase = true) ||
            host.contains("bosszhipin", ignoreCase = true)
        val isPost = method.equals("POST", true)

        if (!(isKeyword || (isZhipin && isPost))) return
        if (!allowLog("$method ${url.substringBefore('?')}")) return

        val body = bodyToString(
            try {
                XposedHelpers.callMethod(request, "body")
            } catch (t: Throwable) {
                null
            }
        )
        val line = "$method $url" + if (body.isNotEmpty()) " | $body" else ""
        report("NET", line.take(1500))
    }

    private fun requestUrl(request: Any?): String? {
        if (request == null) return null
        try {
            val url = XposedHelpers.callMethod(request, "url")
            if (url != null) {
                val text = url.toString()
                if (text.startsWith("http")) return text
            }
        } catch (t: Throwable) {
            // ignore
        }
        return try {
            Regex("https?://[^\\s\"'<>]+").find(request.toString())?.value
        } catch (t: Throwable) {
            null
        }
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
