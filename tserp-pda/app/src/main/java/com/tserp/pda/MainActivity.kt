package com.tserp.pda

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tserp.pda.data.session.SessionStore
import com.tserp.pda.scanner.ScannerManager
import com.tserp.pda.scanner.ScannerPreset
import com.tserp.pda.ui.home.HomeScreen
import com.tserp.pda.ui.login.LoginScreen
import com.tserp.pda.ui.settings.SettingsScreen
import com.tserp.pda.ui.theme.TserpPdaTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import javax.inject.Inject

/**
 * 单 Activity + Compose 导航（04 文档 B1）。
 * dispatchKeyEvent 统一喂给 ScannerManager 实现键盘模拟扫码兜底。
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var scannerManager: ScannerManager

    @Inject
    lateinit var sessionStore: SessionStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 恢复持久化的扫描头预设
        lifecycleScope.launch {
            scannerManager.applyPreset(sessionStore.scannerPreset.first())
        }

        setContent {
            TserpPdaTheme {
                val navController = rememberNavController()
                val token by sessionStore.token.collectAsState(initial = null)

                // token 读取完成前不渲染导航，避免登录态闪跳
                when (token) {
                    null -> Unit
                    else -> {
                        // token 被清空（401 兜底或主动登出）→ 无论当前在哪一屏，强制回登录页
                        LaunchedEffect(token) {
                            if (token!!.isEmpty() &&
                                navController.currentDestination?.route.let { it != null && it != "login" }
                            ) {
                                navController.navigate("login") { popUpTo(0) { inclusive = true } }
                            }
                        }
                        NavHost(
                            navController = navController,
                            startDestination = if (token!!.isEmpty()) "login" else "home",
                        ) {
                        composable("login") {
                            LoginScreen(onLoggedIn = {
                                navController.navigate("home") { popUpTo("login") { inclusive = true } }
                            })
                        }
                        composable("home") {
                            HomeScreen(
                                onLogout = {
                                    navController.navigate("login") { popUpTo("home") { inclusive = true } }
                                },
                                onSettings = { navController.navigate("settings") },
                                onMenu = { route -> navController.navigate(route) },
                            )
                        }
                        composable("settings") {
                            SettingsScreen(onBack = { navController.popBackStack() })
                        }
                        composable("sorting") {
                            com.tserp.pda.ui.sorting.SortingScreen(onBack = { navController.popBackStack() })
                        }
                        composable("acquisition") {
                            com.tserp.pda.ui.acquisition.AcquisitionScreen(onBack = { navController.popBackStack() })
                        }
                        composable("bind") {
                            com.tserp.pda.ui.bind.BindScreen(onBack = { navController.popBackStack() })
                        }
                        composable("photo") {
                            com.tserp.pda.ui.photo.PhotoScreen(onBack = { navController.popBackStack() })
                        }
                        composable("pick") {
                            com.tserp.pda.ui.pick.PickScreen(onBack = { navController.popBackStack() })
                        }
                        composable("move") {
                            com.tserp.pda.ui.wms.MoveScreen(onBack = { navController.popBackStack() })
                        }
                        composable("query") {
                            com.tserp.pda.ui.wms.QueryScreen(onBack = { navController.popBackStack() })
                        }
                        }
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (scannerManager.onKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }
}
