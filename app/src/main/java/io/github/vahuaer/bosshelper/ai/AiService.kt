package io.github.vahuaer.bosshelper.ai

import android.content.Context
import io.github.vahuaer.bosshelper.data.entity.ResumeEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object AiService {

    private const val OPENCODE_USER_AGENT = "BossAuto/1.4.3"
    private val openCodeSessionId: String =
        "ses_" + java.util.UUID.randomUUID().toString().replace("-", "")

    fun testConnection(config: AiConfig): String {
        return chatCompletion(
            config = config,
            systemPrompt = "你是一个连接测试助手，只回复 OK。",
            userPrompt = "请回复 OK",
            maxTokens = 64,
            temperature = 0.0,
            acceptEmptyContent = true
        ).trim().ifBlank { "OK" }
    }

    fun analyzeResume(config: AiConfig, resumeText: String): ResumeAnalysis {
        val content = chatCompletion(
            config = config,
            systemPrompt = "你是专业的简历分析助手。只输出一个 JSON 对象，不要输出 Markdown 代码块或额外解释。",
            userPrompt = """
                请分析以下简历，输出 JSON：
                {"core_skills":["技能1","技能2"],"work_experience":["经历1","经历2"],"education":["教育背景1"],"summary":"一句话总结候选人的核心竞争力"}
                要求：提取真实存在的信息，不要编造；每个数组最多 8 条，每条尽量简短。
                简历内容：
                ${resumeText.take(12000)}
            """.trimIndent(),
            maxTokens = 4096,
            temperature = 0.2
        )
        val json = parseJsonObject(content)
        return ResumeAnalysis(
            coreSkills = jsonArrayStrings(json.optJSONArray("core_skills")),
            workExperience = jsonArrayStrings(json.optJSONArray("work_experience")),
            education = jsonArrayStrings(json.optJSONArray("education")),
            summary = json.optString("summary", "").trim()
        )
    }

    fun generateGreeting(config: AiConfig, resume: ResumeEntity, jobTitle: String): String {
        val text = chatCompletion(
            config = config,
            systemPrompt = "你是求职沟通助手。请用自然、真诚、简洁的中文写一段 BOSS 直聘首次打招呼消息。",
            userPrompt = """
                请根据以下简历和岗位，生成一段用于首次沟通的自我介绍：
                - 岗位：${jobTitle.ifBlank { "目标岗位" }}
                - 字数：120-200 字
                - 突出与岗位最匹配的技能和经验，不要编造简历中没有的内容
                - 不要使用“尊敬的 HR”等过于模板化的称呼，直接开始
                - 只输出招呼语正文，不要加引号或解释

                简历：
                ${resumeContext(resume)}
            """.trimIndent(),
            maxTokens = 2048,
            temperature = 0.7
        )
        return text.trim().trim('"', '“', '”')
    }

    fun judgeChat(
        config: AiConfig,
        resume: ResumeEntity?,
        jobTitle: String,
        companyName: String,
        messages: List<ChatTurn>
    ): ChatJudgment {
        val transcript = messages.joinToString("\n") { turn ->
            val who = if (turn.role == "me") "我" else "HR"
            "$who：${turn.content}"
        }
        val content = chatCompletion(
            config = config,
            systemPrompt = """
                你是求职者的聊天助手。根据简历、岗位和最近的聊天记录，判断 HR 意图并给出一条合适的回复。
                只输出一个 JSON 对象，不要输出 Markdown 代码块或额外解释：
                {
                  "action": "continue|hr_rejected|declined|interview|send_resume",
                  "reply": "要发送给 HR 的中文回复；拒绝或婉拒时必须为空字符串",
                  "reason": "简短判断依据",
                  "interview": false,
                  "send_resume": false,
                  "rejected": false,
                  "declined": false
                }
                规则：
                1. HR 明确表示不合适、已招满、岗位关闭、暂不考虑、不匹配等，action 设为 hr_rejected，rejected=true，reply 必须为空。
                2. HR 委婉拒绝、说“先保持联系/以后有机会/暂时不需要”等，action 设为 declined，declined=true，reply 必须为空。
                3. HR 要求发简历、提到“简历”“发份简历”“附件”，action 设为 send_resume，send_resume=true，reply 可简短礼貌回应。
                4. HR 约面试、问面试时间、让加微信详聊，action 设为 interview，interview=true，reply 礼貌确认并给出合适的回应。
                5. 其他需要继续沟通的情况，action 设为 continue，reply 给出一条自然、简短、个性化的中文回复，不超过 80 字。
                6. 不要编造简历中没有的经历；不要承诺无法确定的时间。
            """.trimIndent(),
            userPrompt = """
                岗位：${jobTitle.ifBlank { "未知" }}
                公司：${companyName.ifBlank { "未知" }}
                我的简历：
                ${resumeContext(resume)}
                最近聊天记录（按时间顺序，最多 20 条）：
                ${transcript.ifBlank { "（暂无聊天记录）" }}
            """.trimIndent(),
            maxTokens = 4096,
            temperature = 0.4
        )
        val json = parseJsonObject(content)
        val action = json.optString("action", "continue").trim().lowercase()
        val interview = json.optBoolean("interview", action == "interview")
        val sendResume = json.optBoolean("send_resume", action == "send_resume")
        val rejected = json.optBoolean("rejected", action == "hr_rejected")
        val declined = json.optBoolean("declined", action == "declined")
        var reply = json.optString("reply", "").trim().trim('"', '“', '”')
        if (rejected || declined || action == "hr_rejected" || action == "declined") {
            reply = ""
        }
        return ChatJudgment(
            action = when {
                rejected || action == "hr_rejected" -> "hr_rejected"
                declined || action == "declined" -> "declined"
                interview || action == "interview" -> "interview"
                sendResume || action == "send_resume" -> "send_resume"
                else -> "continue"
            },
            reply = reply,
            reason = json.optString("reason", "").trim(),
            interview = interview || action == "interview",
            sendResume = sendResume || action == "send_resume",
            rejected = rejected || action == "hr_rejected",
            declined = declined || action == "declined"
        )
    }

    private fun resumeContext(resume: ResumeEntity?): String {
        if (resume == null) return "（未上传简历）"
        val sb = StringBuilder()
        if (resume.name.isNotBlank()) sb.append("简历名称：").append(resume.name).append('\n')
        if (resume.targetJobKeywords.isNotBlank()) sb.append("目标岗位：").append(resume.targetJobKeywords).append('\n')
        if (resume.coreSkills.isNotBlank()) sb.append("核心技能：").append(resume.coreSkills).append('\n')
        if (resume.workExperience.isNotBlank()) sb.append("工作经验：").append(resume.workExperience).append('\n')
        if (resume.education.isNotBlank()) sb.append("教育背景：").append(resume.education).append('\n')
        if (resume.summary.isNotBlank()) sb.append("总结：").append(resume.summary).append('\n')
        sb.append("简历正文：").append(resume.rawText.take(6000))
        return sb.toString()
    }

    private fun chatCompletion(
        config: AiConfig,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
        temperature: Double,
        acceptEmptyContent: Boolean = false
    ): String {
        require(config.baseUrl.isNotBlank()) { "AI 接口地址为空" }
        require(config.apiKey.isNotBlank()) { "AI API Key 为空" }
        require(config.model.isNotBlank()) { "AI 模型名为空" }

        val url = URL(config.baseUrl.trimEnd('/') + "/chat/completions")
        val isOpenCode = config.provider == "opencode" ||
            url.host.equals("opencode.ai", ignoreCase = true) ||
            url.host.endsWith(".opencode.ai", ignoreCase = true)
        val model = config.model
        val body = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                put(JSONObject().put("role", "user").put("content", userPrompt))
            })
            put("temperature", temperature)
            put("max_tokens", maxTokens)
            put("stream", false)
            if (isOpenCode) {
                // Go 网关会把请求翻译到各模型原生 API，部分思考模型不接受自定义温度，统一省略
                remove("temperature")
            }
            // 2026 年现役模型大多默认开启深度思考；按厂商参数关闭或降低思考强度，
            // 避免聊天/简历判断只拿到 reasoning_content 而没有最终正文。
            when (config.provider) {
                "deepseek", "volcengine" -> put("thinking", JSONObject().put("type", "disabled"))
                "moonshot", "minimax", "zhipu", "gemini" -> put("reasoning_effort", "low")
                "dashscope" -> if (model.startsWith("qwen", ignoreCase = true)) {
                    put("enable_thinking", false)
                }
                "openai" -> if (model.startsWith("gpt-6", ignoreCase = true) || model.startsWith("gpt-5", ignoreCase = true)) {
                    put("reasoning_effort", "low")
                    remove("max_tokens")
                    put("max_completion_tokens", maxTokens)
                    remove("temperature")
                }
            }
        }.toString()

        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = (config.timeoutSeconds.coerceIn(10, 180)) * 1000
            readTimeout = (config.timeoutSeconds.coerceIn(10, 180)) * 1000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            setRequestProperty("Accept", "application/json")
            if (isOpenCode) {
                // OpenCode Go 要求客户端发送自有 User-Agent 与会话 ID，用于路由与提示词缓存
                setRequestProperty("User-Agent", OPENCODE_USER_AGENT)
                setRequestProperty("x-opencode-session", openCodeSessionId)
            }
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val responseText = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                throw IllegalStateException("AI 请求失败 HTTP $code: ${responseText.take(300)}")
            }
            val root = JSONObject(responseText)
            val choices = root.optJSONArray("choices")
            val message = choices?.optJSONObject(0)?.optJSONObject("message")
                ?: throw IllegalStateException("AI 返回格式异常: ${responseText.take(200)}")
            val content = message.optString("content", "")
            if (content.isBlank()) {
                if (acceptEmptyContent) return "OK"
                if (message.optString("reasoning_content", "").isNotBlank()) {
                    throw IllegalStateException("模型只返回了思考过程，未给出最终回答；请改用快速/非思考模型或调高输出上限")
                }
                throw IllegalStateException("AI 返回内容为空")
            }
            return content
        } finally {
            conn.disconnect()
        }
    }

    private fun parseJsonObject(raw: String): JSONObject {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            JSONObject(cleaned)
        } catch (t: Throwable) {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start >= 0 && end > start) JSONObject(cleaned.substring(start, end + 1)) else throw t
        }
    }

    private fun jsonArrayStrings(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val list = ArrayList<String>()
        for (i in 0 until array.length()) {
            val s = array.optString(i, "").trim()
            if (s.isNotEmpty()) list.add(s)
        }
        return list
    }
}
