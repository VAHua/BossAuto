package io.github.vahuaer.bosshelper.xposed.helper

import android.content.Context
import android.net.Uri
import android.os.Bundle
import de.robv.android.xposed.XposedBridge
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.ipc.BossHelperProvider

object IpcClient {
    private val PROVIDER_URI: Uri = Uri.parse("content://${BossHelperProvider.AUTHORITY}")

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
                maxDailyDeliveries = bundle.getString("max_daily", "150")?.trim()?.toIntOrNull() ?: 150,
                minDelayMs = bundle.getString("min_delay_ms", "2500")?.trim()?.toLongOrNull() ?: 2500L,
                maxDelayMs = bundle.getString("max_delay_ms", "5000")?.trim()?.toLongOrNull() ?: 5000L,
                autoBackAfterGreet = bundle.getBoolean("auto_back_after_greet", true),
                fastMode = bundle.getBoolean("fast_mode", true),
                directApply = bundle.getBoolean("direct_apply", false),
                customGreeting = bundle.getString("custom_greeting", "") ?: ""
            )

            RemoteSnapshot(
                autoEnabled = bundle.getBoolean("auto_enabled", false),
                floatWindowEnabled = bundle.getBoolean("float_window_enabled", true),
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

    fun setRunningState(context: Context, running: Boolean) {
        try {
            val extras = Bundle().apply {
                putBoolean("auto_enabled", running)
            }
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

    fun reportLogAndStat(
        context: Context,
        type: String,
        message: String,
        deltaScan: Int = 0,
        deltaMatch: Int = 0,
        deltaSuccess: Int = 0,
        deltaSkip: Int = 0,
        deltaFail: Int = 0
    ): Bundle? {
        return try {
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
            null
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
