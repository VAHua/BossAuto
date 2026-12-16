package io.github.vahuaer.bosshelper.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.data.entity.DeliveryLogEntity
import io.github.vahuaer.bosshelper.data.entity.DeliveryRecordEntity
import io.github.vahuaer.bosshelper.data.entity.StatsEntity
import io.github.vahuaer.bosshelper.service.KeepAliveService
import io.github.vahuaer.bosshelper.ui.components.UpdateAvailableBanner
import io.github.vahuaer.bosshelper.update.UpdateInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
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

    var isAutoEnabled by remember {
        mutableStateOf(ConfigRepository.isAutoEnabled(context))
    }
    var isFloatWindow by remember {
        mutableStateOf(ConfigRepository.isFloatWindowEnabled(context))
    }
    var selectedLogFilter by remember { mutableStateOf("ALL") }
    var showAnalytics by remember { mutableStateOf(false) }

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
    val probeStartedAt = remember(nowTick) { ConfigRepository.getHookProbeStarted(context) }
    val probeAge = if (probeStartedAt > 0L) (nowTick - probeStartedAt).coerceAtLeast(0L) else Long.MAX_VALUE
    val probing = !hookLoaded && probeAge < 5_000L
    val heartbeatAge = if (lastHeartbeat > 0) nowTick - lastHeartbeat else Long.MAX_VALUE
    val hookRunning = hookLoaded && heartbeatAge < 15_000
    val hookStatusText = when {
        hookRunning -> "模块运行中 · 心跳 ${(heartbeatAge / 1000).coerceAtLeast(0)}s 前"
        hookLoaded -> "模块已加载 · 打开 BOSS 直聘后开始工作"
        probing -> "正在检测模块状态..."
        else -> "未检测到模块，请确认 LSPosed / Zygisk 已启用并勾选 BOSS 直聘"
    }
    val hookStatusColor = when {
        hookRunning -> MaterialTheme.colorScheme.primary
        hookLoaded -> MaterialTheme.colorScheme.tertiary
        probing -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.error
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // 顶部标题与主控卡片
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = if (isAutoEnabled) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAutoEnabled) "自动投递：运行中" else "自动投递：已暂停",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "今日已投递 $todaySuccess / $maxDailyLimit 个岗位",
                            style = MaterialTheme.typography.bodySmall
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

                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (todaySuccess.toFloat() / maxDailyLimit.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(hookStatusColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = hookStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = hookStatusColor
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isFloatWindow,
                            onCheckedChange = {
                                isFloatWindow = it
                                ConfigRepository.setFloatWindowEnabled(context, it)
                            }
                        )
                        Text("BOSS内显示悬浮控制窗", style = MaterialTheme.typography.bodySmall)
                    }

                    FilledTonalButton(
                        onClick = {
                            val launchIntent = context.packageManager.getLaunchIntentForPackage("com.hpbr.bosszhipin")
                            if (launchIntent != null) {
                                context.startActivity(launchIntent)
                            } else {
                                Toast.makeText(context, "未检测到安装 BOSS直聘", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Text("启动 BOSS直聘")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            try {
                                val intent = Intent(
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:com.hpbr.bosszhipin")
                                )
                                context.startActivity(intent)
                            } catch (t: Throwable) {
                                try {
                                    context.startActivity(
                                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    )
                                } catch (_: Throwable) {
                                    Toast.makeText(context, "无法打开电池优化设置", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) {
                        Text("为 BOSS 直聘开启后台保活")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (updateInfo?.hasUpdate == true) {
            UpdateAvailableBanner(
                info = updateInfo,
                checking = checkingUpdate,
                onRecheck = onCheckUpdate,
                onUpdate = { onOpenUpdate(updateInfo.apkUrl ?: updateInfo.releaseUrl) }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // 仪表盘统计矩阵 (扫描、匹配、成功、跳过、失败)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("扫描数量", stats?.scanCount ?: 0, Modifier.weight(1f))
            StatCard("匹配数量", stats?.matchCount ?: 0, Modifier.weight(1f))
            StatCard("成功投递", stats?.successCount ?: 0, Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("跳过数量", stats?.skipCount ?: 0, Modifier.weight(1f))
            StatCard("失败数量", stats?.failCount ?: 0, Modifier.weight(1f))
            OutlinedCard(
                modifier = Modifier.weight(1f),
                onClick = {
                    scope.launch {
                        dao.updateStats(StatsEntity(id = 1))
                        Toast.makeText(context, "统计已重置", Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Column(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("统计管理", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("重置清零", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        DeliveryAnalyticsCard(deliveryRecords) { showAnalytics = true }
        if (showAnalytics) {
            AnalyticsDialog(deliveryRecords) { showAnalytics = false }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 日志标题与操作栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("实时投递日志 (${logs.size})", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val exportText = logs.joinToString("\n") {
                            "[${formatTime(it.timestamp)}][${it.type}] ${it.message}"
                        }
                        clipboard.setPrimaryClip(ClipData.newPlainText("BOSS_AUTO_LOGS", exportText))
                        Toast.makeText(context, "已复制全部日志到剪贴板", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("导出日志")
                }
                TextButton(
                    onClick = {
                        scope.launch {
                            dao.clearLogs()
                            Toast.makeText(context, "日志已清空", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("清空")
                }
            }
        }

        // 日志级别过滤 Chip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ALL" to "全部", "SUCCESS" to "成功", "SKIP" to "跳过", "WARN" to "警告", "INFO" to "信息").forEach { (key, label) ->
                FilterChip(
                    selected = selectedLogFilter == key,
                    onClick = { selectedLogFilter = key },
                    label = { Text(label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val filteredLogs = remember(logs, selectedLogFilter) {
            if (selectedLogFilter == "ALL") logs else logs.filter { it.type == selectedLogFilter }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            if (filteredLogs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "暂无投递日志，开启开关并打开 BOSS直聘 职位列表页即可自动运行",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                ) {
                    items(filteredLogs) { log ->
                        val tagColor = when (log.type) {
                            "SUCCESS" -> MaterialTheme.colorScheme.primary
                            "WARN", "ERROR" -> MaterialTheme.colorScheme.error
                            "SKIP" -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = "[${formatTime(log.timestamp)}] [${log.type}] ${log.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tagColor,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
    }
}

private fun formatTime(ts: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts))
}

@Composable
fun StatCard(title: String, value: Int, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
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

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "投递分析",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "点击查看详情",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
}

@Composable
private fun MiniChartCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            content()
        }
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
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (showDate) label else count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (showDate) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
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
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            show.forEach { (label, count) ->
                Text(
                    text = "${label.take(8)} · $count",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(2.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(count.toFloat() / max)
                            .height(4.dp)
                            .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(2.dp))
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun AnalyticsDialog(
    records: List<DeliveryRecordEntity>,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "投递数据分析",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "共 ${records.size} 条投递记录",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("近 14 天投递趋势", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                MiniTrendChart(remember(records) { trendData(records, 14) })
                Spacer(modifier = Modifier.height(14.dp))
                Text("岗位分布 TOP10", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                MiniTopList(remember(records) { topGroups(records, 10) { it.jobTitle } }, 10)
                Spacer(modifier = Modifier.height(14.dp))
                Text("地区分布 TOP10", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                MiniTopList(remember(records) { topGroups(records, 10) { it.region } }, 10)
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("关闭")
                }
            }
        }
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
