package io.github.vahuaer.bosshelper.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.sp
import io.github.vahuaer.bosshelper.R
import io.github.vahuaer.bosshelper.ui.components.MiuixCard
import io.github.vahuaer.bosshelper.ui.components.MiuixError
import io.github.vahuaer.bosshelper.ui.components.MiuixTonalButton
import io.github.vahuaer.bosshelper.ui.components.UpdateStatusCard
import io.github.vahuaer.bosshelper.update.UpdateInfo
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.extra.SuperDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtil
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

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
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.4.4"
        } catch (t: Throwable) {
            "1.4.4"
        }
    }
    var previewLabel by remember { mutableStateOf("") }
    var previewRes by remember { mutableStateOf(0) }
    val showPreview = remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.ic_about),
                contentDescription = "BOSS Auto",
                modifier = Modifier
                    .size(92.dp)
                    .clip(SmoothRoundedCornerShape(24.dp))
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "BOSS Auto",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "BOSS直聘自动投递助手 · v$versionName",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onBackgroundVariant
            )

            Spacer(Modifier.height(18.dp))

            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp)
            ) {
                Text(
                    text = "作者",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "by.酷安：苏格拉没有底寻雾启示",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface
                )
            }

            Spacer(Modifier.height(12.dp))

            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                color = MiuixTheme.colorScheme.tertiaryContainer,
                insideMargin = PaddingValues(16.dp)
            ) {
                Text(
                    text = "☕ 支持作者",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onTertiaryContainer
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "如果你喜欢这个软件，欢迎请作者喝杯咖啡。你的每一份支持，都是持续更新的动力。",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MiuixTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.82f)
                )
                Spacer(Modifier.height(14.dp))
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
                        showPreview.value = true
                    }
                    DonationQr(
                        label = "支付宝赞赏",
                        resId = R.drawable.qr_alipay,
                        modifier = Modifier.weight(1f)
                    ) {
                        previewLabel = "支付宝赞赏"
                        previewRes = R.drawable.qr_alipay
                        showPreview.value = true
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "点击二维码可放大，长按识别或截图后用对应 App 扫码",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MiuixTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.72f)
                )
            }

            Spacer(Modifier.height(12.dp))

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

            Spacer(Modifier.height(12.dp))

            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp)
            ) {
                AboutSectionTitle("模块信息")
                Spacer(Modifier.height(10.dp))
                InfoRow("应用包名", "io.github.vahuaer.bosshelper")
                InfoRow("模块版本", "v$versionName")
                InfoRow("作用域", "com.hpbr.bosszhipin")
                InfoRow("运行环境", "LSPosed / Zygisk（Xposed API 82+ 兼容）")
                InfoRow("界面框架", "Jetpack Compose + Miuix")
            }

            Spacer(Modifier.height(12.dp))

            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp)
            ) {
                AboutSectionTitle("功能概览")
                Spacer(Modifier.height(8.dp))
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

            Spacer(Modifier.height(12.dp))

            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp)
            ) {
                AboutSectionTitle("开源与致谢")
                Spacer(Modifier.height(8.dp))
                Credit("Miuix", "YuKongA 及贡献者 · HyperOS 风格 Compose UI · Apache License 2.0")
                Credit("Xposed Framework / XposedBridge API", "rovo89 及社区贡献者 · Apache License 2.0")
                Credit("LSPosed", "LSPosed Developers · GPL-3.0")
                Credit("AndroidX / Jetpack Compose / Material Components", "Google · Apache License 2.0")
                Credit("Room Persistence Library", "Google · Apache License 2.0")
                Credit("Kotlin & Kotlin Coroutines", "JetBrains · Apache License 2.0")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "本项目基于上述优秀开源项目构建，在此向所有原作者与社区贡献者致敬。",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }

            Spacer(Modifier.height(12.dp))

            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp)
            ) {
                Text(
                    text = "使用声明",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixError
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "本模块仅用于提升个人求职投递效率，请遵守 BOSS 直聘用户协议与相关法律法规。" +
                        "自动化操作存在账号风控风险，请合理设置延迟与每日上限，使用风险由使用者自行承担。" +
                        "如果账号或设备已被平台限制，本模块无法解除限制，请通过官方渠道申诉。" +
                        "本项目与 BOSS 直聘官方无任何关联。",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPreview.value && previewRes != 0) {
        SuperDialog(
            show = showPreview,
            title = previewLabel,
            onDismissRequest = { MiuixPopupUtil.dismissDialog(showPreview) }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                shape = SmoothRoundedCornerShape(18.dp),
                color = Color.White
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(previewRes),
                        contentDescription = previewLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "长按识别二维码，或截图后使用对应 App 扫码",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            MiuixTonalButton(
                text = "关闭",
                onClick = { MiuixPopupUtil.dismissDialog(showPreview) },
                modifier = Modifier.fillMaxWidth(),
                compact = true
            )
        }
    }
}

@Composable
private fun AboutSectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = MiuixTheme.colorScheme.onSurface
    )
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
            shape = SmoothRoundedCornerShape(14.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(resId),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onTertiaryContainer
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MiuixTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun Bullet(text: String) {
    Row(modifier = Modifier.padding(vertical = 2.5.dp)) {
        Text(
            text = "·",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.primary
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = MiuixTheme.colorScheme.onSurfaceSecondary
        )
    }
}

@Composable
private fun Credit(name: String, detail: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = name,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface
        )
        Text(
            text = detail,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}
