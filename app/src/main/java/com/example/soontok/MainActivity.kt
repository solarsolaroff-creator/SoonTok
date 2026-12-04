package com.example.soontok

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.soontok.ui.navigation.AppDestination
import com.example.soontok.ui.screens.DiscoverScreen
import com.example.soontok.ui.screens.HomeScreen
import com.example.soontok.ui.screens.InboxScreen
import com.example.soontok.ui.screens.ProfileScreen
import com.example.soontok.ui.screens.SettingsScreen
import com.example.soontok.ui.screens.SettingsDetailScreen
import com.example.soontok.ui.screens.settingsDetailItems
import com.example.soontok.ui.screens.RegionScreen
import com.example.soontok.ui.screens.AuthScreen
import com.example.soontok.ui.screens.CreateScreen
import com.example.soontok.ui.screens.TikTokWebLoginScreen
import com.example.soontok.ui.screens.StyleScreen
import com.example.soontok.data.AuthRepository
import com.example.soontok.data.ModSettings
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.example.soontok.data.UpdateChecker
import com.example.soontok.BuildConfig
import com.example.soontok.ui.theme.SoonTokTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ModSettings.init(applicationContext)
        AuthRepository.init(applicationContext)
        handleTikTokIntent(intent)
        enableEdgeToEdge()
        setContent {
            SoonTokTheme {
                SoonTokApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTikTokIntent(intent)
    }

    private fun handleTikTokIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "soontok" && data.host == "auth") {
            val code = data.getQueryParameter("code")
            if (!code.isNullOrBlank()) {
                AuthRepository.pendingTikTokCode.value = code
            }
        }
    }
}

@Composable
fun SoonTokApp() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val context = LocalContext.current
    var updateInfo by remember { mutableStateOf<UpdateChecker.UpdateInfo?>(null) }

    LaunchedEffect(Unit) {
        updateInfo = UpdateChecker.check(BuildConfig.VERSION_NAME)
    }

    if (updateInfo != null) {
        val info = updateInfo!!
        AlertDialog(
            onDismissRequest = { updateInfo = null },
            title = { Text("Доступно обновление") },
            text = { Text("Новая версия ${info.versionName} доступна.\n\n${info.notes.take(200)}") },
            confirmButton = { TextButton(onClick = { UpdateChecker.openUpdate(context, info.apkUrl); updateInfo = null }) { Text("Обновить") } },
            dismissButton = { TextButton(onClick = { updateInfo = null }) { Text("Позже") } }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                AppDestination.entries.forEach { destination ->
                    val selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                contentDescription = destination.label
                            )
                        },
                        label = { Text(destination.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AppDestination.Home.route) { HomeScreen() }
            composable(AppDestination.Discover.route) { DiscoverScreen() }
            composable(AppDestination.Create.route) { CreateScreen() }
            composable(AppDestination.Inbox.route) { InboxScreen() }
            composable(AppDestination.Profile.route) { ProfileScreen(onOpenSettings = { navController.navigate("settings") }, onOpenAuth = { navController.navigate("auth") }) }
            composable("settings") { SettingsScreen(onBack = { navController.popBackStack() }, onOpenAuth = { navController.navigate("auth") }, onOpenDetail = { key -> navController.navigate("settings/$key") }, onOpenRegion = { navController.navigate("region") }, onOpenStyle = { navController.navigate("style") }) }
            composable("region") { RegionScreen(onBack = { navController.popBackStack() }) }
            composable("style") { StyleScreen(onBack = { navController.popBackStack() }) }
            composable("settings/{key}") { backStackEntry ->
                val key = backStackEntry.arguments?.getString("key") ?: ""
                val (title, items) = settingsDetailItems(key)
                SettingsDetailScreen(title = title, items = items, onBack = { navController.popBackStack() })
            }
            composable("auth") { AuthScreen(onAuthed = { navController.popBackStack() }, onBack = { navController.popBackStack() }, onOpenTikTokWebLogin = { navController.navigate("tiktok_web_login") }) }
            composable("tiktok_web_login") { TikTokWebLoginScreen(onDone = { navController.popBackStack() }, onBack = { navController.popBackStack() }) }
        }
    }
}

