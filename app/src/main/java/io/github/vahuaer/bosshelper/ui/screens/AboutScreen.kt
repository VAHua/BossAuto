package io.github.vahuaer.bosshelper.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.vahuaer.bosshelper.R
import io.github.vahuaer.bosshelper.ui.components.UpdateStatusCard
import io.github.vahuaer.bosshelper.update.UpdateInfo

@Composable
fun AboutScreen(
    updateInfo: UpdateInfo? = null,
    checkingUpdate: Boolean = false,
    updateError: String? = null,
    onCheckUpdate: () -> Unit = {},
    onOpenUpdate: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val versionName = remember {
        try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.2.0"
        } catch (t: Throwable) {
            "1.2.0"
        }
    }
    var previewLabel by remember { mutableStateOf("") }
    var previewRes by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Image(
            painter = painterResource(R.drawable.ic_about),
            contentDescription = "BOSS Auto",
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(24.dp))
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "BOSS Auto",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "BOSS直聘自动投递助手 · v$versionName",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(18.dp))

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("作者", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "by.酷安：苏格拉没有底寻雾启示",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "☕ 支持作者",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "如果你喜欢这个软件，欢迎请作者喝杯咖啡。你的每一份支持，都是持续更新的动力。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DonationQr(
                        label = "微信赞赏",
                        resId = R.drawable.qr_wechat,
                        modifier = Modifier.weight(1f)
                    ) {
                        previewLabel = "微信赞赏"
                        previewRes = R.drawable.qr_wechat
                    }
                    DonationQr(
                        label = "支付宝赞赏",
                        resId = R.drawable.qr_alipay,
                        modifier = Modifier.weight(1f)
                    ) {
                        previewLabel = "支付宝赞赏"
                        previewRes = R.drawable.qr_alipay
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "点击二维码可放大，长按识别或截图后用对应 App 扫码",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        UpdateStatusCard(
            currentVersion = versionName,
            info = updateInfo,
            checking = checkingUpdate,
            error = updateError,
            onCheck = onCheckUpdate,
            onUpdate = {
                val info = updateInfo
                if (info != null) onOpenUpdate(info.apkUrl ?: info.releaseUrl)
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("模块信息", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                InfoRow("应用包名", "io.github.vahuaer.bosshelper")
                InfoRow("模块版本", "v$versionName")
                InfoRow("作用域", "com.hpbr.bosszhipin")
                InfoRow("运行环境", "LSPosed / Zygisk（Xposed API 82+ 兼容）")
                InfoRow("界面框架", "Jetpack Compose + Material 3")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("功能概览", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                Bullet("岗位名称包含词 / 排除词、详情关键词多重过滤")
                Bullet("地区与薪酬区间（上下限）精准匹配")
                Bullet("BOSS 官方经验 / 学历要求过滤、同公司本地去重")
                Bullet("PDF / DOCX / TXT 简历上传与 AI 核心技能分析")
                Bullet("自定义 AI 接口生成自我介绍与聊天回复")
                Bullet("HR 拒绝 / 婉拒识别、自动发简历与结构化判断")
                Bullet("投递趋势 / 岗位分布 / 地区分布可视化分析")
                Bullet("公司黑名单、历史投递去重、多套求职方案")
                Bullet("实时日志、仪表盘统计、BOSS 内悬浮控制窗")
                Bullet("随机延迟防风控 + 每日上限自动停机（官方 150 次）")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("开源与致谢", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                Credit("Xposed Framework / XposedBridge API", "rovo89 及社区贡献者 · Apache License 2.0")
                Credit("LSPosed", "LSPosed Developers · GPL-3.0")
                Credit("AndroidX / Jetpack Compose / Material Components", "Google · Apache License 2.0")
                Credit("Room Persistence Library", "Google · Apache License 2.0")
                Credit("Kotlin & Kotlin Coroutines", "JetBrains · Apache License 2.0")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "本项目基于上述优秀开源项目构建，在此向所有原作者与社区贡献者致敬。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "使用声明",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "本模块仅用于提升个人求职投递效率，请遵守 BOSS 直聘用户协议与相关法律法规。" +
                        "自动化操作存在账号风控风险，请合理设置延迟与每日上限，使用风险由使用者自行承担。" +
                        "如果账号或设备已被平台限制，本模块无法解除限制，请通过官方渠道申诉。" +
                        "本项目与 BOSS 直聘官方无任何关联。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        if (previewRes != 0) {
            Dialog(onDismissRequest = { previewRes = 0 }) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = previewLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Image(
                            painter = painterResource(previewRes),
                            contentDescription = previewLabel,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "长按识别二维码，或截图后使用对应 App 扫码",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.DarkGray,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = { previewRes = 0 }) {
                            Text("关闭")
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun DonationQr(
    label: String,
    resId: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            Image(
                painter = painterResource(resId),
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Bullet(text: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text("· ", style = MaterialTheme.typography.bodySmall)
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Credit(name: String, detail: String) {
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
