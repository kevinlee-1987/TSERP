package com.tserp.pda.ui.wms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tserp.pda.data.inbound.InboundRepository
import com.tserp.pda.data.network.ItemDetailVO
import com.tserp.pda.scanner.ScannerManager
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

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text("单册查询", style = MaterialTheme.typography.titleLarge)
        }

        val detail = state.detail
        if (detail == null) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                Text("请扫图书码", style = MaterialTheme.typography.headlineMedium)
                if (state.error.isNotEmpty()) {
                    Text(
                        state.error,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        } else {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(detail.title ?: detail.isbn13 ?: "-", style = MaterialTheme.typography.titleLarge)
                        Text("码: ${detail.itemCode}", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "品相: ${detail.conditionGrade}  状态: ${detail.status}  库位: ${detail.locationCode ?: "未绑"}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        detail.refPrice?.let { Text("参考价 ¥$it", style = MaterialTheme.typography.bodyLarge) }
                        if (!detail.defectTags.isNullOrEmpty()) {
                            Text("缺陷: ${detail.defectTags.joinToString("/")}", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Text("流水", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 6.dp))
                detail.logs?.forEach { log ->
                    Text(
                        "${log.createdAt ?: ""}  ${log.action}" +
                            (log.toLocationCode?.let { " → $it" } ?: ""),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }
    }
}
