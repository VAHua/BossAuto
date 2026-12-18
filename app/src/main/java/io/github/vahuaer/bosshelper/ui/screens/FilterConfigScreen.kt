package io.github.vahuaer.bosshelper.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.ai.AiConfig
import io.github.vahuaer.bosshelper.ai.AiConfigStore
import io.github.vahuaer.bosshelper.ai.AiService
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.data.entity.ConfigProfileEntity
import io.github.vahuaer.bosshelper.ui.components.MiuixArrowRow
import io.github.vahuaer.bosshelper.ui.components.MiuixCheckRow
import io.github.vahuaer.bosshelper.ui.components.MiuixChip
import io.github.vahuaer.bosshelper.ui.components.MiuixError
import io.github.vahuaer.bosshelper.ui.components.MiuixPageHeader
import io.github.vahuaer.bosshelper.ui.components.MiuixPrimaryButton
import io.github.vahuaer.bosshelper.ui.components.MiuixSectionCard
import io.github.vahuaer.bosshelper.ui.components.MiuixSwitchRow
import io.github.vahuaer.bosshelper.ui.components.MiuixTextField
import io.github.vahuaer.bosshelper.ui.components.MiuixTonalButton
import io.github.vahuaer.bosshelper.xposed.helper.JobFilterEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.extra.SuperDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtil

