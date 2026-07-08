package com.tserp.pda.data.acquisition

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.tserp.pda.data.network.BizException
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

/**
 * 收书书库后台定时同步：每日增量 / 每周全量。
 * 用标准构造 + Hilt EntryPoint 取仓库（免 HiltWorker/Configuration.Provider 样板）；
 * 仅联网时运行，未登录(401)跳过，其它失败退避重试。
 */
class AcqSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun acquisitionRepository(): AcquisitionRepository
    }

    override suspend fun doWork(): Result {
        val full = inputData.getBoolean(KEY_FULL, false)
        val repo = EntryPointAccessors.fromApplication(
            applicationContext, WorkerEntryPoint::class.java,
        ).acquisitionRepository()
        return try {
            repo.sync(full)
            Result.success()
        } catch (e: BizException) {
            // 未登录：本周期跳过，不无谓重试（下次周期或用户登录后进页会再同步）
            if (e.code == 401) Result.success() else Result.retry()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val KEY_FULL = "full"
        private const val DAILY = "acq-sync-daily"
        private const val WEEKLY = "acq-sync-weekly"

        /** Application 启动登记：每日增量 + 每周全量周期任务（联网约束，已存在则保留不重排）。 */
        fun schedule(context: Context) {
            val wm = WorkManager.getInstance(context)
            val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

            val daily = PeriodicWorkRequestBuilder<AcqSyncWorker>(1, TimeUnit.DAYS)
                .setConstraints(net)
                .setInputData(workDataOf(KEY_FULL to false))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, daily)

            val weekly = PeriodicWorkRequestBuilder<AcqSyncWorker>(7, TimeUnit.DAYS)
                .setConstraints(net)
                .setInputData(workDataOf(KEY_FULL to true))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(WEEKLY, ExistingPeriodicWorkPolicy.KEEP, weekly)
        }
    }
}
