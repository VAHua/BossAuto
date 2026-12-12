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
    const val KEY_LAST_HEARTBEAT = "last_heartbeat"
    const val KEY_FAST_MODE = "fast_mode"
    const val KEY_NETWORK_PROBE = "network_probe"
    const val KEY_DIRECT_APPLY = "direct_apply"
    const val KEY_CUSTOM_GREETING = "custom_greeting"

    fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun isAutoEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_ENABLED, false)

    fun setAutoEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun isFloatWindowEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_FLOAT_WINDOW, true)

    fun setFloatWindowEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_FLOAT_WINDOW, enabled).apply()
    }

    fun setHookLoaded(context: Context, loaded: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_HOOK_LOADED, loaded).apply()
    }

    fun isHookLoaded(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_HOOK_LOADED, false)

    fun touchHeartbeat(context: Context) {
        getPrefs(context).edit().putLong(KEY_LAST_HEARTBEAT, System.currentTimeMillis()).apply()
    }

    fun getLastHeartbeat(context: Context): Long =
        getPrefs(context).getLong(KEY_LAST_HEARTBEAT, 0L)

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
            maxDailyDeliveries = prefs.getString(KEY_MAX_DAILY, "150")?.trim()?.toIntOrNull() ?: 150,
            minDelayMs = prefs.getString(KEY_MIN_DELAY, "2500")?.trim()?.toLongOrNull() ?: 2500L,
            maxDelayMs = prefs.getString(KEY_MAX_DELAY, "5000")?.trim()?.toLongOrNull() ?: 5000L,
            autoBackAfterGreet = prefs.getBoolean(KEY_GREETING_BACK, true),
            fastMode = prefs.getBoolean(KEY_FAST_MODE, true),
            directApply = prefs.getBoolean(KEY_DIRECT_APPLY, false),
            customGreeting = prefs.getString(KEY_CUSTOM_GREETING, "") ?: ""
        )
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
