package com.tserp.pda.printer

import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 条码打印抽象。真机接汉印 HPRT 蓝牙 SDK（CPCL 指令直发）；
 * 当前为日志桩实现，便于模拟器验证流程。
 */
interface Printer {
    /** @return 是否成功送出打印 */
    fun print(cpclPayload: String): Boolean
}

@Singleton
class PrinterManager @Inject constructor() : Printer {

    override fun print(cpclPayload: String): Boolean {
        // TODO(真机): 接入汉印 A300 SDK, Bluetooth SPP 发送 CPCL
        Log.i("PrinterManager", "CPCL 打印指令 ${cpclPayload.length} 字节已生成(模拟发送)")
        return true
    }
}
