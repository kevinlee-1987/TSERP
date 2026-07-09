package com.tserp.pda.scanner

import android.content.Context
import android.os.SystemClock
import android.view.KeyEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 扫码统一入口：按预设启用广播适配器，键盘模拟兜底始终生效；
 * 页面只需 collect [scanResults]，无需关心接入方式。
 */
@Singleton
class ScannerManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _scanResults = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val scanResults: SharedFlow<String> = _scanResults

    private val keyboardAdapter = KeyboardWedgeAdapter()
    private var broadcastAdapter: BroadcastScannerAdapter? = null
    private var forwardJobs = mutableListOf<Job>()

    // 去抖：同一码在窗口内只认一次。商米广播+键盘模拟可能对一次扫码双发，
    // 屏幕扫更易触发；不去抖会让两步流程(绑位/移库)被一次扫码填满。
    // 两条 collect 均跑在 Main.immediate 单线程，读写这两个字段无并发问题。
    private var lastCode: String? = null
    private var lastAt: Long = 0L

    private suspend fun emitDeduped(code: String) {
        val now = SystemClock.elapsedRealtime()
        if (code == lastCode && now - lastAt < DEDUPE_WINDOW_MS) return
        lastCode = code
        lastAt = now
        _scanResults.emit(code)
    }

    init {
        applyPreset(ScannerPreset.DEFAULT)
    }

    /** 切换厂商预设（设置页调用） */
    fun applyPreset(preset: ScannerPreset) {
        forwardJobs.forEach { it.cancel() }
        forwardJobs.clear()
        broadcastAdapter?.release()
        broadcastAdapter = null

        if (preset.broadcastAction != null) {
            broadcastAdapter = BroadcastScannerAdapter(preset).also { adapter ->
                adapter.init(context)
                forwardJobs += scope.launch { adapter.scanResults.collect { emitDeduped(it) } }
            }
        }
        keyboardAdapter.init(context)
        forwardJobs += scope.launch { keyboardAdapter.scanResults.collect { emitDeduped(it) } }
    }

    /** MainActivity.dispatchKeyEvent 转发入口 */
    fun onKeyEvent(event: KeyEvent): Boolean = keyboardAdapter.onKeyEvent(event)

    private companion object {
        const val DEDUPE_WINDOW_MS = 700L
    }
}
