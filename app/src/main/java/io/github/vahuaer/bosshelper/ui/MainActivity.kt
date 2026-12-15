package io.github.vahuaer.bosshelper.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import io.github.vahuaer.bosshelper.BossApplication
import io.github.vahuaer.bosshelper.data.ConfigRepository
import io.github.vahuaer.bosshelper.service.KeepAliveService
import io.github.vahuaer.bosshelper.ui.screens.AboutScreen
import io.github.vahuaer.bosshelper.ui.screens.BlacklistScreen
import io.github.vahuaer.bosshelper.ui.screens.DashboardScreen
import io.github.vahuaer.bosshelper.ui.screens.FilterConfigScreen
import io.github.vahuaer.bosshelper.ui.screens.ResumeScreen
import io.github.vahuaer.bosshelper.ui.theme.BossAutoTheme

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

                val stats by dao.getStats().collectAsState(initial = null)
                val logs by dao.getLogs().collectAsState(initial = emptyList())
                val deliveryRecords by dao.getDeliveryRecords().collectAsState(initial = emptyList())

                Scaffold(
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ) {
                            NavigationBarItem(
                                icon = { Icon(Icons.Default.Home, contentDescription = "仪表盘") },
                                label = { Text("仪表盘") },
                                selected = currentRoute == "dashboard",
                                onClick = {
                                    navController.navigate("dashboard") {
                                        launchSingleTop = true
                                    }
                                }
                            )
                            NavigationBarItem(
                                icon = { Icon(Icons.Default.Settings, contentDescription = "过滤配置") },
                                label = { Text("配置") },
                                selected = currentRoute == "config",
                                onClick = {
                                    navController.navigate("config") {
                                        launchSingleTop = true
                                    }
                                }
                            )
                            NavigationBarItem(
                                icon = { Icon(Icons.Default.Person, contentDescription = "简历") },
                                label = { Text("简历") },
                                selected = currentRoute == "resume",
                                onClick = {
                                    navController.navigate("resume") {
                                        launchSingleTop = true
                                    }
                                }
                            )
                            NavigationBarItem(
                                icon = { Icon(Icons.Default.List, contentDescription = "黑名单与去重") },
                                label = { Text("黑名单") },
                                selected = currentRoute == "blacklist",
                                onClick = {
                                    navController.navigate("blacklist") {
                                        launchSingleTop = true
                                    }
                                }
                            )
                            NavigationBarItem(
                                icon = { Icon(Icons.Default.Info, contentDescription = "关于") },
                                label = { Text("关于") },
                                selected = currentRoute == "about",
                                onClick = {
                                    navController.navigate("about") {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "dashboard",
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable("dashboard") { DashboardScreen(stats, logs, deliveryRecords) }
                        composable("config") { FilterConfigScreen() }
                        composable("resume") { ResumeScreen() }
                        composable("blacklist") { BlacklistScreen() }
                        composable("about") { AboutScreen() }
                    }
                }
            }
        }
    }
}
