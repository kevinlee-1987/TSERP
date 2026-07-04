package com.tserp.pda.data.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 网络恢复自动触发离线队列重放（04 文档 B4）
 */
@Singleton
class NetworkMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val replayer: OfflineReplayer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _online = MutableStateFlow(true)
    val online: StateFlow<Boolean> = _online

    fun start() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _online.value = true
                scope.launch {
                    val synced = replayer.replay()
                    if (synced > 0) {
                        Log.i("NetworkMonitor", "网络恢复, 自动同步 $synced 条离线任务")
                    }
                }
            }

            override fun onLost(network: Network) {
                _online.value = false
            }
        })
    }

    /** 手动触发同步（工作台按钮） */
    suspend fun syncNow(): Int = replayer.replay()
}
