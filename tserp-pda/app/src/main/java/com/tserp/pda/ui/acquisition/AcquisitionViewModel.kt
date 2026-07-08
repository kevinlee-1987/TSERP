package com.tserp.pda.ui.acquisition

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tserp.pda.data.acquisition.AcqLookup
import com.tserp.pda.data.acquisition.AcquisitionRepository
import com.tserp.pda.data.network.AcqScanItem
import com.tserp.pda.data.offline.NetworkMonitor
import com.tserp.pda.data.offline.OfflineQueue
import com.tserp.pda.scanner.ScannerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

/** 收书页状态机：待机扫码 → 本地查+算价(结果) → 记 收/不收 → 回待机 */
sealed class AcqState {
    data object Idle : AcqState()
    data object Loading : AcqState()

    data class Result(
        val isbn13: String,
        /** null = 本地书库无此书（未同步/未收录），转人工判断 */
        val lookup: AcqLookup?,
        val selectedGrade: String,
        /** 「收」时的实际收购价（默认建议价，可现场改） */
        val actualPrice: String,
        val submitting: Boolean = false,
    ) : AcqState()
}

@HiltViewModel
class AcquisitionViewModel @Inject constructor(
    private val scannerManager: ScannerManager,
    private val repository: AcquisitionRepository,
    private val networkMonitor: NetworkMonitor,
    offlineQueue: OfflineQueue,
) : ViewModel() {

    private companion object {
        const val DEFAULT_GRADE = "P9"
    }

    private val _state = MutableStateFlow<AcqState>(AcqState.Idle)
    val state: StateFlow<AcqState> = _state

    private val _lastResult = MutableStateFlow("")
    val lastResult: StateFlow<String> = _lastResult

    private val _error = MutableStateFlow("")
    val error: StateFlow<String> = _error

    private val _syncMessage = MutableStateFlow("")
    val syncMessage: StateFlow<String> = _syncMessage

    private val _localCount = MutableStateFlow(0)
    val localCount: StateFlow<Int> = _localCount

    private val _vibrate = MutableStateFlow(0L)
    val vibrate: StateFlow<Long> = _vibrate

    val pendingCount: StateFlow<Int> = offlineQueue.pendingCount
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    init {
        viewModelScope.launch { _localCount.value = repository.localCount() }
        viewModelScope.launch {
            scannerManager.scanResults.collect { code ->
                if (_state.value is AcqState.Idle) onScan(code)
            }
        }
    }

    fun onScan(rawCode: String) {
        val isbn = rawCode.trim()
        if (isbn.isEmpty()) return
        _error.value = ""
        _state.value = AcqState.Loading
        viewModelScope.launch {
            val lookup = runCatching { repository.lookup(isbn, DEFAULT_GRADE) }.getOrNull()
            _state.value = AcqState.Result(
                isbn13 = isbn,
                lookup = lookup,
                selectedGrade = DEFAULT_GRADE,
                actualPrice = lookup?.verdict?.buyPrice?.toString().orEmpty(),
            )
            val s = lookup?.verdict?.suggestion
            if (s == "RARE" || s == "REJECT") _vibrate.value = System.currentTimeMillis()
        }
    }

    fun selectGrade(grade: String) {
        val cur = _state.value as? AcqState.Result ?: return
        viewModelScope.launch {
            val lookup = runCatching { repository.lookup(cur.isbn13, grade) }.getOrNull()
            _state.value = cur.copy(
                lookup = lookup,
                selectedGrade = grade,
                actualPrice = lookup?.verdict?.buyPrice?.toString().orEmpty(),
            )
        }
    }

    fun updateActualPrice(v: String) {
        val cur = _state.value as? AcqState.Result ?: return
        _state.value = cur.copy(actualPrice = v)
    }

    /** decision = TAKEN(收) / SKIPPED(不收) */
    fun record(decision: String) {
        val cur = _state.value as? AcqState.Result ?: return
        _state.value = cur.copy(submitting = true)
        viewModelScope.launch {
            val v = cur.lookup?.verdict
            val actual = if (decision == "TAKEN") cur.actualPrice.toDoubleOrNull() else null
            val item = AcqScanItem(
                requestId = UUID.randomUUID().toString(),
                isbn13 = cur.isbn13,
                grade = cur.selectedGrade,
                suggestion = v?.suggestion,
                suggestBuyPrice = v?.buyPrice,
                actualBuyPrice = actual,
                decision = decision,
                refPrice = v?.refPrice,
                medianPrice = cur.lookup?.row?.medianPrice,
                device = Build.MODEL,
                scannedAt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()),
            )
            runCatching { repository.record(item) }
            val title = cur.lookup?.row?.title ?: cur.isbn13
            _lastResult.value = if (decision == "TAKEN") {
                "$title · 已收 ¥${actual ?: v?.buyPrice ?: "-"}"
            } else {
                "$title · 不收"
            }
            _state.value = AcqState.Idle
            // 在线则立即上传台账（不必等网络状态变化）；离线自动留队列，恢复时重放
            launch { runCatching { networkMonitor.syncNow() } }
        }
    }

    fun cancel() {
        _state.value = AcqState.Idle
    }

    /** 进收书页自动增量同步：仅在线触发，离线/失败静默（不弹「同步失败」），只刷新本地书量 */
    fun autoSync() {
        if (!networkMonitor.online.value) return
        viewModelScope.launch {
            runCatching { repository.sync() }
                .onSuccess { _localCount.value = repository.localCount() }
        }
    }

    /** 同步书库（增量拉 /index + /rules，需联网） */
    fun syncLibrary() {
        viewModelScope.launch {
            _syncMessage.value = "同步中…"
            val r = runCatching { repository.sync() }
            _syncMessage.value = r.fold(
                onSuccess = { "书库 ${it.total} 本（本次新增 ${it.pulled}）" },
                onFailure = { "同步失败(需联网): ${it.message}" },
            )
            _localCount.value = repository.localCount()
        }
    }
}
