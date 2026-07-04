package com.tserp.pda

import android.app.Application
import com.tserp.pda.data.offline.NetworkMonitor
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class TserpApp : Application() {

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    override fun onCreate() {
        super.onCreate()
        // 网络恢复自动重放离线队列（04 文档 B4）
        networkMonitor.start()
    }
}
