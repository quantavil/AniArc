package com.quantavil.aniarc.core.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import timber.log.Timber

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val syncCoordinator: SyncCoordinator,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = try {
        val result = syncCoordinator.drainAndSync()
        when {
            result.isSuccess -> Result.success()
            result.exceptionOrNull() is AuthRequiredException -> Result.failure()
            else -> Result.retry()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: AuthRequiredException) {
        Timber.w(e, "SyncWorker halted: authentication required")
        Result.failure()
    } catch (e: Exception) {
        Timber.w(e, "SyncWorker failed; scheduling retry")
        Result.retry()
    }
}
