package io.github.vahuaer.bosshelper.update

import android.content.Context
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val latestTag: String,
    val latestVersion: String,
    val latestCode: Long?,
    val releaseName: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkUrl: String?,
    val publishedAt: String,
    val checkedAt: Long,
    val hasUpdate: Boolean
)

/**
 * 通过 GitHub Release 检测更新：
 * - 请求 /repos/VAHua/BossAuto/releases/latest
 * - 解析 tag（格式 versionCode-versionName，例如 29-1.3.16）
 * - 与当前应用 versionCode / versionName 比较
 * - 结果本地缓存，每 6 小时最多自动检查一次
 */
object UpdateChecker {
    private const val PREFS_NAME = "boss_auto_update"
    private const val KEY_LAST_CHECK = "last_check_at"
    private const val KEY_INFO_JSON = "info_json"
    private const val API_URL = "https://api.github.com/repos/VAHua/BossAuto/releases/latest"
    private const val AUTO_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L

    fun cached(context: Context): UpdateInfo? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_INFO_JSON, null) ?: return null
        return try {
            parse(context, JSONObject(json))
        } catch (_: Throwable) {
            null
        }
    }

    fun shouldAutoCheck(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val last = prefs.getLong(KEY_LAST_CHECK, 0L)
        return last <= 0L || System.currentTimeMillis() - last > AUTO_CHECK_INTERVAL_MS
    }

    /**
     * 同步请求 GitHub API，需在后台线程调用。
     */
    fun checkNow(context: Context): Result<UpdateInfo> {
        return try {
            val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "BossAuto-Android")
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                if (code !in 200..299) {
                    return Result.failure(IllegalStateException("GitHub HTTP $code"))
                }
                val json = JSONObject(text)
                val now = System.currentTimeMillis()
                val info = parse(context, json).copy(checkedAt = now)
                json.put("_checked_at", now)
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_LAST_CHECK, now)
                    .putString(KEY_INFO_JSON, json.toString())
                    .apply()
                Result.success(info)
            } finally {
                conn.disconnect()
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun parse(context: Context, json: JSONObject): UpdateInfo {
        val (currentCode, currentName) = currentVersion(context)
        val tag = json.optString("tag_name", "").trim()
        val match = Regex("^(\\d+)-(.+)$").matchEntire(tag)
        val latestCode = match?.groupValues?.getOrNull(1)?.toLongOrNull()
        val latestVersion = match?.groupValues?.getOrNull(2)
            ?.takeIf { it.isNotBlank() }
            ?: tag.ifBlank { "未知" }
        val hasUpdate = when {
            latestCode != null -> latestCode > currentCode
            latestVersion != "未知" -> compareVersions(latestVersion, currentName) > 0
            else -> false
        }

        var apkUrl: String? = null
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                    if (apkUrl != null) break
                }
            }
        }

        return UpdateInfo(
            latestTag = tag,
            latestVersion = latestVersion,
            latestCode = latestCode,
            releaseName = json.optString("name", "").ifBlank { "BOSS Auto v$latestVersion" },
            releaseNotes = json.optString("body", "").ifBlank { "暂无更新说明" },
            releaseUrl = json.optString("html_url", "")
                .ifBlank { "https://github.com/VAHua/BossAuto/releases/latest" },
            apkUrl = apkUrl,
            publishedAt = json.optString("published_at", ""),
            checkedAt = json.optLong("_checked_at", 0L),
            hasUpdate = hasUpdate
        )
    }

    private fun currentVersion(context: Context): Pair<Long, String> {
        return try {
            @Suppress("DEPRECATION")
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                info.versionCode.toLong()
            }
            code to (info.versionName ?: "0")
        } catch (_: Throwable) {
            0L to "0"
        }
    }

    private fun compareVersions(a: String, b: String): Int {
        val pa = a.trim().split(Regex("[^0-9A-Za-z]+")).filter { it.isNotEmpty() }
        val pb = b.trim().split(Regex("[^0-9A-Za-z]+")).filter { it.isNotEmpty() }
        val max = maxOf(pa.size, pb.size)
        for (i in 0 until max) {
            val sa = pa.getOrNull(i) ?: "0"
            val sb = pb.getOrNull(i) ?: "0"
            val na = sa.toLongOrNull()
            val nb = sb.toLongOrNull()
            val cmp = if (na != null && nb != null) {
                na.compareTo(nb)
            } else {
                sa.compareTo(sb, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }
}
