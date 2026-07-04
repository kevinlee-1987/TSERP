package com.tserp.pda.scanner

import android.content.Context
import android.view.KeyEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * 键盘模拟兜底：扫码枪按键盘输入逐字符打入，回车作为一帧结束。
 * 由 MainActivity.dispatchKeyEvent 喂入按键事件。
 *
 * 与人工打字的区分（否则登录表单等输入会污染扫码缓冲）：
 * 扫码枪为爆发式输入，按键间隔远小于 [BURST_INTERVAL_MS]；
 * 超过该间隔即重置缓冲，且完整码长必须 ≥ [MIN_CODE_LENGTH] 才发射。
 */
class KeyboardWedgeAdapter : ScannerAdapter {

    companion object {
        private const val BURST_INTERVAL_MS = 300L
        private const val MIN_CODE_LENGTH = 4
    }

    private val results = MutableSharedFlow<String>(extraBufferCapacity = 16)
    override val scanResults: Flow<String> = results

    private val buffer = StringBuilder()
    private var lastKeyAt = 0L

    /** @return true 表示事件已被扫码流消费 */
    fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val now = System.currentTimeMillis()
        val isBurst = now - lastKeyAt <= BURST_INTERVAL_MS
        lastKeyAt = now

        if (event.keyCode == KeyEvent.KEYCODE_ENTER) {
            val code = buffer.toString().trim()
            buffer.clear()
            if (isBurst && code.length >= MIN_CODE_LENGTH) {
                results.tryEmit(code)
                return true
            }
            return false
        }
        val ch = event.unicodeChar
        if (ch != 0) {
            if (!isBurst) buffer.clear()
            buffer.append(ch.toChar())
        }
        return false
    }

    override fun init(ctx: Context) = Unit

    override fun release() {
        buffer.clear()
    }
}
