package io.github.vahuaer.bosshelper.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.data.entity.ConfigProfileEntity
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
        mutableStateOf(prefs.getString(ConfigRepository.KEY_MAX_DAILY, "150") ?: "150")
    }
    var minDelayMs by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_MIN_DELAY, "2500") ?: "2500")
    }
    var maxDelayMs by remember {
        mutableStateOf(prefs.getString(ConfigRepository.KEY_MAX_DELAY, "5000") ?: "5000")
    }
    var autoBackAfterGreet by remember {
        mutableStateOf(prefs.getBoolean(ConfigRepository.KEY_GREETING_BACK, true))
    }

    var newProfileName by remember { mutableStateOf("") }
    var showProfileDialog by remember { mutableStateOf(false) }

    fun persistCurrentConfig() {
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
            .putBoolean(ConfigRepository.KEY_GREETING_BACK, autoBackAfterGreet)
            .apply()
    }

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("保存为求职配置方案") },
            text = {
                OutlinedTextField(
                    value = newProfileName,
                    onValueChange = { newProfileName = it },
                    label = { Text("方案名称 (例如: Android开发 / Go后端)") },
                    singleLine = true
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
                                        maxDelayMs = maxDelayMs
                                    )
                                )
                            }
                            newProfileName = ""
                            showProfileDialog = false
                            Toast.makeText(context, "方案 [$name] 已保存", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("投递过滤与防风控配置", style = MaterialTheme.typography.headlineSmall)
            FilledTonalButton(onClick = { showProfileDialog = true }) {
                Text("存为方案")
            }
        }

        // 多套求职配置快速切换栏
        if (profiles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("点击切换已保存的求职方案：", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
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
                            persistCurrentConfig()
                            Toast.makeText(context, "已切换并生效方案: ${profile.profileName}", Toast.LENGTH_SHORT).show()
                        },
                        label = { Text(profile.profileName) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = includeKeywords,
            onValueChange = { includeKeywords = it },
            label = { Text("1. 岗位名称包含词 (留空则不限)") },
            supportingText = { Text("包含任意一个词才投递；中英文逗号、顿号均可分隔，例如：Android，Kotlin、客户端") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = excludeKeywords,
            onValueChange = { excludeKeywords = it },
            label = { Text("2. 岗位名称排除词") },
            supportingText = { Text("包含任意一个词立即跳过；支持中英文逗号/顿号，例如：外包，外派、销售") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = detailExclude,
            onValueChange = { detailExclude = it },
            label = { Text("3. 岗位详情排除关键词") },
            supportingText = { Text("进入详情页后检测正文，包含则跳过并自动返回；支持中英文逗号/顿号") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = detailInclude,
            onValueChange = { detailInclude = it },
            label = { Text("3+. 岗位详情包含关键词 (选填，留空不限)") },
            supportingText = { Text("要求岗位详情中必须包含任意一个词才投递") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = targetRegions,
            onValueChange = { targetRegions = it },
            label = { Text("4. 岗位所在地区 (留空则不限)") },
            supportingText = { Text("支持城市或区级模糊匹配；中英文逗号/顿号均可，如：北京，上海、杭州") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))

        Text("5. 薪酬区间匹配 (单位: K/月，单边留空即单边不限)", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = minSalary,
                onValueChange = { minSalary = it.filter { ch -> ch.isDigit() } },
                label = { Text("薪酬下限 (K)") },
                placeholder = { Text("不填则不限下限") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = maxSalary,
                onValueChange = { maxSalary = it.filter { ch -> ch.isDigit() } },
                label = { Text("薪酬上限 (K)") },
                placeholder = { Text("不填则不限上限") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("安全防封控策略", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
            value = maxDaily,
            onValueChange = { maxDaily = it.filter { ch -> ch.isDigit() } },
            label = { Text("每日最大投递上限 (达到后自动暂停)") },
            supportingText = { Text("BOSS直聘官方每日沟通上限约150个，建议不超过150；达到后会连同官方弹窗一起自动停机") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = minDelayMs,
                onValueChange = { minDelayMs = it.filter { ch -> ch.isDigit() } },
                label = { Text("最小随机间隔 (ms)") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            OutlinedTextField(
                value = maxDelayMs,
                onValueChange = { maxDelayMs = it.filter { ch -> ch.isDigit() } },
                label = { Text("最大随机间隔 (ms)") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = autoBackAfterGreet,
                onCheckedChange = { autoBackAfterGreet = it }
            )
            Text("点击[立即沟通]进入聊天页后自动返回继续投递下一个")
        }

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = {
                persistCurrentConfig()
                Toast.makeText(context, "配置已保存，BOSS直聘内实时生效！", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("保存并实时生效配置")
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}
