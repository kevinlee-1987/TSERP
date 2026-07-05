package com.tserp.pda.ui.wms

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tserp.pda.data.inbound.InboundRepository
import com.tserp.pda.scanner.ScannerManager
import com.tserp.pda.ui.components.PdaScaffold
import com.tserp.pda.ui.components.ScanPrompt
import com.tserp.pda.ui.components.SectionCard
import com.tserp.pda.ui.components.StatusBanner
import com.tserp.pda.ui.theme.Spacing
import com.tserp.pda.ui.theme.StatusLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MoveViewModel @Inject constructor(
    private val scannerManager: ScannerManager,
    private val repository: InboundRepository,
) : ViewModel() {

    data class UiState(
        val itemCode: String? = null,
        val message: String = "",
        val isError: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch { scannerManager.scanResults.collect(::onScan) }
    }

    fun onScan(code: String) {
        val current = _state.value
        if (current.itemCode == null) {
            _state.value = UiState(itemCode = code)
        } else {
            viewModelScope.launch {
                try {
                    val online = repository.move(current.itemCode, code)
                    _state.value = UiState(
                        message = "${current.itemCode} → $code " + if (online) "移库成功" else "已入离线队列",
                    )
                } catch (e: Exception) {
                    _state.value = UiState(message = e.message ?: "移库失败", isError = true)
                }
            }
        }
    }
}

/** 移库：扫图书码 → 扫新库位码 → 循环 */
@Composable
fun MoveScreen(
    onBack: () -> Unit,
    viewModel: MoveViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    PdaScaffold(title = "移库", onBack = onBack) {
        if (state.message.isNotEmpty()) {
            StatusBanner(
                state.message,
                if (state.isError) StatusLevel.DANGER else StatusLevel.SUCCESS,
            )
            Spacer(Modifier.height(Spacing.lg))
        }
        if (state.itemCode == null) {
            ScanPrompt(title = "① 扫图书码", hint = "扫待移库的图书码")
        } else {
            SectionCard(title = "① 图书码") {
                Text(state.itemCode!!, style = MaterialTheme.typography.headlineMedium)
            }
            Spacer(Modifier.height(Spacing.md))
            ScanPrompt(title = "② 扫目标库位码", hint = "扫新货架库位码")
        }
    }
}
