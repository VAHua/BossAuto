package io.github.vahuaer.bosshelper.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.data.entity.ConfigProfileEntity
import io.github.vahuaer.bosshelper.xposed.helper.JobFilterEngine
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterConfigScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ConfigRepository.getPrefs(context) }
    val dao = remember { BossApplication.getInstance().database.bossDao() }
    val profiles by dao.getProfiles().collectAsState(initial = emptyList())

    var includeKeywords by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_INCLUDE_KEYWORDS, "") ?: "")
    }
    var excludeKeywords by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_EXCLUDE_KEYWORDS, "外包, 外派, 驻场, 销售") ?: "")
    }
    var detailInclude by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_DETAIL_INCLUDE, "") ?: "")
    }
    var detailExclude by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_DETAIL_EXCLUDE, "驻场, 外包") ?: "")
    }
    var targetRegions by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_TARGET_REGIONS, "") ?: "")
    }
    var minSalary by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_MIN_SALARY, "") ?: "")
    }
    var maxSalary by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_MAX_SALARY, "") ?: "")
    }
    var maxDaily by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_MAX_DAILY, "30") ?: "30")
    }
    var minDelayMs by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_MIN_DELAY, "4000") ?: "4000")
    }
    var maxDelayMs by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_MAX_DELAY, "9000") ?: "9000")
    }
    var activeHours by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_ACTIVE_HOURS, "9-23") ?: "9-23")
    }
    var longPauseEnabled by remember {
        mutableStateOf(prefs.getBoolean(ConfigRepository.KEY_LONG_PAUSE, true))
    }
    var autoBackAfterGreet by remember {
        mutableStateOf(prefs.getBoolean(ConfigRepository.KEY_GREETING_BACK, true))
    }
    var fastMode by remember {
        mutableStateOf(prefs.getBoolean(ConfigRepository.KEY_FAST_MODE, false))
    }
    var directApply by remember {
        mutableStateOf(prefs.getBoolean(ConfigRepository.KEY_DIRECT_APPLY, false))
    }
    var customGreeting by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_CUSTOM_GREETING, "") ?: "")
    }
    var networkProbe by remember {
        mutableStateOf(prefs.getBoolean(ConfigRepository.KEY_NETWORK_PROBE, false))
    }
    var selectedStatuses by remember {
        mutableStateOf(
            ConfigRepository.splitKeywords(
                prefs.getString(ConfigRepository.KEY_RECRUITER_STATUS, "") ?: ""
            ).toSet()
        )
    }
    var statusExpanded by remember { mutableStateOf(false) }

    var newProfileName by remember { mutableStateOf("") }
    var showProfileDialog by remember { mutableStateOf(false) }

    fun persistCurrentConfig() {
        // 使用 commit 确保退出/切后台前配置真正落盘
        prefs.edit()
            .putString(ConfigRepository.KEY_INCLUDE_KEYWORDS, includeKeywords)
            .putString(ConfigRepository.KEY_EXCLUDE_KEYWORDS, excludeKeywords)
            .putString(ConfigRepository.KEY_DETAIL_INCLUDE, detailInclude)
            .putString(ConfigRepository.KEY_DETAIL_EXCLUDE, detailExclude)
            .putString(ConfigRepository.KEY_TARGET_REGIONS, targetRegions)
            .putString(ConfigRepository.KEY_MIN_SALARY, minSalary)
            .putString(ConfigRepository.KEY_MAX_SALARY, maxSalary)
            .putString(ConfigRepository.KEY_MAX_DAILY, maxDaily)
            .putString(ConfigRepository.KEY_MIN_DELAY, minDelayMs)
            .putString(ConfigRepository.KEY_MAX_DELAY, maxDelayMs)
            .putString(ConfigRepository.KEY_ACTIVE_HOURS, activeHours)
            .putBoolean(ConfigRepository.KEY_LONG_PAUSE, longPauseEnabled)
            .putString(ConfigRepository.KEY_RECRUITER_STATUS, selectedStatuses.joinToString(","))
            .putBoolean(ConfigRepository.KEY_FAST_MODE, fastMode)
            .putBoolean(ConfigRepository.KEY_DIRECT_APPLY, directApply)
            .putString(ConfigRepository.KEY_CUSTOM_GREETING, customGreeting)
            .putBoolean(ConfigRepository.KEY_NETWORK_PROBE, networkProbe)
            .putBoolean(ConfigRepository.KEY_GREETING_BACK, autoBackAfterGreet)
            .commit()
    }

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("保存为求职配置方案") },
            text = {
                OutlinedTextField(
                    value = newProfileName,
                    onValueChange = { newProfileName = it },
                    label = { Text("方案名称") },
                    placeholder = { Text("例如：Android开发 / Go后端") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = newProfileName.trim()
                        if (name.isNotEmpty()) {
                            persistCurrentConfig()
                            scope.launch {
                                dao.saveProfile(
                                    ConfigProfileEntity(
                                        profileName = name,
                                        includeKeywords = includeKeywords,
                                        excludeKeywords = excludeKeywords,
                                        detailIncludeKeywords = detailInclude,
                                        detailExcludeKeywords = detailExclude,
                                        targetRegions = targetRegions,
                                        minSalary = minSalary,
                                        maxSalary = maxSalary,
                                        maxDaily = maxDaily,
                                        minDelayMs = minDelayMs,
                                        maxDelayMs = maxDelayMs,
                                        recruiterStatuses = selectedStatuses.joinToString(",")
                                    )
                                )
                            }
                            newProfileName = ""
                            showProfileDialog = false
                            Toast.makeText(context, "方案 [$name] 已保存", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) { Text("取消") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        // ---------- 页头 ----------
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "投递规则",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "保存后实时生效，无需重启 BOSS 直聘",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = { showProfileDialog = true },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text("存为方案")
            }
        }

        // ---------- 已保存方案 ----------
        if (profiles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "快速切换方案",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(profiles) { profile ->
                    AssistChip(
                        onClick = {
                            includeKeywords = profile.includeKeywords
                            excludeKeywords = profile.excludeKeywords
                            detailInclude = profile.detailIncludeKeywords
                            detailExclude = profile.detailExcludeKeywords
                            targetRegions = profile.targetRegions
                            minSalary = profile.minSalary
                            maxSalary = profile.maxSalary
                            maxDaily = profile.maxDaily
                            minDelayMs = profile.minDelayMs
                            maxDelayMs = profile.maxDelayMs
                            selectedStatuses = ConfigRepository
                                .splitKeywords(profile.recruiterStatuses)
                                .toSet()
                            persistCurrentConfig()
                            Toast.makeText(context, "已切换方案：${profile.profileName}", Toast.LENGTH_SHORT).show()
                        },
                        label = { Text(profile.profileName) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ---------- 1. 岗位名称 ----------
        SectionCard(
            number = "1",
            title = "岗位名称筛选",
            subtitle = "按标题做第一层过滤，先排除明显不合适的岗位"
        ) {
            KeywordField(
                value = includeKeywords,
                onValueChange = { includeKeywords = it },
                label = "包含词",
                placeholder = "Android, Kotlin, 客户端",
                hint = "岗位名称包含任意一个词才投递；留空表示不限制"
            )
            Spacer(modifier = Modifier.height(12.dp))
            KeywordField(
                value = excludeKeywords,
                onValueChange = { excludeKeywords = it },
                label = "排除词",
                placeholder = "外包, 外派, 销售, 客服",
                hint = "岗位名称命中任意一个词立即跳过"
            )
        }

        // ---------- 2. 岗位详情 ----------
        SectionCard(
            number = "2",
            title = "岗位详情筛选",
            subtitle = "打开详情页后校验正文，可过滤“驻场”“外包”等隐蔽信息"
        ) {
            KeywordField(
                value = detailExclude,
                onValueChange = { detailExclude = it },
                label = "详情排除关键词",
                placeholder = "驻场, 外包, 劳务派遣",
                hint = "详情正文命中任意一个词则跳过并自动返回"
            )
            Spacer(modifier = Modifier.height(12.dp))
            KeywordField(
                value = detailInclude,
                onValueChange = { detailInclude = it },
                label = "详情包含关键词（选填）",
                placeholder = "Spring, 微服务",
                hint = "要求详情正文至少包含其中一个词，留空不限制"
            )
        }

        // ---------- 3. 招聘者状态 ----------
        SectionCard(
            number = "3",
            title = "招聘者活跃状态",
            subtitle = "只投递给近期活跃的招聘者，未识别到状态时默认放行"
        ) {
            ExposedDropdownMenuBox(
                expanded = statusExpanded,
                onExpandedChange = { statusExpanded = !statusExpanded }
            ) {
                OutlinedTextField(
                    value = if (selectedStatuses.isEmpty()) {
                        "不限（全部状态）"
                    } else {
                        selectedStatuses.joinToString("、")
                    },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("招聘者状态（多选）") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusExpanded)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(),
                    shape = RoundedCornerShape(14.dp)
                )
                ExposedDropdownMenu(
                    expanded = statusExpanded,
                    onDismissRequest = { statusExpanded = false },
                    modifier = Modifier.heightIn(max = 360.dp)
                ) {
                    DropdownMenuItem(
                        text = { Text("不限（全部状态）") },
                        onClick = {
                            selectedStatuses = emptySet()
                            statusExpanded = false
                        }
                    )
                    HorizontalDivider()
                    JobFilterEngine.RECRUITER_STATUS_OPTIONS.forEach { status ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = selectedStatuses.contains(status),
                                        onCheckedChange = null
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(status)
                                }
                            },
                            onClick = {
                                selectedStatuses = if (selectedStatuses.contains(status)) {
                                    selectedStatuses - status
                                } else {
                                    selectedStatuses + status
                                }
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "支持：在线、刚刚活跃、今日活跃、昨日活跃、3日内活跃、本周活跃、2周内活跃、1月内活跃等；可多选",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ---------- 4. 地区与薪酬 ----------
        SectionCard(
            number = "4",
            title = "地区与薪酬",
            subtitle = "输入省份会自动匹配下辖城市，例如“四川”可匹配“成都”"
        ) {
            KeywordField(
                value = targetRegions,
                onValueChange = { targetRegions = it },
                label = "目标地区",
                placeholder = "四川, 广东, 杭州",
                hint = "支持省份 / 城市 / 区级模糊匹配，留空表示不限地区"
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "薪酬区间（单位 K/月）",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = minSalary,
                    onValueChange = { minSalary = it.filter { ch -> ch.isDigit() } },
                    label = { Text("下限") },
                    placeholder = { Text("不限") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = maxSalary,
                    onValueChange = { maxSalary = it.filter { ch -> ch.isDigit() } },
                    label = { Text("上限") },
                    placeholder = { Text("不限") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "只填下限即“下限之上全部”，只填上限即“上限之下全部”",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ---------- 5. 安全与节奏 ----------
        SectionCard(
            number = "5",
            title = "安全与节奏",
            subtitle = "控制操作频率与每日上限，降低账号被风控的概率"
        ) {
            OutlinedButton(
                onClick = {
                    maxDaily = "30"
                    minDelayMs = "4000"
                    maxDelayMs = "9000"
                    activeHours = "9-23"
                    longPauseEnabled = true
                    fastMode = false
                    ConfigRepository.setFloatWindowEnabled(context, false)
                    prefs.edit()
                        .putString(ConfigRepository.KEY_MAX_DAILY, "30")
                        .putString(ConfigRepository.KEY_MIN_DELAY, "4000")
                        .putString(ConfigRepository.KEY_MAX_DELAY, "9000")
                        .putString(ConfigRepository.KEY_ACTIVE_HOURS, "9-23")
                        .putBoolean(ConfigRepository.KEY_LONG_PAUSE, true)
                        .putBoolean(ConfigRepository.KEY_FAST_MODE, false)
                        .apply()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("应用安全推荐（每日 30 次 / 4-9 秒间隔 / 关闭悬浮窗）")
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = maxDaily,
                onValueChange = { maxDaily = it.filter { ch -> ch.isDigit() } },
                label = { Text("每日最大投递次数") },
                supportingText = { Text("安全推荐 20-40 次；设置过高会明显增加风控概率") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = activeHours,
                onValueChange = { activeHours = it.filter { ch -> ch.isDigit() || ch == '-' || ch == '~' || ch == ' ' } },
                label = { Text("运行时段（24 小时制）") },
                supportingText = { Text("格式 9-23，表示 9:00 到 23:00；留空表示不限时段") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = minDelayMs,
                    onValueChange = { minDelayMs = it.filter { ch -> ch.isDigit() } },
                    label = { Text("最小间隔 (ms)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = maxDelayMs,
                    onValueChange = { maxDelayMs = it.filter { ch -> ch.isDigit() } },
                    label = { Text("最大间隔 (ms)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "随机长休息",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "每 5-8 个岗位随机暂停 20-45 秒，模拟真人浏览节奏",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = longPauseEnabled,
                    onCheckedChange = {
                        longPauseEnabled = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_LONG_PAUSE, it).apply()
                    }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "极速模式",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Adapter 数据直读 + 直接点击沟通，跳过详情页；配置了详情关键词时会自动回退到详情校验",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = fastMode,
                    onCheckedChange = {
                        fastMode = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_FAST_MODE, it).apply()
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "后端直投（L2 实验）",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "直接调用 BOSS 内部加好友接口，跳过详情页与点击；需要列表数据能读到 bossId / securityId，失败会自动回退 UI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = directApply,
                    onCheckedChange = {
                        directApply = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_DIRECT_APPLY, it).apply()
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = customGreeting,
                onValueChange = {
                    customGreeting = it
                    // 招呼语比较关键，使用 commit 立即落盘，避免进程被杀丢失
                    prefs.edit().putString(ConfigRepository.KEY_CUSTOM_GREETING, it).commit()
                },
                label = { Text("自定义招呼语（选填）") },
                supportingText = { Text("留空使用岗位默认招呼语；多条用单独一行 --- 分隔，每次随机选一条发送") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "网络请求探针（L2 调试）",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "开启后会记录与沟通相关的请求 URL / 表单，用于后续后端直连适配；正常使用请关闭",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = networkProbe,
                    onCheckedChange = {
                        networkProbe = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_NETWORK_PROBE, it).apply()
                    }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = autoBackAfterGreet,
                    onCheckedChange = {
                        autoBackAfterGreet = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_GREETING_BACK, it).apply()
                    }
                )
                Text(
                    text = "打完招呼后自动返回列表，继续投递下一个",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                persistCurrentConfig()
                Toast.makeText(context, "配置已保存，BOSS 直聘内实时生效", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("保存并实时生效", style = MaterialTheme.typography.titleSmall)
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun SectionCard(
    number: String,
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = number,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
    Spacer(modifier = Modifier.height(14.dp))
}

@Composable
private fun KeywordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    hint: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        supportingText = { Text(hint) },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
        maxLines = 4,
        shape = RoundedCornerShape(14.dp)
    )
}
