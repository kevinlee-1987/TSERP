package com.tserp.pda.scanner

import android.content.Context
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
                forwardJobs += scope.launch { adapter.scanResults.collect(_scanResults::emit) }
            }
        }
        keyboardAdapter.init(context)
        forwardJobs += scope.launch { keyboardAdapter.scanResults.collect(_scanResults::emit) }
    }

    /** MainActivity.dispatchKeyEvent 转发入口 */
    fun onKeyEvent(event: KeyEvent): Boolean = keyboardAdapter.onKeyEvent(event)
}
