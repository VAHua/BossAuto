package io.github.vahuaer.bosshelper.ai

import android.content.Context
import io.github.vahuaer.bosshelper.data.ConfigRepository

data class AiModelPreset(
    val id: String,
    val label: String
)

data class AiProviderPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    val hint: String,
    val models: List<AiModelPreset> = emptyList()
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
            defaultModel = "deepseek-ai/DeepSeek-V3",
            hint = "硅基流动 API Key；模型名以控制台「模型广场」为准，可手动填写最新模型 ID",
            models = listOf(
                AiModelPreset("deepseek-ai/DeepSeek-V3", "DeepSeek V3"),
                AiModelPreset("deepseek-ai/DeepSeek-R1", "DeepSeek R1"),
                AiModelPreset("Qwen/Qwen2.5-7B-Instruct", "Qwen2.5 7B"),
                AiModelPreset("Qwen/Qwen2.5-72B-Instruct", "Qwen2.5 72B"),
                AiModelPreset("Qwen/QwQ-32B", "QwQ 32B"),
                AiModelPreset("THUDM/glm-4-9b-chat", "GLM-4 9B"),
                AiModelPreset("meta-llama/Llama-3.3-70B-Instruct", "Llama 3.3 70B")
            )
        ),
        AiProviderPreset(
            id = "deepseek",
            label = "DeepSeek 官方",
            baseUrl = "https://api.deepseek.com/v1",
            defaultModel = "deepseek-chat",
            hint = "DeepSeek 开放平台 API Key；deepseek-chat 为通用对话模型，deepseek-reasoner 为推理模型；新模型名可直接手填",
            models = listOf(
                AiModelPreset("deepseek-chat", "DeepSeek Chat（V3）"),
                AiModelPreset("deepseek-reasoner", "DeepSeek Reasoner（R1）")
            )
        ),
        AiProviderPreset(
            id = "volcengine",
            label = "火山引擎",
            baseUrl = "https://ark.cn-beijing.volces.com/api/v3",
            defaultModel = "doubao-pro-32k",
            hint = "火山方舟 API Key；模型名可填控制台的模型名，或接入点 ID（如 ep-2024xxxx）",
            models = listOf(
                AiModelPreset("doubao-pro-32k", "豆包 Pro 32K"),
                AiModelPreset("doubao-lite-32k", "豆包 Lite 32K"),
                AiModelPreset("doubao-1.5-pro-32k", "豆包 1.5 Pro 32K"),
                AiModelPreset("deepseek-v3", "DeepSeek V3"),
                AiModelPreset("deepseek-r1", "DeepSeek R1")
            )
        ),
        AiProviderPreset(
            id = "xunfei",
            label = "讯飞星火",
            baseUrl = "https://spark-api-open.xf-yun.com/v1",
            defaultModel = "generalv3.5",
            hint = "讯飞开放平台 API Key；不同版本模型名不同，可手动改成 4.0Ultra、max-32k 等",
            models = listOf(
                AiModelPreset("4.0Ultra", "星火 4.0 Ultra"),
                AiModelPreset("max-32k", "星火 Max 32K"),
                AiModelPreset("pro-128k", "星火 Pro 128K"),
                AiModelPreset("generalv3.5", "星火 General 3.5"),
                AiModelPreset("lite", "星火 Lite")
            )
        ),
        AiProviderPreset(
            id = "dashscope",
            label = "阿里云百炼",
            baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            defaultModel = "qwen-plus",
            hint = "阿里云百炼 API Key；通义千问与百炼上的 DeepSeek 模型均使用此兼容地址",
            models = listOf(
                AiModelPreset("qwen-plus", "通义千问 Plus"),
                AiModelPreset("qwen-turbo", "通义千问 Turbo"),
                AiModelPreset("qwen-max", "通义千问 Max"),
                AiModelPreset("qwen-long", "通义千问 Long"),
                AiModelPreset("deepseek-v3", "DeepSeek V3"),
                AiModelPreset("deepseek-r1", "DeepSeek R1")
            )
        ),
        AiProviderPreset(
            id = "zhipu",
            label = "智谱 AI",
            baseUrl = "https://open.bigmodel.cn/api/paas/v4",
            defaultModel = "glm-4-flash",
            hint = "智谱开放平台 API Key；支持 GLM-4 系列，最新模型名可直接手填",
            models = listOf(
                AiModelPreset("glm-4-plus", "GLM-4 Plus"),
                AiModelPreset("glm-4-flash", "GLM-4 Flash"),
                AiModelPreset("glm-4-air", "GLM-4 Air"),
                AiModelPreset("glm-4-long", "GLM-4 Long")
            )
        ),
        AiProviderPreset(
            id = "moonshot",
            label = "月之暗面 Kimi",
            baseUrl = "https://api.moonshot.cn/v1",
            defaultModel = "moonshot-v1-8k",
            hint = "Moonshot 开放平台 API Key；按上下文长度选择 8k / 32k / 128k，新模型名可直接手填",
            models = listOf(
                AiModelPreset("moonshot-v1-8k", "Kimi 8K"),
                AiModelPreset("moonshot-v1-32k", "Kimi 32K"),
                AiModelPreset("moonshot-v1-128k", "Kimi 128K")
            )
        ),
        AiProviderPreset(
            id = "minimax",
            label = "MiniMax",
            baseUrl = "https://api.minimax.chat/v1",
            defaultModel = "abab6.5s-chat",
            hint = "MiniMax 开放平台 API Key；若使用国际站或新模型，请手动修改接口地址和模型名",
            models = listOf(
                AiModelPreset("abab6.5s-chat", "abab6.5s"),
                AiModelPreset("abab6.5-chat", "abab6.5"),
                AiModelPreset("MiniMax-Text-01", "MiniMax-Text-01")
            )
        ),
        AiProviderPreset(
            id = "baidu",
            label = "百度千帆",
            baseUrl = "https://qianfan.baidubce.com/v2",
            defaultModel = "ernie-4.0-turbo-8k",
            hint = "百度智能云千帆 API Key；支持文心 ERNIE 与千帆上的 DeepSeek 模型，模型名以控制台为准",
            models = listOf(
                AiModelPreset("ernie-4.0-turbo-8k", "文心 4.0 Turbo 8K"),
                AiModelPreset("ernie-4.0-8k", "文心 4.0 8K"),
                AiModelPreset("ernie-3.5-8k", "文心 3.5 8K"),
                AiModelPreset("deepseek-v3", "DeepSeek V3"),
                AiModelPreset("deepseek-r1", "DeepSeek R1")
            )
        ),
        AiProviderPreset(
            id = "openai",
            label = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            defaultModel = "gpt-4o-mini",
            hint = "OpenAI API Key；需要可访问 api.openai.com 的网络环境，新模型名可直接手填",
            models = listOf(
                AiModelPreset("gpt-4o-mini", "GPT-4o mini"),
                AiModelPreset("gpt-4o", "GPT-4o"),
                AiModelPreset("gpt-4.1-mini", "GPT-4.1 mini"),
                AiModelPreset("gpt-4.1", "GPT-4.1")
            )
        ),
        AiProviderPreset(
            id = "openrouter",
            label = "OpenRouter",
            baseUrl = "https://openrouter.ai/api/v1",
            defaultModel = "deepseek/deepseek-chat",
            hint = "OpenRouter API Key；一个 Key 可调用多家模型，模型名格式为 厂商/模型",
            models = listOf(
                AiModelPreset("deepseek/deepseek-chat", "DeepSeek Chat"),
                AiModelPreset("deepseek/deepseek-r1", "DeepSeek R1"),
                AiModelPreset("openai/gpt-4o-mini", "GPT-4o mini"),
                AiModelPreset("google/gemini-2.0-flash-001", "Gemini 2.0 Flash"),
                AiModelPreset("anthropic/claude-3.5-sonnet", "Claude 3.5 Sonnet")
            )
        ),
        AiProviderPreset(
            id = "custom",
            label = "自定义 / 本地",
            baseUrl = "",
            defaultModel = "",
            hint = "任意兼容 OpenAI /chat/completions 的接口，例如 OneAPI、NewAPI、Ollama（http://局域网IP:11434/v1）等；请手动填写 Base URL 与模型名",
            models = emptyList()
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
