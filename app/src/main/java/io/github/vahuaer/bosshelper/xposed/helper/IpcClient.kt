package io.github.vahuaer.bosshelper.xposed.helper

import android.content.Context
import android.net.Uri
import android.os.Bundle
import de.robv.android.xposed.XposedBridge
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.ipc.BossHelperProvider
import java.util.concurrent.Executors

object IpcClient {
    private val PROVIDER_URI: Uri = Uri.parse("content://${BossHelperProvider.AUTHORITY}")

    /**
     * 所有 IPC 都在后台线程执行，避免控制端 App 被系统冻结时阻塞 BOSS 主线程。
     */
    private val ioExecutor = Executors.newFixedThreadPool(3) { runnable ->
        Thread(runnable, "BossAuto-Ipc").apply { isDaemon = true }
    }

    @Volatile
    private var cached: RemoteSnapshot? = null

    @Volatile
    private var refreshing = false
    private var lastRefreshAt = 0L

    data class RemoteSnapshot(
        val autoEnabled: Boolean,
        val floatWindowEnabled: Boolean,
        val networkProbeEnabled: Boolean,
        val filterConfig: JobFilterEngine.FilterConfig,
        val deliveredKeys: Set<String>,
        val scanCount: Int,
        val matchCount: Int,
        val successCount: Int,
        val skipCount: Int,
        val failCount: Int,
        val todaySuccessCount: Int
    )

    fun cachedSnapshot(): RemoteSnapshot? = cached

    fun updateCachedAutoEnabled(enabled: Boolean) {
        val current = cached ?: return
        cached = current.copy(autoEnabled = enabled)
    }

    /**
     * 异步刷新配置；主线程不会等待。
     * 如果 provider 被冻结，后台线程会卡住，但自动化的主循环继续使用上一次缓存。
     */
    fun refreshSnapshotAsync(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (refreshing) return
        if (!force && now - lastRefreshAt < 2_500L) return
        refreshing = true
        ioExecutor.execute {
            try {
                val snapshot = fetchSnapshot(context)
                if (snapshot != null) {
                    cached = snapshot
                    lastRefreshAt = System.currentTimeMillis()
                }
            } catch (t: Throwable) {
                XposedBridge.log("BOSS Auto IPC refresh error: ${t.message}")
            } finally {
                refreshing = false
            }
        }
    }

    /**
     * 同步读取（仅后台线程使用）。
     */
    fun fetchSnapshot(context: Context): RemoteSnapshot? {
        return try {
            val bundle = context.contentResolver.call(
                PROVIDER_URI,
                BossHelperProvider.METHOD_GET_CONFIG,
                null,
                null
            ) ?: return null

            val blackCompanies = bundle.getStringArrayList("black_companies") ?: arrayListOf()
            val deliveredKeys = (bundle.getStringArrayList("delivered_keys") ?: arrayListOf()).toSet()

            val config = JobFilterEngine.FilterConfig(
                includeKeywords = ConfigRepository.splitKeywords(bundle.getString("include_keywords", "")),
                excludeKeywords = ConfigRepository.splitKeywords(bundle.getString("exclude_keywords", "")),
                detailIncludeKeywords = ConfigRepository.splitKeywords(bundle.getString("detail_include_keywords", "")),
                detailExcludeKeywords = ConfigRepository.splitKeywords(bundle.getString("detail_exclude_keywords", "")),
                targetRegions = ConfigRepository.splitKeywords(bundle.getString("target_regions", "")),
                minSalary = bundle.getString("min_salary", "")?.trim()?.toIntOrNull(),
                maxSalary = bundle.getString("max_salary", "")?.trim()?.toIntOrNull(),
                blackCompanies = blackCompanies,
                recruiterStatuses = ConfigRepository.splitKeywords(bundle.getString("recruiter_status", "")),
                maxDailyDeliveries = bundle.getString("max_daily", "30")?.trim()?.toIntOrNull() ?: 30,
                minDelayMs = bundle.getString("min_delay_ms", "4000")?.trim()?.toLongOrNull() ?: 4000L,
                maxDelayMs = bundle.getString("max_delay_ms", "9000")?.trim()?.toLongOrNull() ?: 9000L,
                autoBackAfterGreet = bundle.getBoolean("auto_back_after_greet", true),
                fastMode = bundle.getBoolean("fast_mode", false),
                directApply = bundle.getBoolean("direct_apply", false),
                customGreeting = bundle.getString("custom_greeting", "") ?: "",
                activeHours = bundle.getString("active_hours", "9-23") ?: "9-23",
                longPauseEnabled = bundle.getBoolean("long_pause_enabled", true)
            )

            RemoteSnapshot(
                autoEnabled = bundle.getBoolean("auto_enabled", false),
                floatWindowEnabled = bundle.getBoolean("float_window_enabled", false),
                networkProbeEnabled = bundle.getBoolean("network_probe", false),
                filterConfig = config,
                deliveredKeys = deliveredKeys,
                scanCount = bundle.getInt("scan_count", 0),
                matchCount = bundle.getInt("match_count", 0),
                successCount = bundle.getInt("success_count", 0),
                skipCount = bundle.getInt("skip_count", 0),
                failCount = bundle.getInt("fail_count", 0),
                todaySuccessCount = bundle.getInt("today_success_count", 0)
            )
        } catch (e: Throwable) {
            XposedBridge.log("BOSS Auto IPC fetchSnapshot error: ${e.message}")
            null
        }
    }

