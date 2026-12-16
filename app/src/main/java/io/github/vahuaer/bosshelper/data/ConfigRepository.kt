package io.github.vahuaer.bosshelper.data

import android.content.Context
import android.content.SharedPreferences
import io.github.vahuaer.bosshelper.xposed.helper.JobFilterEngine

object ConfigRepository {
    private const val PREF_NAME = "boss_auto_config"

    const val KEY_ENABLED = "auto_enabled"
    const val KEY_FLOAT_WINDOW = "float_window_enabled"
    const val KEY_INCLUDE_KEYWORDS = "include_keywords"
    const val KEY_EXCLUDE_KEYWORDS = "exclude_keywords"
    const val KEY_DETAIL_INCLUDE = "detail_include_keywords"
    const val KEY_DETAIL_EXCLUDE = "detail_exclude_keywords"
    const val KEY_TARGET_REGIONS = "target_regions"
    const val KEY_MIN_SALARY = "min_salary"
    const val KEY_MAX_SALARY = "max_salary"
    const val KEY_MAX_DAILY = "max_daily"
    const val KEY_RECRUITER_STATUS = "recruiter_status"
    const val KEY_MIN_DELAY = "min_delay_ms"
    const val KEY_MAX_DELAY = "max_delay_ms"
    const val KEY_GREETING_BACK = "auto_back_after_greet"
    const val KEY_HOOK_LOADED = "hook_loaded"
    const val KEY_HOOK_MODE = "hook_mode"
    const val KEY_LAST_HEARTBEAT = "last_heartbeat"
    const val KEY_HOOK_PROBE_STARTED = "hook_probe_started"
    const val KEY_FAST_MODE = "fast_mode"
    const val KEY_NETWORK_PROBE = "network_probe"
    const val KEY_DIRECT_APPLY = "direct_apply"
    const val KEY_CUSTOM_GREETING = "custom_greeting"
    const val KEY_ACTIVE_HOURS = "active_hours"
    const val KEY_LONG_PAUSE = "long_pause_enabled"
    const val KEY_EXPERIENCE_FILTERS = "experience_filters"
    const val KEY_EDUCATION_FILTERS = "education_filters"
    const val KEY_DEDUPE_COMPANY = "dedupe_company"

    /** 多条招呼语分隔符：单独一行 --- */
    private val GREETING_SEPARATOR = Regex("(?m)^\\s*---\\s*$")

    fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun isAutoEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_ENABLED, false)

    fun setAutoEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun isFloatWindowEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_FLOAT_WINDOW, false)

    fun setFloatWindowEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_FLOAT_WINDOW, enabled).apply()
    }

    fun setHookLoaded(context: Context, loaded: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_HOOK_LOADED, loaded).apply()
    }

    fun isHookLoaded(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_HOOK_LOADED, false)

    fun setHookMode(context: Context, mode: String) {
        getPrefs(context).edit().putString(KEY_HOOK_MODE, mode).apply()
    }

    fun getHookMode(context: Context): String =
        getPrefs(context).getString(KEY_HOOK_MODE, "") ?: ""

    fun touchHeartbeat(context: Context) {
        getPrefs(context).edit().putLong(KEY_LAST_HEARTBEAT, System.currentTimeMillis()).apply()
    }

    fun getLastHeartbeat(context: Context): Long =
        getPrefs(context).getLong(KEY_LAST_HEARTBEAT, 0L)

    /**
     * 每次进入控制端 / 从后台回到前台时调用：
     * 清空历史 Hook 心跳，重新等待目标应用里的模块上报一次新的心跳，
     * 避免取消 LSPosed 作用域后仍显示上次残留的“模块已加载”。
     */
    fun beginHookProbe(context: Context) {
        getPrefs(context).edit()
            .putBoolean(KEY_HOOK_LOADED, false)
            .putString(KEY_HOOK_MODE, "")
            .putLong(KEY_LAST_HEARTBEAT, 0L)
            .putLong(KEY_HOOK_PROBE_STARTED, System.currentTimeMillis())
            .apply()
    }

    fun getHookProbeStarted(context: Context): Long =
        getPrefs(context).getLong(KEY_HOOK_PROBE_STARTED, 0L)

    fun loadFilterConfig(context: Context, blackCompanies: List<String>): JobFilterEngine.FilterConfig {
        val prefs = getPrefs(context)
        return JobFilterEngine.FilterConfig(
            includeKeywords = splitKeywords(prefs.getString(KEY_INCLUDE_KEYWORDS, "") ?: ""),
            excludeKeywords = splitKeywords(prefs.getString(KEY_EXCLUDE_KEYWORDS, "外包, 外派, 驻场") ?: ""),
            detailIncludeKeywords = splitKeywords(prefs.getString(KEY_DETAIL_INCLUDE, "") ?: ""),
            detailExcludeKeywords = splitKeywords(prefs.getString(KEY_DETAIL_EXCLUDE, "驻场, 外包") ?: ""),
            targetRegions = splitKeywords(prefs.getString(KEY_TARGET_REGIONS, "") ?: ""),
            minSalary = prefs.getString(KEY_MIN_SALARY, "")?.trim()?.toIntOrNull(),
            maxSalary = prefs.getString(KEY_MAX_SALARY, "")?.trim()?.toIntOrNull(),
            blackCompanies = blackCompanies,
            recruiterStatuses = splitKeywords(prefs.getString(KEY_RECRUITER_STATUS, "") ?: ""),
            maxDailyDeliveries = prefs.getString(KEY_MAX_DAILY, "30")?.trim()?.toIntOrNull() ?: 30,
            minDelayMs = prefs.getString(KEY_MIN_DELAY, "4000")?.trim()?.toLongOrNull() ?: 4000L,
            maxDelayMs = prefs.getString(KEY_MAX_DELAY, "9000")?.trim()?.toLongOrNull() ?: 9000L,
            autoBackAfterGreet = prefs.getBoolean(KEY_GREETING_BACK, true),
            fastMode = prefs.getBoolean(KEY_FAST_MODE, false),
            directApply = prefs.getBoolean(KEY_DIRECT_APPLY, false),
            customGreeting = prefs.getString(KEY_CUSTOM_GREETING, "") ?: "",
            activeHours = prefs.getString(KEY_ACTIVE_HOURS, "9-23") ?: "9-23",
            longPauseEnabled = prefs.getBoolean(KEY_LONG_PAUSE, true),
            experienceFilters = splitKeywords(prefs.getString(KEY_EXPERIENCE_FILTERS, "") ?: ""),
            educationFilters = splitKeywords(prefs.getString(KEY_EDUCATION_FILTERS, "") ?: ""),
            dedupeCompany = prefs.getBoolean(KEY_DEDUPE_COMPANY, true)
        )
    }

    fun parseGreetings(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(GREETING_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun pickRandomGreeting(raw: String): String {
        val list = parseGreetings(raw)
        if (list.isEmpty()) return ""
        if (list.size == 1) return list[0]
        return list[kotlin.random.Random.nextInt(list.size)]
    }

    // 同时兼容中英文逗号、顿号、分号、竖线、换行、制表符分隔
    // 注意：不按空格拆分，避免把 "Java 开发" 这类含空格的词组拆坏
    private val KEYWORD_SEPARATORS = arrayOf(
        ",", "，", ";", "；", "、", "|", "\n", "\r", "\t"
    )

    fun splitKeywords(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(*KEYWORD_SEPARATORS)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
}
