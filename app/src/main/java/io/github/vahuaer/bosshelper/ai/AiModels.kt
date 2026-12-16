package io.github.vahuaer.bosshelper.ai

data class AiConfig(
    val provider: String = "siliconflow",
    val baseUrl: String = "https://api.siliconflow.cn/v1",
    val apiKey: String = "",
    val model: String = "deepseek-ai/DeepSeek-V4.1-Flash",
    val timeoutSeconds: Int = 60,
    val chatEnabled: Boolean = false,
    val autoReply: Boolean = false,
    val autoSendResume: Boolean = true,
    val localReject: Boolean = true,
    val judgeReject: Boolean = true
)

data class ResumeAnalysis(
    val coreSkills: List<String> = emptyList(),
    val workExperience: List<String> = emptyList(),
    val education: List<String> = emptyList(),
    val summary: String = ""
)

data class ChatTurn(
    val role: String, // me / hr
    val content: String
)

data class ChatJudgment(
    val action: String = "continue", // continue / hr_rejected / declined / interview / send_resume
    val reply: String = "",
    val reason: String = "",
    val interview: Boolean = false,
    val sendResume: Boolean = false,
    val rejected: Boolean = false,
    val declined: Boolean = false
)
