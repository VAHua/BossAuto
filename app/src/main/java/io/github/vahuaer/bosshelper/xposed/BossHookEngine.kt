package io.github.vahuaer.bosshelper.xposed

import android.app.Activity
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import io.github.vahuaer.bosshelper.xposed.helper.AntiBanHelper
import io.github.vahuaer.bosshelper.xposed.helper.InAppFloatingOverlay
import io.github.vahuaer.bosshelper.xposed.helper.IpcClient
import io.github.vahuaer.bosshelper.xposed.helper.JobFilterEngine
import io.github.vahuaer.bosshelper.xposed.helper.ScrollHelper
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.HashSet

object BossHookEngine {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var isLoopScheduled = false

    @Volatile
    private var isAutoRunning = false

    private var topActivityRef: WeakReference<Activity>? = null

    // 当前选定并点击进入详情页的待校验岗位上下文
    data class PendingJobContext(
        val jobKey: String,
        val jobTitle: String,
        val companyName: String,
        val salaryText: String,
        val regionText: String,
        val enterTimestamp: Long = System.currentTimeMillis()
    )

    private var pendingJob: PendingJobContext? = null

    // 已经扫描处理过的岗位唯一键 (内存 + 远程持久化双重去重)
    private val scannedJobKeys = Collections.synchronizedSet(HashSet<String>())
    private val deliveredJobKeys = Collections.synchronizedSet(HashSet<String>())

    // 统计缓存 (用于悬浮窗实时显示)
    private var statScan = 0
    private var statMatch = 0
    private var statSuccess = 0
    private var statSkip = 0
    private var statFail = 0
    private var statTodaySuccess = 0
    private var currentStatusHint = "等待启动..."

    // 在聊天页停留计数器，用于发送打招呼后自动返回
    private var chatStayTicks = 0
    // 在详情页停留计数器，避免卡死在详情页
    private var detailStayTicks = 0
    // 列表页未识别到卡片 / 无法滚动的连续循环次数
    private var noCardCycles = 0

    // 列表扫描时的快速循环延迟覆盖（滚动后加速扫描）
    private var stepDelayOverride: Long? = null

    // 官方上限提示 & 每日上限只提示一次，避免日志刷屏
    private var limitStopNotified = false

    // 打招呼弹层是否已经点过「发送」
    private var greetingSent = false

    // BOSS 官方每日沟通/投递上限提示文案（命中任意一条即自动停止）
    private val LIMIT_PHRASES = listOf(
        "今日沟通人数已达上限",
        "今日沟通已达上限",
        "今日沟通次数已达上限",
        "沟通人数已达上限",
        "沟通次数已达上限",
        "沟通次数已用完",
        "今日沟通次数已用完",
        "今日投递已达上限",
        "今日投递次数已达上限",
        "今日投递次数已用完",
        "今日招呼已达上限",
        "打招呼次数已用完",
        "打招呼次数已达上限",
        "购买沟通加油包",
        "升级VIP继续沟通"
    )

