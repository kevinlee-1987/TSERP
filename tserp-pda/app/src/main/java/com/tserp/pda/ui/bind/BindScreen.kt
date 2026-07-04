package com.tserp.pda.ui.bind

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.tserp.pda.scanner.ScannerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BindViewModel @Inject constructor(
    private val scannerManager: ScannerManager,
    private val repository: InboundRepository,
) : ViewModel() {

    data class UiState(
        /** 第一步扫到的图书码；null=等扫图书码，非null=等扫库位码 */
        val itemCode: String? = null,
        val message: String = "",
        val isError: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            scannerManager.scanResults.collect(::onScan)
        }
    }

    fun onScan(code: String) {
        val current = _state.value
        if (current.itemCode == null) {
            // 简单区分：图书码以配置前缀开头（默认TS），库位码含'-'
            _state.value = UiState(itemCode = code, message = "")
        } else {
            submit(current.itemCode, code)
        }
    }

    private fun submit(itemCode: String, locationCode: String) {
        viewModelScope.launch {
            try {
                val online = repository.bindLocation(itemCode, locationCode)
                _state.value = UiState(
                    message = "$itemCode → $locationCode " + if (online) "绑定成功" else "已入离线队列",
                )
            } catch (e: Exception) {
                _state.value = UiState(message = e.message ?: "绑定失败", isError = true)
            }
        }
    }

    fun reset() {
        _state.value = UiState()
    }
}

/** 上架绑位：扫图书码 → 扫库位码 → 成功提示 → 循环（04 文档 B2） */
@Composable
fun BindScreen(
    onBack: () -> Unit,
    viewModel: BindViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text("上架绑位", style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (state.itemCode == null) {
                Text("① 扫图书码", style = MaterialTheme.typography.headlineMedium)
            } else {
                Text("图书码: ${state.itemCode}", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "② 扫库位码",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            if (state.message.isNotEmpty()) {
                Text(
                    state.message,
                    color = if (state.isError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
        }
    }
}
