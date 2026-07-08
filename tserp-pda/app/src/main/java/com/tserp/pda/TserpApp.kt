package com.tserp.pda

import android.app.Application
import com.tserp.pda.data.acquisition.AcqSyncWorker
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
        // 收书书库后台定时同步：每日增量 + 每周全量（联网约束，去重登记）
        AcqSyncWorker.schedule(this)
    }
}
