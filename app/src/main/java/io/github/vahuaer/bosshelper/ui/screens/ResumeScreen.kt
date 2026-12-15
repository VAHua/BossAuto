package io.github.vahuaer.bosshelper.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.ai.AiConfigStore
import io.github.vahuaer.bosshelper.ai.AiService
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.data.entity.ResumeEntity
import io.github.vahuaer.bosshelper.util.ResumeParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResumeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { BossApplication.getInstance().database.bossDao() }
    val resumes by dao.getResumes().collectAsState(initial = emptyList())
    val prefs = remember { ConfigRepository.getPrefs(context) }

    var busy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var generatedGreeting by remember { mutableStateOf("") }
    var showGreetingDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editingResume by remember { mutableStateOf<ResumeEntity?>(null) }
    var editName by remember { mutableStateOf("") }
    var editKeywords by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            busy = true
            statusMessage = "正在解析简历文件..."
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val displayName = ResumeParser.queryDisplayName(context, uri)
                        val parsed = ResumeParser.parse(context, uri, displayName)
                        ResumeParser.saveCopyToInternal(context, uri, displayName)
                        val baseName = displayName.substringBeforeLast('.').ifBlank { "我的简历" }
                        dao.insertResume(
                            ResumeEntity(
                                name = baseName,
                                fileName = parsed.displayName,
                                fileType = parsed.type,
                                rawText = parsed.text,
                                isDefault = dao.getResumesSync().isEmpty()
                            )
                        )
                        parsed
                    }
                }
                result.onSuccess { parsed ->
                    statusMessage = "已导入 ${parsed.displayName}（${parsed.text.length} 字），可在下方进行 AI 分析"
                }.onFailure {
                    statusMessage = "导入失败：${it.message ?: "未知错误"}"
                }
                busy = false
            }
        }
    }

    fun analyzeResume(resume: ResumeEntity) {
        val config = AiConfigStore.load(context)
        if (!AiConfigStore.isConfigured(config)) {
            statusMessage = "请先在「配置 → AI 设置」填写 Base URL、API Key 和模型名称"
            Toast.makeText(context, "AI 未配置", Toast.LENGTH_SHORT).show()
            return
        }
        busy = true
        statusMessage = "AI 正在分析核心技能 / 工作经验 / 教育背景..."
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { AiService.analyzeResume(config, resume.rawText) }
            }
            result.onSuccess { analysis ->
                val updated = resume.copy(
                    coreSkills = analysis.coreSkills.joinToString("\n"),
                    workExperience = analysis.workExperience.joinToString("\n"),
                    education = analysis.education.joinToString("\n"),
                    summary = analysis.summary,
                    updatedAt = System.currentTimeMillis()
                )
                withContext(Dispatchers.IO) { dao.insertResume(updated) }
                statusMessage = "AI 分析完成：${resume.name}"
            }.onFailure {
                statusMessage = "AI 分析失败：${it.message ?: "未知错误"}"
            }
            busy = false
        }
    }

    fun generateGreeting(resume: ResumeEntity) {
        val config = AiConfigStore.load(context)
        if (!AiConfigStore.isConfigured(config)) {
            statusMessage = "请先在「配置 → AI 设置」填写 Base URL、API Key 和模型名称"
            Toast.makeText(context, "AI 未配置", Toast.LENGTH_SHORT).show()
            return
        }
        busy = true
        statusMessage = "AI 正在生成个性化自我介绍..."
        scope.launch {
            val jobTitle = resume.targetJobKeywords.ifBlank { "目标岗位" }
            val result = withContext(Dispatchers.IO) {
                runCatching { AiService.generateGreeting(config, resume, jobTitle) }
            }
            result.onSuccess {
                generatedGreeting = it
                showGreetingDialog = true
                statusMessage = "自我介绍已生成，可替换或追加到招呼语池"
            }.onFailure {
                statusMessage = "生成失败：${it.message ?: "未知错误"}"
            }
            busy = false
        }
    }

    fun applyGreeting(text: String, append: Boolean) {
        if (text.isBlank()) return
        val current = prefs.getString(ConfigRepository.KEY_CUSTOM_GREETING, "") ?: ""
        val newValue = if (append && current.isNotBlank()) {
            current.trimEnd() + "\n---\n" + text.trim()
        } else {
            text.trim()
        }
        prefs.edit().putString(ConfigRepository.KEY_CUSTOM_GREETING, newValue).commit()
        Toast.makeText(
            context,
            if (append) "已追加到自定义招呼语池，首次沟通会随机使用" else "已替换为新的自我介绍",
            Toast.LENGTH_SHORT
        ).show()
    }

    if (showGreetingDialog) {
        AlertDialog(
            onDismissRequest = { showGreetingDialog = false },
            title = { Text("AI 生成的自我介绍") },
            text = {
                Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    Text(generatedGreeting, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        applyGreeting(generatedGreeting, append = false)
                        showGreetingDialog = false
                    }) { Text("替换现有") }
                    TextButton(onClick = {
                        applyGreeting(generatedGreeting, append = true)
                        showGreetingDialog = false
                    }) { Text("追加到招呼语池") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showGreetingDialog = false }) { Text("取消") }
            }
        )
    }

    if (showEditDialog && editingResume != null) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("编辑简历信息") },
            text = {
                Column {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("简历名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = editKeywords,
                        onValueChange = { editKeywords = it },
                        label = { Text("目标岗位关键词") },
                        placeholder = { Text("测试, 自动化, 测试开发") },
                        supportingText = { Text("用逗号分隔；HR 提到简历时会自动匹配最合适的一份") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val resume = editingResume
                    if (resume != null) {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                dao.insertResume(
                                    resume.copy(
                                        name = editName.trim().ifBlank { resume.name },
                                        targetJobKeywords = editKeywords.trim(),
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                            }
                            statusMessage = "简历信息已更新"
                        }
                    }
                    showEditDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("取消") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Text(
            text = "我的简历",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "支持 PDF / DOCX / TXT · AI 分析后用于首次沟通、自动回复与附件简历匹配",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                picker.launch(
                    arrayOf(
                        "application/pdf",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "application/msword",
                        "text/plain"
                    )
                )
            },
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Text("上传简历（PDF / DOCX / TXT）", style = MaterialTheme.typography.titleSmall)
        }

        if (busy) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (statusMessage.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (resumes.isEmpty()) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("还没有上传简历", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "上传后可以先让 AI 分析核心技能、工作经验和教育背景，再一键生成个性化自我介绍。" +
                            "多份简历可以用「目标岗位关键词」区分，例如：测试 / 开发 / 产品。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            resumes.forEach { resume ->
                ResumeCard(
                    resume = resume,
                    busy = busy,
                    onAnalyze = { analyzeResume(resume) },
                    onGenerateGreeting = { generateGreeting(resume) },
                    onSetDefault = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                dao.clearDefaultResumeSync()
                                dao.markDefaultResumeSync(resume.id)
                            }
                            statusMessage = "已设为默认简历：${resume.name}"
                        }
                    },
                    onEdit = {
                        editingResume = resume
                        editName = resume.name
                        editKeywords = resume.targetJobKeywords
                        showEditDialog = true
                    },
                    onDelete = {
                        scope.launch {
                            withContext(Dispatchers.IO) { dao.deleteResume(resume.id) }
                            statusMessage = "已删除简历：${resume.name}"
                        }
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResumeCard(
    resume: ResumeEntity,
    busy: Boolean,
    onAnalyze: () -> Unit,
    onGenerateGreeting: () -> Unit,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = resume.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (resume.isDefault) {
                            Spacer(modifier = Modifier.width(8.dp))
                            SuggestionChip(onClick = {}, label = { Text("默认") })
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${resume.fileType.uppercase()} · ${resume.rawText.length} 字" +
                            if (resume.targetJobKeywords.isNotBlank()) " · 目标：${resume.targetJobKeywords}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (resume.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "AI 总结：${resume.summary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (resume.coreSkills.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                ResumeInfoBlock("核心技能", resume.coreSkills)
            }
            if (resume.workExperience.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                ResumeInfoBlock("工作经验", resume.workExperience)
            }
            if (resume.education.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                ResumeInfoBlock("教育背景", resume.education)
            }
            if (resume.coreSkills.isBlank() && resume.workExperience.isBlank() && resume.education.isBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "尚未进行 AI 分析，点击「AI 分析」提取核心技能、工作经验和教育背景。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledTonalButton(onClick = onAnalyze, enabled = !busy) {
                    Text("AI 分析")
                }
                OutlinedButton(onClick = onGenerateGreeting, enabled = !busy) {
                    Text("生成自我介绍")
                }
                if (!resume.isDefault) {
                    TextButton(onClick = onSetDefault) { Text("设为默认") }
                }
                TextButton(onClick = onEdit) { Text("编辑") }
                TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun ResumeInfoBlock(title: String, content: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = content.lines().filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
