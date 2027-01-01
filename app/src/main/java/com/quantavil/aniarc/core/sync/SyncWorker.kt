package com.quantavil.aniarc.core.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.quantavil.aniarc.core.data.SessionRecoveryManager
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
    private val sessionRecoveryManager: SessionRecoveryManager,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (runAttemptCount >= MAX_SYNC_ATTEMPTS) {
            Timber.w("SyncWorker stopped after reaching max attempts (%d)", runAttemptCount)
            return Result.failure()
        }
        return try {
            val result = syncCoordinator.drainAndSync()
            if (result.exceptionOrNull() is AuthRequiredException) {
                sessionRecoveryManager.recoverStaleSessions()
            }
            classifyResult(result, runAttemptCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AuthRequiredException) {
            Timber.w(e, "SyncWorker halted: authentication required")
            sessionRecoveryManager.recoverStaleSessions()
            Result.failure()
        } catch (e: Exception) {
            Timber.w(e, "SyncWorker failed (attempt %d)", runAttemptCount + 1)
            if (runAttemptCount + 1 >= MAX_SYNC_ATTEMPTS) Result.failure() else Result.retry()
        }
    }

    companion object {
        const val MAX_SYNC_ATTEMPTS = 5

        internal fun classifyResult(result: kotlin.Result<Unit>, runAttemptCount: Int): Result = when {
            result.isSuccess -> Result.success()

            result.exceptionOrNull() is AuthRequiredException -> Result.failure()

            runAttemptCount + 1 >= MAX_SYNC_ATTEMPTS -> {
                Timber.w(result.exceptionOrNull(), "SyncWorker reached max attempts (%d)", MAX_SYNC_ATTEMPTS)
                Result.failure()
            }

            else -> Result.retry()
        }
    }
}
