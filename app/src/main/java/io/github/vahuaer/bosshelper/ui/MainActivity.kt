package io.github.vahuaer.bosshelper.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.service.KeepAliveService
import io.github.vahuaer.bosshelper.ui.screens.AboutScreen
import io.github.vahuaer.bosshelper.ui.screens.BlacklistScreen
import io.github.vahuaer.bosshelper.ui.screens.DashboardScreen
import io.github.vahuaer.bosshelper.ui.screens.FilterConfigScreen
import io.github.vahuaer.bosshelper.ui.screens.ResumeScreen
import io.github.vahuaer.bosshelper.ui.theme.BossAutoTheme
import io.github.vahuaer.bosshelper.update.UpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Scaffold

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (ConfigRepository.isAutoEnabled(this)) {
            KeepAliveService.start(this)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                1001
            )
        }

        val dao = BossApplication.getInstance().database.bossDao()

        setContent {
            BossAutoTheme {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route ?: "dashboard"
                val routes = remember { listOf("dashboard", "config", "resume", "blacklist", "about") }
                val selectedTab = routes.indexOf(currentRoute).coerceAtLeast(0)
                val navItems = remember {
                    listOf(
                        NavigationItem("仪表盘", Icons.Rounded.Dashboard),
                        NavigationItem("配置", Icons.Rounded.Tune),
                        NavigationItem("简历", Icons.Rounded.Description),
                        NavigationItem("黑名单", Icons.Rounded.Block),
                        NavigationItem("关于", Icons.Rounded.Info)
                    )
                }

                val stats by dao.getStats().collectAsState(initial = null)
                val logs by dao.getLogs().collectAsState(initial = emptyList())
                val deliveryRecords by dao.getDeliveryRecords().collectAsState(initial = emptyList())

                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                var updateInfo by remember { mutableStateOf(UpdateChecker.cached(context)) }
                var checkingUpdate by remember { mutableStateOf(false) }
                var updateError by remember { mutableStateOf<String?>(null) }

                fun runUpdateCheck(force: Boolean) {
                    if (checkingUpdate) return
                    if (!force && !UpdateChecker.shouldAutoCheck(context)) return
                    checkingUpdate = true
                    updateError = null
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { UpdateChecker.checkNow(context) }
                        result.onSuccess { updateInfo = it }
                            .onFailure { updateError = it.message ?: "检查更新失败" }
                        checkingUpdate = false
                    }
                }

                fun openUpdateUrl(url: String) {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (t: Throwable) {
                        Toast.makeText(context, "无法打开链接：${url.take(60)}", Toast.LENGTH_SHORT).show()
                    }
                }

                LaunchedEffect(Unit) {
                    val cached = UpdateChecker.cached(context)
                    if (cached != null) updateInfo = cached
                    runUpdateCheck(force = false)
                }

                Scaffold(
                    bottomBar = {
                        NavigationBar(
                            items = navItems,
                            selected = selectedTab,
                            onClick = { index ->
                                navController.navigate(routes[index]) {
                                    // 底部导航只保留「仪表盘 + 当前二级页」两层，
                                    // 返回手势/返回键先退出二级页回到仪表盘，不再回到上一个操作页。
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "dashboard",
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable("dashboard") {
                            DashboardScreen(
                                stats, logs, deliveryRecords,
                                updateInfo = updateInfo,
                                checkingUpdate = checkingUpdate,
                                updateError = updateError,
                                onCheckUpdate = { runUpdateCheck(true) },
                                onOpenUpdate = { openUpdateUrl(it) }
                            )
                        }
                        composable("config") { FilterConfigScreen() }
                        composable("resume") { ResumeScreen() }
                        composable("blacklist") { BlacklistScreen() }
                        composable("about") {
                            AboutScreen(
                                updateInfo = updateInfo,
                                checkingUpdate = checkingUpdate,
                                updateError = updateError,
                                onCheckUpdate = { runUpdateCheck(true) },
                                onOpenUpdate = { openUpdateUrl(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
