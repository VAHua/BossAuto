package io.github.vahuaer.bosshelper.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.data.entity.DeliveryLogEntity
import io.github.vahuaer.bosshelper.data.entity.DeliveryRecordEntity
import io.github.vahuaer.bosshelper.data.entity.StatsEntity
import io.github.vahuaer.bosshelper.service.KeepAliveService
import io.github.vahuaer.bosshelper.ui.components.MiuixCard
import io.github.vahuaer.bosshelper.ui.components.MiuixCheckRow
import io.github.vahuaer.bosshelper.ui.components.MiuixChip
import io.github.vahuaer.bosshelper.ui.components.MiuixError
import io.github.vahuaer.bosshelper.ui.components.MiuixLinkButton
import io.github.vahuaer.bosshelper.ui.components.MiuixPageHeader
import io.github.vahuaer.bosshelper.ui.components.MiuixPrimaryButton
import io.github.vahuaer.bosshelper.ui.components.MiuixProgressBar
import io.github.vahuaer.bosshelper.ui.components.MiuixSuccess
import io.github.vahuaer.bosshelper.ui.components.MiuixTag
import io.github.vahuaer.bosshelper.ui.components.MiuixTonalButton
import io.github.vahuaer.bosshelper.ui.components.UpdateAvailableBanner
import io.github.vahuaer.bosshelper.update.UpdateInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.extra.SuperDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider
import top.yukonga.miuix.kmp.utils.MiuixPopupUtil
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    stats: StatsEntity?,
    logs: List<DeliveryLogEntity>,
    deliveryRecords: List<DeliveryRecordEntity> = emptyList(),
    updateInfo: UpdateInfo? = null,
    checkingUpdate: Boolean = false,
    updateError: String? = null,
    onCheckUpdate: () -> Unit = {},
    onOpenUpdate: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { BossApplication.getInstance().database.bossDao() }
    val prefs = remember { ConfigRepository.getPrefs(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    var isAutoEnabled by remember { mutableStateOf(ConfigRepository.isAutoEnabled(context)) }
    var isFloatWindow by remember { mutableStateOf(ConfigRepository.isFloatWindowEnabled(context)) }
    var selectedLogFilter by remember { mutableStateOf("ALL") }
    val showAnalytics = remember { mutableStateOf(false) }

    // 每次进入页面 / 从后台回到前台都重新探测 Hook；心跳每 2 秒刷新一次状态
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ConfigRepository.beginHookProbe(context)
                nowTick = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        ConfigRepository.beginHookProbe(context)
        nowTick = System.currentTimeMillis()
        while (true) {
            delay(2000)
            nowTick = System.currentTimeMillis()
        }
    }
    val lastHeartbeat = remember(nowTick) { ConfigRepository.getLastHeartbeat(context) }
    val hookLoaded = remember(nowTick) { ConfigRepository.isHookLoaded(context) }
    val hookMode = remember(nowTick) { ConfigRepository.getHookMode(context) }
    val probeStartedAt = remember(nowTick) { ConfigRepository.getHookProbeStarted(context) }
    val probeAge = if (probeStartedAt > 0L) (nowTick - probeStartedAt).coerceAtLeast(0L) else Long.MAX_VALUE
    val probing = !hookLoaded && probeAge < 5_000L
    val heartbeatAge = if (lastHeartbeat > 0) nowTick - lastHeartbeat else Long.MAX_VALUE
    val hookRunning = hookLoaded && heartbeatAge < 15_000
    val hookModeLabel = when (hookMode) {
        "zygisk" -> "Zygisk 模式"
        "lsposed" -> "LSPosed 模式"
        else -> "模块"
    }
    val hookStatusText = when {
        hookRunning -> "${hookModeLabel}运行中 · 心跳 ${(heartbeatAge / 1000).coerceAtLeast(0)}s 前"
        hookLoaded -> "${hookModeLabel}已加载 · 打开 BOSS 直聘后开始工作"
        probing -> "正在检测模块状态..."
        else -> "未检测到模块，请确认 LSPosed / Zygisk 已启用并勾选 BOSS 直聘"
    }
    val hookStatusColor = when {
        hookRunning -> MiuixTheme.colorScheme.primary
        hookLoaded -> MiuixSuccess
        probing -> MiuixTheme.colorScheme.onBackgroundVariant
        else -> MiuixError
    }

    LaunchedEffect(Unit) {
        if (isAutoEnabled) {
            KeepAliveService.start(context)
        }
    }

    // 悬浮窗或其他入口修改运行状态后，控制端开关实时同步
    LaunchedEffect(Unit) {
        while (true) {
            val enabled = ConfigRepository.isAutoEnabled(context)
            if (enabled != isAutoEnabled) {
                isAutoEnabled = enabled
            }
            delay(1000)
        }
    }

    val maxDailyLimit = remember {
        prefs.getString(ConfigRepository.KEY_MAX_DAILY, "30")?.toIntOrNull() ?: 30
    }
    val todaySuccess = stats?.todaySuccessCount ?: 0

    fun launchTargetApp() {
        val launchIntent = context.packageManager.getLaunchIntentForPackage("com.hpbr.bosszhipin")
        if (launchIntent != null) {
            context.startActivity(launchIntent)
        } else {
            Toast.makeText(context, "未检测到安装 BOSS直聘", Toast.LENGTH_SHORT).show()
        }
    }

    fun openBatterySettings() {
        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:com.hpbr.bosszhipin")
            )
            context.startActivity(intent)
        } catch (t: Throwable) {
            try {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Throwable) {
                Toast.makeText(context, "无法打开电池优化设置", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MiuixPageHeader(
            title = "仪表盘",
            subtitle = "BOSS Auto · 今日已投递 $todaySuccess / $maxDailyLimit"
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
        ) {
            // 主控卡片
            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                color = if (isAutoEnabled) {
                    MiuixTheme.colorScheme.tertiaryContainer
                } else {
                    MiuixTheme.colorScheme.surface
                },
                insideMargin = PaddingValues(16.dp)
            ) {
                val primaryTextColor = if (isAutoEnabled) {
                    MiuixTheme.colorScheme.onTertiaryContainer
                } else {
                    MiuixTheme.colorScheme.onSurface
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isAutoEnabled) "自动投递：运行中" else "自动投递：已暂停",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryTextColor
                            )
                            Spacer(Modifier.width(8.dp))
                            MiuixTag(
                                text = if (isAutoEnabled) "运行" else "暂停",
                                color = if (isAutoEnabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.secondaryContainer,
                                contentColor = if (isAutoEnabled) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurfaceSecondary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "今日已投递 $todaySuccess / $maxDailyLimit 个岗位",
                            fontSize = 13.sp,
                            color = primaryTextColor.copy(alpha = 0.72f)
                        )
                    }
                    Switch(
                        checked = isAutoEnabled,
                        onCheckedChange = { enabled ->
                            isAutoEnabled = enabled
                            ConfigRepository.setAutoEnabled(context, enabled)
                            if (enabled) {
                                KeepAliveService.start(context)
                            } else {
                                KeepAliveService.stop(context)
                            }
                            scope.launch {
                                dao.insertLog(
                                    DeliveryLogEntity(
                                        timestamp = System.currentTimeMillis(),
                                        type = "INFO",
                                        message = if (enabled) "控制端开启了自动投递任务" else "控制端暂停了自动投递任务"
                                    )
                                )
                            }
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))
                MiuixProgressBar(
                    progress = todaySuccess.toFloat() / maxDailyLimit.coerceAtLeast(1)
                )

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(hookStatusColor, CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = hookStatusText,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        color = hookStatusColor,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (hookLoaded && hookMode == "zygisk") {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Zygisk 模式：可在 KernelSU 管理器的本模块 WebUI 中开启或关闭 Hook",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = if (isAutoEnabled) {
                            primaryTextColor.copy(alpha = 0.68f)
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiuixPrimaryButton(
                        text = "启动 BOSS直聘",
                        onClick = { launchTargetApp() },
                        modifier = Modifier.weight(1f),
                        compact = true
                    )
                    MiuixTonalButton(
                        text = "后台保活",
                        onClick = { openBatterySettings() },
                        modifier = Modifier.weight(1f),
                        compact = true,
                        containerColor = MiuixTheme.colorScheme.surface,
                        contentColor = MiuixTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(4.dp))
                MiuixCheckRow(
                    title = "BOSS内显示悬浮控制窗",
                    checked = isFloatWindow,
                    onCheckedChange = {
                        isFloatWindow = it
                        ConfigRepository.setFloatWindowEnabled(context, it)
                    }
                )
            }

            Spacer(Modifier.height(12.dp))

            if (updateInfo?.hasUpdate == true) {
                UpdateAvailableBanner(
                    info = updateInfo,
                    checking = checkingUpdate,
                    onRecheck = onCheckUpdate,
                    onUpdate = { onOpenUpdate(updateInfo.apkUrl ?: updateInfo.releaseUrl) }
                )
                Spacer(Modifier.height(12.dp))
            }

            // 统计矩阵
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("扫描数量", stats?.scanCount ?: 0, Modifier.weight(1f))
                StatCard("匹配数量", stats?.matchCount ?: 0, Modifier.weight(1f))
                StatCard("成功投递", stats?.successCount ?: 0, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("跳过数量", stats?.skipCount ?: 0, Modifier.weight(1f))
                StatCard("失败数量", stats?.failCount ?: 0, Modifier.weight(1f))
                MiuixCard(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            dao.updateStats(StatsEntity(id = 1))
                            Toast.makeText(context, "统计已重置", Toast.LENGTH_SHORT).show()
                        }
                    },
                    cornerRadius = 16.dp,
                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "统计管理",
                        fontSize = 11.5.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "重置清零",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            DeliveryAnalyticsCard(deliveryRecords) { showAnalytics.value = true }
            if (showAnalytics.value) {
                AnalyticsDialog(deliveryRecords, showAnalytics)
            }

            Spacer(Modifier.height(14.dp))

            // 日志标题与操作栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "实时投递日志 (${logs.size})",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onBackground
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    MiuixLinkButton(
                        text = "导出日志",
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val exportText = logs.joinToString("\n") {
                                "[${formatTime(it.timestamp)}][${it.type}] ${it.message}"
                            }
                            clipboard.setPrimaryClip(ClipData.newPlainText("BOSS_AUTO_LOGS", exportText))
                            Toast.makeText(context, "已复制全部日志到剪贴板", Toast.LENGTH_SHORT).show()
                        }
                    )
                    MiuixLinkButton(
                        text = "清空",
                        onClick = {
                            scope.launch {
                                dao.clearLogs()
                                Toast.makeText(context, "日志已清空", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL" to "全部", "SUCCESS" to "成功", "SKIP" to "跳过", "WARN" to "警告", "INFO" to "信息").forEach { (key, label) ->
                    MiuixChip(
                        label = label,
                        selected = selectedLogFilter == key,
                        onClick = { selectedLogFilter = key }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            val filteredLogs = remember(logs, selectedLogFilter) {
                if (selectedLogFilter == "ALL") logs else logs.filter { it.type == selectedLogFilter }
            }

            MiuixCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                insideMargin = PaddingValues(0.dp)
            ) {
                if (filteredLogs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "暂无投递日志，开启开关并打开 BOSS直聘 职位列表页即可自动运行",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        items(filteredLogs) { log ->
                            val tagColor = when (log.type) {
                                "SUCCESS" -> MiuixSuccess
                                "WARN", "ERROR" -> MiuixError
                                "SKIP" -> MiuixTheme.colorScheme.primary
                                else -> MiuixTheme.colorScheme.onSurfaceSecondary
                            }
                            Text(
                                text = "[${formatTime(log.timestamp)}] [${log.type}] ${log.message}",
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = tagColor,
                                modifier = Modifier.padding(vertical = 5.dp)
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MiuixTheme.colorScheme.dividerLine
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun formatTime(ts: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts))
}

@Composable
fun StatCard(title: String, value: Int, modifier: Modifier = Modifier) {
    MiuixCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 11.5.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value.toString(),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun DeliveryAnalyticsCard(
    records: List<DeliveryRecordEntity>,
    onClick: () -> Unit
) {
    val trend = remember(records) { trendData(records, 7) }
    val topJobs = remember(records) { topGroups(records, 5) { it.jobTitle } }
    val topRegions = remember(records) { topGroups(records, 5) { it.region } }
    val statusLine = remember(records) {
        val counts = records.groupingBy { it.status }.eachCount()
        "已投递 ${counts["delivered"] ?: 0} · 已回复 ${counts["replied"] ?: 0} · 已发简历 ${counts["send_resume"] ?: 0} · " +
            "约面 ${counts["interview"] ?: 0} · 拒绝 ${counts["rejected"] ?: 0} · 婉拒 ${counts["declined"] ?: 0}"
    }

    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        insideMargin = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "投递分析",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface
            )
            Text(
                text = "点击查看详情",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = statusLine,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniChartCard("近 7 天趋势", Modifier.weight(1f)) {
                MiniTrendChart(trend)
            }
            MiniChartCard("热门岗位 TOP5", Modifier.weight(1f)) {
                MiniTopList(topJobs, 5)
            }
            MiniChartCard("地区分布 TOP5", Modifier.weight(1f)) {
                MiniTopList(topRegions, 5)
            }
        }
    }
}

@Composable
private fun MiniChartCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    MiuixCard(
        modifier = modifier,
        cornerRadius = 14.dp,
        color = MiuixTheme.colorScheme.background,
        insideMargin = PaddingValues(8.dp)
    ) {
        Text(
            text = title,
            fontSize = 10.5.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1
        )
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun MiniTrendChart(days: List<Pair<String, Int>>) {
    val max = (days.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    val showDate = days.size <= 7
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEach { (label, count) ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Box(
                    modifier = Modifier
                        .width(if (showDate) 6.dp else 3.dp)
                        .height((count.toFloat() / max * 40f).dp)
                        .background(MiuixTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (showDate) label else count.toString(),
                    fontSize = 9.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1
                )
                if (showDate) {
                    Text(
                        text = count.toString(),
                        fontSize = 9.sp,
                        color = MiuixTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniTopList(items: List<Pair<String, Int>>, maxItems: Int) {
    val max = (items.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Column(modifier = Modifier.fillMaxWidth()) {
        val show = items.take(maxItems)
        if (show.isEmpty()) {
            Text(
                text = "暂无数据",
                fontSize = 10.5.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        } else {
            show.forEach { (label, count) ->
                Text(
                    text = "${label.take(8)} · $count",
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    color = MiuixTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(MiuixTheme.colorScheme.secondaryContainer, RoundedCornerShape(2.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(count.toFloat() / max)
                            .height(4.dp)
                            .background(MiuixTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun AnalyticsDialog(
    records: List<DeliveryRecordEntity>,
    show: androidx.compose.runtime.MutableState<Boolean>
) {
    SuperDialog(
        show = show,
        title = "投递数据分析",
        summary = "共 ${records.size} 条投递记录",
        onDismissRequest = { MiuixPopupUtil.dismissDialog(show) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "近 14 天投递趋势",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            MiniTrendChart(remember(records) { trendData(records, 14) })
            Spacer(Modifier.height(14.dp))
            Text(
                text = "岗位分布 TOP10",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            MiniTopList(remember(records) { topGroups(records, 10) { it.jobTitle } }, 10)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "地区分布 TOP10",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            MiniTopList(remember(records) { topGroups(records, 10) { it.region } }, 10)
        }
        Spacer(Modifier.height(14.dp))
        MiuixTonalButton(
            text = "关闭",
            onClick = { MiuixPopupUtil.dismissDialog(show) },
            modifier = Modifier.fillMaxWidth(),
            compact = true
        )
    }
}

private fun trendData(records: List<DeliveryRecordEntity>, days: Int): List<Pair<String, Int>> {
    val fmt = SimpleDateFormat("M/d", Locale.getDefault())
    val result = ArrayList<Pair<String, Int>>()
    for (offset in days - 1 downTo 0) {
        val day = Calendar.getInstance()
        day.add(Calendar.DAY_OF_YEAR, -offset)
        day.set(Calendar.HOUR_OF_DAY, 0)
        day.set(Calendar.MINUTE, 0)
        day.set(Calendar.SECOND, 0)
        day.set(Calendar.MILLISECOND, 0)
        val start = day.timeInMillis
        val next = day.clone() as Calendar
        next.add(Calendar.DAY_OF_YEAR, 1)
        val end = next.timeInMillis
        val count = records.count { it.timestamp in start until end }
        result.add(fmt.format(Date(start)) to count)
    }
    return result
}

private fun topGroups(
    records: List<DeliveryRecordEntity>,
    limit: Int,
    keySelector: (DeliveryRecordEntity) -> String
): List<Pair<String, Int>> {
    return records
        .groupingBy { keySelector(it).ifBlank { "未知" } }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .take(limit)
        .map { it.key to it.value }
}
