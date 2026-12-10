package ar.com.ingenieriaalimentacion.data.measurement

import ar.com.ingenieriaalimentacion.data.auth.SessionLifecycle
import ar.com.ingenieriaalimentacion.data.auth.scopedResult
import ar.com.ingenieriaalimentacion.data.measurement.local.MeasurementLocalStore
import ar.com.ingenieriaalimentacion.data.measurement.mapper.encodeAlerts
import ar.com.ingenieriaalimentacion.data.measurement.mapper.encodeAssessments
import ar.com.ingenieriaalimentacion.data.measurement.mapper.toStatureMethodOrNull
import ar.com.ingenieriaalimentacion.data.measurement.mapper.toDomain
import ar.com.ingenieriaalimentacion.data.measurement.mapper.toPendingUpload
import ar.com.ingenieriaalimentacion.data.measurement.mapper.toRequest
import ar.com.ingenieriaalimentacion.data.subject.local.SubjectLocalStore
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementUpload
import ar.com.ingenieriaalimentacion.domain.model.measurement.NewMeasurement
import ar.com.ingenieriaalimentacion.domain.model.measurement.isEligibleAt
import ar.com.ingenieriaalimentacion.domain.model.subject.MAX_SYNC_ATTEMPTS
import ar.com.ingenieriaalimentacion.domain.model.subject.SyncState
import ar.com.ingenieriaalimentacion.domain.model.subject.SyncSummary
import ar.com.ingenieriaalimentacion.domain.repository.MeasurementRepository
import ar.com.ingenieriaalimentacion.domain.util.IdGenerator
import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow

/**
 * Offline-first measurement repository: the local DB is the source of truth. [enqueue] writes a
 * PENDING row instantly; [syncPending] pushes eligible rows and reconciles each outcome into a local
 * state transition, persisting server-computed `bmi`/`alerts` on success. Parallel to
 * [ar.com.ingenieriaalimentacion.data.subject.SubjectRepositoryImpl] on a separate queue.
 */
class MeasurementRepositoryImpl(
    private val api: MeasurementApi,
    private val local: MeasurementLocalStore,
    private val subjects: SubjectLocalStore,
    private val idGenerator: IdGenerator,
    private val now: () -> Long,
    private val lifecycle: SessionLifecycle,
) : MeasurementRepository {

    override suspend fun enqueue(measurement: NewMeasurement): Result<Unit> = lifecycle.scopedResult {
        val nowMs = now()
        local.insert(
            measurement.toPendingUpload(id = idGenerator.newId(), measuredAt = measurement.measuredAt.toString(), now = nowMs),
        )
    }

    override fun observeUploads(): Flow<List<MeasurementUpload>> = local.observeAll()

    override suspend fun syncPending(): SyncSummary = lifecycle.scoped { syncOwnedPending() }

    private suspend fun syncOwnedPending(): SyncSummary {
        var synced = 0
        var failed = 0
        var pending = 0
        // Backoff: read all PENDING, then keep only rows whose backoff window has elapsed.
        local.syncable().filter { it.isEligibleAt(now()) }.forEach { upload ->
            // Resolve/gate against the subject's queue state (no schema JOIN): a measurement must
            // not be POSTed before its subject lands server-side, or it dead-letters on a sure 404.
            val subject = subjects.find(upload.subjectId)
            val resolvedSubjectId = when {
                // Pre-existing server subject (no local row) → POST as-is.
                subject == null -> upload.subjectId
                // Subject landed: happy path keeps localId; a 409 DNI-merge swaps in the canonical id.
                subject.syncState == SyncState.Synced || subject.syncState == SyncState.Merged ->
                    subject.canonicalId ?: upload.subjectId
                // Subject dead-lettered → the FK can never resolve; dead-letter the measurement too.
                subject.syncState == SyncState.Failed -> {
                    local.markFailed(upload.localId, "El sujeto no se pudo sincronizar.")
                    failed++
                    return@forEach
                }
                // Subject still PENDING/SYNCING → hold; a later pass retries once it lands.
                else -> {
                    pending++
                    return@forEach
                }
            }
            local.markSyncing(upload.localId)
            when (val outcome = api.create(upload.copy(subjectId = resolvedSubjectId).toRequest())) {
                is MeasurementUploadOutcome.Created -> {
                    val alertsJson = encodeAlerts(outcome.response.alerts.map { it.toDomain() })
                    val assessments = outcome.response.assessments?.map { it.toDomain() }
                    local.markSynced(
                        localId = upload.localId,
                        bmi = outcome.response.bmi,
                        alertsJson = alertsJson,
                        assessmentsJson = assessments?.let(::encodeAssessments),
                        serverStatureMethod = outcome.response.statureMethod.toStatureMethodOrNull()?.wire,
                    )
                    synced++
                }
                MeasurementUploadOutcome.NotFound -> {
                    local.markFailed(upload.localId, "El sujeto o establecimiento no existe.")
                    failed++
                }
                MeasurementUploadOutcome.Forbidden -> {
                    local.markFailed(upload.localId, "No tenés acceso a ese establecimiento.")
                    failed++
                }
                MeasurementUploadOutcome.InvalidData -> {
                    local.markFailed(upload.localId, "Datos inválidos. Revisá peso, talla y fecha.")
                    failed++
                }
                // 401/network: stay PENDING + backoff until the cap, then dead-letter to FAILED.
                MeasurementUploadOutcome.Unauthorized ->
                    if (retryOrDeadLetter(upload, "Sesión expirada. Reintentando…")) pending++ else failed++
                is MeasurementUploadOutcome.Retryable ->
                    if (retryOrDeadLetter(upload, "Sin conexión. Reintentando…")) pending++ else failed++
            }
        }
        return SyncSummary(synced = synced, merged = 0, failed = failed, stillPending = pending)
    }

    /**
     * Stay PENDING + count the attempt while under the cap (returns true); dead-letter to FAILED at
     * the cap (returns false).
     */
    private suspend fun retryOrDeadLetter(upload: MeasurementUpload, retryMsg: String): Boolean =
        if (upload.attemptCount + 1 >= MAX_SYNC_ATTEMPTS) {
            local.markFailed(upload.localId, "No se pudo sincronizar tras varios intentos.")
            false
        } else {
            local.bumpRetry(upload.localId, retryMsg)
            true
        }

    override suspend fun retry(localId: String): Result<Unit> = lifecycle.scopedResult { local.resetForRetry(localId) }

    override suspend fun delete(localId: String): Result<Unit> = lifecycle.scopedResult { local.delete(localId) }

    override suspend fun resetStuckSyncing() = lifecycle.scoped { local.resetStuckSyncing() }

    override suspend fun pruneTerminal(olderThan: Duration) = lifecycle.scoped {
        local.pruneTerminalOlderThan(now() - olderThan.inWholeMilliseconds)
    }
}