    fun initHook(lpparam: XC_LoadPackage.LoadPackageParam) {
        XposedBridge.log("BOSS Auto: Initializing Hook Engine for ${lpparam.packageName}")

        try {
            // 统一 Hook Activity.onResume，精准跟踪当前栈顶 Activity
            XposedHelpers.findAndHookMethod(
                Activity::class.java,
                "onResume",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val activity = param.thisObject as? Activity ?: return
                        if (activity.packageName != "com.hpbr.bosszhipin") return

                        topActivityRef = WeakReference(activity)
                        XposedBridge.log("BOSS Auto: Resumed Activity -> ${activity.javaClass.name}")

                        syncConfigFromProvider(activity)
                        ensureLoopRunning()
                    }
                }
            )
        } catch (e: Throwable) {
            XposedBridge.log("BOSS Auto: Hook Activity.onResume failed: ${e.message}")
        }
    }

    private fun syncConfigFromProvider(activity: Activity) {
        val snapshot = IpcClient.fetchSnapshot(activity) ?: return
        isAutoRunning = snapshot.autoEnabled
        deliveredJobKeys.addAll(snapshot.deliveredKeys)
        statScan = snapshot.scanCount
        statMatch = snapshot.matchCount
        statSuccess = snapshot.successCount
        statSkip = snapshot.skipCount
        statFail = snapshot.failCount
        statTodaySuccess = snapshot.todaySuccessCount

        updateOverlay(activity, snapshot.floatWindowEnabled)
    }

    private fun updateOverlay(activity: Activity, floatWindowEnabled: Boolean = true) {
        if (!floatWindowEnabled) {
            InAppFloatingOverlay.detach(activity)
            return
        }
        InAppFloatingOverlay.attachOrUpdate(
            activity = activity,
            isRunning = isAutoRunning,
            scanCount = statScan,
            successCount = statSuccess,
            skipCount = statSkip,
            statusHint = currentStatusHint,
            onToggleRunning = { newRunning ->
                isAutoRunning = newRunning
                if (newRunning) {
                    // 用户重新启动时重置上限提示状态
                    limitStopNotified = false
                    noCardCycles = 0
                    currentStatusHint = "自动化巡航已启动"
                } else {
                    currentStatusHint = "已手动暂停"
                }
                IpcClient.setRunningState(activity, newRunning)
                IpcClient.reportLogAndStat(
                    context = activity,
                    type = "INFO",
                    message = if (newRunning) "用户在悬浮窗启动了自动投递" else "用户在悬浮窗暂停了自动投递"
                )
                updateOverlay(activity, true)
            }
        )
    }

    private fun ensureLoopRunning() {
        if (isLoopScheduled) return
        isLoopScheduled = true
        scheduleNextStep(1800L)
    }

    private fun scheduleNextStep(delayMs: Long) {
        mainHandler.postDelayed({
            var nextDelay = 2800L
            try {
                val activity = topActivityRef?.get()
                if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
                    IpcClient.fetchSnapshot(activity)?.let { snapshot ->
                        isAutoRunning = snapshot.autoEnabled
                        deliveredJobKeys.addAll(snapshot.deliveredKeys)
                        statScan = snapshot.scanCount
                        statMatch = snapshot.matchCount
                        statSuccess = snapshot.successCount
                        statSkip = snapshot.skipCount
                        statFail = snapshot.failCount
                        statTodaySuccess = snapshot.todaySuccessCount

                        updateOverlay(activity, snapshot.floatWindowEnabled)

                        if (isAutoRunning) {
                            nextDelay = AntiBanHelper.nextRandomDelay(
                                snapshot.filterConfig.minDelayMs,
                                snapshot.filterConfig.maxDelayMs
                            )
                            executeStep(activity, snapshot.filterConfig)
                            stepDelayOverride?.let {
                                nextDelay = it
                                stepDelayOverride = null
                            }
                        } else {
                            stepDelayOverride = null
                            currentStatusHint = "已暂停，点击下方按钮开始"
                            updateOverlay(activity, snapshot.floatWindowEnabled)
                        }
                    }
                }
            } catch (e: Throwable) {
                XposedBridge.log("BOSS Auto: Step execution error: ${e.message}")
            } finally {
                scheduleNextStep(nextDelay)
            }
        }, delayMs)
    }

    /**
     * 核心状态机：自动识别当前处于【职位列表页】、【职位详情页】还是【沟通聊天页】并执行对应动作
     */
    private fun executeStep(activity: Activity, config: JobFilterEngine.FilterConfig) {
        // 0. 本地每日计数达到上限，自动停止
        if (statTodaySuccess >= config.maxDailyDeliveries) {
            stopByDailyCount(activity, config.maxDailyDeliveries)
            return
        }

        val rootView = activity.window?.decorView ?: return
        val className = activity.javaClass.name

        // 1. 官方上限 / 风控弹窗检测（命中即自动停止）
        if (detectBossDailyLimit(activity, rootView)) {
            return
        }

        // 2. 打招呼弹层：点击“立即沟通”后若弹出打招呼面板，自动点一次「发送」再返回
        val sendBtn = findGreetingSendButton(rootView)
        if (sendBtn != null) {
            if (!greetingSent) {
                greetingSent = true
                performViewOrTouchClick(sendBtn)
                currentStatusHint = "已自动发送打招呼消息..."
                recordEvent(
                    activity,
                    type = "INFO",
                    message = "检测到打招呼面板，已自动点击[发送]"
                )
                updateOverlay(activity, true)
            } else {
                greetingSent = false
                currentStatusHint = "打招呼完成，返回列表继续"
                pendingJob = null
                performSafeBack(activity)
            }
            return
        }

        // 3. 判断是否在聊天/沟通页面
        if (isChatPage(className, rootView)) {
            handleChatPage(activity, config)
            return
        } else {
            chatStayTicks = 0
        }

        // 4. 判断是否在职位详情页
        val communicateButton = findButtonByText(rootView, listOf("立即沟通", "继续沟通"))
        if (communicateButton != null || isJobDetailPage(className, rootView)) {
            handleJobDetailPage(activity, rootView, communicateButton, config)
            return
        } else {
            detailStayTicks = 0
        }

        // 5. 默认作为职位列表页进行岗位卡片扫描与滚动
        greetingSent = false
        handleJobListPage(activity, rootView, config)
    }

    // ==================== 官方上限检测 ====================

    private fun detectBossDailyLimit(activity: Activity, rootView: View): Boolean {
        val nodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(rootView, nodes)
        if (nodes.isEmpty()) return false

        val combined = nodes.joinToString(" ") { it.text }

        // 一级：精确文案匹配
        var hit = LIMIT_PHRASES.firstOrNull { combined.contains(it) }

        // 二级：模糊规则兜底 —— 同时出现「今日 + 沟通/投递/招呼 + 上限/用完」才判定，避免误伤普通页面文案
        if (hit == null) {
            val hasToday = combined.contains("今日") || combined.contains("今天")
            val hasAction = combined.contains("沟通") || combined.contains("投递") || combined.contains("招呼")
            val hasQuota = combined.contains("上限") || combined.contains("用完") || combined.contains("次数不足")
            if (hasToday && hasAction && hasQuota) {
                hit = "今日沟通/投递次数已达上限"
            }
        }

        if (hit == null) return false

        if (!limitStopNotified) {
            limitStopNotified = true
            isAutoRunning = false
            IpcClient.setRunningState(activity, false)
            currentStatusHint = "检测到 BOSS 官方沟通上限，已自动停止"
            recordEvent(
                activity,
                type = "WARN",
                message = "检测到 BOSS 直聘官方上限提示「$hit」，已自动停止投递任务以保护账号！"
            )
        }
        updateOverlay(activity, true)
        return true
    }

    private fun stopByDailyCount(activity: Activity, limit: Int) {
        if (!limitStopNotified) {
            limitStopNotified = true
            isAutoRunning = false
            IpcClient.setRunningState(activity, false)
            currentStatusHint = "已达今日投递上限(${limit})，已自动停止"
            recordEvent(
                activity,
                type = "WARN",
                message = "今日投递已达设定上限(${limit}次)，自动停止以保护账号安全！"
            )
        }
        updateOverlay(activity, true)
    }

    private fun isChatPage(className: String, rootView: View): Boolean {
        if (className.contains("Chat", ignoreCase = true) || className.contains("Message", ignoreCase = true)) {
            // 排除主界面的“消息”Tab列表
            if (!className.contains("MainActivity", ignoreCase = true)) {
                return true
            }
        }
        val sendBtn = findButtonByText(rootView, listOf("发送"))
        val exchangeBtn = findButtonByText(rootView, listOf("换电话", "换微信", "发简历", "投简历"))
        return sendBtn != null && exchangeBtn != null
    }

    private fun handleChatPage(activity: Activity, config: JobFilterEngine.FilterConfig) {
        chatStayTicks++
        currentStatusHint = "已发起沟通，准备返回列表..."
        updateOverlay(activity, true)

        if (config.autoBackAfterGreet || chatStayTicks >= 1) {
            chatStayTicks = 0
            pendingJob = null
            XposedBridge.log("BOSS Auto: Navigating back from chat page to job list.")
            performSafeBack(activity)
        }
    }

    private fun isJobDetailPage(className: String, rootView: View): Boolean {
        if (className.contains("JobDetail", ignoreCase = true) || className.contains("PositionDetail", ignoreCase = true)) {
            return true
        }
        val nodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(rootView, nodes)
        return nodes.any { it.text == "职位详情" || it.text == "职位描述" }
    }

    private fun handleJobDetailPage(
        activity: Activity,
        rootView: View,
        communicateBtn: View?,
        config: JobFilterEngine.FilterConfig
    ) {
        detailStayTicks++
        val nodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(rootView, nodes)

        val currentPending = pendingJob
        val jobTitle = currentPending?.jobTitle ?: extractDetailJobTitle(nodes)
        val companyName = currentPending?.companyName ?: extractDetailCompany(nodes)
        val salaryText = currentPending?.salaryText ?: extractSalaryText(nodes)
        val regionText = currentPending?.regionText ?: extractRegionText(nodes)
        val jobKey = currentPending?.jobKey ?: "$jobTitle|$companyName|$salaryText"

        // 拼接详情页所有描述文字用于“岗位详情排除关键词”与“包含关键词”校验
        val detailFullText = nodes.joinToString("\n") { it.text }

        // 检查按钮是不是“继续沟通”（说明已经沟通过了）
        val btnText = (communicateBtn as? TextView)?.text?.toString() ?: findTextInside(communicateBtn)
        if (btnText.contains("继续沟通") || deliveredJobKeys.contains(jobKey)) {
            currentStatusHint = "已沟通过: $jobTitle，返回列表"
            deliveredJobKeys.add(jobKey)
            recordEvent(
                activity,
                type = "SKIP",
                message = "跳过已沟通岗位：$jobTitle ($companyName)",
                deltaSkip = 1
            )
            pendingJob = null
            performSafeBack(activity)
            return
        }

        // 执行包含详情文本的完整过滤检查
        val (passed, reason) = JobFilterEngine.shouldApply(
            jobTitle = jobTitle,
            companyName = companyName,
            region = regionText,
            salaryText = salaryText,
            detailText = detailFullText,
            config = config,
            checkDetail = true
        )

        if (!passed) {
            currentStatusHint = "详情不符: $reason"
            recordEvent(
                activity,
                type = "SKIP",
                message = "详情过滤跳过 [$jobTitle | $companyName] -> $reason",
                deltaSkip = 1
            )
            pendingJob = null
            performSafeBack(activity)
            return
        }

        // 匹配通过！点击“立即沟通”
        if (communicateBtn != null) {
            currentStatusHint = "投递中: $jobTitle"
            val clicked = performViewOrTouchClick(communicateBtn)
            if (clicked) {
                deliveredJobKeys.add(jobKey)
                IpcClient.markDelivered(
                    context = activity,
                    jobKey = jobKey,
                    jobTitle = jobTitle,
                    companyName = companyName,
                    salary = salaryText,
                    region = regionText
                )
                recordEvent(
                    activity,
                    type = "SUCCESS",
                    message = "成功投递沟通：$jobTitle | $companyName | $salaryText | $regionText",
                    deltaMatch = 1,
                    deltaSuccess = 1
                )
                pendingJob = null
            } else {
                recordEvent(
                    activity,
                    type = "ERROR",
                    message = "点击[立即沟通]失败：$jobTitle ($companyName)",
                    deltaFail = 1
                )
                pendingJob = null
                performSafeBack(activity)
            }
        } else if (detailStayTicks >= 2) {
            detailStayTicks = 0
            pendingJob = null
            performSafeBack(activity)
        }
    }

    /**
     * 在职位列表页提取可见的岗位卡片，逐个进行预检并点击进入详情页（或向下滚动加载更多）
     */
    private fun handleJobListPage(
        activity: Activity,
        rootView: View,
        config: JobFilterEngine.FilterConfig
    ) {
        val cards = extractJobCardsFromViewTree(rootView)

        if (cards.isEmpty()) {
            noCardCycles++
            currentStatusHint = "等待岗位列表加载... (第${noCardCycles}次)"
            updateOverlay(activity, true)
            if (noCardCycles == 1 || noCardCycles == 5) {
                recordEvent(
                    activity,
                    type = "INFO",
                    message = "未识别到岗位卡片，正在尝试向下滑动以触发列表加载"
                )
            }
            // 即使没识别到卡片也尝试滑动，避免卡在当前屏
            applyScrollOutcome(ScrollHelper.scrollListDown(rootView))
            return
        }
        noCardCycles = 0

        for (card in cards) {
            val jobKey = "${card.jobTitle}|${card.companyName}|${card.salaryText}"
            if (scannedJobKeys.contains(jobKey)) {
                continue
            }
            scannedJobKeys.add(jobKey)

            // 已在历史投递库中则直接跳过
            if (deliveredJobKeys.contains(jobKey)) {
                recordEvent(
                    activity,
                    type = "SKIP",
                    message = "历史已投递去重跳过：${card.jobTitle} (${card.companyName})",
                    deltaScan = 1,
                    deltaSkip = 1
                )
                continue
            }

            // 列表卡片预检（名称包含词、名称排除词、薪酬区间、地区、公司黑名单）
            val (cardPassed, reason) = JobFilterEngine.checkListCard(
                jobTitle = card.jobTitle,
                companyName = card.companyName,
                region = card.regionText,
                salaryText = card.salaryText,
                config = config
            )

            if (!cardPassed) {
                currentStatusHint = "跳过: ${card.jobTitle}"
                recordEvent(
                    activity,
                    type = "SKIP",
                    message = "列表过滤跳过 [${card.jobTitle} | ${card.salaryText} | ${card.companyName} | ${card.regionText}] -> $reason",
                    deltaScan = 1,
                    deltaSkip = 1
                )
                continue
            }

            // 列表预检通过！点击该卡片进入岗位详情页核查详情词并点击“立即沟通”
            currentStatusHint = "查看详情: ${card.jobTitle}"
            recordEvent(
                activity,
                type = "INFO",
                message = "初筛命中 [${card.jobTitle} | ${card.salaryText} | ${card.companyName}]，正在打开详情页...",
                deltaScan = 1
            )

            pendingJob = PendingJobContext(
                jobKey = jobKey,
                jobTitle = card.jobTitle,
                companyName = card.companyName,
                salaryText = card.salaryText,
                regionText = card.regionText
            )

            val clicked = performViewOrTouchClick(card.cardContainer)
            if (clicked) {
                return
            } else {
                pendingJob = null
                recordEvent(
                    activity,
                    type = "ERROR",
                    message = "点击职位卡片失败：${card.jobTitle}",
                    deltaFail = 1
                )
            }
        }

        // 当前屏幕内的卡片全部扫描完毕，模拟真人向上滑动列表加载下一页岗位
        val scannedCount = cards.count {
            scannedJobKeys.contains("${it.jobTitle}|${it.companyName}|${it.salaryText}")
        }
        currentStatusHint = "本屏 ${cards.size} 个岗位已扫描，向下滑动继续..."
        updateOverlay(activity, true)
        XposedBridge.log("BOSS Auto: Screen scanned ($scannedCount/${cards.size}), now scrolling down.")

        applyScrollOutcome(ScrollHelper.scrollListDown(rootView))
    }

    /**
     * 根据滚动结果调整下一次扫描节奏：
     * - 正常滚动：约 0.7~1.1 秒后立刻扫描下一屏（暴力快速扫描）
     * - 触底：约 1.4~2.0 秒后重试，给列表加载留出时间
     */
    private fun applyScrollOutcome(outcome: ScrollHelper.Outcome) {
        stepDelayOverride = when (outcome) {
            ScrollHelper.Outcome.MOVED -> kotlin.random.Random.nextLong(700L, 1100L)
            ScrollHelper.Outcome.AT_BOTTOM -> kotlin.random.Random.nextLong(1400L, 2000L)
            ScrollHelper.Outcome.NO_TARGET -> kotlin.random.Random.nextLong(1500L, 2200L)
        }
    }

    // ==================== View 树卡片识别与提取 ====================

    data class JobCardInfo(
        val cardContainer: View,
        val jobTitle: String,
        val salaryText: String,
        val companyName: String,
        val regionText: String
    )

    data class TextNode(
        val view: TextView,
        val text: String,
        val rect: Rect
    )

    private val salaryRegex = Regex("(\\d+(?:\\.\\d+)?\\s*[-~至]\\s*\\d+(?:\\.\\d+)?\\s*[KkWw万]|\\d+\\s*[-~至]\\s*\\d+\\s*元/天|\\d+\\s*[Kk]·\\d+薪)")

    private fun extractJobCardsFromViewTree(rootView: View): List<JobCardInfo> {
        val textNodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(rootView, textNodes)

        // 找到所有匹配薪资格式的 TextView 作为每张职位卡片的锚点
        val salaryNodes = textNodes.filter { salaryRegex.containsMatchIn(it.text) }
        val result = mutableListOf<JobCardInfo>()
        val usedContainers = HashSet<View>()

        for (salaryNode in salaryNodes) {
            val container = findCardContainer(salaryNode.view) ?: continue
            if (usedContainers.contains(container)) continue
            usedContainers.add(container)

            val cardTexts = mutableListOf<TextNode>()
            collectVisibleTextNodes(container, cardTexts)
            if (cardTexts.size < 2) continue

            // 按从上到下、从左到右排序卡片内的文本块
            cardTexts.sortWith(compareBy<TextNode> { it.rect.top / 15 }.thenBy { it.rect.left })

            val salaryText = salaryNode.text
            // 职位名称通常位于卡片最上方左侧（且不是薪资本身）
            val titleCandidate = cardTexts.firstOrNull {
                it.text != salaryText &&
                    it.text.length in 2..35 &&
                    !salaryRegex.containsMatchIn(it.text)
            }?.text ?: continue

            var companyCandidate = ""
            var regionCandidate = ""

            for (node in cardTexts) {
                val t = node.text
                if (t == titleCandidate || t == salaryText) continue

                // 识别公司名称特征
                if (companyCandidate.isEmpty() && (
                        t.contains("公司") || t.contains("科技") || t.contains("集团") ||
                            t.contains("网络") || t.contains("信息") || t.contains("有限") ||
                            t.contains("工作室") || t.contains("银行") || t.contains("智能") ||
                            (node.rect.top > salaryNode.rect.bottom && t.length in 2..24 && !isTagText(t))
                        )
                ) {
                    companyCandidate = t
                    continue
                }

                // 识别地区特征 (例如 "北京·海淀区"、"上海·浦东新区"、"杭州"、"深圳·南山区")
                if (regionCandidate.isEmpty() && (
                        t.contains("·") || t.endsWith("区") || t.endsWith("市") ||
                            CITY_KEYWORDS.any { city -> t.contains(city) }
                        )
                ) {
                    regionCandidate = t
                }
            }

            // 如果没有找到明确的地区，就把卡片内剩余文本拼接供地区模糊匹配
            if (regionCandidate.isEmpty()) {
                regionCandidate = cardTexts.joinToString(" ") { it.text }
            }
            if (companyCandidate.isEmpty()) {
                companyCandidate = cardTexts.getOrNull(2)?.text ?: "未知公司"
            }

            result.add(
                JobCardInfo(
                    cardContainer = container,
                    jobTitle = titleCandidate,
                    salaryText = salaryText,
                    companyName = companyCandidate,
                    regionText = regionCandidate
                )
            )
        }

        return result
    }

    private val CITY_KEYWORDS = listOf(
        "北京", "上海", "广州", "深圳", "杭州", "成都", "武汉", "南京",
        "西安", "苏州", "天津", "重庆", "长沙", "郑州", "东莞", "青岛",
        "合肥", "佛山", "宁波", "无锡", "厦门", "福州", "济南", "大连", "全国"
    )

    private fun isTagText(t: String): Boolean {
        return t.contains("本科") || t.contains("大专") || t.contains("硕士") ||
            t.contains("经验") || t.contains("年") || t.contains("人") ||
            t.contains("融资") || t.contains("已上市") || t.contains("不需要融资")
    }

    /**
     * 向上回溯找到 clickable 的卡片容器或者 RecyclerView 的直接子 ItemView
     */
    private fun findCardContainer(startView: View): View? {
        var current: View? = startView
        var bestClickable: View? = null
        var depth = 0
        while (current != null && depth < 8) {
            val parent = current.parent as? ViewGroup ?: break
            val parentName = parent.javaClass.name
            if (parentName.contains("RecyclerView")) {
                return current
            }
            if (current.isClickable && current.height > 100) {
                bestClickable = current
            }
            current = parent
            depth++
        }
        return bestClickable
    }

    private fun collectVisibleTextNodes(view: View?, out: MutableList<TextNode>) {
        if (view == null || view.visibility != View.VISIBLE || view.alpha < 0.05f) return
        if (view.tag == "BOSS_AUTO_M3_OVERLAY") return

        if (view is TextView) {
            val txt = view.text?.toString()?.trim()
            if (!txt.isNullOrEmpty()) {
                val rect = Rect()
                if (view.getGlobalVisibleRect(rect) && rect.height() > 0 && rect.width() > 0) {
                    out.add(TextNode(view, txt, rect))
                }
            }
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collectVisibleTextNodes(view.getChildAt(i), out)
            }
        }
    }

    private fun findButtonByText(rootView: View, targetTexts: List<String>): View? {
        val nodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(rootView, nodes)
        for (target in targetTexts) {
            val match = nodes.firstOrNull { it.text == target || it.text.contains(target) }
            if (match != null) {
                // 如果 TextView 自身不可点击，找它可点击的父容器
                var v: View? = match.view
                var d = 0
                while (v != null && d < 4) {
                    if (v.isClickable) return v
                    v = v.parent as? View
                    d++
                }
                return match.view
            }
        }
        return null
    }

    /**
     * 仅在同时存在输入框的情况下识别「发送」按钮，
     * 避免把职位卡片中的「发送简历」等文案误判成打招呼按钮。
     */
    private fun findGreetingSendButton(rootView: View): View? {
        if (!hasEditableInput(rootView)) return null
        val nodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(rootView, nodes)
        val target = nodes.firstOrNull {
            it.text == "发送" || it.text == "发送消息" || it.text == "发送打招呼" || it.text == "立即发送"
        } ?: return null
        var v: View? = target.view
        var d = 0
        while (v != null && d < 4) {
            if (v.isClickable) return v
            v = v.parent as? View
            d++
        }
        return target.view
    }

    private fun hasEditableInput(view: View?): Boolean {
        if (view == null || view.visibility != View.VISIBLE) return false
        val name = view.javaClass.name
        if (name.contains("EditText") || name.contains("EditTextCompat")) return true
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                if (hasEditableInput(view.getChildAt(i))) return true
            }
        }
        return false
    }

    private fun findTextInside(view: View?): String {
        if (view == null) return ""
        if (view is TextView) return view.text?.toString() ?: ""
        val nodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(view, nodes)
        return nodes.joinToString(" ") { it.text }
    }

    private fun extractDetailJobTitle(nodes: List<TextNode>): String {
        val salaryNode = nodes.firstOrNull { salaryRegex.containsMatchIn(it.text) }
        if (salaryNode != null) {
            return nodes.firstOrNull {
                it != salaryNode &&
                    kotlin.math.abs(it.rect.top - salaryNode.rect.top) < 180 &&
                    it.text.length in 2..35
            }?.text ?: "未知岗位"
        }
        return nodes.firstOrNull { it.text.length in 2..30 }?.text ?: "未知岗位"
    }

    private fun extractDetailCompany(nodes: List<TextNode>): String {
        return nodes.firstOrNull {
            it.text.contains("公司") || it.text.contains("科技") || it.text.contains("集团") || it.text.contains("有限")
        }?.text ?: "未知公司"
    }

    private fun extractSalaryText(nodes: List<TextNode>): String {
        return nodes.firstOrNull { salaryRegex.containsMatchIn(it.text) }?.text ?: ""
    }

    private fun extractRegionText(nodes: List<TextNode>): String {
        return nodes.firstOrNull { node ->
            CITY_KEYWORDS.any { city -> node.text.contains(city) }
        }?.text ?: ""
    }

    // ==================== 模拟点击、返回 ====================

    private fun performViewOrTouchClick(target: View): Boolean {
        try {
            if (target.isClickable && target.performClick()) {
                return true
            }
            var parent: View? = target.parent as? View
            var depth = 0
            while (parent != null && depth < 5) {
                if (parent.isClickable && parent.performClick()) {
                    return true
                }
                parent = parent.parent as? View
                depth++
            }
            // 兜底：向 DecorView 注入真实坐标的 MotionEvent 点击
            val rect = Rect()
            if (target.getGlobalVisibleRect(rect)) {
                val cx = rect.exactCenterX()
                val cy = rect.exactCenterY()
                val root = target.rootView
                val downTime = SystemClock.uptimeMillis()
                val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, cx, cy, 0)
                val upEvent = MotionEvent.obtain(downTime, downTime + 65, MotionEvent.ACTION_UP, cx, cy, 0)
                root.dispatchTouchEvent(downEvent)
                root.dispatchTouchEvent(upEvent)
                downEvent.recycle()
                upEvent.recycle()
                return true
            }
        } catch (e: Throwable) {
            XposedBridge.log("BOSS Auto: performViewOrTouchClick error: ${e.message}")
        }
        return false
    }

    private fun performSafeBack(activity: Activity) {
        activity.runOnUiThread {
            try {
                activity.onBackPressed()
            } catch (e: Throwable) {
                XposedBridge.log("BOSS Auto: onBackPressed error: ${e.message}")
            }
        }
    }

    private fun recordEvent(
        activity: Activity,
        type: String,
        message: String,
        deltaScan: Int = 0,
        deltaMatch: Int = 0,
        deltaSuccess: Int = 0,
        deltaSkip: Int = 0,
        deltaFail: Int = 0
    ) {
        XposedBridge.log("BOSS Auto [$type]: $message")
        val reply = IpcClient.reportLogAndStat(
            context = activity,
            type = type,
            message = message,
            deltaScan = deltaScan,
            deltaMatch = deltaMatch,
            deltaSuccess = deltaSuccess,
            deltaSkip = deltaSkip,
            deltaFail = deltaFail
        )
        if (reply != null) {
            statScan = reply.getInt("scan_count", statScan + deltaScan)
            statMatch = reply.getInt("match_count", statMatch + deltaMatch)
            statSuccess = reply.getInt("success_count", statSuccess + deltaSuccess)
            statSkip = reply.getInt("skip_count", statSkip + deltaSkip)
            statFail = reply.getInt("fail_count", statFail + deltaFail)
            statTodaySuccess = reply.getInt("today_success_count", statTodaySuccess + deltaSuccess)
        } else {
            statScan += deltaScan
            statMatch += deltaMatch
            statSuccess += deltaSuccess
            statSkip += deltaSkip
            statFail += deltaFail
            statTodaySuccess += deltaSuccess
        }
        updateOverlay(activity, true)
    }
}
