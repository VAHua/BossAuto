package io.github.vahuaer.bosshelper.ipc

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import io.github.vahuaer.bosshelper.ai.AiConfigStore
import io.github.vahuaer.bosshelper.ai.AiService
import io.github.vahuaer.bosshelper.ai.ChatTurn
import io.github.vahuaer.bosshelper.data.AppDatabase
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.data.ResumeMatcher
import io.github.vahuaer.bosshelper.data.entity.ChatMessageEntity
import io.github.vahuaer.bosshelper.data.entity.DeliveredJobEntity
import io.github.vahuaer.bosshelper.data.entity.DeliveryLogEntity
import io.github.vahuaer.bosshelper.data.entity.DeliveryRecordEntity
import io.github.vahuaer.bosshelper.data.entity.StatsEntity
import io.github.vahuaer.bosshelper.service.KeepAliveService
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BossHelperProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = IpcContract.AUTHORITY
        val BASE_URI: Uri = IpcContract.BASE_URI

        const val METHOD_GET_CONFIG = IpcContract.METHOD_GET_CONFIG
        const val METHOD_SET_RUNNING = IpcContract.METHOD_SET_RUNNING
        const val METHOD_LOG_AND_STAT = IpcContract.METHOD_LOG_AND_STAT
        const val METHOD_HEARTBEAT = IpcContract.METHOD_HEARTBEAT
        const val METHOD_MARK_DELIVERED = IpcContract.METHOD_MARK_DELIVERED
        const val METHOD_CHECK_DELIVERED = IpcContract.METHOD_CHECK_DELIVERED
        const val METHOD_RESET_STATS = IpcContract.METHOD_RESET_STATS
        const val METHOD_RECORD_CHAT = IpcContract.METHOD_RECORD_CHAT
        const val METHOD_AI_CHAT_JUDGE = IpcContract.METHOD_AI_CHAT_JUDGE
        const val METHOD_UPDATE_DELIVERY_STATUS = IpcContract.METHOD_UPDATE_DELIVERY_STATUS
        const val METHOD_GET_RESUMES = IpcContract.METHOD_GET_RESUMES

        private const val CODE_CONFIG = 1
        private val uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "config", CODE_CONFIG)
        }

        private fun todayDateStr(): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        }
    }

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val ctx = context ?: return Bundle()
        val dao = AppDatabase.getDatabase(ctx).bossDao()
        val reply = Bundle()

        when (method) {
            METHOD_GET_CONFIG -> {
                val prefs = ConfigRepository.getPrefs(ctx)
                val blackCompanies = dao.getBlackCompaniesSync()
                val deliveredKeys = dao.getDeliveredJobKeysSync()
                val stats = ensureTodayStats(dao)

                reply.putBoolean("auto_enabled", prefs.getBoolean(ConfigRepository.KEY_ENABLED, false))
                reply.putBoolean("float_window_enabled", prefs.getBoolean(ConfigRepository.KEY_FLOAT_WINDOW, false))
                reply.putString("include_keywords", prefs.getString(ConfigRepository.KEY_INCLUDE_KEYWORDS, "") ?: "")
                reply.putString("exclude_keywords", prefs.getString(ConfigRepository.KEY_EXCLUDE_KEYWORDS, "外包, 外派, 驻场") ?: "")
                reply.putString("detail_include_keywords", prefs.getString(ConfigRepository.KEY_DETAIL_INCLUDE, "") ?: "")
                reply.putString("detail_exclude_keywords", prefs.getString(ConfigRepository.KEY_DETAIL_EXCLUDE, "驻场, 外包") ?: "")
                reply.putString("target_regions", prefs.getString(ConfigRepository.KEY_TARGET_REGIONS, "") ?: "")
                reply.putString("min_salary", prefs.getString(ConfigRepository.KEY_MIN_SALARY, "") ?: "")
                reply.putString("max_salary", prefs.getString(ConfigRepository.KEY_MAX_SALARY, "") ?: "")
                reply.putString("max_daily", prefs.getString(ConfigRepository.KEY_MAX_DAILY, "30") ?: "30")
                reply.putString("recruiter_status", prefs.getString(ConfigRepository.KEY_RECRUITER_STATUS, "") ?: "")
                reply.putString("min_delay_ms", prefs.getString(ConfigRepository.KEY_MIN_DELAY, "4000") ?: "4000")
                reply.putString("max_delay_ms", prefs.getString(ConfigRepository.KEY_MAX_DELAY, "9000") ?: "9000")
                reply.putBoolean("auto_back_after_greet", prefs.getBoolean(ConfigRepository.KEY_GREETING_BACK, true))
                reply.putBoolean("fast_mode", prefs.getBoolean(ConfigRepository.KEY_FAST_MODE, false))
                reply.putBoolean("direct_apply", prefs.getBoolean(ConfigRepository.KEY_DIRECT_APPLY, false))
                reply.putString("custom_greeting", prefs.getString(ConfigRepository.KEY_CUSTOM_GREETING, "") ?: "")
                reply.putString("active_hours", prefs.getString(ConfigRepository.KEY_ACTIVE_HOURS, "9-23") ?: "9-23")
                reply.putBoolean("long_pause_enabled", prefs.getBoolean(ConfigRepository.KEY_LONG_PAUSE, true))
                reply.putBoolean("network_probe", prefs.getBoolean(ConfigRepository.KEY_NETWORK_PROBE, false))
                reply.putString("experience_filters", prefs.getString(ConfigRepository.KEY_EXPERIENCE_FILTERS, "") ?: "")
                reply.putString("education_filters", prefs.getString(ConfigRepository.KEY_EDUCATION_FILTERS, "") ?: "")
                reply.putBoolean("dedupe_company", prefs.getBoolean(ConfigRepository.KEY_DEDUPE_COMPANY, true))
                reply.putStringArrayList("delivered_companies", ArrayList(dao.getDeliveredCompanyNamesSync()))

                val resumesArr = JSONArray()
                for (resume in dao.getResumesSync()) {
                    resumesArr.put(
                        JSONObject()
                            .put("id", resume.id)
                            .put("name", resume.name)
                            .put("targetJobKeywords", resume.targetJobKeywords)
                            .put("coreSkills", resume.coreSkills)
                            .put("isDefault", resume.isDefault)
                    )
                }
                reply.putString("resumes_json", resumesArr.toString())

                val aiConfig = AiConfigStore.load(ctx)
                reply.putBoolean("ai_chat_enabled", aiConfig.chatEnabled)
                reply.putBoolean("ai_auto_reply", aiConfig.autoReply)
                reply.putBoolean("ai_auto_send_resume", aiConfig.autoSendResume)
                reply.putBoolean("ai_local_reject", aiConfig.localReject)
                reply.putBoolean("ai_judge_reject", aiConfig.judgeReject)
                reply.putStringArrayList("black_companies", ArrayList(blackCompanies))
                reply.putStringArrayList("delivered_keys", ArrayList(deliveredKeys))

                reply.putInt("scan_count", stats.scanCount)
                reply.putInt("match_count", stats.matchCount)
                reply.putInt("success_count", stats.successCount)
                reply.putInt("skip_count", stats.skipCount)
                reply.putInt("fail_count", stats.failCount)
                reply.putInt("today_success_count", stats.todaySuccessCount)
            }

            METHOD_HEARTBEAT -> {
                val loaded = extras?.getBoolean("loaded", true) ?: true
                val sentAt = extras?.getLong("sent_at", 0L) ?: 0L
                val hookMode = extras?.getString("hook_mode") ?: ""
                val probeStartedAt = ConfigRepository.getHookProbeStarted(ctx)
                // 忽略本次检测开始前旧进程排队发出的心跳，防止取消作用域后仍误判已加载
                val isFresh = sentAt <= 0L || sentAt >= probeStartedAt
                if (isFresh) {
                    ConfigRepository.setHookLoaded(ctx, loaded)
                    if (loaded) {
                        ConfigRepository.touchHeartbeat(ctx)
                        if (hookMode == "zygisk" || hookMode == "lsposed") {
                            ConfigRepository.setHookMode(ctx, hookMode)
                        }
                    }
                }
                reply.putBoolean("ok", true)
                reply.putBoolean("accepted", isFresh)
            }

            METHOD_SET_RUNNING -> {
                val running = extras?.getBoolean("auto_enabled", false) ?: false
                ConfigRepository.setAutoEnabled(ctx, running)
                if (running) {
                    KeepAliveService.start(ctx)
                } else {
                    KeepAliveService.stop(ctx)
                }
                ctx.contentResolver.notifyChange(BASE_URI, null)
                reply.putBoolean("ok", true)
            }

            METHOD_LOG_AND_STAT -> {
                val logType = extras?.getString("type") ?: "INFO"
                val message = extras?.getString("message") ?: ""
                val deltaScan = extras?.getInt("delta_scan", 0) ?: 0
                val deltaMatch = extras?.getInt("delta_match", 0) ?: 0
                val deltaSuccess = extras?.getInt("delta_success", 0) ?: 0
                val deltaSkip = extras?.getInt("delta_skip", 0) ?: 0
                val deltaFail = extras?.getInt("delta_fail", 0) ?: 0

                if (message.isNotBlank()) {
                    dao.insertLogSync(
                        DeliveryLogEntity(
                            timestamp = System.currentTimeMillis(),
                            type = logType,
                            message = message
                        )
                    )
                }

                if (deltaScan != 0 || deltaMatch != 0 || deltaSuccess != 0 || deltaSkip != 0 || deltaFail != 0) {
                    val current = ensureTodayStats(dao)
                    val updated = current.copy(
                        scanCount = current.scanCount + deltaScan,
                        matchCount = current.matchCount + deltaMatch,
                        successCount = current.successCount + deltaSuccess,
                        skipCount = current.skipCount + deltaSkip,
                        failCount = current.failCount + deltaFail,
                        todaySuccessCount = current.todaySuccessCount + deltaSuccess
                    )
                    dao.updateStatsSync(updated)
                    reply.putInt("scan_count", updated.scanCount)
                    reply.putInt("match_count", updated.matchCount)
                    reply.putInt("success_count", updated.successCount)
                    reply.putInt("skip_count", updated.skipCount)
                    reply.putInt("fail_count", updated.failCount)
                    reply.putInt("today_success_count", updated.todaySuccessCount)
                }
            }

            METHOD_MARK_DELIVERED -> {
                val jobKey = extras?.getString("job_key") ?: ""
                val jobTitle = extras?.getString("job_title") ?: ""
                val companyName = extras?.getString("company_name") ?: ""
                val salary = extras?.getString("salary") ?: ""
                val region = extras?.getString("region") ?: ""
                val friendId = extras?.getString("friend_id") ?: ""
                val jobId = extras?.getString("job_id") ?: ""
                val resumeName = extras?.getString("resume_name") ?: ""
                val now = System.currentTimeMillis()
                if (jobKey.isNotBlank()) {
                    dao.insertDeliveredJobSync(
                        DeliveredJobEntity(
                            jobKey = jobKey,
                            jobTitle = jobTitle,
                            companyName = companyName,
                            salary = salary,
                            region = region,
                            timestamp = now
                        )
                    )
                    dao.insertDeliveryRecordSync(
                        DeliveryRecordEntity(
                            jobKey = jobKey,
                            jobTitle = jobTitle,
                            companyName = companyName,
                            salary = salary,
                            region = region,
                            timestamp = now,
                            status = "delivered",
                            friendId = friendId,
                            jobId = jobId,
                            resumeName = resumeName
                        )
                    )
                }
                reply.putBoolean("ok", true)
            }

            METHOD_RECORD_CHAT -> {
                val friendId = extras?.getString("friend_id") ?: ""
                val companyName = extras?.getString("company_name") ?: ""
                val jobTitle = extras?.getString("job_title") ?: ""
                val role = extras?.getString("role") ?: "hr"
                val content = extras?.getString("content") ?: ""
                if (content.isNotBlank()) {
                    dao.insertChatMessageSync(
                        ChatMessageEntity(
                            friendId = friendId,
                            companyName = companyName,
                            jobTitle = jobTitle,
                            role = role,
                            content = content.trim().take(1000),
                            timestamp = System.currentTimeMillis()
                        )
                    )
                    dao.trimChatMessagesSync()
                }
                reply.putBoolean("ok", true)
            }

            METHOD_AI_CHAT_JUDGE -> {
                val friendId = extras?.getString("friend_id") ?: ""
                val companyName = extras?.getString("company_name") ?: ""
                val jobTitle = extras?.getString("job_title") ?: ""
                val messagesJson = extras?.getString("messages_json") ?: "[]"
                val result = handleAiChatJudge(
                    ctx, dao, friendId, companyName, jobTitle, messagesJson
                )
                reply.putBoolean("ok", true)
                reply.putString("judgment_json", result.first)
                reply.putString("resume_name", result.second)
            }

            METHOD_UPDATE_DELIVERY_STATUS -> {
                val friendId = extras?.getString("friend_id") ?: ""
                val companyName = extras?.getString("company_name") ?: ""
                val jobTitle = extras?.getString("job_title") ?: ""
                val status = extras?.getString("status") ?: "delivered"
                val note = extras?.getString("note") ?: ""
                val resumeName = extras?.getString("resume_name") ?: ""
                val now = System.currentTimeMillis()
                if (friendId.isNotBlank() || companyName.isNotBlank()) {
                    dao.updateDeliveryStatusSync(friendId, companyName, status, note, now)
                }
                // 如果历史记录不存在（例如升级前已投递），补一条记录以便统计
                if (jobTitle.isNotBlank() || companyName.isNotBlank()) {
                    val existing = dao.getDeliveryRecordsSync().any {
                        (friendId.isNotBlank() && it.friendId == friendId) ||
                            (companyName.isNotBlank() && it.companyName == companyName)
                    }
                    if (!existing) {
                        dao.insertDeliveryRecordSync(
                            DeliveryRecordEntity(
                                jobKey = "$companyName|$jobTitle",
                                jobTitle = jobTitle,
                                companyName = companyName,
                                timestamp = now,
                                status = status,
                                note = note,
                                resumeName = resumeName,
                                friendId = friendId,
                                statusUpdatedAt = now
                            )
                        )
                    }
                }
                reply.putBoolean("ok", true)
            }

            METHOD_GET_RESUMES -> {
                val resumesArr = JSONArray()
                for (resume in dao.getResumesSync()) {
                    resumesArr.put(
                        JSONObject()
                            .put("id", resume.id)
                            .put("name", resume.name)
                            .put("targetJobKeywords", resume.targetJobKeywords)
                            .put("coreSkills", resume.coreSkills)
                            .put("isDefault", resume.isDefault)
                    )
                }
                reply.putString("resumes_json", resumesArr.toString())
                reply.putBoolean("ok", true)
            }

            METHOD_RESET_STATS -> {
                dao.updateStatsSync(StatsEntity(id = 1, lastResetDate = todayDateStr()))
                reply.putBoolean("ok", true)
            }
        }
        return reply
    }

    private fun handleAiChatJudge(
        ctx: android.content.Context,
        dao: io.github.vahuaer.bosshelper.data.dao.BossDao,
        friendId: String,
        companyName: String,
        jobTitle: String,
        messagesJson: String
    ): Pair<String, String> {
        val resumes = dao.getResumesSync()
        val resume = ResumeMatcher.findBest(resumes, jobTitle)
        val resumeName = resume?.name ?: ""
        val aiConfig = AiConfigStore.load(ctx)

        // 合并界面可见消息到本地聊天记录，去重后取最近 20 条
        try {
            val visible = JSONArray(messagesJson)
            val existing = dao.getRecentChatMessagesSync(friendId, companyName, 20)
            val known = existing.map { "${it.role}|${it.content}" }.toHashSet()
            val baseTime = System.currentTimeMillis()
            for (i in 0 until visible.length()) {
                val obj = visible.optJSONObject(i) ?: continue
                val role = obj.optString("role", "hr").let { if (it == "me") "me" else "hr" }
                val content = obj.optString("content", "").trim()
                if (content.isBlank()) continue
                val key = "$role|${content.take(1000)}"
                if (known.add(key)) {
                    dao.insertChatMessageSync(
                        ChatMessageEntity(
                            friendId = friendId,
                            companyName = companyName,
                            jobTitle = jobTitle,
                            role = role,
                            content = content.take(1000),
                            timestamp = baseTime + i
                        )
                    )
                }
            }
            dao.trimChatMessagesSync()
        } catch (_: Throwable) {
        }

        val recent = dao.getRecentChatMessagesSync(friendId, companyName, 20)
            .sortedBy { it.timestamp }
            .map { ChatTurn(role = it.role, content = it.content) }

        if (!AiConfigStore.isConfigured(aiConfig)) {
            return JSONObject()
                .put("action", "continue")
                .put("reply", "")
                .put("reason", "AI 未配置")
                .put("error", "not_configured")
                .toString() to resumeName
        }

        return try {
            val judgment = AiService.judgeChat(
                config = aiConfig,
                resume = resume,
                jobTitle = jobTitle,
                companyName = companyName,
                messages = recent
            )
            JSONObject()
                .put("action", judgment.action)
                .put("reply", judgment.reply)
                .put("reason", judgment.reason)
                .put("interview", judgment.interview)
                .put("send_resume", judgment.sendResume)
                .put("rejected", judgment.rejected)
                .put("declined", judgment.declined)
                .toString() to resumeName
        } catch (t: Throwable) {
            JSONObject()
                .put("action", "continue")
                .put("reply", "")
                .put("reason", t.message ?: "AI 调用失败")
                .put("error", "request_failed")
                .toString() to resumeName
        }
    }

    private fun ensureTodayStats(dao: io.github.vahuaer.bosshelper.data.dao.BossDao): StatsEntity {
        val today = todayDateStr()
        val current = dao.getStatsSync() ?: StatsEntity(id = 1, lastResetDate = today)
        return if (current.lastResetDate != today) {
            val resetToday = current.copy(todaySuccessCount = 0, lastResetDate = today)
            dao.updateStatsSync(resetToday)
            resetToday
        } else {
            current
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val ctx = context ?: return null
        if (uriMatcher.match(uri) == CODE_CONFIG) {
            val cursor = MatrixCursor(arrayOf("auto_enabled"))
            cursor.addRow(arrayOf(if (ConfigRepository.isAutoEnabled(ctx)) 1 else 0))
            return cursor
        }
        return null
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
