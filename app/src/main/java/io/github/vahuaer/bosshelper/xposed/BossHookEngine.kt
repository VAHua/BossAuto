package io.github.vahuaer.bosshelper.xposed

import android.app.Activity
import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.xposed.helper.AdapterDataExtractor
import io.github.vahuaer.bosshelper.xposed.helper.AntiBanHelper
import io.github.vahuaer.bosshelper.xposed.helper.ChatHelper
import io.github.vahuaer.bosshelper.xposed.helper.DirectApplyHelper
import io.github.vahuaer.bosshelper.xposed.helper.F1ListRefresher
import io.github.vahuaer.bosshelper.xposed.helper.InAppFloatingOverlay
import io.github.vahuaer.bosshelper.xposed.helper.IpcClient
import io.github.vahuaer.bosshelper.xposed.helper.JobFilterEngine
import io.github.vahuaer.bosshelper.xposed.helper.NetworkProbe
import io.github.vahuaer.bosshelper.xposed.helper.ScrollHelper
import java.lang.ref.WeakReference
import java.util.Calendar
import java.util.Collections
import java.util.HashSet
import org.json.JSONObject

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
        val recruiterStatus: String = "",
        val experience: String = "",
        val education: String = "",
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
    // AI 聊天处理状态
    private var aiChatPending = false
    private var aiChatPendingAt = 0L
    private var lastChatHandledSignature = ""
    private var aiChatBackPending = false
    private var pendingResumeSendName: String? = null
    private var pendingResumeSendStep = 0
    private var pendingResumeSendAt = 0L
    private var lastAppliedJobTitle = ""
    private var lastAppliedCompany = ""
    private var lastAppliedFriendId = ""
    // 在详情页停留计数器，避免卡死在详情页
    private var detailStayTicks = 0
    // 列表页未识别到卡片 / 无法滚动的连续循环次数
    private var noCardCycles = 0

    // 列表扫描时的快速循环延迟覆盖（滚动后加速扫描）
    private var stepDelayOverride: Long? = null

    // 随机长休息：每成功投递 5-8 个岗位后暂停 20-45 秒
    private var successSinceLongPause = 0
    private var pendingLongPauseMs = 0L
    // 非运行时段只提示一次，避免刷屏
    private var outsideActiveHoursLogged = false

    // 模块心跳（供控制端检测模块是否正常运行）
    private var lastHeartbeatAt = 0L

    // 后端直投进行中（避免并发请求）
    @Volatile
    private var directApplyInFlight = false
    private var directApplyStartedAt = 0L
    private var directApplyLogged = false
    private var offscreenModeLogged = false
    private var lastBgLoadAt = 0L
    private var bgLoadUnavailableLogged = false
    // 前台时缓存的 RecyclerView，后台不可见时仍可读取 Adapter 数据
    private var cachedListRef: WeakReference<View>? = null

    // 前台状态与后台唤醒锁
    @Volatile
    private var resumedActivityCount = 0
    private var backgroundWarned = false
    private var wakeLock: PowerManager.WakeLock? = null

    // 预加载阶段：先滚到列表底部，再回到顶部开始筛选
    private enum class PreloadStage { IDLE, SCROLL_DOWN, SCROLL_UP }
    private var preloadStage = PreloadStage.IDLE
    private var preloadScreens = 0
    private var preloadBottomHits = 0
    private var preloadDone = false
    private var lastAutoEnabled = false

    private const val MAX_PRELOAD_SCREENS = 30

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

    fun initHook(
        classLoader: ClassLoader,
        packageName: String,
        hookMode: String = HookRuntime.MODE_LSPOSED
    ) {
        HookRuntime.mode = hookMode
        XposedBridge.log("BOSS Auto: Initializing Hook Engine for $packageName (mode=$hookMode)")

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
                        resumedActivityCount++
                        backgroundWarned = false
                        offscreenModeLogged = false
                        XposedBridge.log("BOSS Auto: Resumed Activity -> ${activity.javaClass.name}")

                        syncConfigFromProvider(activity)
                        ensureLoopRunning()
                    }
                }
            )
        } catch (e: Throwable) {
            XposedBridge.log("BOSS Auto: Hook Activity.onResume failed: ${e.message}")
        }

        try {
            XposedHelpers.findAndHookMethod(
                Activity::class.java,
                "onPause",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val activity = param.thisObject as? Activity ?: return
                        if (activity.packageName != "com.hpbr.bosszhipin") return
                        resumedActivityCount = (resumedActivityCount - 1).coerceAtLeast(0)
                        XposedBridge.log(
                            "BOSS Auto: Paused Activity -> ${activity.javaClass.name}, resumed=$resumedActivityCount"
                        )
                    }
                }
            )
        } catch (e: Throwable) {
            XposedBridge.log("BOSS Auto: Hook Activity.onPause failed: ${e.message}")
        }

        // 后端直投期间抑制 BOSS 的成功跳转（跳到聊天页），保持无界面直投
        try {
            val j3Class = XposedHelpers.findClass("com.hpbr.bosszhipin.utils.j3", classLoader)
            XposedBridge.hookAllMethods(j3Class, "c", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (DirectApplyHelper.suppressNavigation) {
                        param.result = null
                    }
                }
            })
        } catch (e: Throwable) {
            XposedBridge.log("BOSS Auto: Hook j3.c failed: ${e.message}")
        }
    }

    private fun syncConfigFromProvider(activity: Activity) {
        IpcClient.heartbeat(activity, true)
        // 异步刷新，避免控制端 App 被冻结时阻塞 BOSS 主线程
        IpcClient.refreshSnapshotAsync(activity, force = true)

        val snapshot = IpcClient.cachedSnapshot()
        if (snapshot != null) {
            NetworkProbe.enabled = snapshot.networkProbeEnabled
            isAutoRunning = snapshot.autoEnabled
            deliveredJobKeys.addAll(snapshot.deliveredKeys)
            statScan = snapshot.scanCount
            statMatch = snapshot.matchCount
            statSuccess = snapshot.successCount
            statSkip = snapshot.skipCount
            statFail = snapshot.failCount
            statTodaySuccess = snapshot.todaySuccessCount
            updateOverlay(activity, snapshot.floatWindowEnabled)
        } else {
            updateOverlay(activity, true)
        }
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
                IpcClient.reportLogAndStatAsync(
                    context = activity,
                    type = "INFO",
                    message = if (newRunning) "用户在悬浮窗启动了自动投递" else "用户在悬浮窗暂停了自动投递"
                )
                updateOverlay(activity, true)
            }
        )
    }

    private fun sendHeartbeat(activity: Activity) {
        val now = System.currentTimeMillis()
        if (now - lastHeartbeatAt < 2500L) return
        lastHeartbeatAt = now
        IpcClient.heartbeat(activity, true)
    }

    private fun acquireWakeLock(activity: Activity) {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.acquire(30 * 60 * 1000L)
                return
            }
            val powerManager = activity.applicationContext
                .getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "BossAuto:AutoApply"
            ).apply {
                setReferenceCounted(false)
                acquire(30 * 60 * 1000L)
            }
            XposedBridge.log("BOSS Auto: partial wake lock acquired")
        } catch (t: Throwable) {
            XposedBridge.log("BOSS Auto: acquire wake lock failed: ${t.message}")
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
        } catch (t: Throwable) {
            XposedBridge.log("BOSS Auto: release wake lock failed: ${t.message}")
        }
        wakeLock = null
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
                    sendHeartbeat(activity)
                    IpcClient.refreshSnapshotAsync(activity)
                    IpcClient.cachedSnapshot()?.let { snapshot ->
                        val wasAutoEnabled = lastAutoEnabled
                        // 用户从暂停切到运行时，重新执行一次“到底再回顶”的预加载
                        if (snapshot.autoEnabled && !wasAutoEnabled) {
                            preloadDone = false
                            preloadStage = PreloadStage.IDLE
                            preloadScreens = 0
                            preloadBottomHits = 0
                            // 每次启动时以控制端统计为准，避免本地旧值阻止运行
                            statTodaySuccess = snapshot.todaySuccessCount
                            acquireWakeLock(activity)
                        }
                        if (!snapshot.autoEnabled && wasAutoEnabled) {
                            releaseWakeLock()
                        }
                        lastAutoEnabled = snapshot.autoEnabled
                        NetworkProbe.enabled = snapshot.networkProbeEnabled

                        if (snapshot.autoEnabled && snapshot.filterConfig.directApply && !directApplyLogged) {
                            directApplyLogged = true
                            recordEvent(
                                activity,
                                type = "INFO",
                                message = "后端直投已开启（L2）：将直接调用 BOSS 内部加好友接口"
                            )
                        }

                        isAutoRunning = snapshot.autoEnabled
                        deliveredJobKeys.addAll(snapshot.deliveredKeys)
                        statScan = snapshot.scanCount
                        statMatch = snapshot.matchCount
                        statSuccess = snapshot.successCount
                        statSkip = snapshot.skipCount
                        statFail = snapshot.failCount
                        // 只增不减，避免异步回写滞后把本地计数覆盖小
                        statTodaySuccess = maxOf(statTodaySuccess, snapshot.todaySuccessCount)

                        updateOverlay(activity, snapshot.floatWindowEnabled)

                        if (isAutoRunning) {
                            if (resumedActivityCount == 0 && !backgroundWarned) {
                                backgroundWarned = true
                                currentStatusHint = "BOSS 在后台，列表可能停止加载"
                                recordEvent(
                                    activity,
                                    type = "WARN",
                                    message = "BOSS 直聘已进入后台：列表加载 / 滑动可能被系统暂停，建议保持前台；L2 后端直投仍会处理当前已加载的岗位"
                                )
                            }
                            nextDelay = AntiBanHelper.nextRandomDelay(
                                snapshot.filterConfig.minDelayMs,
                                snapshot.filterConfig.maxDelayMs
                            )
                            executeStep(activity, snapshot.filterConfig)
                            stepDelayOverride?.let {
                                nextDelay = it
                                stepDelayOverride = null
                            }
                            if (pendingLongPauseMs > 0) {
                                nextDelay = pendingLongPauseMs
                                pendingLongPauseMs = 0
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
        // 0. 运行时段外暂停投递，保持循环但不操作
        if (!isWithinActiveHours(config.activeHours)) {
            currentStatusHint = "非运行时段，已暂停投递"
            if (!outsideActiveHoursLogged) {
                outsideActiveHoursLogged = true
                recordEvent(
                    activity,
                    type = "INFO",
                    message = "当前不在运行时段（${config.activeHours}），已暂停投递"
                )
            }
            return
        }
        outsideActiveHoursLogged = false

        // 0. 本地每日计数达到上限，自动停止
        if (statTodaySuccess >= config.maxDailyDeliveries) {
            stopByDailyCount(activity, config.maxDailyDeliveries)
            return
        }

        val rootView = activity.window?.decorView ?: return
        val className = activity.javaClass.name

        // 发送简历流程可能跨页面（聊天页 -> 简历选择页），优先继续状态机
        if (pendingResumeSendName != null) {
            handleResumeSendStep(activity, rootView, config)
            return
        }
        if (aiChatBackPending) {
            aiChatBackPending = false
            chatStayTicks = 0
            pendingJob = null
            performSafeBack(activity)
            return
        }

        // 1. 官方上限 / 风控弹窗检测（命中即自动停止）
        if (detectBossDailyLimit(activity, rootView)) {
            return
        }

        // 2. 打招呼弹层：点击“立即沟通”后若弹出打招呼面板，自动点一次「发送」再返回
        val sendBtn = findGreetingSendButton(rootView)
        if (sendBtn != null) {
            if (!greetingSent) {
                greetingSent = true
                val custom = ConfigRepository.pickRandomGreeting(config.customGreeting)
                if (custom.isNotBlank()) {
                    ChatHelper.fillInput(rootView, custom)
                }
                performViewOrTouchClick(sendBtn)
                currentStatusHint = "已自动发送打招呼消息..."
                recordEvent(
                    activity,
                    type = "INFO",
                    message = if (custom.isNotBlank()) {
                        "检测到打招呼面板，已写入自定义招呼语并点击[发送]"
                    } else {
                        "检测到打招呼面板，已自动点击[发送]"
                    }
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

    private fun isWithinActiveHours(raw: String): Boolean {
        val text = raw.trim().replace('~', '-').replace(' ', '-')
        if (text.isBlank()) return true
        val parts = text.split("-").filter { it.isNotBlank() }
        if (parts.size != 2) return true
        val start = parts[0].toIntOrNull() ?: return true
        val end = parts[1].toIntOrNull() ?: return true
        if (start !in 0..23 || end !in 0..24) return true
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            start == end -> true
            start < end -> hour in start until end
            else -> hour >= start || hour < end
        }
    }

    private fun onSuccessForPacing(activity: Activity, config: JobFilterEngine.FilterConfig) {
        if (!config.longPauseEnabled) return
        successSinceLongPause++
        val threshold = 5 + kotlin.random.Random.nextInt(4)
        if (successSinceLongPause >= threshold) {
            successSinceLongPause = 0
            val seconds = 20 + kotlin.random.Random.nextInt(26)
            pendingLongPauseMs = seconds * 1000L
            recordEvent(
                activity,
                type = "INFO",
                message = "已连续投递，随机休息 ${seconds} 秒以模拟真人节奏"
            )
        }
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
        val rootView = activity.window?.decorView ?: return
        val snapshot = IpcClient.cachedSnapshot()

        if (pendingResumeSendName != null) {
            handleResumeSendStep(activity, rootView, config)
            return
        }

        if (aiChatBackPending) {
            aiChatBackPending = false
            chatStayTicks = 0
            pendingJob = null
            performSafeBack(activity)
            return
        }

        if (aiChatPending) {
            val now = System.currentTimeMillis()
            if (now - aiChatPendingAt > 90_000L) {
                aiChatPending = false
                recordEvent(activity, "WARN", "AI 分析超时，跳过本次聊天处理")
            } else {
                currentStatusHint = "AI 分析聊天中..."
                updateOverlay(activity, true)
                return
            }
        }

        val jobTitle = lastAppliedJobTitle.ifBlank { ChatHelper.extractJobTitle(rootView) }
        val company = lastAppliedCompany
        val friendId = lastAppliedFriendId
        val messages = ChatHelper.extractMessages(rootView, jobTitle, company)
        val lastHr = ChatHelper.lastHrMessage(messages)
        val signature = buildChatSignature(messages)

        if (signature.isNotBlank() && signature == lastChatHandledSignature) {
            chatStayTicks++
            if (config.autoBackAfterGreet || chatStayTicks >= 1) {
                chatStayTicks = 0
                pendingJob = null
                performSafeBack(activity)
            }
            return
        }

        // 没有识别到 HR 消息（只有自己的招呼语或岗位卡片），不调用 AI，直接返回
        if (lastHr.isBlank()) {
            chatStayTicks++
            if (config.autoBackAfterGreet || chatStayTicks >= 1) {
                chatStayTicks = 0
                pendingJob = null
                performSafeBack(activity)
            }
            return
        }

        // 本地拒绝/婉拒识别：只记录不回复
        val localReject = snapshot?.aiLocalReject ?: true
        if (localReject) {
            val reject = ChatHelper.detectRejection(lastHr)
            if (reject != null) {
                lastChatHandledSignature = signature
                IpcClient.updateDeliveryStatus(
                    activity, friendId, company, jobTitle,
                    reject.status, "HR回复: ${lastHr.take(60)}"
                )
                recordEvent(
                    activity,
                    "WARN",
                    "识别到 HR ${if (reject.status == "rejected") "拒绝" else "婉拒"}（${reject.reason}），仅记录不回复"
                )
                aiChatBackPending = true
                return
            }
        }

        val mentionsResume = ChatHelper.containsResumeRequest(lastHr)
        val aiEnabled = snapshot?.aiChatEnabled == true &&
            (snapshot.aiAutoReply || snapshot.aiJudgeReject)

        if (!aiEnabled) {
            if (mentionsResume && snapshot?.aiAutoSendResume == true) {
                val resumeName = pickResumeForJob(snapshot.resumes, jobTitle)?.name ?: ""
                startResumeSend(activity, resumeName, signature, "HR 提到简历")
                return
            }
            chatStayTicks++
            if (config.autoBackAfterGreet || chatStayTicks >= 1) {
                chatStayTicks = 0
                pendingJob = null
                performSafeBack(activity)
            }
            return
        }

        if (messages.isEmpty() && !mentionsResume) {
            chatStayTicks++
            if (config.autoBackAfterGreet || chatStayTicks >= 1) {
                chatStayTicks = 0
                pendingJob = null
                performSafeBack(activity)
            }
            return
        }

        aiChatPending = true
        aiChatPendingAt = System.currentTimeMillis()
        currentStatusHint = "AI 分析聊天中..."
        updateOverlay(activity, true)

        val messagesJson = ChatHelper.toJsonArray(messages)
        IpcClient.aiChatJudgeAsync(activity, friendId, company, jobTitle, messagesJson) { judgmentJson, resumeNameFromAi ->
            aiChatPending = false
            if (activity.isFinishing || activity.isDestroyed) return@aiChatJudgeAsync
            val obj = try {
                JSONObject(judgmentJson.ifBlank { "{}" })
            } catch (t: Throwable) {
                JSONObject()
            }
            val action = obj.optString("action", "continue")
            val reply = obj.optString("reply", "").trim()
            val reason = obj.optString("reason", "").trim()
            val error = obj.optString("error", "").trim()
            val interview = obj.optBoolean("interview", false)
            val sendResume = obj.optBoolean("send_resume", false) || action == "send_resume"
            val rejected = obj.optBoolean("rejected", false) || action == "hr_rejected"
            val declined = obj.optBoolean("declined", false) || action == "declined"
            val resumeName = resumeNameFromAi.ifBlank {
                pickResumeForJob(snapshot?.resumes, jobTitle)?.name ?: ""
            }

            lastChatHandledSignature = signature
            recordEvent(
                activity,
                "INFO",
                "AI 判断：$action" +
                    (if (reason.isNotBlank()) "（${reason.take(60)}）" else "") +
                    (if (error.isNotBlank()) " 错误=$error" else "")
            )

            if (rejected || declined) {
                val status = if (rejected) "rejected" else "declined"
                IpcClient.updateDeliveryStatus(
                    activity, friendId, company, jobTitle,
                    status, "AI: ${reason.take(60)}"
                )
                recordEvent(activity, "WARN", "AI 识别 HR ${if (rejected) "拒绝" else "婉拒"}，仅记录不回复")
                aiChatBackPending = true
                return@aiChatJudgeAsync
            }

            if (error.isNotBlank()) {
                aiChatBackPending = true
                return@aiChatJudgeAsync
            }

            val shouldSendResume = (sendResume && snapshot?.aiAutoSendResume != false) ||
                (mentionsResume && snapshot?.aiAutoSendResume == true)
            if (shouldSendResume && pendingResumeSendName == null) {
                IpcClient.updateDeliveryStatus(
                    activity, friendId, company, jobTitle,
                    "send_resume", "AI/HR 要求简历", resumeName
                )
                if (reply.isNotBlank()) {
                    val sent = ChatHelper.sendReply(activity.window?.decorView, reply)
                    if (sent) recordEvent(activity, "INFO", "已发送 AI 回复：${reply.take(40)}")
                }
                pendingResumeSendName = resumeName
                pendingResumeSendStep = 0
                pendingResumeSendAt = System.currentTimeMillis()
                currentStatusHint = "准备发送附件简历..."
                return@aiChatJudgeAsync
            }

            if (reply.isNotBlank()) {
                val sent = ChatHelper.sendReply(activity.window?.decorView, reply)
                if (sent) {
                    IpcClient.updateDeliveryStatus(
                        activity, friendId, company, jobTitle,
                        if (interview) "interview" else "replied", "AI 已回复"
                    )
                    recordEvent(activity, "SUCCESS", "已发送 AI 回复：${reply.take(40)}")
                } else {
                    recordEvent(activity, "WARN", "AI 回复发送失败（未找到输入框或发送按钮）")
                }
            } else if (interview) {
                IpcClient.updateDeliveryStatus(
                    activity, friendId, company, jobTitle,
                    "interview", "AI 识别约面试"
                )
                recordEvent(activity, "SUCCESS", "AI 识别到约面试意向，已记录")
            }

            if (config.autoBackAfterGreet) aiChatBackPending = true
        }
    }

    private fun buildChatSignature(messages: List<ChatHelper.ChatMessage>): String {
        if (messages.isEmpty()) return ""
        val tail = messages.takeLast(3).joinToString("|") { "${it.role}:${it.text.take(60)}" }
        return "${messages.size}#${tail.hashCode()}"
    }

    private fun startResumeSend(
        activity: Activity,
        resumeName: String,
        signature: String,
        reason: String
    ) {
        lastChatHandledSignature = signature
        pendingResumeSendName = resumeName
        pendingResumeSendStep = 0
        pendingResumeSendAt = System.currentTimeMillis()
        currentStatusHint = "准备发送附件简历..."
        recordEvent(
            activity,
            "INFO",
            "$reason，准备发送简历：${resumeName.ifBlank { "默认简历" }}"
        )
        updateOverlay(activity, true)
    }

    private fun handleResumeSendStep(
        activity: Activity,
        rootView: View,
        config: JobFilterEngine.FilterConfig
    ) {
        val resumeName = pendingResumeSendName ?: return
        val now = System.currentTimeMillis()
        if (now - pendingResumeSendAt > 30_000L) {
            pendingResumeSendName = null
            pendingResumeSendStep = 0
            recordEvent(activity, "WARN", "发送简历超时，已放弃")
            aiChatBackPending = true
            return
        }
        updateOverlay(activity, true)

        when (pendingResumeSendStep) {
            0 -> {
                val entry = ChatHelper.findResumeSendEntry(rootView)
                if (entry != null && performViewOrTouchClick(entry)) {
                    pendingResumeSendStep = 255
                    currentStatusHint = "已点击发简历，等待选择简历..."
                    recordEvent(activity, "INFO", "检测到发简历/同意入口，已点击")
                } else {
                    recordEvent(activity, "WARN", "未找到发简历/同意入口，跳过发送简历")
                    IpcClient.updateDeliveryStatus(
                        activity, lastAppliedFriendId, lastAppliedCompany, lastAppliedJobTitle,
                        "send_resume", "未找到发简历入口", resumeName
                    )
                    pendingResumeSendName = null
                    pendingResumeSendStep = 0
                    aiChatBackPending = true
                }
            }
            255 -> {
                // 等待页面切换/简历选择页出现
                val switched = !isChatPage(activity.javaClass.name, rootView)
                if (ChatHelper.selectResumeByName(rootView, resumeName)) {
                    pendingResumeSendStep = 2
                    recordEvent(activity, "INFO", "已选择简历：${resumeName.ifBlank { "默认简历" }}")
                } else if (now - pendingResumeSendAt > 3500L) {
                    // 没找到选择页：尝试直接点确认（部分版本点击“发简历”后直接发送默认简历）
                    if (switched) {
                        pendingResumeSendStep = 2
                    } else {
                        recordEvent(activity, "WARN", "未找到简历选择项，跳过发送简历")
                        pendingResumeSendName = null
                        pendingResumeSendStep = 0
                        aiChatBackPending = true
                    }
                }
            }
            else -> {
                if (ChatHelper.clickConfirmSend(rootView)) {
                    recordEvent(activity, "SUCCESS", "已发送附件简历：${resumeName.ifBlank { "默认简历" }}")
                    IpcClient.updateDeliveryStatus(
                        activity, lastAppliedFriendId, lastAppliedCompany, lastAppliedJobTitle,
                        "send_resume", "已发送简历", resumeName
                    )
                    pendingResumeSendName = null
                    pendingResumeSendStep = 0
                    aiChatBackPending = true
                } else if (now - pendingResumeSendAt > 6000L) {
                    // 某些版本选择简历后会自动发送
                    recordEvent(activity, "INFO", "简历选择后未找到确认按钮，按已发送处理")
                    IpcClient.updateDeliveryStatus(
                        activity, lastAppliedFriendId, lastAppliedCompany, lastAppliedJobTitle,
                        "send_resume", "已选择简历", resumeName
                    )
                    pendingResumeSendName = null
                    pendingResumeSendStep = 0
                    aiChatBackPending = true
                }
            }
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
        val recruiterStatus = currentPending?.recruiterStatus?.takeIf { it.isNotBlank() }
            ?: extractRecruiterStatus(nodes)
        val experience = currentPending?.experience?.takeIf { it.isNotBlank() }
            ?: extractExperienceFromNodes(nodes)
        val education = currentPending?.education?.takeIf { it.isNotBlank() }
            ?: extractEducationFromNodes(nodes)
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
            checkDetail = true,
            recruiterStatus = recruiterStatus,
            experience = experience,
            education = education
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
                lastAppliedJobTitle = jobTitle
                lastAppliedCompany = companyName
                lastAppliedFriendId = ""
                lastChatHandledSignature = ""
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
                onSuccessForPacing(activity, config)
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
        // 预加载：先把列表滚到底部，再回到顶部，然后才开始筛选投递
        if (!preloadDone) {
            if (resumedActivityCount == 0) {
                // 后台无法可靠滑动列表，直接跳过预加载，处理 Adapter 中已加载的岗位
                preloadDone = true
                preloadStage = PreloadStage.IDLE
                recordEvent(
                    activity,
                    type = "INFO",
                    message = "后台模式：跳过预加载，直接处理已加载岗位"
                )
            } else {
                handlePreload(activity, rootView)
                return
            }
        }

        // 极速模式 / 后端直投：直接从 Adapter 数据源读取职位
        if ((config.fastMode || config.directApply) && tryFastMode(activity, rootView, config)) {
            return
        }

        val cards = extractJobCardsFromViewTree(rootView)

        if (cards.isEmpty()) {
            if (resumedActivityCount == 0) {
                // 后台窗口不可见，无法滑动；尝试让 BOSS 自己加载下一页
                currentStatusHint = "后台等待列表更新..."
                maybeRequestBackgroundPage(activity, config)
                stepDelayOverride = 2_500L
                updateOverlay(activity, true)
                return
            }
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
            val cardText = collectViewText(card.cardContainer)
            val cardExperience = extractExperienceFromText(cardText)
            val cardEducation = extractEducationFromText(cardText)
            val (cardPassed, reason) = JobFilterEngine.checkListCard(
                jobTitle = card.jobTitle,
                companyName = card.companyName,
                region = card.regionText,
                salaryText = card.salaryText,
                config = config,
                recruiterStatus = card.recruiterStatus,
                experience = cardExperience,
                education = cardEducation
            )

            if (!cardPassed) {
                currentStatusHint = "跳过: ${card.jobTitle}"
                recordEvent(
                    activity,
                    type = "SKIP",
                    message = "列表过滤跳过 [${card.jobTitle} | ${card.salaryText} | ${card.companyName} | " +
                        "地区=${card.regionText.ifBlank { "未知" }} | 状态=${card.recruiterStatus.ifBlank { "未知" }}] -> $reason",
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
                regionText = card.regionText,
                recruiterStatus = card.recruiterStatus,
                experience = cardExperience,
                education = cardEducation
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
     * 预加载：先一直下拉到列表底部，再回到顶部，之后才进入筛选投递阶段。
     */
    private fun handlePreload(activity: Activity, rootView: View) {
        when (preloadStage) {
            PreloadStage.IDLE -> {
                preloadStage = PreloadStage.SCROLL_DOWN
                preloadScreens = 0
                preloadBottomHits = 0
                currentStatusHint = "预加载岗位：正在滚动到列表底部..."
                recordEvent(
                    activity,
                    type = "INFO",
                    message = "开始预加载岗位：先滚动到列表底部，再回到顶部开始筛选"
                )
                stepDelayOverride = 300L
                updateOverlay(activity, true)
            }

            PreloadStage.SCROLL_DOWN -> {
                val outcome = ScrollHelper.scrollListDown(rootView)
                preloadScreens++
                when (outcome) {
                    ScrollHelper.Outcome.MOVED -> {
                        preloadBottomHits = 0
                        currentStatusHint = "预加载岗位中：第 $preloadScreens 屏"
                        stepDelayOverride = 300L + kotlin.random.Random.nextLong(0L, 150L)
                        if (preloadScreens % 5 == 0) {
                            recordEvent(
                                activity,
                                type = "INFO",
                                message = "预加载进度：已加载 $preloadScreens 屏岗位"
                            )
                        }
                    }

                    ScrollHelper.Outcome.AT_BOTTOM -> {
                        preloadBottomHits++
                        if (preloadBottomHits >= 2 || preloadScreens >= MAX_PRELOAD_SCREENS) {
                            preloadStage = PreloadStage.SCROLL_UP
                            currentStatusHint = "已到底部（$preloadScreens 屏），正在回到顶部..."
                            recordEvent(
                                activity,
                                type = "INFO",
                                message = "已加载到列表底部（$preloadScreens 屏），正在返回顶部..."
                            )
                            ScrollHelper.scrollListToTop(rootView)
                            stepDelayOverride = 800L
                        } else {
                            currentStatusHint = "到达底部，等待加载更多..."
                            stepDelayOverride = 1000L
                        }
                    }

                    ScrollHelper.Outcome.NO_TARGET -> {
                        preloadStage = PreloadStage.SCROLL_UP
                        currentStatusHint = "未找到可滚动列表，准备开始筛选..."
                        stepDelayOverride = 800L
                    }
                }
                updateOverlay(activity, true)
            }

            PreloadStage.SCROLL_UP -> {
                preloadDone = true
                preloadStage = PreloadStage.IDLE
                currentStatusHint = "预加载完成，开始筛选投递"
                recordEvent(
                    activity,
                    type = "INFO",
                    message = "预加载完成：共加载 $preloadScreens 屏岗位，已回到顶部，开始筛选投递"
                )
                stepDelayOverride = 600L
                updateOverlay(activity, true)
            }
        }
    }

    /**
     * L1.5 极速模式：
     * - 直接读取 Adapter 数据源，避免遍历 TextView
     * - 没有配置「详情关键词」时，优先点击卡片内的「沟通」按钮，跳过详情页
     * - 一次循环批量预筛当前屏所有职位
     */
    private fun tryFastMode(
        activity: Activity,
        rootView: View,
        config: JobFilterEngine.FilterConfig
    ): Boolean {
        if (directApplyInFlight && System.currentTimeMillis() - directApplyStartedAt > 15_000L) {
            directApplyInFlight = false
            DirectApplyHelper.clearNavigationSuppression()
            recordEvent(
                activity,
                type = "ERROR",
                message = "后端直投超时未收到回调，已重置",
                deltaFail = 1
            )
        }

        val foundList = ScrollHelper.findVerticalScrollableView(rootView)
        if (foundList != null) {
            cachedListRef = WeakReference(foundList)
        }
        // 后台窗口不可见时回退到前台缓存的 RecyclerView
        val recyclerView = foundList ?: cachedListRef?.get() ?: return false
        val jobs = AdapterDataExtractor.extract(recyclerView)
        if (jobs.isEmpty()) return false

        val hasDetailRules = config.detailIncludeKeywords.isNotEmpty() ||
            config.detailExcludeKeywords.isNotEmpty()

        var visibleHandled = false
        var offscreenHandled = false
        for (job in jobs) {
            val cardView = job.itemView
            val canDirectByData = config.directApply &&
                job.friendId.isNotBlank() &&
                job.jobId.isNotBlank() &&
                job.securityId.isNotBlank()

            // 后台/离屏时，itemView 可能为 null，但 Adapter 数据仍然完整，L2 可以直接投递
            if (cardView == null && !canDirectByData) continue
            if (cardView != null && !cardView.isShown && !canDirectByData) continue

            if (cardView != null && cardView.isShown) {
                visibleHandled = true
            } else {
                offscreenHandled = true
                if (!offscreenModeLogged) {
                    offscreenModeLogged = true
                    recordEvent(
                        activity,
                        type = "INFO",
                        message = "已进入后台/离屏模式：继续处理 Adapter 中已加载的岗位"
                    )
                }
            }

            val jobKey = "${job.jobTitle}|${job.company}|${job.salary}"
            if (scannedJobKeys.contains(jobKey)) continue
            scannedJobKeys.add(jobKey)

            if (deliveredJobKeys.contains(jobKey)) {
                recordEvent(
                    activity,
                    type = "SKIP",
                    message = "历史已投递去重跳过：${job.jobTitle} (${job.company})",
                    deltaScan = 1,
                    deltaSkip = 1
                )
                continue
            }

            val region = job.region.ifBlank {
                cardView?.let { extractRegionFromView(it) } ?: ""
            }
            val status = job.recruiterStatus.ifBlank {
                cardView?.let { extractRecruiterStatusFromView(it) } ?: ""
            }
            val company = job.company.ifBlank { "未知公司" }
            val viewText = cardView?.let { collectViewText(it) } ?: ""
            val experience = job.experience.ifBlank { extractExperienceFromText(viewText) }
            val education = job.education.ifBlank { extractEducationFromText(viewText) }

            val hasDetailText = job.detailText.isNotBlank()
            val (passed, reason) = JobFilterEngine.shouldApply(
                jobTitle = job.jobTitle,
                companyName = company,
                region = region,
                salaryText = job.salary,
                detailText = job.detailText,
                config = config,
                checkDetail = hasDetailText,
                recruiterStatus = status,
                experience = experience,
                education = education
            )
            val detailSkipped = hasDetailRules && !hasDetailText

            if (!passed) {
                currentStatusHint = "跳过: ${job.jobTitle}"
                recordEvent(
                    activity,
                    type = "SKIP",
                    message = "极速过滤跳过 [${job.jobTitle} | ${job.salary} | ${company} | " +
                        "地区=${region.ifBlank { "未知" }} | 状态=${status.ifBlank { "未知" }}] -> $reason",
                    deltaScan = 1,
                    deltaSkip = 1
                )
                continue
            }

            // 已沟通过的岗位直接跳过
            if (job.hasChat || job.communicateText == "继续沟通") {
                currentStatusHint = "已沟通过: ${job.jobTitle}"
                recordEvent(
                    activity,
                    type = "SKIP",
                    message = "跳过已沟通岗位：${job.jobTitle} ($company)",
                    deltaScan = 1,
                    deltaSkip = 1
                )
                continue
            }

            // L2 后端直投：直接调用 BOSS 内部「加好友 / 发起沟通」接口
            if (config.directApply) {
                if (directApplyInFlight) {
                    currentStatusHint = "等待后端直投回调..."
                    return true
                }
                val callbackJobKey = jobKey
                val callbackTitle = job.jobTitle
                val callbackCompany = company
                val callbackSalary = job.salary
                val callbackRegion = region
                val greeting = ConfigRepository.pickRandomGreeting(config.customGreeting)
                    .ifBlank { job.greetingText }
                val result = DirectApplyHelper.apply(activity, job, greeting = greeting) { success, message ->
                    directApplyInFlight = false
                    if (success) {
                        deliveredJobKeys.add(callbackJobKey)
                        lastAppliedJobTitle = callbackTitle
                        lastAppliedCompany = callbackCompany
                        lastAppliedFriendId = job.friendId
                        lastChatHandledSignature = ""
                        IpcClient.markDelivered(
                            context = activity,
                            jobKey = callbackJobKey,
                            jobTitle = callbackTitle,
                            companyName = callbackCompany,
                            salary = callbackSalary,
                            region = callbackRegion,
                            friendId = job.friendId,
                            jobId = job.jobId,
                            resumeName = pickResumeForJob(IpcClient.cachedSnapshot()?.resumes, callbackTitle)?.name ?: ""
                        )
                        recordEvent(
                            activity,
                            type = "SUCCESS",
                            message = "后端直投成功：$callbackTitle | $callbackCompany | $callbackSalary | $callbackRegion",
                            deltaSuccess = 1
                        )
                        mainHandler.post { onSuccessForPacing(activity, config) }
                    } else {
                        recordEvent(
                            activity,
                            type = "ERROR",
                            message = "后端直投失败：$callbackTitle -> $message",
                            deltaFail = 1
                        )
                    }
                }
                if (result.invoked) {
                    directApplyInFlight = true
                    directApplyStartedAt = System.currentTimeMillis()
                    currentStatusHint = "后端直投: ${job.jobTitle}"
                    val greetingDesc = if (greeting.isNotBlank()) {
                        " | 招呼语=${greeting.take(20)}"
                    } else {
                        " | 招呼语=默认"
                    }
                    val detailDesc = if (detailSkipped) "（无详情文本，已跳过详情词校验）" else ""
                    recordEvent(
                        activity,
                        type = "INFO",
                        message = "后端直投已提交：${job.jobTitle} | $company | ${job.salary} | " +
                            "bossId=${job.friendId} jobId=${job.jobId}" + greetingDesc + detailDesc,
                        deltaScan = 1,
                        deltaMatch = 1
                    )
                    pendingJob = null
                    return true
                } else {
                    recordEvent(
                        activity,
                        type = "WARN",
                        message = "后端直投不可用（${result.reason}），回退 UI",
                        deltaScan = 1
                    )
                }
            }

            // 没有详情关键词规则时，直接点卡片里的「沟通」，跳过详情页
            if (!hasDetailRules) {
                val directButton = cardView?.let { findDirectGreetButton(it) }
                if (directButton != null) {
                    currentStatusHint = "极速直投: ${job.jobTitle}"
                    if (performViewOrTouchClick(directButton)) {
                        deliveredJobKeys.add(jobKey)
                        lastAppliedJobTitle = job.jobTitle
                        lastAppliedCompany = company
                        lastAppliedFriendId = job.friendId
                        lastChatHandledSignature = ""
                        IpcClient.markDelivered(
                            context = activity,
                            jobKey = jobKey,
                            jobTitle = job.jobTitle,
                            companyName = company,
                            salary = job.salary,
                            region = region,
                            friendId = job.friendId,
                            jobId = job.jobId,
                            resumeName = pickResumeForJob(IpcClient.cachedSnapshot()?.resumes, job.jobTitle)?.name ?: ""
                        )
                        recordEvent(
                            activity,
                            type = "SUCCESS",
                            message = "极速直投成功：${job.jobTitle} | $company | ${job.salary} | $region",
                            deltaMatch = 1,
                            deltaSuccess = 1
                        )
                        onSuccessForPacing(activity, config)
                        pendingJob = null
                        return true
                    }
                }
            }

            // 离屏岗位没有可点击的 View，无法回退 UI，只能记录跳过
            if (cardView == null) {
                recordEvent(
                    activity,
                    type = "SKIP",
                    message = "离屏岗位无法 UI 回退，已跳过：${job.jobTitle} ($company)",
                    deltaScan = 1,
                    deltaSkip = 1
                )
                continue
            }

            // 回退：打开详情页，走完整详情校验
            currentStatusHint = "查看详情: ${job.jobTitle}"
            recordEvent(
                activity,
                type = "INFO",
                message = "极速初筛命中 [${job.jobTitle} | ${job.salary} | $company]，正在打开详情页...",
                deltaScan = 1
            )
            pendingJob = PendingJobContext(
                jobKey = jobKey,
                jobTitle = job.jobTitle,
                companyName = company,
                salaryText = job.salary,
                regionText = region,
                recruiterStatus = status
            )
            if (performViewOrTouchClick(cardView)) {
                return true
            }
            pendingJob = null
            recordEvent(
                activity,
                type = "ERROR",
                message = "点击职位卡片失败：${job.jobTitle}",
                deltaFail = 1
            )
        }

        if (visibleHandled) {
            currentStatusHint = "极速模式：本屏 ${jobs.size} 个职位已处理，向下滑动..."
            applyScrollOutcome(ScrollHelper.scrollListDown(rootView))
            return true
        }
        if (offscreenHandled) {
            currentStatusHint = "已处理完已加载岗位，正在请求加载下一页..."
            maybeRequestBackgroundPage(activity, config)
            stepDelayOverride = 2500L
            updateOverlay(activity, true)
            return true
        }
        return false
    }

    /**
     * 后台时触发 BOSS 自己的 F1 Presenter 加载下一页。
     * 不伪造请求，复用 App 的网络栈、登录态和签名。
     */
    private fun maybeRequestBackgroundPage(activity: Activity, config: JobFilterEngine.FilterConfig) {
        if (!config.directApply) return
        if (resumedActivityCount > 0) return

        val now = System.currentTimeMillis()
        if (now - lastBgLoadAt < 5_000L) return
        lastBgLoadAt = now

        val ok = F1ListRefresher.triggerLoadMore()
        if (ok) {
            recordEvent(
                activity,
                type = "INFO",
                message = "后台已请求加载下一页岗位，等待列表更新..."
            )
        } else if (!bgLoadUnavailableLogged) {
            bgLoadUnavailableLogged = true
            recordEvent(
                activity,
                type = "WARN",
                message = "后台无法触发列表加载（未捕获到 F1 Presenter），请回到前台一次或等待 L2 列表接口适配"
            )
        }
    }

    private fun extractRegionFromView(view: View): String {
        val nodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(view, nodes)
        return nodes.firstOrNull { isRegionLike(it.text.trim()) }
            ?.text?.trim()
            ?.let { extractRegionPart(it) } ?: ""
    }

    private fun extractRecruiterStatusFromView(view: View): String {
        val nodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(view, nodes)
        return extractRecruiterStatus(nodes)
    }

    private fun collectViewText(view: View?): String {
        if (view == null) return ""
        val nodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(view, nodes)
        return nodes.joinToString(" ") { it.text }
    }

    private fun extractExperienceFromNodes(nodes: List<TextNode>): String {
        val top = nodes.take(30).joinToString(" ")
        return extractExperienceFromText(top).ifBlank {
            extractExperienceFromText(nodes.joinToString(" "))
        }
    }

    private fun extractExperienceFromText(text: String): String {
        val normalized = text.replace(" ", "").replace("·", "")
        return JobFilterEngine.EXPERIENCE_OPTIONS.firstOrNull { option ->
            when (option) {
                "经验不限" -> normalized.contains("经验不限")
                "应届生" -> normalized.contains("应届")
                "1年以内" -> normalized.contains("1年以内") || normalized.contains("一年以内")
                else -> normalized.contains(option)
            }
        } ?: ""
    }

    private fun extractEducationFromNodes(nodes: List<TextNode>): String {
        val top = nodes.take(30).joinToString(" ")
        return extractEducationFromText(top).ifBlank {
            extractEducationFromText(nodes.joinToString(" "))
        }
    }

    private fun extractEducationFromText(text: String): String {
        val normalized = text.replace(" ", "").replace("·", "")
        return JobFilterEngine.EDUCATION_OPTIONS.firstOrNull { option ->
            when (option) {
                "学历不限" -> normalized.contains("学历不限")
                "中专/中技" -> normalized.contains("中专") || normalized.contains("中技")
                else -> normalized.contains(option)
            }
        } ?: ""
    }

    private fun pickResumeForJob(
        resumes: List<IpcClient.ResumeInfo>?,
        jobTitle: String
    ): IpcClient.ResumeInfo? {
        if (resumes.isNullOrEmpty()) return null
        return resumes.maxByOrNull { resume ->
            var score = if (resume.isDefault) 5 else 0
            val title = jobTitle.trim()
            for (kw in ConfigRepository.splitKeywords(resume.targetJobKeywords)) {
                if (kw.isNotBlank() && title.contains(kw, ignoreCase = true)) score += 30
            }
            for (kw in ConfigRepository.splitKeywords(resume.name)) {
                if (kw.isNotBlank() && title.contains(kw, ignoreCase = true)) score += 6
            }
            for (kw in ConfigRepository.splitKeywords(resume.coreSkills)) {
                if (kw.isNotBlank() && title.contains(kw, ignoreCase = true)) score += 10
            }
            score
        }
    }

    /**
     * 查找职位卡片内的「沟通」按钮，用于跳过详情页直接发起沟通。
     */
    private fun findDirectGreetButton(card: View): View? {
        val nodes = mutableListOf<TextNode>()
        collectVisibleTextNodes(card, nodes)
        val node = nodes.firstOrNull { n ->
            val t = n.text.trim()
            t == "沟通" || t == "立即沟通" || t == "开聊" || t == "打招呼" || t == "聊一聊"
        } ?: return null

        var v: View? = node.view
        var depth = 0
        while (v != null && depth < 4) {
            if (v.isClickable) return v
            v = v.parent as? View
            depth++
        }
        return node.view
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
        val regionText: String,
        val recruiterStatus: String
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
                val t = node.text.trim()
                if (t == titleCandidate || t == salaryText) continue

                // 招聘者信息（姓名·招聘者）不是公司也不是地区，直接跳过
                if (isRecruiterText(t)) continue

                // 先识别地区（例如 "北京·海淀区"、"成都·3-5年·本科"），
                // 必须在标签判断之前，避免 "城市·经验·学历" 整行被当成标签丢弃
                if (regionCandidate.isEmpty() && isRegionLike(t)) {
                    regionCandidate = extractRegionPart(t)
                    continue
                }

                // 经验/学历/融资/福利等标签文本跳过
                if (isTagText(t)) continue

                // 再识别公司名称特征
                if (companyCandidate.isEmpty() && isCompanyLike(t)) {
                    companyCandidate = t
                }
            }

            // 招聘者活跃状态（在线 / 今日活跃 / 3日内活跃...）
            val recruiterStatus = extractRecruiterStatus(cardTexts)

            // 地区兜底：只取具备城市/省份/区县特征的文本，绝不拼接招聘者信息
            if (regionCandidate.isEmpty()) {
                regionCandidate = cardTexts.firstOrNull { node ->
                    val t = node.text.trim()
                    t != titleCandidate && t != salaryText &&
                        !isRecruiterText(t) && isRegionLike(t)
                }?.text?.trim()?.let { extractRegionPart(it) } ?: ""
            }

            // 公司兜底：取薪资下方第一行“不是地区/不是标签/不是招聘者”的文本
            if (companyCandidate.isEmpty()) {
                companyCandidate = cardTexts.firstOrNull { node ->
                    val t = node.text.trim()
                    node.rect.top > salaryNode.rect.bottom &&
                        t != regionCandidate &&
                        t.length in 2..24 &&
                        !isTagText(t) &&
                        !isRecruiterText(t) &&
                        !isRegionLike(t)
                }?.text?.trim() ?: "未知公司"
            }

            XposedBridge.log(
                "BOSS Auto [Card] 岗位=$titleCandidate | 公司=$companyCandidate | " +
                    "地区=$regionCandidate | 薪资=$salaryText | 招聘者状态=$recruiterStatus"
            )

            result.add(
                JobCardInfo(
                    cardContainer = container,
                    jobTitle = titleCandidate,
                    salaryText = salaryText,
                    companyName = companyCandidate,
                    regionText = regionCandidate,
                    recruiterStatus = recruiterStatus
                )
            )
        }

        return result
    }

    private val CITY_KEYWORDS = listOf(
        "北京", "上海", "广州", "深圳", "杭州", "成都", "武汉", "南京",
        "西安", "苏州", "天津", "重庆", "长沙", "郑州", "东莞", "青岛",
        "合肥", "佛山", "宁波", "无锡", "厦门", "福州", "济南", "大连", "全国",
        // 补充常见地级市，避免漏识别
        "珠海", "中山", "惠州", "汕头", "江门", "肇庆", "湛江", "茂名",
        "温州", "嘉兴", "绍兴", "金华", "台州", "泉州", "漳州", "南昌",
        "赣州", "太原", "石家庄", "唐山", "保定", "廊坊", "沈阳", "长春",
        "哈尔滨", "昆明", "贵阳", "南宁", "海口", "兰州", "乌鲁木齐",
        "呼和浩特", "银川", "西宁", "拉萨", "绵阳", "德阳", "宜宾", "南充"
    )

    private val PROVINCE_KEYWORDS = listOf(
        "北京", "天津", "上海", "重庆", "河北", "山西", "内蒙古", "辽宁", "吉林",
        "黑龙江", "江苏", "浙江", "安徽", "福建", "江西", "山东", "河南", "湖北",
        "湖南", "广东", "广西", "海南", "四川", "贵州", "云南", "西藏", "陕西",
        "甘肃", "青海", "宁夏", "新疆", "香港", "澳门", "台湾"
    )

    private val COMPANY_KEYWORDS = listOf(
        "公司", "科技", "集团", "有限", "网络", "信息", "技术", "工作室",
        "银行", "智能", "软件", "传媒", "文化", "教育", "医疗", "电子",
        "咨询", "服务", "实业", "投资", "控股", "数据", "互联网", "通信",
        "半导体", "医药", "生物", "能源", "物流", "地产", "证券", "保险"
    )

    private val RECRUITER_STATUS_KEYWORDS = listOf(
        "半年前活跃", "3月内活跃", "2月内活跃", "1月内活跃", "2周内活跃",
        "本周活跃", "3日内活跃", "今日活跃", "昨日活跃", "刚刚活跃", "在线", "离线"
    )

    /**
     * 招聘者信息行：例如 “崔雨萌 · 招聘者”“王先生 · HR”“李女士 · 人事”
     * 这类文本既不是公司也不是地区。
     */
    private fun isRecruiterText(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        if (t.contains("招聘者") || t.contains("招聘官") || t.contains("招聘中")) return true
        if (t.contains("HR", ignoreCase = true) || t.contains("人事")) return true
        if (t.contains("先生") || t.contains("女士") || t.contains("小姐")) return true
        // “姓名 · 招聘者” 这类组合
        if (t.contains("·") && (t.contains("招聘") || t.contains("HR", ignoreCase = true))) return true
        return false
    }

    private fun isCompanyLike(text: String): Boolean {
        val t = text.trim()
        if (t.length < 2 || t.length > 30) return false
        if (isRecruiterText(t) || isTagText(t)) return false
        return COMPANY_KEYWORDS.any { t.contains(it) }
    }

    private fun isTagText(t: String): Boolean {
        val tags = listOf(
            "本科", "大专", "硕士", "博士", "学历", "经验", "应届", "在校",
            "融资", "已上市", "不需要融资", "天使轮", "A轮", "B轮", "C轮", "D轮",
            "五险一金", "六险一金", "年终奖", "双休", "弹性工作", "弹性", "团建",
            "餐补", "房补", "交通补助", "股票期权", "零食", "下午茶", "节日福利",
            "定期体检", "加班补助", "绩效奖金", "带薪年假", "补充医疗", "免费班车",
            "包吃", "包住", "14薪", "13薪", "15薪", "16薪"
        )
        if (tags.any { t.contains(it) }) return true
        // “3-5年”“100-499人” 这类标签
        if (t.contains("年") && (t.contains("-") || t.endsWith("年"))) return true
        if (t.contains("人") && (t.contains("-") || t.endsWith("人"))) return true
        return false
    }

    private fun isRegionLike(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty() || t.length > 40) return false
        if (isRecruiterText(t)) return false
        // 公司名即使含城市名也不算地区
        if (COMPANY_KEYWORDS.any { t.contains(it) }) return false

        val hasRegionWord = CITY_KEYWORDS.any { t.contains(it) } ||
            PROVINCE_KEYWORDS.any { t.contains(it) } ||
            Regex("[\\u4e00-\\u9fa5]{2,10}(区|县|市|镇)").containsMatchIn(t)
        if (!hasRegionWord) return false

        // 纯标签（如 "3-5年"）不算地区；"成都·3-5年·本科" 这种组合行算地区
        if (isTagText(t) && !t.contains("·")) return false
        if (t.length > 22 && !t.contains("·")) return false
        return true
    }

    /**
     * 从 "上海·浦东新区·3-5年" 这类文本中提取真正的地区部分，
     * 得到 "上海·浦东新区" 或 "成都"。
     */
    private fun extractRegionPart(text: String): String {
        val t = text.trim()
        val parts = t.split("·", "•").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return t
        val first = parts[0]
        val second = parts.getOrNull(1)
        return if (second != null &&
            Regex("[\\u4e00-\\u9fa5]{2,10}(区|县|市|镇)").matches(second)
        ) {
            "$first·$second"
        } else {
            first
        }
    }

    private fun extractRecruiterStatus(nodes: List<TextNode>): String {
        // 1. 优先在招聘者信息行里找状态，例如 “崔雨萌 · 招聘者 · 今日活跃”
        for (node in nodes) {
            val t = node.text.trim()
            if (!isRecruiterText(t)) continue
            matchRecruiterStatus(t)?.let { return it }
        }
        // 2. 状态单独成行，例如 “今日活跃”
        for (node in nodes) {
            val t = node.text.trim()
            if (t.length > 10) continue
            val status = matchRecruiterStatus(t) ?: continue
            val normalized = t.replace(" ", "").replace("·", "").replace("•", "")
            if (normalized == status) return status
        }
        return ""
    }

    private fun matchRecruiterStatus(text: String): String? {
        val normalized = text.replace(" ", "").replace("·", "").replace("•", "")
        return RECRUITER_STATUS_KEYWORDS.firstOrNull { normalized.contains(it) }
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
        }?.text?.trim()?.let { extractRegionPart(it) } ?: ""
    }

    // ==================== 模拟点击、返回 ====================

    fun performViewOrTouchClick(target: View): Boolean {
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

        // 本地先更新，保证 UI 与流程不依赖 provider 响应
        statScan += deltaScan
        statMatch += deltaMatch
        statSuccess += deltaSuccess
        statSkip += deltaSkip
        statFail += deltaFail
        statTodaySuccess += deltaSuccess

        IpcClient.reportLogAndStatAsync(
            context = activity,
            type = type,
            message = message,
            deltaScan = deltaScan,
            deltaMatch = deltaMatch,
            deltaSuccess = deltaSuccess,
            deltaSkip = deltaSkip,
            deltaFail = deltaFail
        )
        updateOverlay(activity, true)
    }
}
