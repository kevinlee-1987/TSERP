package com.tserp.pda.scanner

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * 扫描头抽象（04 文档 B3）：不同接入方式（厂商广播 / 键盘模拟）统一出 Flow<String>
 */
interface ScannerAdapter {
    fun init(ctx: Context)
    fun release()
    val scanResults: Flow<String>
}
