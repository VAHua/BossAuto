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
            defaultModel = "deepseek-ai/DeepSeek-V4.1-Flash",
            hint = "硅基流动 API Key；已按官方模型广场更新为 DeepSeek V4.1 / GLM-5.3 / Kimi K3 等现役模型，模型名以控制台为准，可手动填写最新模型 ID",
            models = listOf(
                AiModelPreset("deepseek-ai/DeepSeek-V4.1-Flash", "DeepSeek V4.1 Flash"),
                AiModelPreset("deepseek-ai/DeepSeek-V4-Pro", "DeepSeek V4 Pro"),
                AiModelPreset("zai-org/GLM-5.3", "GLM-5.3"),
                AiModelPreset("zai-org/GLM-5.3-Flash", "GLM-5.3 Flash"),
                AiModelPreset("moonshotai/Kimi-K3", "Kimi K3"),
                AiModelPreset("Qwen/Qwen3.8-27B", "Qwen3.8 27B"),
                AiModelPreset("Qwen/Qwen3.6-35B-A3B", "Qwen3.6 35B A3B")
            )
        ),
        AiProviderPreset(
            id = "deepseek",
            label = "DeepSeek 官方",
            baseUrl = "https://api.deepseek.com/v1",
            defaultModel = "deepseek-flash",
            hint = "DeepSeek 开放平台 API Key；现役模型为 deepseek-flash（V4.1 Flash）与 deepseek-v4-pro（V4 Pro），旧 deepseek-chat / deepseek-reasoner 已停用",
            models = listOf(
                AiModelPreset("deepseek-flash", "DeepSeek V4.1 Flash"),
                AiModelPreset("deepseek-v4-pro", "DeepSeek V4 Pro")
            )
        ),
        AiProviderPreset(
            id = "volcengine",
            label = "火山引擎",
            baseUrl = "https://ark.cn-beijing.volces.com/api/v3",
            defaultModel = "doubao-seed-2-2-turbo-261215",
            hint = "火山方舟 API Key；已更新为豆包 Seed 2.2 / 2.1 与方舟上的 DeepSeek、GLM、Kimi 现役模型，也可填写控制台的接入点 ID（如 ep-2026xxxx）",
            models = listOf(
                AiModelPreset("doubao-seed-2-2-turbo-261215", "豆包 Seed 2.2 Turbo"),
                AiModelPreset("doubao-seed-2-1-pro-260915", "豆包 Seed 2.1 Pro"),
                AiModelPreset("doubao-seed-2-1-lite-260915", "豆包 Seed 2.1 Lite"),
                AiModelPreset("deepseek-v4-1-flash-261214", "DeepSeek V4.1 Flash"),
                AiModelPreset("deepseek-v4-pro-ga-260813", "DeepSeek V4 Pro"),
                AiModelPreset("glm-5-4-261123", "GLM-5.4"),
                AiModelPreset("kimi-k3-1-pro-261024", "Kimi K3.1 Pro")
            )
        ),
        AiProviderPreset(
            id = "xunfei",
            label = "讯飞星火",
            baseUrl = "https://maas-api.cn-huabei-1.xf-yun.com/v2",
            defaultModel = "spark-x2.6",
            hint = "讯飞星辰 MaaS API Key；现役星火模型为 Spark-X2.6 系列。若使用旧版星火 1.0 接口，请把地址改为 https://spark-api-open.xf-yun.com/v1 并填写旧模型名",
            models = listOf(
                AiModelPreset("spark-x2.6", "Spark-X2.6"),
                AiModelPreset("spark-x2.6-4b", "Spark-X2.6-4B"),
                AiModelPreset("spark-x2.6-preview", "Spark-X2.6-Preview")
            )
        ),
        AiProviderPreset(
            id = "dashscope",
            label = "阿里云百炼",
            baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            defaultModel = "qwen3.7-plus",
            hint = "阿里云百炼 API Key；已更新为 Qwen3.8 / Qwen3.7 / Qwen4 等现役模型，百炼同时提供 DeepSeek、Kimi、GLM 等第三方模型",
            models = listOf(
                AiModelPreset("qwen3.7-plus", "Qwen3.7 Plus（均衡推荐）"),
                AiModelPreset("qwen3.8-flash", "Qwen3.8 Flash"),
                AiModelPreset("qwen4-max", "Qwen4 Max"),
                AiModelPreset("qwen3.8-max", "Qwen3.8 Max"),
                AiModelPreset("qwen3.7-max", "Qwen3.7 Max"),
                AiModelPreset("deepseek-v4.1-flash-1214", "DeepSeek V4.1 Flash"),
                AiModelPreset("kimi-k3.1-pro", "Kimi K3.1 Pro"),
                AiModelPreset("glm-5.3", "GLM-5.3")
            )
        ),
        AiProviderPreset(
            id = "zhipu",
            label = "智谱 AI",
            baseUrl = "https://open.bigmodel.cn/api/paas/v4",
            defaultModel = "glm-5.3-flash",
            hint = "智谱开放平台 API Key；已更新为 GLM-5.4 / GLM-5.3 系列，旧 GLM-4 系列已逐步下线，最新模型名可直接手填",
            models = listOf(
                AiModelPreset("glm-5.3-flash", "GLM-5.3 Flash"),
                AiModelPreset("glm-5.4", "GLM-5.4"),
                AiModelPreset("glm-5.3", "GLM-5.3"),
                AiModelPreset("glm-5.3-flashx", "GLM-5.3 FlashX"),
                AiModelPreset("glm-4.7-flash", "GLM-4.7 Flash（免费）")
            )
        ),
        AiProviderPreset(
            id = "moonshot",
            label = "月之暗面 Kimi",
            baseUrl = "https://api.moonshot.cn/v1",
            defaultModel = "kimi-k3.1-pro",
            hint = "Kimi 开放平台 API Key；现役模型为 K3.1 Pro / K3 系列，旧 moonshot-v1 系列已下线，新模型名可直接手填",
            models = listOf(
                AiModelPreset("kimi-k3.1-pro", "Kimi K3.1 Pro"),
                AiModelPreset("kimi-k3.1-pro-highspeed", "Kimi K3.1 Pro 高速版"),
                AiModelPreset("kimi-k3", "Kimi K3")
            )
        ),
        AiProviderPreset(
            id = "minimax",
            label = "MiniMax",
            baseUrl = "https://api.minimax.cn/v1",
            defaultModel = "MiniMax-M3.1-Flash",
            hint = "MiniMax 开放平台 API Key（国内站 api.minimax.cn）；旧 M2.5 / M2.7 已下线，国际站请把地址改为 https://api.minimax.io/v1",
            models = listOf(
                AiModelPreset("MiniMax-M3.1-Flash", "MiniMax M3.1 Flash"),
                AiModelPreset("MiniMax-M4", "MiniMax M4"),
                AiModelPreset("MiniMax-M4-Highspeed", "MiniMax M4 高速版"),
                AiModelPreset("MiniMax-M3", "MiniMax M3"),
                AiModelPreset("DeepSeek-Flash", "DeepSeek Flash（平台三方）")
            )
        ),
        AiProviderPreset(
            id = "baidu",
            label = "百度千帆",
            baseUrl = "https://qianfan.baidubce.com/v2",
            defaultModel = "ernie-5.5-flash-preview",
            hint = "百度智能云千帆 API Key（V2 接口）；已更新为文心 ERNIE 5.5 与千帆上的 DeepSeek V4.1 模型，模型名以控制台为准",
            models = listOf(
                AiModelPreset("ernie-5.5-flash-preview", "文心 ERNIE 5.5 Flash Preview"),
                AiModelPreset("deepseek-v4.1-flash-1214", "DeepSeek V4.1 Flash"),
                AiModelPreset("deepseek-v4.1-flash", "DeepSeek V4.1 Flash（旧名兼容）")
            )
        ),
        AiProviderPreset(
            id = "openai",
            label = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            defaultModel = "gpt-6.2-sol",
            hint = "OpenAI API Key；已更新为 GPT-6.3 / 6.2 系列，需要可访问 api.openai.com 的网络环境，新模型名可直接手填",
            models = listOf(
                AiModelPreset("gpt-6.2-sol", "GPT-6.2 Sol（均衡推荐）"),
                AiModelPreset("gpt-6.3-astra", "GPT-6.3 Astra"),
                AiModelPreset("gpt-6.2-astra", "GPT-6.2 Astra"),
                AiModelPreset("gpt-6.1-terra", "GPT-6.1 Terra"),
                AiModelPreset("gpt-6-luna", "GPT-6 Luna")
            )
        ),
        AiProviderPreset(
            id = "gemini",
            label = "Google Gemini",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai/",
            defaultModel = "gemini-4-hydrogen",
            hint = "Google AI Studio（Gemini API）Key；使用官方 OpenAI 兼容地址，已内置 Gemini 4 / 3.8 现役模型；新一代模型默认思考，调用时会自动降低思考强度",
            models = listOf(
                AiModelPreset("gemini-4-hydrogen", "Gemini 4 Hydrogen（均衡推荐）"),
                AiModelPreset("gemini-4-neon", "Gemini 4 Neon"),
                AiModelPreset("gemini-4-carbon", "Gemini 4 Carbon"),
                AiModelPreset("gemini-3.8-flash", "Gemini 3.8 Flash"),
                AiModelPreset("gemini-3.6-flash", "Gemini 3.6 Flash"),
                AiModelPreset("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite")
            )
        ),
        AiProviderPreset(
            id = "openrouter",
            label = "OpenRouter",
            baseUrl = "https://openrouter.ai/api/v1",
            defaultModel = "deepseek/deepseek-v4.1-flash-1214",
            hint = "OpenRouter API Key；一个 Key 可调用多家模型，模型名格式为 厂商/模型，模型 ID 以 openrouter.ai/models 为准",
            models = listOf(
                AiModelPreset("deepseek/deepseek-v4.1-flash-1214", "DeepSeek V4.1 Flash"),
                AiModelPreset("openai/gpt-6.2-sol", "GPT-6.2 Sol"),
                AiModelPreset("openai/gpt-6.3-astra", "GPT-6.3 Astra"),
                AiModelPreset("google/gemini-4-neon", "Gemini 4 Neon"),
                AiModelPreset("anthropic/claude-sonnet-5.5", "Claude Sonnet 5.5"),
                AiModelPreset("moonshotai/kimi-k3.1-pro", "Kimi K3.1 Pro"),
                AiModelPreset("z-ai/glm-5.4", "GLM-5.4"),
                AiModelPreset("qwen/qwen3.8-flash-next", "Qwen3.8 Flash Next")
            )
        ),
        AiProviderPreset(
            id = "opencode",
            label = "OpenCode Go",
            baseUrl = "https://opencode.ai/inference/go/openai/v1",
            defaultModel = "deepseek-v4.1-flash",
            hint = "OpenCode Console API Key（oc_sk_ 开头）；Go 订阅专用 OpenAI 兼容地址，已按 opencode.ai/zh/console/go 页面内置全部 31 个 Go 模型（Go / Go Plus / Go Teams 通用）。未订阅 Go 可手动改为按量付费地址 https://opencode.ai/inference/openai/v1；标注限地区 / 限时的模型以官方控制台为准",
            models = listOf(
                AiModelPreset("kimi-k3", "Kimi K3"),
                AiModelPreset("gemini-4-argon", "Gemini 4 Argon"),
                AiModelPreset("qwen3.8-max", "Qwen3.8 Max"),
                AiModelPreset("grok-4.7", "Grok 4.7"),
                AiModelPreset("glm-5.4", "GLM-5.4"),
                AiModelPreset("qwen4-max", "Qwen4 Max"),
                AiModelPreset("kimi-k3.1-pro", "Kimi K3.1 Pro"),
                AiModelPreset("minimax-m4", "MiniMax M4"),
                AiModelPreset("deepseek-v4-pro", "DeepSeek V4 Pro"),
                AiModelPreset("step-5", "Step 5（限时）"),
                AiModelPreset("gpt-5.6-luna", "GPT-5.6 Luna"),
                AiModelPreset("glm-5.3", "GLM-5.3"),
                AiModelPreset("hy4", "Hy4"),
                AiModelPreset("minimax-m3", "MiniMax-M3"),
                AiModelPreset("mimo-v2.6-pro", "MiMo-V2.6-Pro"),
                AiModelPreset("claude-haiku-5-5", "Claude Haiku 5.5"),
                AiModelPreset("minimax-m3.1-flash", "MiniMax M3.1 Flash"),
                AiModelPreset("gpt-6-luna", "GPT-6 Luna"),
                AiModelPreset("qwen3.7-plus", "Qwen3.7 Plus"),
                AiModelPreset("qwen3.8-flash", "Qwen3.8 Flash"),
                AiModelPreset("glm-5.3-flash", "GLM-5.3-Flash"),
                AiModelPreset("longcat-2.5", "LongCat-2.5"),
                AiModelPreset("mimo-v2.6-flash", "MiMo-V2.6-Flash"),
                AiModelPreset("muse-ember-1.1", "Muse Ember 1.1（限地区）"),
                AiModelPreset("deepseek-v4.1-flash", "DeepSeek V4.1 Flash 1214（均衡推荐）"),
                AiModelPreset("muse-spark-1.2-contributor", "Muse Spark 1.2 Contributor（限地区）"),
                AiModelPreset("muse-spark-1.3-contributor", "Muse Spark 1.3 Contributor（限地区）"),
                AiModelPreset("hy4-flash", "Hy4 flash"),
                AiModelPreset("beam-contributor", "Beam Contributor（限地区/限时）"),
                AiModelPreset("iceman-contributor-free", "Iceman Contributor Free（限时）"),
                AiModelPreset("subq-savant-1.4-free", "SubQ Savant 1.4 Free（限地区/限时）")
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
