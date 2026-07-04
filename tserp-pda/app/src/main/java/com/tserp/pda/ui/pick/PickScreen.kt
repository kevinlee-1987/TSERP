package com.tserp.pda.ui.pick

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tserp.pda.data.network.ApiService
import com.tserp.pda.data.network.BizException
import com.tserp.pda.data.network.PickTaskVO
import com.tserp.pda.data.network.WaveVO
import com.tserp.pda.data.network.unwrap
import com.tserp.pda.scanner.ScannerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

sealed class PickState {
    data class WaveList(val waves: List<WaveVO>, val loading: Boolean = false) : PickState()
    data class Picking(val task: PickTaskVO, val error: String? = null, val picked: Int = 0) : PickState()
    data class Done(val picked: Int, val lack: Int) : PickState()
}

@HiltViewModel
class PickViewModel @Inject constructor(
    private val api: ApiService,
    private val scannerManager: ScannerManager,
) : ViewModel() {

    private val _state = MutableStateFlow<PickState>(PickState.WaveList(emptyList(), loading = true))
    val state: StateFlow<PickState> = _state

    /** 错书震动信号 */
    private val _vibrate = MutableStateFlow(0L)
    val vibrate: StateFlow<Long> = _vibrate

    private var pickedCount = 0
    private var lackCount = 0
    private var waveId: Long = 0

    init {
        loadWaves()
        viewModelScope.launch {
            scannerManager.scanResults.collect { code ->
                val current = _state.value
                if (current is PickState.Picking) {
                    confirm(current.task, code)
                }
            }
        }
    }

    fun loadWaves() {
        viewModelScope.launch {
            runCatching { api.pickWaves().unwrap() ?: emptyList() }
                .onSuccess { _state.value = PickState.WaveList(it) }
                .onFailure { _state.value = PickState.WaveList(emptyList()) }
        }
    }

    fun claim(wave: WaveVO) {
        viewModelScope.launch {
            runCatching {
                api.pickClaim(wave.id).unwrap()
                waveId = wave.id
                pickedCount = 0
                lackCount = 0
                nextTask()
            }
        }
    }

    private suspend fun nextTask() {
        val task = api.pickNext(waveId).data
        _state.value = if (task == null) {
            PickState.Done(pickedCount, lackCount)
        } else {
            PickState.Picking(task, picked = pickedCount)
        }
    }

    private fun confirm(task: PickTaskVO, itemCode: String) {
        viewModelScope.launch {
            try {
                api.pickConfirm(UUID.randomUUID().toString(), task.id, itemCode).unwrap()
                pickedCount++
                nextTask()
            } catch (e: BizException) {
                // 错书红屏 + 震动
                _state.value = PickState.Picking(task, error = e.message, picked = pickedCount)
                _vibrate.value = System.currentTimeMillis()
            } catch (e: Exception) {
                _state.value = PickState.Picking(task, error = e.message ?: "核对失败", picked = pickedCount)
            }
        }
    }

    fun reportLack(task: PickTaskVO) {
        viewModelScope.launch {
            runCatching {
                api.pickLack(UUID.randomUUID().toString(), task.id)
                lackCount++
                nextTask()
            }
        }
    }
}

/** 拣货（04 文档 B2）：领波次 → 按 seq 显示"库位+书名+码后6位" → 扫码核对循环 */
@Composable
fun PickScreen(
    onBack: () -> Unit,
    viewModel: PickViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val vibrateSignal by viewModel.vibrate.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(vibrateSignal) {
        if (vibrateSignal > 0) {
            val vibrator = context.getSystemService(Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(500)
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text("拣货", style = MaterialTheme.typography.titleLarge)
        }

        when (val s = state) {
            is PickState.WaveList -> WaveListPane(s.waves, onClaim = viewModel::claim, onRefresh = viewModel::loadWaves)
            is PickState.Picking -> PickingPane(s, onLack = { viewModel.reportLack(s.task) })
            is PickState.Done -> Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("波次完成", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "已拣 ${s.picked} 册" + if (s.lack > 0) " · 缺书 ${s.lack} 册" else "",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (s.lack > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Button(onClick = { viewModel.loadWaves() }, modifier = Modifier.padding(top = 24.dp)) {
                    Text("返回波次列表")
                }
            }
        }
    }
}

@Composable
private fun WaveListPane(waves: List<WaveVO>, onClaim: (WaveVO) -> Unit, onRefresh: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("可领取波次（${waves.size}）", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onRefresh) { Text("刷新") }
        }
        LazyColumn {
            items(waves) { wave ->
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(wave.waveNo ?: "-", style = MaterialTheme.typography.titleLarge)
                            Text("共 ${wave.totalTasks ?: 0} 册", style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.outline)
                        }
                        Button(onClick = { onClaim(wave) }, modifier = Modifier.height(48.dp)) {
                            Text("领取")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickingPane(state: PickState.Picking, onLack: () -> Unit) {
    val task = state.task
    Column(Modifier.fillMaxSize()) {
        if (state.error != null) {
            Box(
                Modifier.fillMaxWidth().background(Color(0xFFC62828), RoundedCornerShape(8.dp)).padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(state.error, color = Color.White, style = MaterialTheme.typography.titleLarge)
            }
        }
        Text(
            "第 ${task.seq} 件 · 剩 ${task.remaining ?: "-"} 件",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            task.locationCode ?: "未绑位",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(task.title ?: "-", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
        Text(
            "码后6位: ${task.itemCodeSuffix ?: "-"}",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            "扫图书码核对",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(
            Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedButton(onClick = onLack, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("缺书上报", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