    fun heartbeat(context: Context, loaded: Boolean = true) {
        ioExecutor.execute {
            try {
                val extras = Bundle().apply { putBoolean("loaded", loaded) }
                context.contentResolver.call(
                    PROVIDER_URI,
                    BossHelperProvider.METHOD_HEARTBEAT,
                    null,
                    extras
                )
            } catch (e: Throwable) {
                XposedBridge.log("BOSS Auto IPC heartbeat error: ${e.message}")
            }
        }
    }

    fun setRunningState(context: Context, running: Boolean) {
        updateCachedAutoEnabled(running)
        ioExecutor.execute {
            try {
                val extras = Bundle().apply { putBoolean("auto_enabled", running) }
                context.contentResolver.call(
                    PROVIDER_URI,
                    BossHelperProvider.METHOD_SET_RUNNING,
                    null,
                    extras
                )
            } catch (e: Throwable) {
                XposedBridge.log("BOSS Auto IPC setRunningState error: ${e.message}")
            }
        }
    }

    /**
     * 异步写日志/统计，主线程不等待 provider。
     */
    fun reportLogAndStatAsync(
        context: Context,
        type: String,
        message: String,
        deltaScan: Int = 0,
        deltaMatch: Int = 0,
        deltaSuccess: Int = 0,
        deltaSkip: Int = 0,
        deltaFail: Int = 0
    ) {
        ioExecutor.execute {
            try {
                val extras = Bundle().apply {
                    putString("type", type)
                    putString("message", message)
                    putInt("delta_scan", deltaScan)
                    putInt("delta_match", deltaMatch)
                    putInt("delta_success", deltaSuccess)
                    putInt("delta_skip", deltaSkip)
                    putInt("delta_fail", deltaFail)
                }
                context.contentResolver.call(
                    PROVIDER_URI,
                    BossHelperProvider.METHOD_LOG_AND_STAT,
                    null,
                    extras
                )
            } catch (e: Throwable) {
                XposedBridge.log("BOSS Auto IPC reportLogAndStat error: ${e.message}")
            }
        }
    }

    fun markDelivered(
        context: Context,
        jobKey: String,
        jobTitle: String,
        companyName: String,
        salary: String,
        region: String
    ) {
        ioExecutor.execute {
            try {
                val extras = Bundle().apply {
                    putString("job_key", jobKey)
                    putString("job_title", jobTitle)
                    putString("company_name", companyName)
                    putString("salary", salary)
                    putString("region", region)
                }
                context.contentResolver.call(
                    PROVIDER_URI,
                    BossHelperProvider.METHOD_MARK_DELIVERED,
                    null,
                    extras
                )
            } catch (e: Throwable) {
                XposedBridge.log("BOSS Auto IPC markDelivered error: ${e.message}")
            }
        }
    }
}
