package ar.com.ingenieriaalimentacion.data.food

import ar.com.ingenieriaalimentacion.data.food.dto.FoodIntakeRequest
import ar.com.ingenieriaalimentacion.data.food.dto.FoodLineRequest
import ar.com.ingenieriaalimentacion.data.food.mapper.toRequest
import ar.com.ingenieriaalimentacion.domain.model.food.FoodIntakeOrigin
import ar.com.ingenieriaalimentacion.domain.model.food.NewFoodIntake
import ar.com.ingenieriaalimentacion.domain.model.food.NewFoodIntakeLine
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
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
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FoodIntakeApiTest {

    private val request = FoodIntakeRequest(
        id = "11111111-1111-4111-8111-111111111111",
        establishmentId = "22222222-2222-4222-8222-222222222222",
        occurredAt = "2026-09-06T12:00:00Z",
        comments = "Donación",
        originType = "foundation",
        isRecurring = false,
        items = listOf(FoodLineRequest(foodId = "food-1", quantity = "12.5")),
    )

    private val successBody = """{"id":"11111111-1111-4111-8111-111111111111"}"""

    // The authed client deliberately does NOT set expectSuccess, so a non-2xx must not throw and
    // the test exercises the real status branching instead of masking it.
    private fun api(
        json: Json = Json { ignoreUnknownKeys = true },
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): FoodIntakeApi {
        val client = HttpClient(MockEngine(handler)) {
            install(ContentNegotiation) { json(json) }
            defaultRequest { url("https://api.example.com/") }
        }
        return FoodIntakeApi(client)
    }

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun problemHeaders() = headersOf(HttpHeaders.ContentType, "application/problem+json")

    @Test
    fun `shared command mapper carries typed origin and false recurrence`() {
        val command = NewFoodIntake(
            id = "intake-1", establishmentId = "e1", receivedAtEpochMillis = 0L,
            comments = null, originType = FoodIntakeOrigin.CollectionEvent,
            isRecurring = false, items = listOf(NewFoodIntakeLine("f1", "1")),
        )
        val body = command.toRequest("2026-09-06T12:00:00Z")
        assertEquals("collection_event", body.originType)
        assertEquals(false, body.isRecurring)
        assertEquals("manual", body.source)
    }

    @Test
    fun `201 maps to Created`() = runTest {
        val api = api { respond(successBody, HttpStatusCode.Created, jsonHeaders()) }
        val created = assertIs<FoodIntakeUploadOutcome.Created>(api.create(request))
        assertEquals("11111111-1111-4111-8111-111111111111", created.response.id)
    }

    @Test
    fun `200 idempotent replay maps to Created`() = runTest {
        val api = api { respond(successBody, HttpStatusCode.OK, jsonHeaders()) }
        assertIs<FoodIntakeUploadOutcome.Created>(api.create(request))
    }

    @Test
    fun `403 maps to EstablishmentAccessDenied`() = runTest {
        val api = api { respondError(HttpStatusCode.Forbidden) }
        assertEquals(FoodIntakeUploadOutcome.EstablishmentAccessDenied, api.create(request))
    }

    @Test
    fun `404 food-not-found maps to FoodNotFound`() = runTest {
        val api = api {
            respond("""{"type":"/errors/food-not-found"}""", HttpStatusCode.NotFound, problemHeaders())
        }
        assertEquals(FoodIntakeUploadOutcome.FoodNotFound, api.create(request))
    }

    @Test
    fun `404 establishment-not-found maps to EstablishmentNotFound`() = runTest {
        val api = api {
            respond("""{"type":"/errors/establishment-not-found"}""", HttpStatusCode.NotFound, problemHeaders())
        }
        assertEquals(FoodIntakeUploadOutcome.EstablishmentNotFound, api.create(request))
    }

    @Test
    fun `404 with an unrecognized type maps to InvalidData`() = runTest {
        val api = api {
            respond("""{"type":"/errors/something-new"}""", HttpStatusCode.NotFound, problemHeaders())
        }
        assertEquals(FoodIntakeUploadOutcome.InvalidData, api.create(request))
    }

    @Test
    fun `422 maps to InvalidData`() = runTest {
        val api = api { respondError(HttpStatusCode.UnprocessableEntity) }
        assertEquals(FoodIntakeUploadOutcome.InvalidData, api.create(request))
    }

    @Test
    fun `422 unconvertible-quantity maps to UnconvertibleQuantity with its reason`() = runTest {
        val roundsToZero = api {
            respond(
                """{"type":"/errors/unconvertible-quantity","food_id":"food-1","reason":"rounds_to_zero"}""",
                HttpStatusCode.UnprocessableEntity,
                problemHeaders(),
            )
        }
        assertEquals(
            FoodIntakeUploadOutcome.UnconvertibleQuantity("food-1", roundsToZero = true),
            roundsToZero.create(request),
        )

        val otherReason = api {
            respond(
                """{"type":"/errors/unconvertible-quantity","food_id":"food-1","reason":"exceeds_max_quantity"}""",
                HttpStatusCode.UnprocessableEntity,
                problemHeaders(),
            )
        }
        assertEquals(
            FoodIntakeUploadOutcome.UnconvertibleQuantity("food-1", roundsToZero = false),
            otherReason.create(request),
        )
    }

    @Test
    fun `422 unconvertible without food_id or of another type maps to InvalidData`() = runTest {
        val noFood = api {
            respond(
                """{"type":"/errors/unconvertible-quantity","reason":"rounds_to_zero"}""",
                HttpStatusCode.UnprocessableEntity,
                problemHeaders(),
            )
        }
        assertEquals(FoodIntakeUploadOutcome.InvalidData, noFood.create(request))

        val otherType = api {
            respond(
                """{"type":"/errors/validation","food_id":"food-1"}""",
                HttpStatusCode.UnprocessableEntity,
                problemHeaders(),
            )
        }
        assertEquals(FoodIntakeUploadOutcome.InvalidData, otherType.create(request))
    }

    @Test
    fun `400 maps to InvalidData even with an unconvertible body`() = runTest {
        val api = api {
            respond(
                """{"type":"/errors/unconvertible-quantity","food_id":"food-1"}""",
                HttpStatusCode.BadRequest,
                problemHeaders(),
            )
        }
        assertEquals(FoodIntakeUploadOutcome.InvalidData, api.create(request))
    }

    // The production Json encodes defaults; the measure key must still be omitted when unset.
    @Test
    fun `measure is sent only when set, even with encodeDefaults`() = runTest {
        val bodies = mutableListOf<String>()
        val api = api(Json { ignoreUnknownKeys = true; encodeDefaults = true }) { req ->
            bodies += (req.body as io.ktor.http.content.TextContent).text
            respond(successBody, HttpStatusCode.Created, jsonHeaders())
        }
        api.create(
            request.copy(items = listOf(FoodLineRequest(foodId = "food-1", quantity = "3", measure = "unidades"))),
        )
        api.create(request)

        assertTrue(bodies[0].contains("\"measure\":\"unidades\""), "body: ${bodies[0]}")
        assertFalse(bodies[1].contains("\"measure\""), "body: ${bodies[1]}")
    }

    @Test
    fun `401 maps to Unauthorized`() = runTest {
        val api = api { respondError(HttpStatusCode.Unauthorized) }
        assertEquals(FoodIntakeUploadOutcome.Unauthorized, api.create(request))
    }

    @Test
    fun `500 maps to Retryable`() = runTest {
        val api = api { respondError(HttpStatusCode.InternalServerError) }
        assertIs<FoodIntakeUploadOutcome.Retryable>(api.create(request))
    }

    @Test
    fun `transport failure maps to Retryable with cause`() = runTest {
        val api = api { throw RuntimeException("no network") }
        val retryable = assertIs<FoodIntakeUploadOutcome.Retryable>(api.create(request))
        assertTrue(retryable.cause != null)
    }

    @Test
    fun `quantity is serialized as a JSON number, not a string`() = runTest {
        var captured: String? = null
        val api = api { req ->
            captured = (req.body as io.ktor.http.content.TextContent).text
            respond(successBody, HttpStatusCode.Created, jsonHeaders())
        }
        api.create(request)
        val body = assertNotNull(captured)
        assertTrue(body.contains("\"quantity\":12.5"), "body: $body")
        assertFalse(body.contains("\"quantity\":\"12.5\""), "quantity must not be quoted: $body")
    }

    @Test
    fun `request always encodes origin and either recurrence choice`() = runTest {
        val bodies = mutableListOf<String>()
        val api = api { req ->
            bodies += (req.body as io.ktor.http.content.TextContent).text
            respond(successBody, HttpStatusCode.Created, jsonHeaders())
        }
        api.create(request.copy(isRecurring = false))
        api.create(request.copy(isRecurring = true))
        assertTrue(bodies.all { it.contains("\"origin_type\":\"foundation\"") })
        assertTrue(bodies[0].contains("\"is_recurring\":false"))
        assertTrue(bodies[1].contains("\"is_recurring\":true"))
    }

    @Test
    fun `request body carries the idempotency id`() = runTest {
        var captured: String? = null
        val api = api { req ->
            captured = (req.body as io.ktor.http.content.TextContent).text
            respond(successBody, HttpStatusCode.Created, jsonHeaders())
        }
        api.create(request)
        assertTrue(
            captured?.contains("\"id\":\"11111111-1111-4111-8111-111111111111\"") == true,
            "body: $captured",
        )
    }

    @Test
    fun `request body uses occurred_at and never received_at`() = runTest {
        var captured: String? = null
        val api = api { req ->
            captured = (req.body as io.ktor.http.content.TextContent).text
            respond(successBody, HttpStatusCode.Created, jsonHeaders())
        }
        api.create(request)
        val body = assertNotNull(captured)
        assertTrue(body.contains("\"occurred_at\":"), "body: $body")
        assertFalse(body.contains("\"received_at\":"), "body: $body")
    }
}
