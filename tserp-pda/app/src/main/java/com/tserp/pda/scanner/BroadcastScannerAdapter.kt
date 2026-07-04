package com.tserp.pda.scanner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.Flow

/**
 * 广播模式扫描适配：按厂商预设注册广播接收器，收到扫码数据即发射。
 */
class BroadcastScannerAdapter(private val preset: ScannerPreset) : ScannerAdapter {

    private val results = MutableSharedFlow<String>(extraBufferCapacity = 16)
    override val scanResults: Flow<String> = results

    private var context: Context? = null
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val code = intent.getStringExtra(preset.dataExtraKey ?: return)?.trim()
            if (!code.isNullOrEmpty()) {
                results.tryEmit(code)
            }
        }
    }

    override fun init(ctx: Context) {
        val action = preset.broadcastAction ?: return
        context = ctx.applicationContext
        val filter = IntentFilter(action)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context?.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context?.registerReceiver(receiver, filter)
        }
    }

    override fun release() {
        runCatching { context?.unregisterReceiver(receiver) }
        context = null
    }
}
