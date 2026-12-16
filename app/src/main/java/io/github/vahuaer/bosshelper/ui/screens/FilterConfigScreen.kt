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
import io.github.vahuaer.bosshelper.ai.AiConfig
import io.github.vahuaer.bosshelper.ai.AiConfigStore
import io.github.vahuaer.bosshelper.ai.AiService
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.data.entity.ConfigProfileEntity
import io.github.vahuaer.bosshelper.xposed.helper.JobFilterEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.input.PasswordVisualTransformation

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    var selectedExperience by remember {
        mutableStateOf(
            ConfigRepository.splitKeywords(
                prefs.getString(ConfigRepository.KEY_EXPERIENCE_FILTERS, "") ?: ""
            ).toSet()
        )
    }
    var selectedEducation by remember {
        mutableStateOf(
            ConfigRepository.splitKeywords(
                prefs.getString(ConfigRepository.KEY_EDUCATION_FILTERS, "") ?: ""
            ).toSet()
        )
    }
    var dedupeCompany by remember {
        mutableStateOf(prefs.getBoolean(ConfigRepository.KEY_DEDUPE_COMPANY, true))
    }

    val initialAi = remember { AiConfigStore.load(context) }
    var aiProvider by remember { mutableStateOf(initialAi.provider) }
    var aiBaseUrl by remember { mutableStateOf(initialAi.baseUrl) }
    var aiApiKey by remember { mutableStateOf(initialAi.apiKey) }
    var aiModel by remember { mutableStateOf(initialAi.model) }
    var aiChatEnabled by remember { mutableStateOf(initialAi.chatEnabled) }
    var aiAutoReply by remember { mutableStateOf(initialAi.autoReply) }
    var aiAutoSendResume by remember { mutableStateOf(initialAi.autoSendResume) }
    var aiLocalReject by remember { mutableStateOf(initialAi.localReject) }
    var aiJudgeReject by remember { mutableStateOf(initialAi.judgeReject) }
    var aiTesting by remember { mutableStateOf(false) }
    var aiTestMessage by remember { mutableStateOf("") }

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
            .putString(ConfigRepository.KEY_EXPERIENCE_FILTERS, selectedExperience.joinToString(","))
            .putString(ConfigRepository.KEY_EDUCATION_FILTERS, selectedEducation.joinToString(","))
            .putBoolean(ConfigRepository.KEY_DEDUPE_COMPANY, dedupeCompany)
            .putString(ConfigRepository.KEY_RECRUITER_STATUS, selectedStatuses.joinToString(","))
            .putBoolean(ConfigRepository.KEY_FAST_MODE, fastMode)
            .putBoolean(ConfigRepository.KEY_DIRECT_APPLY, directApply)
            .putString(ConfigRepository.KEY_CUSTOM_GREETING, customGreeting)
            .putBoolean(ConfigRepository.KEY_NETWORK_PROBE, networkProbe)
            .putBoolean(ConfigRepository.KEY_GREETING_BACK, autoBackAfterGreet)
            .commit()
        AiConfigStore.save(
            context,
            AiConfig(
                provider = aiProvider,
                baseUrl = aiBaseUrl.trim(),
                apiKey = aiApiKey.trim(),
                model = aiModel.trim(),
                chatEnabled = aiChatEnabled,
                autoReply = aiAutoReply,
                autoSendResume = aiAutoSendResume,
                localReject = aiLocalReject,
                judgeReject = aiJudgeReject
            )
        )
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

        // ---------- 5. 官方经验与学历筛选 ----------
        SectionCard(
            number = "5",
            title = "官方经验与学历筛选",
            subtitle = "对接 BOSS 列表/详情页展示的经验、学历要求，未识别到标签时默认放行"
        ) {
            Text(
                text = "经验要求（可多选，留空不限）",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                JobFilterEngine.EXPERIENCE_OPTIONS.forEach { option ->
                    FilterChip(
                        selected = selectedExperience.contains(option),
                        onClick = {
                            selectedExperience = if (selectedExperience.contains(option)) {
                                selectedExperience - option
                            } else {
                                selectedExperience + option
                            }
                        },
                        label = { Text(option) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "学历要求（可多选，留空不限）",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                JobFilterEngine.EDUCATION_OPTIONS.forEach { option ->
                    FilterChip(
                        selected = selectedEducation.contains(option),
                        onClick = {
                            selectedEducation = if (selectedEducation.contains(option)) {
                                selectedEducation - option
                            } else {
                                selectedEducation + option
                            }
                        },
                        label = { Text(option) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "说明：这些选项对应 BOSS 官方的经验/学历标签；例如选择「3-5年」+「本科」，只投递要求匹配的岗位。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ---------- 6. 安全与节奏 ----------
        SectionCard(
            number = "6",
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
                        text = "同一公司只投递一次",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "本地缓存已投递公司，避免重复投递同一公司的其他岗位",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = dedupeCompany,
                    onCheckedChange = {
                        dedupeCompany = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_DEDUPE_COMPANY, it).apply()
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

        // ---------- 7. AI 设置 ----------
        SectionCard(
            number = "7",
            title = "AI 设置",
            subtitle = "支持 DeepSeek / 硅基流动 / 火山引擎 / 阿里云百炼 / 讯飞星火 / 智谱 / Kimi / MiniMax / 百度千帆 / OpenAI / Gemini / OpenRouter 等"
        ) {
            val currentPreset = AiConfigStore.preset(aiProvider)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AiConfigStore.PRESETS.forEach { preset ->
                    FilterChip(
                        selected = aiProvider == preset.id,
                        onClick = {
                            aiProvider = preset.id
                            if (preset.id != "custom") {
                                aiBaseUrl = preset.baseUrl
                                aiModel = preset.defaultModel
                            }
                        },
                        label = { Text(preset.label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = currentPreset.hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (currentPreset.models.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "预设模型（按 2026-12 官方文档更新，点击快速填入；也可在下方手动输入最新模型名）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    currentPreset.models.forEach { modelPreset ->
                        FilterChip(
                            selected = aiModel == modelPreset.id,
                            onClick = { aiModel = modelPreset.id },
                            label = { Text(modelPreset.label) }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = aiBaseUrl,
                onValueChange = { aiBaseUrl = it },
                label = { Text("API Base URL") },
                placeholder = { Text(currentPreset.baseUrl.ifBlank { "https://api.deepseek.com/v1" }) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(18.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = aiApiKey,
                onValueChange = { aiApiKey = it },
                label = { Text("API Key") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(18.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = aiModel,
                onValueChange = { aiModel = it },
                label = { Text("模型名称") },
                placeholder = { Text(currentPreset.defaultModel.ifBlank { "deepseek-flash" }) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(18.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    if (!aiTesting) {
                        aiTesting = true
                        aiTestMessage = "正在测试连接..."
                        val testConfig = AiConfig(
                            provider = aiProvider,
                            baseUrl = aiBaseUrl.trim(),
                            apiKey = aiApiKey.trim(),
                            model = aiModel.trim()
                        )
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { AiService.testConnection(testConfig) }
                            }
                            aiTestMessage = result.fold(
                                { "连接成功：${it.take(40)}" },
                                { "连接失败：${it.message ?: "未知错误"}" }
                            )
                            aiTesting = false
                        }
                    }
                },
                enabled = !aiTesting,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(if (aiTesting) "测试中..." else "测试 AI 连接")
            }
            if (aiTestMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = aiTestMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (aiTestMessage.startsWith("连接成功")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            ToggleRow(
                title = "启用 AI 聊天处理",
                subtitle = "开启后读取聊天页最近消息，按 AI 判断决定回复 / 记录拒绝 / 发简历",
                checked = aiChatEnabled,
                onCheckedChange = { aiChatEnabled = it }
            )
            ToggleRow(
                title = "AI 自动生成回复",
                subtitle = "结合简历、岗位和最近 20 条聊天记录生成个性化回复",
                checked = aiAutoReply,
                onCheckedChange = { aiAutoReply = it }
            )
            ToggleRow(
                title = "HR 提到简历自动发送",
                subtitle = "识别到“简历/附件”等关键词时自动点击发简历/同意，并选择匹配的附件简历",
                checked = aiAutoSendResume,
                onCheckedChange = { aiAutoSendResume = it }
            )
            ToggleRow(
                title = "本地识别拒绝/婉拒话术",
                subtitle = "命中“不合适/已招满/保持联系”等文案时只记录不回复",
                checked = aiLocalReject,
                onCheckedChange = { aiLocalReject = it }
            )
            ToggleRow(
                title = "AI 判断拒绝只记录不回复",
                subtitle = "AI 返回 hr_rejected / declined 时结束对话，不发送任何回复",
                checked = aiJudgeReject,
                onCheckedChange = { aiJudgeReject = it }
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "提示：AI 会自动从“简历”页上传的简历中选择与岗位最匹配的一份，并把最近 20 条聊天记录作为上下文。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                persistCurrentConfig()
                Toast.makeText(context, "配置已保存，BOSS 直聘内实时生效", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(24.dp)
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
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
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
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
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
