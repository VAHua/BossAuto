package io.github.vahuaer.bosshelper.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.ai.AiConfigStore
import io.github.vahuaer.bosshelper.ai.AiService
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.data.entity.ResumeEntity
import io.github.vahuaer.bosshelper.ui.components.MiuixAlertDialog
import io.github.vahuaer.bosshelper.ui.components.MiuixCard
import io.github.vahuaer.bosshelper.ui.components.MiuixError
import io.github.vahuaer.bosshelper.ui.components.MiuixLinkButton
import io.github.vahuaer.bosshelper.ui.components.MiuixPageHeader
import io.github.vahuaer.bosshelper.ui.components.MiuixPrimaryButton
import io.github.vahuaer.bosshelper.ui.components.MiuixSpinner
import io.github.vahuaer.bosshelper.ui.components.MiuixTag
import io.github.vahuaer.bosshelper.ui.components.MiuixTextField
import io.github.vahuaer.bosshelper.ui.components.MiuixTonalButton
import io.github.vahuaer.bosshelper.util.ResumeParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.extra.SuperDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtil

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
    val showGreetingDialog = remember { mutableStateOf(false) }
    val showEditDialog = remember { mutableStateOf(false) }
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
                showGreetingDialog.value = true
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

    if (showGreetingDialog.value) {
        SuperDialog(
            show = showGreetingDialog,
            title = "AI 生成的自我介绍",
            onDismissRequest = { MiuixPopupUtil.dismissDialog(showGreetingDialog) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = generatedGreeting,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = MiuixTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(14.dp))
            MiuixPrimaryButton(
                text = "替换现有",
                onClick = {
                    applyGreeting(generatedGreeting, append = false)
                    MiuixPopupUtil.dismissDialog(showGreetingDialog)
                },
                modifier = Modifier.fillMaxWidth(),
                compact = true
            )
            Spacer(Modifier.height(8.dp))
            MiuixTonalButton(
                text = "追加到招呼语池",
                onClick = {
                    applyGreeting(generatedGreeting, append = true)
                    MiuixPopupUtil.dismissDialog(showGreetingDialog)
                },
                modifier = Modifier.fillMaxWidth(),
                compact = true
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                MiuixLinkButton(
                    text = "取消",
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    onClick = { MiuixPopupUtil.dismissDialog(showGreetingDialog) }
                )
            }
        }
    }

    if (showEditDialog.value && editingResume != null) {
        MiuixAlertDialog(
            show = showEditDialog,
            title = "编辑简历信息",
            onDismissRequest = { showEditDialog.value = false },
            confirmText = "保存",
            onConfirm = {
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
                showEditDialog.value = false
            }
        ) {
            MiuixTextField(
                value = editName,
                onValueChange = { editName = it },
                label = "简历名称",
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(10.dp))
            MiuixTextField(
                value = editKeywords,
                onValueChange = { editKeywords = it },
                label = "目标岗位关键词",
                hint = "用逗号分隔；HR 提到简历时会自动匹配最合适的一份",
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        MiuixPageHeader(
            title = "我的简历",
            subtitle = "支持 PDF / DOCX / TXT · AI 分析后用于首次沟通、自动回复与附件简历匹配"
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            MiuixPrimaryButton(
                text = "上传简历（PDF / DOCX / TXT）",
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
                modifier = Modifier.fillMaxWidth()
            )

            if (statusMessage.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (busy) {
                        MiuixSpinner()
                        Spacer(Modifier.width(8.dp))
                    }
                    val isError = statusMessage.contains("失败") || statusMessage.contains("未配置")
                    Text(
                        text = statusMessage,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = if (isError) MiuixError else MiuixTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (resumes.isEmpty()) {
                MiuixCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(20.dp)
                ) {
                    Text(
                        text = "还没有上传简历",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "上传后可以先让 AI 分析核心技能、工作经验和教育背景，再一键生成个性化自我介绍。" +
                            "多份简历可以用「目标岗位关键词」区分，例如：测试 / 开发 / 产品。",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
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
                            showEditDialog.value = true
                        },
                        onDelete = {
                            scope.launch {
                                withContext(Dispatchers.IO) { dao.deleteResume(resume.id) }
                                statusMessage = "已删除简历：${resume.name}"
                            }
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }

            Spacer(Modifier.height(20.dp))
        }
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
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = resume.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (resume.isDefault) {
                        Spacer(Modifier.width(8.dp))
                        MiuixTag(text = "默认")
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${resume.fileType.uppercase()} · ${resume.rawText.length} 字" +
                        if (resume.targetJobKeywords.isNotBlank()) " · 目标：${resume.targetJobKeywords}" else "",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }

        if (resume.summary.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "AI 总结：${resume.summary}",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.primary
            )
        }
        if (resume.coreSkills.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            ResumeInfoBlock("核心技能", resume.coreSkills)
        }
        if (resume.workExperience.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            ResumeInfoBlock("工作经验", resume.workExperience)
        }
        if (resume.education.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            ResumeInfoBlock("教育背景", resume.education)
        }
        if (resume.coreSkills.isBlank() && resume.workExperience.isBlank() && resume.education.isBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "尚未进行 AI 分析，点击「AI 分析」提取核心技能、工作经验和教育背景。",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }

        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MiuixTonalButton(
                text = "AI 分析",
                onClick = onAnalyze,
                enabled = !busy,
                compact = true
            )
            MiuixTonalButton(
                text = "生成自我介绍",
                onClick = onGenerateGreeting,
                enabled = !busy,
                compact = true
            )
            if (!resume.isDefault) {
                MiuixLinkButton(text = "设为默认", onClick = onSetDefault)
            }
            MiuixLinkButton(text = "编辑", onClick = onEdit)
            MiuixLinkButton(text = "删除", onClick = onDelete, color = MiuixError)
        }
    }
}

@Composable
private fun ResumeInfoBlock(title: String, content: String) {
    Column {
        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.primary
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = content.lines().filter { it.isNotBlank() }.joinToString(" · "),
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = MiuixTheme.colorScheme.onSurfaceSecondary
        )
    }
}