@OptIn(ExperimentalLayoutApi::class)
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
    val statusExpanded = remember { mutableStateOf(false) }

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
    val showProfileDialog = remember { mutableStateOf(false) }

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

    if (showProfileDialog.value) {
        SuperDialog(
            show = showProfileDialog,
            title = "保存为求职配置方案",
            onDismissRequest = { MiuixPopupUtil.dismissDialog(showProfileDialog) }
        ) {
            MiuixTextField(
                value = newProfileName,
                onValueChange = { newProfileName = it },
                label = "方案名称",
                hint = "例如：Android开发 / Go后端",
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiuixTonalButton(
                    text = "取消",
                    onClick = { MiuixPopupUtil.dismissDialog(showProfileDialog) },
                    modifier = Modifier.weight(1f),
                    compact = true
                )
                MiuixPrimaryButton(
                    text = "保存",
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
                            MiuixPopupUtil.dismissDialog(showProfileDialog)
                            Toast.makeText(context, "方案 [$name] 已保存", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    compact = true
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        MiuixPageHeader(
            title = "投递规则",
            subtitle = "保存后实时生效，无需重启 BOSS 直聘",
            trailing = {
                MiuixTonalButton(
                    text = "存为方案",
                    onClick = { showProfileDialog.value = true },
                    compact = true
                )
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            // ---------- 已保存方案 ----------
            if (profiles.isNotEmpty()) {
                Text(
                    text = "快速切换方案",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(profiles) { profile ->
                        MiuixChip(
                            label = profile.profileName,
                            selected = false,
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
                            }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            // ---------- 1. 岗位名称 ----------
            MiuixSectionCard(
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
                Spacer(Modifier.height(12.dp))
                KeywordField(
                    value = excludeKeywords,
                    onValueChange = { excludeKeywords = it },
                    label = "排除词",
                    placeholder = "外包, 外派, 销售, 客服",
                    hint = "岗位名称命中任意一个词立即跳过"
                )
            }
            Spacer(Modifier.height(12.dp))

            // ---------- 2. 岗位详情 ----------
            MiuixSectionCard(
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
                Spacer(Modifier.height(12.dp))
                KeywordField(
                    value = detailInclude,
                    onValueChange = { detailInclude = it },
                    label = "详情包含关键词（选填）",
                    placeholder = "Spring, 微服务",
                    hint = "要求详情正文至少包含其中一个词，留空不限制"
                )
            }
            Spacer(Modifier.height(12.dp))

            // ---------- 3. 招聘者状态 ----------
            MiuixSectionCard(
                number = "3",
                title = "招聘者活跃状态",
                subtitle = "只投递给近期活跃的招聘者，未识别到状态时默认放行"
            ) {
                MiuixArrowRow(
                    title = "招聘者状态（多选）",
                    summary = if (selectedStatuses.isEmpty()) {
                        "不限（全部状态）"
                    } else {
                        selectedStatuses.joinToString("、")
                    },
                    onClick = { statusExpanded.value = true }
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "支持：在线、刚刚活跃、今日活跃、昨日活跃、3日内活跃、本周活跃、2周内活跃、1月内活跃等；可多选",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )

                SuperDialog(
                    show = statusExpanded,
                    title = "招聘者状态（多选）",
                    onDismissRequest = { MiuixPopupUtil.dismissDialog(statusExpanded) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        MiuixCheckRow(
                            title = "不限（全部状态）",
                            checked = selectedStatuses.isEmpty(),
                            onCheckedChange = { checked ->
                                if (checked) selectedStatuses = emptySet()
                            }
                        )
                        JobFilterEngine.RECRUITER_STATUS_OPTIONS.forEach { status ->
                            MiuixCheckRow(
                                title = status,
                                checked = selectedStatuses.contains(status),
                                onCheckedChange = { checked ->
                                    selectedStatuses = if (checked) {
                                        selectedStatuses + status
                                    } else {
                                        selectedStatuses - status
                                    }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    MiuixPrimaryButton(
                        text = "完成",
                        onClick = { MiuixPopupUtil.dismissDialog(statusExpanded) },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            // ---------- 4. 地区与薪酬 ----------
            MiuixSectionCard(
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
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "薪酬区间（单位 K/月）",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiuixTextField(
                        value = minSalary,
                        onValueChange = { minSalary = it.filter { ch -> ch.isDigit() } },
                        label = "下限（不限）",
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    MiuixTextField(
                        value = maxSalary,
                        onValueChange = { maxSalary = it.filter { ch -> ch.isDigit() } },
                        label = "上限（不限）",
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "只填下限即“下限之上全部”，只填上限即“上限之下全部”",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
            Spacer(Modifier.height(12.dp))

            // ---------- 5. 官方经验与学历筛选 ----------
            MiuixSectionCard(
                number = "5",
                title = "官方经验与学历筛选",
                subtitle = "对接 BOSS 列表/详情页展示的经验、学历要求，未识别到标签时默认放行"
            ) {
                Text(
                    text = "经验要求（可多选，留空不限）",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    JobFilterEngine.EXPERIENCE_OPTIONS.forEach { option ->
                        MiuixChip(
                            label = option,
                            selected = selectedExperience.contains(option),
                            onClick = {
                                selectedExperience = if (selectedExperience.contains(option)) {
                                    selectedExperience - option
                                } else {
                                    selectedExperience + option
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "学历要求（可多选，留空不限）",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    JobFilterEngine.EDUCATION_OPTIONS.forEach { option ->
                        MiuixChip(
                            label = option,
                            selected = selectedEducation.contains(option),
                            onClick = {
                                selectedEducation = if (selectedEducation.contains(option)) {
                                    selectedEducation - option
                                } else {
                                    selectedEducation + option
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "说明：这些选项对应 BOSS 官方的经验/学历标签；例如选择「3-5年」+「本科」，只投递要求匹配的岗位。",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
            Spacer(Modifier.height(12.dp))

            // ---------- 6. 安全与节奏 ----------
            MiuixSectionCard(
                number = "6",
                title = "安全与节奏",
                subtitle = "控制操作频率与每日上限，降低账号被风控的概率"
            ) {
                MiuixTonalButton(
                    text = "应用安全推荐（每日 30 次 / 4-9 秒间隔 / 关闭悬浮窗）",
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
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
                Spacer(Modifier.height(12.dp))
                MiuixTextField(
                    value = maxDaily,
                    onValueChange = { maxDaily = it.filter { ch -> ch.isDigit() } },
                    label = "每日最大投递次数",
                    hint = "安全推荐 20-40 次；设置过高会明显增加风控概率",
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(12.dp))
                MiuixTextField(
                    value = activeHours,
                    onValueChange = { activeHours = it.filter { ch -> ch.isDigit() || ch == '-' || ch == '~' || ch == ' ' } },
                    label = "运行时段（24 小时制）",
                    hint = "格式 9-23，表示 9:00 到 23:00；留空表示不限时段",
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiuixTextField(
                        value = minDelayMs,
                        onValueChange = { minDelayMs = it.filter { ch -> ch.isDigit() } },
                        label = "最小间隔 (ms)",
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    MiuixTextField(
                        value = maxDelayMs,
                        onValueChange = { maxDelayMs = it.filter { ch -> ch.isDigit() } },
                        label = "最大间隔 (ms)",
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(4.dp))
                MiuixSwitchRow(
                    title = "随机长休息",
                    summary = "每 5-8 个岗位随机暂停 20-45 秒，模拟真人浏览节奏",
                    checked = longPauseEnabled,
                    onCheckedChange = {
                        longPauseEnabled = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_LONG_PAUSE, it).apply()
                    }
                )
                MiuixSwitchRow(
                    title = "同一公司只投递一次",
                    summary = "本地缓存已投递公司，避免重复投递同一公司的其他岗位",
                    checked = dedupeCompany,
                    onCheckedChange = {
                        dedupeCompany = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_DEDUPE_COMPANY, it).apply()
                    }
                )
                MiuixSwitchRow(
                    title = "极速模式",
                    summary = "Adapter 数据直读 + 直接点击沟通，跳过详情页；配置了详情关键词时会自动回退到详情校验",
                    checked = fastMode,
                    onCheckedChange = {
                        fastMode = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_FAST_MODE, it).apply()
                    }
                )
                MiuixSwitchRow(
                    title = "后端直投（L2 实验）",
                    summary = "直接调用 BOSS 内部加好友接口，跳过详情页与点击；需要列表数据能读到 bossId / securityId，失败会自动回退 UI",
                    checked = directApply,
                    onCheckedChange = {
                        directApply = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_DIRECT_APPLY, it).apply()
                    }
                )
                Spacer(Modifier.height(8.dp))
                MiuixTextField(
                    value = customGreeting,
                    onValueChange = {
                        customGreeting = it
                        // 招呼语比较关键，使用 commit 立即落盘，避免进程被杀丢失
                        prefs.edit().putString(ConfigRepository.KEY_CUSTOM_GREETING, it).commit()
                    },
                    label = "自定义招呼语（选填）",
                    hint = "留空使用岗位默认招呼语；多条用单独一行 --- 分隔，每次随机选一条发送",
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
                Spacer(Modifier.height(4.dp))
                MiuixSwitchRow(
                    title = "网络请求探针（L2 调试）",
                    summary = "开启后会记录与沟通相关的请求 URL / 表单，用于后续后端直连适配；正常使用请关闭",
                    checked = networkProbe,
                    onCheckedChange = {
                        networkProbe = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_NETWORK_PROBE, it).apply()
                    }
                )
                MiuixCheckRow(
                    title = "打完招呼后自动返回列表，继续投递下一个",
                    checked = autoBackAfterGreet,
                    onCheckedChange = {
                        autoBackAfterGreet = it
                        prefs.edit().putBoolean(ConfigRepository.KEY_GREETING_BACK, it).apply()
                    }
                )
            }
            Spacer(Modifier.height(12.dp))

            // ---------- 7. AI 设置 ----------
            MiuixSectionCard(
                number = "7",
                title = "AI 设置",
                subtitle = "支持 DeepSeek / 硅基流动 / 火山引擎 / 阿里云百炼 / 讯飞星火 / 智谱 / Kimi / MiniMax / 百度千帆 / OpenAI / Gemini / OpenRouter / OpenCode Go 等"
            ) {
                val currentPreset = AiConfigStore.preset(aiProvider)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiConfigStore.PRESETS.forEach { preset ->
                        MiuixChip(
                            label = preset.label,
                            selected = aiProvider == preset.id,
                            onClick = {
                                aiProvider = preset.id
                                if (preset.id != "custom") {
                                    aiBaseUrl = preset.baseUrl
                                    aiModel = preset.defaultModel
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = currentPreset.hint,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                if (currentPreset.models.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "预设模型（按 2026-12 官方文档更新，点击快速填入；也可在下方手动输入最新模型名）",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        currentPreset.models.forEach { modelPreset ->
                            MiuixChip(
                                label = modelPreset.label,
                                selected = aiModel == modelPreset.id,
                                onClick = { aiModel = modelPreset.id }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                MiuixTextField(
                    value = aiBaseUrl,
                    onValueChange = { aiBaseUrl = it },
                    label = "API Base URL",
                    hint = "留空时使用当前预设：${currentPreset.baseUrl.ifBlank { "https://api.deepseek.com/v1" }}",
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                MiuixTextField(
                    value = aiApiKey,
                    onValueChange = { aiApiKey = it },
                    label = "API Key",
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
                Spacer(Modifier.height(10.dp))
                MiuixTextField(
                    value = aiModel,
                    onValueChange = { aiModel = it },
                    label = "模型名称",
                    hint = "当前预设默认模型：${currentPreset.defaultModel.ifBlank { "deepseek-flash" }}",
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                MiuixTonalButton(
                    text = if (aiTesting) "测试中..." else "测试 AI 连接",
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
                    compact = true
                )
                if (aiTestMessage.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = aiTestMessage,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = if (aiTestMessage.startsWith("连接成功")) MiuixTheme.colorScheme.primary else MiuixError
                    )
                }
                Spacer(Modifier.height(6.dp))
                MiuixSwitchRow(
                    title = "启用 AI 聊天处理",
                    summary = "开启后读取聊天页最近消息，按 AI 判断决定回复 / 记录拒绝 / 发简历",
                    checked = aiChatEnabled,
                    onCheckedChange = { aiChatEnabled = it }
                )
                MiuixSwitchRow(
                    title = "AI 自动生成回复",
                    summary = "结合简历、岗位和最近 20 条聊天记录生成个性化回复",
                    checked = aiAutoReply,
                    onCheckedChange = { aiAutoReply = it }
                )
                MiuixSwitchRow(
                    title = "HR 提到简历自动发送",
                    summary = "识别到“简历/附件”等关键词时自动点击发简历/同意，并选择匹配的附件简历",
                    checked = aiAutoSendResume,
                    onCheckedChange = { aiAutoSendResume = it }
                )
                MiuixSwitchRow(
                    title = "本地识别拒绝/婉拒话术",
                    summary = "命中“不合适/已招满/保持联系”等文案时只记录不回复",
                    checked = aiLocalReject,
                    onCheckedChange = { aiLocalReject = it }
                )
                MiuixSwitchRow(
                    title = "AI 判断拒绝只记录不回复",
                    summary = "AI 返回 hr_rejected / declined 时结束对话，不发送任何回复",
                    checked = aiJudgeReject,
                    onCheckedChange = { aiJudgeReject = it }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "提示：AI 会自动从“简历”页上传的简历中选择与岗位最匹配的一份，并把最近 20 条聊天记录作为上下文。",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }

            Spacer(Modifier.height(16.dp))

            MiuixPrimaryButton(
                text = "保存并实时生效",
                onClick = {
                    persistCurrentConfig()
                    Toast.makeText(context, "配置已保存，BOSS 直聘内实时生效", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(28.dp))
        }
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
    MiuixTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        hint = "$hint · 示例：$placeholder",
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
        maxLines = 4
    )
}
