package io.github.vahuaer.bosshelper.xposed.helper

import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import io.github.vahuaer.bosshelper.xposed.BossHookEngine
import org.json.JSONArray
import org.json.JSONObject

/**
 * 聊天页视图读取与操作辅助：
 * - 从聊天列表提取最近消息（按左右位置区分“我/HR”）
 * - 定位输入框并发送回复
 * - 点击“发简历 / 同意”并在简历选择页选择匹配简历后发送
 * - 本地识别拒绝/婉拒文案
 */
object ChatHelper {

    data class ChatMessage(
        val role: String, // me / hr
        val text: String
    )

    data class RejectResult(
        val status: String, // rejected / declined
        val reason: String
    )

    private val CHROME_EXACT = setOf(
        "换电话", "换微信", "发简历", "投简历", "不感兴趣", "发送", "收藏职位",
        "职位详情", "继续沟通", "立即沟通", "在线", "刚刚活跃", "今日活跃", "昨日活跃",
        "3日内活跃", "本周活跃", "未知", "请输入", "说点什么", "常用语", "表情", "更多",
        "同意", "拒绝", "确定", "取消", "完成", "打招呼", "沟通中", "已读", "送达",
        "职位描述", "任职要求", "岗位职责", "公司介绍", "工作地址", "查看全部",
        "展开", "收起", "不合适", "感兴趣", "打招呼语", "附件简历", "选择简历"
    )

    private val JOB_TITLE_HINTS = listOf(
        "工程师", "开发", "测试", "产品", "运营", "设计", "销售", "实习",
        "顾问", "经理", "主管", "专员", "客服", "财务", "人事", "行政",
        "算法", "前端", "后端", "数据", "运维", "实施", "售前", "售后",
        "分析师", "架构师", "研究员", "教师", "讲师"
    )

