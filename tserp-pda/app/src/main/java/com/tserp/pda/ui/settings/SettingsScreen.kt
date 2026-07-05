package com.tserp.pda.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tserp.pda.data.session.SessionStore
import com.tserp.pda.scanner.ScannerManager
import com.tserp.pda.scanner.ScannerPreset
import com.tserp.pda.ui.components.PdaScaffold
import com.tserp.pda.ui.components.SectionCard
import com.tserp.pda.ui.theme.Spacing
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

    PdaScaffold(title = "扫描头设置", onBack = onBack) {
        SectionCard(title = "扫描头预设") {
            ScannerPreset.entries.forEach { preset ->
                Row(preset, selected, onSelect = { viewModel.selectPreset(preset) })
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        Text(
            "键盘模拟在任何预设下都同时生效（USB 扫码枪即插即用）",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun Row(
    preset: ScannerPreset,
    selected: ScannerPreset,
    onSelect: () -> Unit,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected == preset, onClick = onSelect)
            .padding(vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected == preset, onClick = onSelect)
        Column(Modifier.padding(start = Spacing.sm)) {
            Text(preset.label, style = MaterialTheme.typography.bodyLarge)
            preset.broadcastAction?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}
