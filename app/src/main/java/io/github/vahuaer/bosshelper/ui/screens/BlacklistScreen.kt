package io.github.vahuaer.bosshelper.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.data.entity.BlackCompanyEntity
import kotlinx.coroutines.launch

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("公司黑名单 (${blackCompanies.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("已投递去重库 (${deliveredJobs.size})") }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (selectedTab == 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newCompany,
                    onValueChange = { newCompany = it },
                    label = { Text("输入要拉黑的公司名称关键词") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp)
                )
                Button(
                    onClick = {
                        val trimmed = newCompany.trim()
                        if (trimmed.isNotEmpty()) {
                            scope.launch {
                                dao.addBlackCompany(BlackCompanyEntity(trimmed))
                            }
                            newCompany = ""
                        }
                    }
                ) {
                    Text("添加")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("包含以下任意名称的公司将被自动跳过", style = MaterialTheme.typography.bodySmall)
                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            presetOutsourceCompanies.forEach { name ->
                                dao.addBlackCompany(BlackCompanyEntity(name))
                            }
                            Toast.makeText(context, "已导入 ${presetOutsourceCompanies.size} 家常见外包公司", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("一键导入常见外包黑名单")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(blackCompanies) { company ->
                    OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(company, style = MaterialTheme.typography.bodyLarge)
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        dao.removeBlackCompany(company)
                                    }
                                }
                            ) {
                                Text("移除", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("已投递过的岗位将自动跳过，避免重复打扰", style = MaterialTheme.typography.bodySmall)
                TextButton(
                    onClick = {
                        scope.launch {
                            dao.clearDeliveredJobs()
                            Toast.makeText(context, "已清空去重记录", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("清空去重记录")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(deliveredJobs) { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${item.jobTitle} · ${item.salary}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${item.companyName} | ${item.region}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}