    fun extractMessages(
        rootView: View,
        ignoreJobTitle: String = "",
        ignoreCompany: String = ""
    ): List<ChatMessage> {
        val rootLoc = IntArray(2)
        rootView.getLocationOnScreen(rootLoc)
        val rootWidth = rootView.width.coerceAtLeast(1)

        data class Item(val top: Int, val msg: ChatMessage)
        val items = ArrayList<Item>()

        fun visit(v: View) {
            if (v.visibility != View.VISIBLE) return
            if (v is TextView && v !is EditText) {
                val text = v.text?.toString()?.trim() ?: ""
                if (isMessageCandidate(text) &&
                    !isIgnoredJobCardText(text, ignoreJobTitle, ignoreCompany)
                ) {
                    val rect = Rect()
                    val visible = v.getGlobalVisibleRect(rect)
                    if (visible && rect.width() > 0 && rect.height() > 0) {
                        val centerX = rect.centerX() - rootLoc[0]
                        val role = if (centerX > rootWidth * 0.55f) "me" else "hr"
                        items.add(Item(rect.top, ChatMessage(role, text)))
                    }
                }
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) visit(v.getChildAt(i))
            }
        }
        visit(rootView)
        items.sortBy { it.top }
        return items.map { it.msg }.takeLast(20)
    }

    private fun isIgnoredJobCardText(text: String, jobTitle: String, company: String): Boolean {
        val title = jobTitle.trim()
        val comp = company.trim()
        if (title.length >= 2 && (text == title || text.contains(title))) return true
        if (comp.length >= 2 && (text.contains(comp) || comp.contains(text))) return true
        if (Regex("(不需要融资|未融资|天使轮|A轮|B轮|C轮|D轮|已上市|融资)").containsMatchIn(text)) return true
        if (Regex("^\\d+(-\\d+)?人$").matches(text)) return true
        if (Regex("^\\d+(-\\d+)?人.*").matches(text) && text.length <= 12) return true
        if (text in setOf(
                "经验不限", "应届生", "1年以内", "1-3年", "3-5年", "5-10年", "10年以上",
                "学历不限", "中专/中技", "高中", "大专", "本科", "硕士", "博士"
            )
        ) return true
        return false
    }

    private fun isMessageCandidate(text: String): Boolean {
        if (text.isBlank() || text.length > 500) return false
        if (CHROME_EXACT.contains(text)) return false
        if (text.startsWith("由你发起") || text.startsWith("你已") || text.startsWith("对方已")) return false
        if (Regex("^\\d{1,2}:\\d{2}$").matches(text)) return false
        if (Regex("^\\d{4}-\\d{2}-\\d{2}.*").matches(text)) return false
        if (Regex("^(昨天|今天|星期|周)[一二三四五六日天]?.*").matches(text)) return false
        if (Regex("^\\d+(\\.\\d+)?-\\d+(\\.\\d+)?\\s*[Kk万]").containsMatchIn(text)) return false
        if (text.length <= 8 && (text.endsWith("活跃") || text.endsWith("在线"))) return false
        return true
    }

    fun toJsonArray(messages: List<ChatMessage>): String {
        val arr = JSONArray()
        for (m in messages) {
            arr.put(JSONObject().put("role", m.role).put("content", m.text))
        }
        return arr.toString()
    }

    fun lastHrMessage(messages: List<ChatMessage>): String {
        return messages.lastOrNull { it.role == "hr" }?.text?.trim() ?: ""
    }

    fun containsResumeRequest(text: String): Boolean {
        if (text.isBlank()) return false
        return text.contains("简历") || text.contains("附件")
    }

    fun detectRejection(text: String): RejectResult? {
        val t = text.replace(" ", "")
        if (t.isBlank()) return null
        val rejectedKeywords = listOf(
            "不合适", "不太合适", "不匹配", "已招满", "招满了", "岗位已关闭", "岗位关闭",
            "暂不考虑", "暂不需要", "暂时不需要", "无法安排", "已找到合适", "不考虑",
            "不符合要求", "不太符合", "不满足要求", "已招到", "名额已满"
        )
        for (k in rejectedKeywords) {
            if (t.contains(k)) return RejectResult("rejected", k)
        }
        val declinedKeywords = listOf(
            "保持联系", "以后有机会", "有机会再", "先不考虑", "暂时没有合适", "后续有需要", "祝求职顺利"
        )
        for (k in declinedKeywords) {
            if (t.contains(k)) return RejectResult("declined", k)
        }
        return null
    }

    fun findInput(rootView: View): View? {
        val candidates = ArrayList<Pair<Int, View>>()
        fun visit(v: View) {
            if (v.visibility != View.VISIBLE) return
            val name = v.javaClass.name
            if ((name.contains("EditText") || name.contains("EditText", ignoreCase = true)) &&
                (v is EditText || v is TextView)
            ) {
                val rect = Rect()
                if (v.getGlobalVisibleRect(rect) && rect.width() > 0 && rect.height() > 0) {
                    candidates.add(rect.bottom to v)
                }
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) visit(v.getChildAt(i))
            }
        }
        visit(rootView)
        return candidates.maxByOrNull { it.first }?.second
    }

    fun sendReply(rootView: View?, text: String): Boolean {
        if (rootView == null || text.isBlank()) return false
        val input = findInput(rootView) ?: return false
        val send = findButtonByTexts(rootView, listOf("发送")) ?: return false
        try {
            (input as? TextView)?.setText(text)
            (input as? EditText)?.let { it.setSelection(it.text.length) }
            input.requestFocus()
            return BossHookEngine.performViewOrTouchClick(send)
        } catch (t: Throwable) {
            return false
        }
    }

    fun fillInput(rootView: View?, text: String): Boolean {
        if (rootView == null || text.isBlank()) return false
        val input = findInput(rootView) ?: return false
        return try {
            (input as? TextView)?.setText(text)
            (input as? EditText)?.let { it.setSelection(it.text.length) }
            input.requestFocus()
            true
        } catch (t: Throwable) {
            false
        }
    }

    fun findButtonByTexts(
        rootView: View,
        targets: List<String>,
        contains: Boolean = false
    ): View? {
        var found: View? = null
        fun visit(v: View) {
            if (found != null || v.visibility != View.VISIBLE) return
            if (v is TextView) {
                val text = v.text?.toString()?.trim() ?: ""
                val match = targets.any { target ->
                    if (contains) text.contains(target) else text == target
                }
                if (match) {
                    found = findClickableAncestor(v) ?: v
                    return
                }
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) {
                    visit(v.getChildAt(i))
                    if (found != null) return
                }
            }
        }
        visit(rootView)
        return found
    }

    fun findResumeSendEntry(rootView: View): View? {
        // 优先找带“简历”的按钮/请求卡片
        val exact = findButtonByTexts(
            rootView,
            listOf("发简历", "发送简历", "同意发送", "同意并发送", "发送附件简历", "同意", "允许"),
            contains = false
        )
        if (exact != null) return exact
        return findButtonByTexts(
            rootView,
            listOf("同意", "发简历", "简历"),
            contains = true
        )
    }

    fun selectResumeByName(rootView: View, resumeName: String): Boolean {
        val target = resumeName.trim()
        var candidate: View? = null
        fun visit(v: View) {
            if (candidate != null || v.visibility != View.VISIBLE) return
            if (v is TextView && v !is EditText) {
                val text = v.text?.toString()?.trim() ?: ""
                if (text.isBlank()) return
                val matchByName = target.isNotBlank() &&
                    (text.contains(target, ignoreCase = true) || (text.length >= 2 && target.contains(text, ignoreCase = true)))
                val looksLikeResume = (text.contains(".pdf", true) || text.contains(".docx", true) ||
                    text.contains(".doc", true) || text.contains("附件简历")) &&
                    !text.contains("发简历")
                if (matchByName || looksLikeResume) {
                    candidate = findClickableAncestor(v) ?: v
                }
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) {
                    visit(v.getChildAt(i))
                    if (candidate != null) return
                }
            }
        }
        visit(rootView)
        return candidate?.let { BossHookEngine.performViewOrTouchClick(it) } ?: false
    }

    fun clickConfirmSend(rootView: View): Boolean {
        val btn = findButtonByTexts(rootView, listOf("发送", "确定", "完成", "确认", "选择")) ?: return false
        return BossHookEngine.performViewOrTouchClick(btn)
    }

    fun extractJobTitle(rootView: View): String {
        var result = ""
        fun visit(v: View) {
            if (result.isNotBlank() || v.visibility != View.VISIBLE) return
            if (v is TextView && v !is EditText) {
                val text = v.text?.toString()?.trim() ?: ""
                if (text.length in 2..25 &&
                    !text.contains("职位") && !text.contains("简历") &&
                    !text.contains("沟通") && !CHROME_EXACT.contains(text)
                ) {
                    val hint = JOB_TITLE_HINTS.any { text.contains(it) }
                    if (hint && text != "发送") result = text
                }
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) {
                    visit(v.getChildAt(i))
                    if (result.isNotBlank()) return
                }
            }
        }
        visit(rootView)
        return result
    }

    private fun findClickableAncestor(v: View): View? {
        var current: View? = v
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable) return current
            current = current.parent as? View
            depth++
        }
        return null
    }
}
