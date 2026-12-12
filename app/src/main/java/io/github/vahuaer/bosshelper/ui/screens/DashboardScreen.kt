package io.github.vahuaer.bosshelper.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.data.entity.DeliveryLogEntity
import io.github.vahuaer.bosshelper.data.entity.StatsEntity
import io.github.vahuaer.bosshelper.service.KeepAliveService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    stats: StatsEntity?,
    logs: List<DeliveryLogEntity>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { BossApplication.getInstance().database.bossDao() }
    val prefs = remember { ConfigRepository.getPrefs(context) }

    var isAutoEnabled by remember {
        mutableStateOf(ConfigRepository.isAutoEnabled(context))
    }
    var isFloatWindow by remember {
        mutableStateOf(ConfigRepository.isFloatWindowEnabled(context))
    }
    var selectedLogFilter by remember { mutableStateOf("ALL") }

    // 模块心跳：每 2 秒刷新一次状态
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowTick = System.currentTimeMillis()
            delay(2000)
        }
    }
    val lastHeartbeat = remember(nowTick) { ConfigRepository.getLastHeartbeat(context) }
    val hookLoaded = remember(nowTick) { ConfigRepository.isHookLoaded(context) }
    val heartbeatAge = if (lastHeartbeat > 0) nowTick - lastHeartbeat else Long.MAX_VALUE
    val hookRunning = heartbeatAge < 15_000
    val hookStatusText = when {
        hookRunning -> "模块运行中 · 心跳 ${(heartbeatAge / 1000).coerceAtLeast(0)}s 前"
        hookLoaded -> "模块已加载 · 打开 BOSS 直聘后开始工作"
        else -> "未检测到模块，请确认 LSPosed 已启用并勾选 BOSS 直聘"
    }
    val hookStatusColor = when {
        hookRunning -> MaterialTheme.colorScheme.primary
        hookLoaded -> MaterialTheme.colorScheme.tertiary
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
        prefs.getString(ConfigRepository.KEY_MAX_DAILY, "150")?.toIntOrNull() ?: 150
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
