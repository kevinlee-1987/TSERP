package com.tserp.pda.ui.wms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.tserp.pda.data.network.ItemDetailVO
import com.tserp.pda.scanner.ScannerManager
import com.tserp.pda.ui.components.PdaScaffold
import com.tserp.pda.ui.components.ScanPrompt
import com.tserp.pda.ui.components.SectionCard
import com.tserp.pda.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class QueryViewModel @Inject constructor(
    private val scannerManager: ScannerManager,
    private val repository: InboundRepository,
) : ViewModel() {

    data class UiState(
        val detail: ItemDetailVO? = null,
        val error: String = "",
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch { scannerManager.scanResults.collect(::onScan) }
    }

    fun onScan(code: String) {
        viewModelScope.launch {
            try {
                _state.value = UiState(detail = repository.itemDetail(code))
            } catch (e: Exception) {
                _state.value = UiState(error = e.message ?: "查询失败")
            }
        }
    }
}

/** 单册查询：扫图书码 → 详情（状态/库位/流水时间线） */
@Composable
fun QueryScreen(
    onBack: () -> Unit,
    viewModel: QueryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    PdaScaffold(title = "单册查询", onBack = onBack) {
        val detail = state.detail
        if (detail == null) {
            ScanPrompt(
                title = "请扫图书码",
                hint = if (state.error.isNotEmpty()) null else "扫码查看库位/状态/流水",
            ) {
                if (state.error.isNotEmpty()) {
                    Spacer(Modifier.height(Spacing.lg))
                    Text(state.error, color = MaterialTheme.colorScheme.error)
                }
            }
        } else {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SectionCard {
                    Text(detail.title ?: detail.isbn13 ?: "-", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(Spacing.xs))
                    Text("码: ${detail.itemCode}", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "品相 ${detail.conditionGrade}   状态 ${detail.status}   库位 ${detail.locationCode ?: "未绑"}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    detail.refPrice?.let { Text("参考价 ¥$it", style = MaterialTheme.typography.bodyLarge) }
                    if (!detail.defectTags.isNullOrEmpty()) {
                        Text("缺陷: ${detail.defectTags.joinToString("/")}", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(Spacing.md))
                SectionCard(title = "库存流水") {
                    detail.logs.orEmpty().forEach { log ->
                        Text(
                            "${log.createdAt ?: ""}  ${log.action}" +
                                (log.toLocationCode?.let { " → $it" } ?: ""),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(vertical = Spacing.xs),
                        )
                    }
                    if (detail.logs.isNullOrEmpty()) {
                        Text("暂无流水", color = MaterialTheme.colorScheme.outline)
                    }
                }
                Spacer(Modifier.height(Spacing.lg))
            }
        }
    }
}
