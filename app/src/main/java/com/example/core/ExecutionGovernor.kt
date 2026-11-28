package com.example.core

import com.example.data.local.ExecutionLockEntity
import com.example.data.local.GovernanceDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

enum class ExecutionKind {
    USER_COMMAND,
    NOTIFICATION_ACTION,
    SYSTEM_JOB
}

enum class InterruptReason {
    USER_STOP,
    SUPERSEDED,
    TIMEOUT,
    LIFECYCLE,
    PERMISSION_REVOKED,
    CONNECTIVITY_LOST
}

class InterruptSignal {
    private val interrupted = AtomicBoolean(false)
    @Volatile
    var reason: InterruptReason? = null
        private set

    val isInterrupted: Boolean get() = interrupted.get()

    fun trigger(interruptReason: InterruptReason) {
        if (interrupted.compareAndSet(false, true)) {
            reason = interruptReason
        }
    }

    fun checkpoint(): MaxResult<Unit> {
        return if (isInterrupted) {
            MaxResult.Failure(MaxErrors.interrupted(reason?.name ?: "STOPPED"))
        } else {
            MaxResult.Success(Unit)
        }
    }
}

sealed interface ExecutionUiStatus {
    data object Idle : ExecutionUiStatus
    data class Running(
        val executionId: String,
        val label: String,
        val kind: ExecutionKind,
        val queuedCount: Int
    ) : ExecutionUiStatus
}

/**
 * Addendum X Execution Governor:
 * - Guarantees strict single-flight exclusivity across commands, notification actions, and sync jobs.
 * - Bounded FIFO queue (max 5 waiting items).
 * - Room-backed lease lock + fencing token verification.
 * - Cooperative InterruptSignal + coroutine Job cancellation on User Stop.
 */
class ExecutionGovernor(
    private val governanceDao: GovernanceDao,
    private val maxQueueDepth: Int = 5
) {
    private val singleFlightMutex = Mutex()
    private val waitingCounter = AtomicInteger(0)
    private val ownerId = "max-proc-${UUID.randomUUID().toString().take(8)}"

    @Volatile
    private var activeSignal: InterruptSignal? = null

    @Volatile
    private var activeJob: Job? = null

    private val _status = MutableStateFlow<ExecutionUiStatus>(ExecutionUiStatus.Idle)
    val status: StateFlow<ExecutionUiStatus> = _status.asStateFlow()

    fun interruptCurrent(reason: InterruptReason = InterruptReason.USER_STOP) {
        activeSignal?.trigger(reason)
        activeJob?.cancel(CancellationException("MAX execution interrupted: ${reason.name}"))
    }

    suspend fun <T> execute(
        label: String,
        kind: ExecutionKind = ExecutionKind.USER_COMMAND,
        operationId: String = UUID.randomUUID().toString(),
        block: suspend (signal: InterruptSignal, fencingToken: Long) -> MaxResult<T>
    ): MaxResult<T> {
        val currentWaiting = waitingCounter.incrementAndGet()
        if (currentWaiting > maxQueueDepth + 1) {
            waitingCounter.decrementAndGet()
            return MaxResult.Failure(MaxErrors.busy(maxQueueDepth))
        }

        // Preempt background SYSTEM_JOB if a user command or notification action arrives
        val currentStatus = _status.value
        if (kind != ExecutionKind.SYSTEM_JOB &&
            currentStatus is ExecutionUiStatus.Running &&
            currentStatus.kind == ExecutionKind.SYSTEM_JOB
        ) {
            interruptCurrent(InterruptReason.SUPERSEDED)
        }

        return try {
            singleFlightMutex.withLock {
                val signal = InterruptSignal()
                val job = currentCoroutineContext()[Job]
                activeSignal = signal
                activeJob = job

                val now = System.currentTimeMillis()
                val existingLock = governanceDao.getLock()
                val nextToken = (existingLock?.fencingToken ?: 0L) + 1L
                governanceDao.upsertLock(
                    ExecutionLockEntity(
                        lockKey = "MAX_GLOBAL_LOCK",
                        ownerId = ownerId,
                        executionId = operationId,
                        leaseExpiresAtUtc = now + 65_000L,
                        fencingToken = nextToken
                    )
                )

                val queuedBehind = (waitingCounter.get() - 1).coerceAtLeast(0)
                _status.value = ExecutionUiStatus.Running(
                    executionId = operationId,
                    label = label,
                    kind = kind,
                    queuedCount = queuedBehind
                )

                try {
                    when (val check = signal.checkpoint()) {
                        is MaxResult.Failure -> check
                        is MaxResult.Success -> block(signal, nextToken)
                    }
                } catch (ce: CancellationException) {
                    if (signal.isInterrupted) {
                        MaxResult.Failure(MaxErrors.interrupted(signal.reason?.name ?: "USER_STOP"))
                    } else {
                        throw ce
                    }
                } finally {
                    activeSignal = null
                    activeJob = null
                    _status.value = ExecutionUiStatus.Idle
                }
            }
        } finally {
            waitingCounter.decrementAndGet()
        }
    }

    suspend fun verifyFencingToken(expectedToken: Long): Boolean {
        val current = governanceDao.getLock() ?: return true
        return current.fencingToken == expectedToken
    }
}
