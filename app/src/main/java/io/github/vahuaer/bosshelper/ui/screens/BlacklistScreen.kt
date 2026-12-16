package io.github.vahuaer.bosshelper.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.data.entity.BlackCompanyEntity
import io.github.vahuaer.bosshelper.ui.components.MiuixCard
import io.github.vahuaer.bosshelper.ui.components.MiuixError
import io.github.vahuaer.bosshelper.ui.components.MiuixLinkButton
import io.github.vahuaer.bosshelper.ui.components.MiuixPageHeader
import io.github.vahuaer.bosshelper.ui.components.MiuixPrimaryButton
import io.github.vahuaer.bosshelper.ui.components.MiuixSegmentedTabs
import io.github.vahuaer.bosshelper.ui.components.MiuixTextField
import io.github.vahuaer.bosshelper.ui.components.MiuixTonalButton
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun BlacklistScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { BossApplication.getInstance().database.bossDao() }
    val blackCompanies by dao.getBlackCompanies().collectAsState(initial = emptyList())
    val deliveredJobs by dao.getDeliveredJobs().collectAsState(initial = emptyList())

    var newCompany by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }

    val presetOutsourceCompanies = remember {
        listOf(
            "中软国际", "软通动力", "博彦科技", "文思海辉", "东软",
            "法本信息", "纬创软件", "佰钧成", "润和软件", "赛意信息",
            "宇信科技", "柯莱特", "微创软件", "汉得信息", "中科软"
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MiuixPageHeader(
            title = "黑名单与去重",
            subtitle = "屏蔽目标公司，管理已投递历史，避免重复打扰"
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
        ) {
            MiuixSegmentedTabs(
                titles = listOf("公司黑名单 (${blackCompanies.size})", "已投递去重库 (${deliveredJobs.size})"),
                selected = selectedTab,
                onSelect = { selectedTab = it }
            )

            Spacer(Modifier.height(14.dp))

            if (selectedTab == 0) {
                MiuixCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiuixTextField(
                            value = newCompany,
                            onValueChange = { newCompany = it },
                            label = "公司名称关键词",
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        MiuixPrimaryButton(
                            text = "添加",
                            onClick = {
                                val trimmed = newCompany.trim()
                                if (trimmed.isNotEmpty()) {
                                    scope.launch {
                                        dao.addBlackCompany(BlackCompanyEntity(trimmed))
                                    }
                                    newCompany = ""
                                }
                            },
                            compact = true
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "包含以下任意名称的公司将被自动跳过",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                    Spacer(Modifier.height(10.dp))
                    MiuixTonalButton(
                        text = "一键导入常见外包黑名单",
                        onClick = {
                            scope.launch {
                                presetOutsourceCompanies.forEach { name ->
                                    dao.addBlackCompany(BlackCompanyEntity(name))
                                }
                                Toast.makeText(context, "已导入 ${presetOutsourceCompanies.size} 家常见外包公司", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true
                    )
                }

                Spacer(Modifier.height(10.dp))

                if (blackCompanies.isEmpty()) {
                    MiuixCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(20.dp)
                    ) {
                        Text(
                            text = "还没有拉黑任何公司，可在上方输入公司名称关键词后点击添加。",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(blackCompanies) { company ->
                            MiuixCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 16.dp,
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = company,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MiuixTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MiuixLinkButton(
                                        text = "移除",
                                        color = MiuixError,
                                        onClick = {
                                            scope.launch {
                                                dao.removeBlackCompany(company)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                MiuixCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "已投递过的岗位将自动跳过",
                            fontSize = 12.5.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.weight(1f)
                        )
                        MiuixLinkButton(
                            text = "清空去重记录",
                            color = MiuixError,
                            onClick = {
                                scope.launch {
                                    dao.clearDeliveredJobs()
                                    Toast.makeText(context, "已清空去重记录", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (deliveredJobs.isEmpty()) {
                    MiuixCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(20.dp)
                    ) {
                        Text(
                            text = "暂无已投递岗位记录，投递成功后会自动记录到这里用于去重。",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(deliveredJobs) { item ->
                            MiuixCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 16.dp,
                                insideMargin = PaddingValues(14.dp)
                            ) {
                                Text(
                                    text = "${item.jobTitle} · ${item.salary}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${item.companyName} | ${item.region}",
                                    fontSize = 12.5.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
