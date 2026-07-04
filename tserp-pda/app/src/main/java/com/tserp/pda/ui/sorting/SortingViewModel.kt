package com.tserp.pda.ui.sorting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tserp.pda.data.inbound.CodePool
import com.tserp.pda.data.inbound.InboundRepository
import com.tserp.pda.data.network.BizException
import com.tserp.pda.data.network.ScanVO
import com.tserp.pda.data.offline.OfflineQueue
import com.tserp.pda.printer.PrinterManager
import com.tserp.pda.scanner.ScannerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/** 分拣缺陷标签（PRD F1.4） */
val DEFECT_TAGS = listOf("笔记", "划线", "水渍", "破损", "缺页", "盖章", "书脊损伤")

/** 分拣页状态机：待机 → 结果(选品相/缺陷) → 提交 → 回待机 */
sealed class SortingState {
    data object Idle : SortingState()
    data object Loading : SortingState()

    data class Result(
        val isbn13: String,
        val scan: ScanVO?,
        /** true=离线盲收（无书目/价格数据） */
        val offline: Boolean,
        val selectedGrade: String? = null,
        val defects: Set<String> = emptySet(),
        val submitting: Boolean = false,
    ) : SortingState()
}

@HiltViewModel
class SortingViewModel @Inject constructor(
    private val scannerManager: ScannerManager,
    private val repository: InboundRepository,
    private val printer: PrinterManager,
    private val codePool: CodePool,
    offlineQueue: OfflineQueue,
) : ViewModel() {

    private val _state = MutableStateFlow<SortingState>(SortingState.Idle)
    val state: StateFlow<SortingState> = _state

    /** 待机页显示的上一册结果，如 "TS26.. 已打印" */
    private val _lastResult = MutableStateFlow("")
    val lastResult: StateFlow<String> = _lastResult

    private val _error = MutableStateFlow("")
    val error: StateFlow<String> = _error

    /** 建议横幅触发震动的信号（RARE/REJECT） */
    private val _vibrate = MutableStateFlow(0L)
    val vibrate: StateFlow<Long> = _vibrate

    val pendingCount: StateFlow<Int> = offlineQueue.pendingCount
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    init {
        viewModelScope.launch { codePool.refillIfNeeded() }
        viewModelScope.launch {
            scannerManager.scanResults.collect { code ->
                if (_state.value is SortingState.Idle) {
                    onScan(code)
                }
            }
        }
    }

    fun onScan(rawCode: String) {
        val code = rawCode.trim()
        if (code.isEmpty()) return
        _error.value = ""
        _state.value = SortingState.Loading
        viewModelScope.launch {
            try {
                val scan = repository.scan(code)
                _state.value = SortingState.Result(
                    isbn13 = scan?.catalog?.isbn13 ?: code,
                    scan = scan,
                    offline = false,
                )
                if (scan?.suggestion == "RARE" || scan?.suggestion == "REJECT") {
                    _vibrate.value = System.currentTimeMillis()
                }
            } catch (e: IOException) {
                // 离线盲收模式：无书目价格，仅记 ISBN+品相
                _state.value = SortingState.Result(isbn13 = code, scan = null, offline = true)
            } catch (e: BizException) {
                _error.value = e.message ?: "扫码失败"
                _state.value = SortingState.Idle
            } catch (e: Exception) {
                _error.value = "扫码失败: ${e.message}"
                _state.value = SortingState.Idle
            }
        }
    }

    fun selectGrade(grade: String) {
        val current = _state.value as? SortingState.Result ?: return
        _state.value = current.copy(selectedGrade = grade)
    }

    fun toggleDefect(tag: String) {
        val current = _state.value as? SortingState.Result ?: return
        val defects = current.defects.toMutableSet().apply { if (!add(tag)) remove(tag) }
        _state.value = current.copy(defects = defects)
    }

    fun confirm() {
        val current = _state.value as? SortingState.Result ?: return
        val grade = current.selectedGrade ?: return
        _state.value = current.copy(submitting = true)
        viewModelScope.launch {
            try {
                when (val outcome =
                    repository.inbound(current.isbn13, grade, current.defects.toList(), null)) {
                    is InboundRepository.InboundOutcome.Online -> {
                        outcome.vo.printPayload?.let(printer::print)
                        _lastResult.value = "${outcome.vo.itemCode} 已打印"
                    }

                    is InboundRepository.InboundOutcome.Offline -> {
                        printer.print(localCpcl(outcome.itemCode, grade))
                        _lastResult.value = "${outcome.itemCode} 已打印(离线待同步)"
                    }
                }
                _state.value = SortingState.Idle
            } catch (e: Exception) {
                _error.value = e.message ?: "入库失败"
                _state.value = current.copy(submitting = false)
            }
        }
    }

    fun cancel() {
        _state.value = SortingState.Idle
    }

    /** 离线盲收本地简版标签（服务端 CPCL 拿不到时用） */
    private fun localCpcl(itemCode: String, grade: String): String =
        "! 0 200 200 240 1\r\nPAGE-WIDTH 320\r\n" +
            "TEXT 4 0 8 8 $grade\r\n" +
            "BARCODE 128 1 1 80 8 60 $itemCode\r\n" +
            "TEXT 7 0 8 160 $itemCode\r\nFORM\r\nPRINT\r\n"
}
