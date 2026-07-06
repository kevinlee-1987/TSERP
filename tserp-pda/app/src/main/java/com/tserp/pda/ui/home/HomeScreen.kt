package com.tserp.pda.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

private data class MenuEntry(val title: String, val route: String? = null)

/** 工作台大按钮菜单（04 文档 B2），功能页随 T2.x/T4.x 逐个点亮 */
private val MENUS = listOf(
    MenuEntry("收书", "acquisition"),
    MenuEntry("分拣入库", "sorting"),
    MenuEntry("上架绑位", "bind"),
    MenuEntry("拣货", "pick"),
    MenuEntry("盘点"),
    MenuEntry("移库", "move"),
    MenuEntry("查询", "query"),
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

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("工作台 · $realName", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (pendingCount > 0) {
                Badge(modifier = Modifier.clickable { viewModel.syncNow() }) { Text("待同步 $pendingCount") }
            } else if (syncMessage.isNotEmpty()) {
                Text(syncMessage, style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.secondary)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "设置")
            }
            IconButton(onClick = { viewModel.logout(onLogout) }) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "退出登录")
            }
        }

        Card(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("扫码测试", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = lastScan.ifEmpty { "等待扫码…（键盘模式：直接输入+回车）" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(MENUS) { menu ->
                Button(
                    onClick = { menu.route?.let(onMenu) },
                    enabled = menu.route != null,
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                ) {
                    Text(menu.title, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
