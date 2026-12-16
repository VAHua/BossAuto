package io.github.vahuaer.bosshelper.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.bosshelper.update.UpdateInfo
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun UpdateAvailableBanner(
    info: UpdateInfo,
    checking: Boolean,
    onRecheck: () -> Unit,
    onUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    MiuixCard(
        modifier = modifier.fillMaxWidth(),
        color = MiuixTheme.colorScheme.tertiaryContainer,
        insideMargin = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiuixTag(
                text = "发现新版本",
                color = MiuixTheme.colorScheme.primary,
                contentColor = MiuixTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "v${info.latestVersion}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onTertiaryContainer
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = info.releaseNotes
                .lineSequence()
                .map { it.trim().removePrefix("-").trim() }
                .filter { it.isNotBlank() }
                .take(3)
                .joinToString(" · ")
                .ifBlank { "点击立即更新获取新版本" }
                .take(140),
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = MiuixTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.82f)
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiuixPrimaryButton(
                text = "立即更新",
                onClick = onUpdate,
                modifier = Modifier.weight(1f),
                compact = true
            )
            MiuixTonalButton(
                text = if (checking) "检查中..." else "重新检查",
                onClick = onRecheck,
                enabled = !checking,
                modifier = Modifier.weight(1f),
                compact = true,
                containerColor = MiuixTheme.colorScheme.surface,
                contentColor = MiuixTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun UpdateStatusCard(
    currentVersion: String,
    info: UpdateInfo?,
    checking: Boolean,
    error: String?,
    onCheck: () -> Unit,
    onUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    MiuixCard(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp)
    ) {
        Text(
            text = "版本更新",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(10.dp))
        UpdateInfoLine("当前版本", "v$currentVersion")
        Spacer(Modifier.height(6.dp))
        UpdateInfoLine("最新版本", info?.let { "v${it.latestVersion}" } ?: "尚未检查")
        Spacer(Modifier.height(8.dp))
        when {
            info?.hasUpdate == true -> {
                Text(
                    text = "发现新版本 v${info.latestVersion}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.primary
                )
                if (info.releaseNotes.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = info.releaseNotes
                            .lineSequence()
                            .map { it.trim().removePrefix("-").trim() }
                            .filter { it.isNotBlank() }
                            .take(4)
                            .joinToString("\n")
                            .take(260),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                Spacer(Modifier.height(12.dp))
                MiuixPrimaryButton(
                    text = "立即更新",
                    onClick = onUpdate,
                    modifier = Modifier.fillMaxWidth(),
                    compact = true
                )
                Spacer(Modifier.height(8.dp))
            }
            info != null -> {
                Text(
                    text = "当前已是最新版本",
                    fontSize = 13.sp,
                    color = MiuixSuccess
                )
                Spacer(Modifier.height(10.dp))
            }
        }
        if (!error.isNullOrBlank()) {
            Text(
                text = "检查失败：${error.take(100)}",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MiuixError
            )
            Spacer(Modifier.height(8.dp))
        }
        MiuixTonalButton(
            text = if (checking) "检查中..." else "检查更新",
            onClick = onCheck,
            enabled = !checking,
            modifier = Modifier.fillMaxWidth(),
            compact = true
        )
    }
}

@Composable
private fun UpdateInfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
        Text(
            text = value,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurface
        )
    }
}
