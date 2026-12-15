package io.github.vahuaer.bosshelper.ai

import android.content.Context
import io.github.vahuaer.bosshelper.data.ConfigRepository

data class AiProviderPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    val hint: String
)

object AiConfigStore {
    private const val KEY_PROVIDER = "ai_provider"
    private const val KEY_BASE_URL = "ai_base_url"
    private const val KEY_API_KEY = "ai_api_key"
    private const val KEY_MODEL = "ai_model"
    private const val KEY_CHAT_ENABLED = "ai_chat_enabled"
    private const val KEY_AUTO_REPLY = "ai_auto_reply"
    private const val KEY_AUTO_SEND_RESUME = "ai_auto_send_resume"
    private const val KEY_LOCAL_REJECT = "ai_local_reject"
    private const val KEY_JUDGE_REJECT = "ai_judge_reject"

    val PRESETS = listOf(
        AiProviderPreset(
            id = "siliconflow",
            label = "硅基流动",
            baseUrl = "https://api.siliconflow.cn/v1",
            defaultModel = "Qwen/Qwen2.5-7B-Instruct",
            hint = "填写硅基流动 API Key；模型可改为 deepseek-ai/DeepSeek-V3 等"
        ),
        AiProviderPreset(
            id = "xunfei",
            label = "讯飞星火",
            baseUrl = "https://spark-api-open.xf-yun.com/v1",
            defaultModel = "generalv3.5",
            hint = "填写讯飞开放平台 API Key；模型可改为 4.0Ultra 等"
        ),
        AiProviderPreset(
            id = "volcengine",
            label = "火山引擎",
            baseUrl = "https://ark.cn-beijing.volces.com/api/v3",
            defaultModel = "doubao-pro-32k",
            hint = "火山方舟通常以接入点 ID 作为模型名，如 ep-2024xxxx"
        ),
        AiProviderPreset(
            id = "custom",
            label = "自定义",
            baseUrl = "",
            defaultModel = "",
            hint = "任意兼容 OpenAI /chat/completions 的服务"
        )
    )

    fun preset(id: String): AiProviderPreset =
        PRESETS.firstOrNull { it.id == id } ?: PRESETS.first()

    fun load(context: Context): AiConfig {
        val p = ConfigRepository.getPrefs(context)
        val provider = p.getString(KEY_PROVIDER, "siliconflow") ?: "siliconflow"
        val preset = preset(provider)
        return AiConfig(
            provider = provider,
            baseUrl = p.getString(KEY_BASE_URL, preset.baseUrl) ?: preset.baseUrl,
            apiKey = p.getString(KEY_API_KEY, "") ?: "",
            model = p.getString(KEY_MODEL, preset.defaultModel) ?: preset.defaultModel,
            chatEnabled = p.getBoolean(KEY_CHAT_ENABLED, false),
            autoReply = p.getBoolean(KEY_AUTO_REPLY, false),
            autoSendResume = p.getBoolean(KEY_AUTO_SEND_RESUME, true),
            localReject = p.getBoolean(KEY_LOCAL_REJECT, true),
            judgeReject = p.getBoolean(KEY_JUDGE_REJECT, true)
        )
    }

    fun save(context: Context, config: AiConfig) {
        ConfigRepository.getPrefs(context).edit()
            .putString(KEY_PROVIDER, config.provider)
            .putString(KEY_BASE_URL, config.baseUrl)
            .putString(KEY_API_KEY, config.apiKey)
            .putString(KEY_MODEL, config.model)
            .putBoolean(KEY_CHAT_ENABLED, config.chatEnabled)
            .putBoolean(KEY_AUTO_REPLY, config.autoReply)
            .putBoolean(KEY_AUTO_SEND_RESUME, config.autoSendResume)
            .putBoolean(KEY_LOCAL_REJECT, config.localReject)
            .putBoolean(KEY_JUDGE_REJECT, config.judgeReject)
            .commit()
    }

    fun isConfigured(config: AiConfig): Boolean =
        config.baseUrl.isNotBlank() && config.apiKey.isNotBlank() && config.model.isNotBlank()
}
