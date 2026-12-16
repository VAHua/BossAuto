package io.github.vahuaer.bosshelper.xposed.helper

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import de.robv.android.xposed.XposedBridge
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.ipc.IpcContract
import io.github.vahuaer.bosshelper.xposed.HookRuntime
import org.json.JSONArray
import java.util.concurrent.Executors

object IpcClient {
    private val PROVIDER_URI: Uri = Uri.parse("content://${IpcContract.AUTHORITY}")
    private val mainHandler = Handler(Looper.getMainLooper())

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

    data class ResumeInfo(
        val id: Long,
        val name: String,
        val targetJobKeywords: String = "",
        val coreSkills: String = "",
        val isDefault: Boolean = false
    )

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
        val todaySuccessCount: Int,
        val resumes: List<ResumeInfo> = emptyList(),
        val aiChatEnabled: Boolean = false,
        val aiAutoReply: Boolean = false,
        val aiAutoSendResume: Boolean = false,
        val aiLocalReject: Boolean = true,
        val aiJudgeReject: Boolean = true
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
                IpcContract.METHOD_GET_CONFIG,
                null,
                null
            ) ?: return null

            val blackCompanies = bundle.getStringArrayList("black_companies") ?: arrayListOf()
            val deliveredKeys = (bundle.getStringArrayList("delivered_keys") ?: arrayListOf()).toSet()
            val deliveredCompanies = (bundle.getStringArrayList("delivered_companies") ?: arrayListOf()).toSet()
            val resumes = parseResumes(bundle.getString("resumes_json", "[]") ?: "[]")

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
                longPauseEnabled = bundle.getBoolean("long_pause_enabled", true),
                experienceFilters = ConfigRepository.splitKeywords(bundle.getString("experience_filters", "")),
                educationFilters = ConfigRepository.splitKeywords(bundle.getString("education_filters", "")),
                dedupeCompany = bundle.getBoolean("dedupe_company", true),
                deliveredCompanies = deliveredCompanies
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
                todaySuccessCount = bundle.getInt("today_success_count", 0),
                resumes = resumes,
                aiChatEnabled = bundle.getBoolean("ai_chat_enabled", false),
                aiAutoReply = bundle.getBoolean("ai_auto_reply", false),
                aiAutoSendResume = bundle.getBoolean("ai_auto_send_resume", false),
                aiLocalReject = bundle.getBoolean("ai_local_reject", true),
                aiJudgeReject = bundle.getBoolean("ai_judge_reject", true)
            )
        } catch (e: Throwable) {
            XposedBridge.log("BOSS Auto IPC fetchSnapshot error: ${e.message}")
            null
        }
    }

    private fun parseResumes(json: String): List<ResumeInfo> {
        return try {
            val arr = JSONArray(json)
            val list = ArrayList<ResumeInfo>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    ResumeInfo(
                        id = obj.optLong("id", 0L),
                        name = obj.optString("name", ""),
                        targetJobKeywords = obj.optString("targetJobKeywords", ""),
                        coreSkills = obj.optString("coreSkills", ""),
                        isDefault = obj.optBoolean("isDefault", false)
                    )
                )
            }
            list
        } catch (t: Throwable) {
            emptyList()
        }
    }

    fun heartbeat(context: Context, loaded: Boolean = true) {
        val sentAt = System.currentTimeMillis()
        ioExecutor.execute {
            try {
                val extras = Bundle().apply {
                    putBoolean("loaded", loaded)
                    putLong("sent_at", sentAt)
                    putString("hook_mode", HookRuntime.mode)
                }
                context.contentResolver.call(
                    PROVIDER_URI,
                    IpcContract.METHOD_HEARTBEAT,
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
                    IpcContract.METHOD_SET_RUNNING,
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
                    IpcContract.METHOD_LOG_AND_STAT,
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
        region: String,
        friendId: String = "",
        jobId: String = "",
        resumeName: String = ""
    ) {
        ioExecutor.execute {
            try {
                val extras = Bundle().apply {
                    putString("job_key", jobKey)
                    putString("job_title", jobTitle)
                    putString("company_name", companyName)
                    putString("salary", salary)
                    putString("region", region)
                    putString("friend_id", friendId)
                    putString("job_id", jobId)
                    putString("resume_name", resumeName)
                }
                context.contentResolver.call(
                    PROVIDER_URI,
                    IpcContract.METHOD_MARK_DELIVERED,
                    null,
                    extras
                )
            } catch (e: Throwable) {
                XposedBridge.log("BOSS Auto IPC markDelivered error: ${e.message}")
            }
        }
    }

    fun recordChatAsync(
        context: Context,
        friendId: String,
        companyName: String,
        jobTitle: String,
        role: String,
        content: String
    ) {
        if (content.isBlank()) return
        ioExecutor.execute {
            try {
                val extras = Bundle().apply {
                    putString("friend_id", friendId)
                    putString("company_name", companyName)
                    putString("job_title", jobTitle)
                    putString("role", role)
                    putString("content", content.take(1000))
                }
                context.contentResolver.call(
                    PROVIDER_URI,
                    IpcContract.METHOD_RECORD_CHAT,
                    null,
                    extras
                )
            } catch (e: Throwable) {
                XposedBridge.log("BOSS Auto IPC recordChat error: ${e.message}")
            }
        }
    }

    fun aiChatJudgeAsync(
        context: Context,
        friendId: String,
        companyName: String,
        jobTitle: String,
        messagesJson: String,
        onResult: (judgmentJson: String, resumeName: String) -> Unit
    ) {
        ioExecutor.execute {
            var resultJson = ""
            var resumeName = ""
            try {
                val extras = Bundle().apply {
                    putString("friend_id", friendId)
                    putString("company_name", companyName)
                    putString("job_title", jobTitle)
                    putString("messages_json", messagesJson)
                }
                val bundle = context.contentResolver.call(
                    PROVIDER_URI,
                    IpcContract.METHOD_AI_CHAT_JUDGE,
                    null,
                    extras
                )
                resultJson = bundle?.getString("judgment_json") ?: ""
                resumeName = bundle?.getString("resume_name") ?: ""
            } catch (e: Throwable) {
                XposedBridge.log("BOSS Auto IPC aiChatJudge error: ${e.message}")
            }
            val finalJson = resultJson
            val finalResume = resumeName
            mainHandler.post { onResult(finalJson, finalResume) }
        }
    }

    fun updateDeliveryStatus(
        context: Context,
        friendId: String,
        companyName: String,
        jobTitle: String,
        status: String,
        note: String = "",
        resumeName: String = ""
    ) {
        ioExecutor.execute {
            try {
                val extras = Bundle().apply {
                    putString("friend_id", friendId)
                    putString("company_name", companyName)
                    putString("job_title", jobTitle)
                    putString("status", status)
                    putString("note", note)
                    putString("resume_name", resumeName)
                }
                context.contentResolver.call(
                    PROVIDER_URI,
                    IpcContract.METHOD_UPDATE_DELIVERY_STATUS,
                    null,
                    extras
                )
            } catch (e: Throwable) {
                XposedBridge.log("BOSS Auto IPC updateDeliveryStatus error: ${e.message}")
            }
        }
    }
}
