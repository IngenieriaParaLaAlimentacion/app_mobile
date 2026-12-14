package ar.com.ingenieriaalimentacion.data.measurement

import ar.com.ingenieriaalimentacion.fake.activeSessionLifecycle
import ar.com.ingenieriaalimentacion.domain.model.measurement.StatureMethod
import ar.com.ingenieriaalimentacion.domain.model.measurement.AssessmentStatus
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementIndicator
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementAssessment
import ar.com.ingenieriaalimentacion.data.activity.ActivityApi
import ar.com.ingenieriaalimentacion.data.activity.local.ActivityItemType
import ar.com.ingenieriaalimentacion.data.activity.local.CachedActivityRow
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementHistoryEntry
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementUpload
import ar.com.ingenieriaalimentacion.domain.model.subject.SyncState
import ar.com.ingenieriaalimentacion.fake.FakeActivityLocalStore
import ar.com.ingenieriaalimentacion.fake.FakeMeasurementLocalStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.url
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class MeasurementHistoryRepositoryImplTest {

    private val testJson = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }

    private fun api(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): ActivityApi {
        val client = HttpClient(MockEngine(handler)) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; encodeDefaults = true }) }
            defaultRequest { url("https://api.example.com/") }
        }
        return ActivityApi(client)
    }

    private fun page(items: String, page: Int = 1, totalPages: Int = 1): String = """
        { "items": [$items], "total": 1, "page": $page, "page_size": 20, "total_pages": $totalPages }
    """.trimIndent()

    private fun remoteMeasurementItem(id: String, bmi: Double = 24.2): String = """
        {
            "type": "measurement",
            "occurred_at": "2026-06-01T12:00:00Z",
            "measurement": {
                "id": "$id",
                "measured_at": "2026-06-01T12:00:00Z",
                "weight_kg": 70.0,
                "height_cm": 170.0,
                "bmi": $bmi,
                "subject": {
                    "id": "subj-1", "dni": 111, "sex": "male", "name": "Remote", "last_name": "Server",
                    "birth_date": "1990-01-01"
                },
                "establishment": { "id": "est-1", "name": "Escuela", "city": "Ciudad", "province": "Provincia" },
                "alerts": []
            }
        }
    """.trimIndent()

    private fun respondPage(scope: MockRequestHandleScope, body: String) = scope.respond(
        content = body,
        status = HttpStatusCode.OK,
        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
    )

    private fun queuedUpload(
        localId: String,
        state: SyncState = SyncState.Pending,
        updatedAt: Long = 0L,
        subjectName: String = "Local",
    ) = MeasurementUpload(
        localId = localId,
        subjectId = "s1",
        subjectName = subjectName,
        subjectLastName = "Queue",
        subjectDni = 42,
        establishmentId = "e1",
        establishmentName = "Escuela 1",
        weightKg = 70.0,
        heightCm = 172.0,
        measuredAt = "2026-06-01T10:00:00Z",
        syncState = state,
        errorMessage = null,
        attemptCount = 0,
        bmi = null,
        alerts = emptyList(),
        createdAt = updatedAt,
        updatedAt = updatedAt,
    )

    private fun cachedRow(id: String, occurredAtMillis: Long = 1L) = CachedActivityRow(
        id = id,
        occurredAtMillis = occurredAtMillis,
        payloadJson = testJson.encodeToString(
            MeasurementHistoryEntry(
                id = id,
                subjectName = "Cached",
                subjectLastName = "Row",
                subjectDni = 99,
                establishmentName = "Escuela",
                weightKg = 65.0,
                heightCm = 165.0,
                measuredAt = "2026-06-01T09:00:00Z",
                syncState = SyncState.Synced,
                errorMessage = null,
                bmi = 23.9,
                alerts = emptyList(),
                isLocal = false,
                createdAt = occurredAtMillis,
                updatedAt = occurredAtMillis,
            ),
        ),
    )

    @Test
    fun `queue's copy wins when the same id is also returned remotely on page 1`() = runTest {
        val queue = FakeMeasurementLocalStore().apply {
            insert(queuedUpload("shared-id", subjectName = "Local", updatedAt = 5L))
        }
        val cache = FakeActivityLocalStore()
        val activityApi = api { respondPage(this, page(remoteMeasurementItem("shared-id"))) }
        val repo = MeasurementHistoryRepositoryImpl(activityApi, cache, queue, testJson, activeSessionLifecycle(), now = { 0L })

        val items = repo.loadPage(page = 1, pageSize = 20).getOrThrow().items

        assertEquals(1, items.count { it.id == "shared-id" })
        assertEquals("Local", items.single { it.id == "shared-id" }.subjectName)
    }

    @Test
    fun `later observed feed replaces synced queue result without losing local identity`() = runTest {
        val queue = FakeMeasurementLocalStore().apply {
            insert(queuedUpload("shared-id", state = SyncState.Synced, updatedAt = 10L).copy(bmi = 19.1))
        }
        val cache = FakeActivityLocalStore()
        val activityApi = api { respondPage(this, page(remoteMeasurementItem("shared-id"))) }
        var observedAt = 10L
        val repo = MeasurementHistoryRepositoryImpl(activityApi, cache, queue, testJson, activeSessionLifecycle(), now = { observedAt })
        val sameTime = repo.loadPage(page = 1, pageSize = 20).getOrThrow().items.single()
        assertEquals(19.1, sameTime.bmi)

        observedAt = 11L
        val corrected = repo.loadPage(page = 1, pageSize = 20).getOrThrow().items.single()
        assertEquals(24.2, corrected.bmi)
        assertTrue(corrected.isLocal)
        assertEquals(10L, corrected.updatedAt)
        assertEquals(corrected, repo.observeLocalMerged().first().single())
    }

    @Test
    fun `a slow load neither blocks a later one nor overwrites its newer cached results`() = runTest {
        val slowStarted = CompletableDeferred<Unit>()
        val releaseSlow = CompletableDeferred<Unit>()
        var calls = 0
        val activityApi = api {
            if (++calls == 1) {
                slowStarted.complete(Unit)
                releaseSlow.await()
                respondPage(this, page(remoteMeasurementItem("shared-id", bmi = 19.0)))
            } else {
                respondPage(this, page(remoteMeasurementItem("shared-id", bmi = 24.2)))
            }
        }
        var clock = 0L
        val repo = MeasurementHistoryRepositoryImpl(
            activityApi, FakeActivityLocalStore(), FakeMeasurementLocalStore(), testJson, activeSessionLifecycle(),
            now = { ++clock },
        )

        val slow = async { repo.loadPage(page = 1, pageSize = 20) }
        slowStarted.await()
        // Holding a lock across the request would suspend this call until the slow one finished.
        assertEquals(24.2, repo.loadPage(page = 1, pageSize = 20).getOrThrow().items.single().bmi)
        releaseSlow.complete(Unit)

        assertEquals(19.0, slow.await().getOrThrow().items.single().bmi)
        assertEquals(24.2, repo.observeLocalMerged().first().single().bmi)
    }

    @Test
    fun `later feed without assessment fields keeps the results stored from the upload`() = runTest {
        val stored = listOf(
            MeasurementAssessment(
                indicator = MeasurementIndicator.WeightForAge,
                status = AssessmentStatus.Evaluated,
                classification = "normal",
                zScore = 0.4,
                referenceVersion = "who-2006-2007",
                alert = null,
            ),
        )
        val queue = FakeMeasurementLocalStore().apply {
            insert(
                queuedUpload("shared-id", state = SyncState.Synced, updatedAt = 10L)
                    .copy(statureMethod = StatureMethod.Recumbent, assessments = stored),
            )
        }
        val activityApi = api { respondPage(this, page(remoteMeasurementItem("shared-id"))) }
        val repo = MeasurementHistoryRepositoryImpl(
            activityApi, FakeActivityLocalStore(), queue, testJson, activeSessionLifecycle(), now = { 11L },
        )
        val merged = repo.loadPage(page = 1, pageSize = 20).getOrThrow().items.single()
        assertEquals(24.2, merged.bmi)
        assertEquals(stored, merged.assessments)
        assertEquals(StatureMethod.Recumbent, merged.statureMethod)
    }

    @Test
    fun `a FAILED-only local row with no remote counterpart still appears on page 1`() = runTest {
        val queue = FakeMeasurementLocalStore().apply {
            insert(queuedUpload("failed-1", state = SyncState.Failed, updatedAt = 5L))
        }
        val cache = FakeActivityLocalStore()
        val activityApi = api { respondPage(this, page("")) }
        val repo = MeasurementHistoryRepositoryImpl(activityApi, cache, queue, testJson, activeSessionLifecycle(), now = { 0L })

        val items = repo.loadPage(page = 1, pageSize = 20).getOrThrow().items

        assertEquals(listOf("failed-1"), items.map { it.id })
    }

    @Test
    fun `page 2 request never includes local queue rows`() = runTest {
        val queue = FakeMeasurementLocalStore().apply {
            insert(queuedUpload("local-1", updatedAt = 5L))
        }
        val cache = FakeActivityLocalStore()
        val activityApi = api {
            respondPage(this, page(remoteMeasurementItem("remote-2"), page = 2, totalPages = 2))
        }
        val repo = MeasurementHistoryRepositoryImpl(activityApi, cache, queue, testJson, activeSessionLifecycle(), now = { 0L })

        val items = repo.loadPage(page = 2, pageSize = 20).getOrThrow().items

        assertEquals(listOf("remote-2"), items.map { it.id })
    }

    @Test
    fun `network failure on page 1 with a warm queue and cache falls back to a merged local page`() = runTest {
        val queue = FakeMeasurementLocalStore().apply {
            insert(queuedUpload("local-1", updatedAt = 5L))
        }
        val cache = FakeActivityLocalStore().apply {
            seed(ActivityItemType.MEASUREMENT, listOf(cachedRow("cached-1")))
        }
        val activityApi = api { respond("boom", HttpStatusCode.InternalServerError) }
        val repo = MeasurementHistoryRepositoryImpl(activityApi, cache, queue, testJson, activeSessionLifecycle(), now = { 0L })

        val result = repo.loadPage(page = 1, pageSize = 20)

        val ids = result.getOrThrow().items.map { it.id }
        assertTrue(ids.containsAll(listOf("local-1", "cached-1")))
    }

    @Test
    fun `network failure on page 2 falls back to the cached page`() = runTest {
        val queue = FakeMeasurementLocalStore()
        val cache = FakeActivityLocalStore().apply {
            seed(
                ActivityItemType.MEASUREMENT,
                listOf(cachedRow("cached-1", occurredAtMillis = 2L), cachedRow("cached-2", occurredAtMillis = 1L)),
            )
        }
        val activityApi = api { respond("boom", HttpStatusCode.InternalServerError) }
        val repo = MeasurementHistoryRepositoryImpl(activityApi, cache, queue, testJson, activeSessionLifecycle(), now = { 0L })

        // pageSize=1 so page 2 (offset 1) lands on the older cached row only.
        val result = repo.loadPage(page = 2, pageSize = 1)

        assertEquals(listOf("cached-2"), result.getOrThrow().items.map { it.id })
    }

    @Test
    fun `network failure with nothing local or cached propagates the failure`() = runTest {
        val queue = FakeMeasurementLocalStore()
        val cache = FakeActivityLocalStore()
        val activityApi = api { respond("boom", HttpStatusCode.InternalServerError) }
        val repo = MeasurementHistoryRepositoryImpl(activityApi, cache, queue, testJson, activeSessionLifecycle(), now = { 0L })

        val result = repo.loadPage(page = 1, pageSize = 20)

        assertTrue(result.isFailure)
    }
    @Test
    fun `backdated pending entry stays behind newer measurement despite latest queue timestamps`() = runTest {
        val queue = FakeMeasurementLocalStore().apply {
            insert(queuedUpload("past").copy(
                measuredAt = "2024-05-02T13:45:00Z", createdAt = 9000L, updatedAt = 9999L,
            ))
            insert(queuedUpload("recent", state = SyncState.Synced).copy(
                measuredAt = "2024-05-03T13:45:00Z", createdAt = 1L, updatedAt = 1L,
            ))
        }
        val cache = FakeActivityLocalStore()
        val activityApi = api { respondPage(this, page(remoteMeasurementItem("past"))) }
        val repo = MeasurementHistoryRepositoryImpl(activityApi, cache, queue, testJson, activeSessionLifecycle(), now = { 0L })
        repo.loadPage(page = 1, pageSize = 20).getOrThrow()
        val entries = repo.observeLocalMerged().first()
        assertEquals(listOf("recent", "past"), entries.map { it.id })
        assertEquals("2024-05-02T13:45:00Z", entries.last().measuredAt)
        assertEquals(SyncState.Pending, entries.last().syncState)
    }

}
