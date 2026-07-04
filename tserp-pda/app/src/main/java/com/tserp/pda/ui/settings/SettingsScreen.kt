package com.tserp.pda.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tserp.pda.data.session.SessionStore
import com.tserp.pda.scanner.ScannerManager
import com.tserp.pda.scanner.ScannerPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val sessionStore: SessionStore,
    private val scannerManager: ScannerManager,
) : ViewModel() {

    val preset: StateFlow<ScannerPreset> = sessionStore.scannerPreset
        .stateIn(viewModelScope, SharingStarted.Eagerly, ScannerPreset.DEFAULT)

    fun selectPreset(preset: ScannerPreset) {
        viewModelScope.launch {
            sessionStore.saveScannerPreset(preset)
            scannerManager.applyPreset(preset)
        }
    }
}

/** 扫描头厂商预设选择（04 文档 B3：换机型走设置页预设） */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val selected by viewModel.preset.collectAsState()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text("扫描头设置", style = MaterialTheme.typography.titleLarge)
        }
        ScannerPreset.entries.forEach { preset ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = selected == preset, onClick = { viewModel.selectPreset(preset) })
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected == preset, onClick = { viewModel.selectPreset(preset) })
                Column(Modifier.padding(start = 8.dp)) {
                    Text(preset.label, style = MaterialTheme.typography.bodyLarge)
                    preset.broadcastAction?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
        Text(
            "键盘模拟在任何预设下都同时生效（USB 扫码枪即插即用）",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}
