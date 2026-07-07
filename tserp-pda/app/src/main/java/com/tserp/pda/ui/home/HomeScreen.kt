package com.tserp.pda.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import com.tserp.pda.ui.components.MenuTile
import com.tserp.pda.ui.components.PdaScaffold
import com.tserp.pda.ui.components.SectionCard
import com.tserp.pda.ui.components.StatusPill
import com.tserp.pda.ui.theme.Spacing
import com.tserp.pda.ui.theme.StatusLevel

private data class MenuEntry(val title: String, val icon: ImageVector, val route: String? = null)

/** 工作台大按钮菜单（04 文档 B2），功能页随 T2.x/T4.x 逐个点亮 */
private val MENUS = listOf(
    MenuEntry("收书", Icons.Filled.AddShoppingCart, "acquisition"),
    MenuEntry("分拣入库", Icons.Filled.MoveToInbox, "sorting"),
    MenuEntry("上架绑位", Icons.Filled.Place, "bind"),
    MenuEntry("实拍上传", Icons.Filled.PhotoCamera, "photo"),
    MenuEntry("拣货", Icons.Filled.ShoppingCart, "pick"),
    MenuEntry("盘点", Icons.Filled.FactCheck),
    MenuEntry("移库", Icons.Filled.SwapHoriz, "move"),
    MenuEntry("查询", Icons.Filled.Search, "query"),
)

@Composable
fun HomeScreen(
    onLogout: () -> Unit,
    onSettings: () -> Unit,
    onMenu: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val realName by viewModel.realName.collectAsState()
    val lastScan by viewModel.lastScan.collectAsState()
    val pendingCount by viewModel.pendingCount.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()

    PdaScaffold(
        title = "工作台 · $realName",
        actions = {
            if (pendingCount > 0) {
                StatusPill(
                    "待同步 $pendingCount",
                    StatusLevel.WARNING,
                    modifier = Modifier.padding(end = Spacing.sm),
                    onClick = { viewModel.syncNow() },
                )
            } else if (syncMessage.isNotEmpty()) {
                StatusPill(syncMessage, StatusLevel.SUCCESS, modifier = Modifier.padding(end = Spacing.sm))
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "设置")
            }
            IconButton(onClick = { viewModel.logout(onLogout) }) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "退出登录")
            }
        },
    ) {
        SectionCard(
            modifier = Modifier.padding(bottom = Spacing.lg),
            title = "扫码测试",
        ) {
            Text(
                text = lastScan.ifEmpty { "等待扫码…（键盘模式：直接输入+回车）" },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(MENUS) { menu ->
                MenuTile(
                    title = menu.title,
                    icon = menu.icon,
                    enabled = menu.route != null,
                    onClick = { menu.route?.let(onMenu) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
