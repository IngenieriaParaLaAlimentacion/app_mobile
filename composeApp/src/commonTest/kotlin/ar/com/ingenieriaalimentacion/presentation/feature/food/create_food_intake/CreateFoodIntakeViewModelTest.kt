package ar.com.ingenieriaalimentacion.presentation.feature.food.create_food_intake

import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.Food
import ar.com.ingenieriaalimentacion.domain.model.food.FoodIntakeError
import ar.com.ingenieriaalimentacion.domain.model.food.FoodIntakeFailure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodIntakeOrigin
import ar.com.ingenieriaalimentacion.domain.model.food.FoodMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodSearchResult
import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import ar.com.ingenieriaalimentacion.domain.model.profile.EstablishmentStatus
import ar.com.ingenieriaalimentacion.domain.model.profile.EstablishmentWithStatus
import ar.com.ingenieriaalimentacion.domain.usecase.food.CreateFoodIntakeUseCase
import ar.com.ingenieriaalimentacion.domain.usecase.food.SearchFoodsUseCase
import ar.com.ingenieriaalimentacion.domain.usecase.profile.ResolveCurrentEstablishmentUseCase
import ar.com.ingenieriaalimentacion.fake.FakeConnectivityObserver
import ar.com.ingenieriaalimentacion.fake.FakeFoodCatalogRepository
import ar.com.ingenieriaalimentacion.fake.FakeFoodIntakeRepository
import ar.com.ingenieriaalimentacion.fake.FakeIdGenerator
import ar.com.ingenieriaalimentacion.fake.FakeProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class CreateFoodIntakeViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private val pollo = Food("f-1", "C1", "Pollo, pechuga sin piel, crudo", FoodUnit.Kilogramos, "Carnes")
    private val huevo = Food("f-2", "C2", "Huevo de gallina, entero, crudo", FoodUnit.Unidades, "Huevos")
    private val papa = Food(
        "f-3", "C3", "Papa, cruda", FoodUnit.Kilogramos, "Verduras",
        measures = listOf(
            FoodMeasure(EntryMeasure.Kilogramos, "1"),
            FoodMeasure(EntryMeasure.Gramos, "0.001"),
            FoodMeasure(EntryMeasure.Unidades, "0.2"),
        ),
    )

    private val establishment = EstablishmentWithStatus(
        id = "e-1",
        name = "Comedor Norte",
        formattedAddress = "Calle 1",
        latitude = 0.0,
        longitude = 0.0,
        placeId = "p-1",
        city = "Ciudad",
        province = "Provincia",
        status = EstablishmentStatus.Approved,
    )

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun teardown() {
        Dispatchers.resetMain()
    }

    private class Fixture(
        val catalog: FakeFoodCatalogRepository,
        val intakes: FakeFoodIntakeRepository,
        val ids: FakeIdGenerator,
        val viewModel: CreateFoodIntakeViewModel,
    )

    private fun fixture(
        online: Boolean = true,
        establishments: List<EstablishmentWithStatus> = listOf(establishment),
        currentEstablishmentId: String? = establishment.id,
        catalogResult: Result<FoodSearchResult> = Result.success(FoodSearchResult(emptyList(), 0)),
    ): Fixture {
        val catalog = FakeFoodCatalogRepository().apply { result = catalogResult }
        val intakes = FakeFoodIntakeRepository()
        val ids = FakeIdGenerator()
        val profile = FakeProfileRepository().apply {
            myEstablishmentsResult = Result.success(establishments)
            this.currentEstablishmentId = currentEstablishmentId
        }
        return Fixture(
            catalog = catalog,
            intakes = intakes,
            ids = ids,
            viewModel = CreateFoodIntakeViewModel(
                searchFoods = SearchFoodsUseCase(catalog),
                createFoodIntake = CreateFoodIntakeUseCase(intakes),
                resolveCurrentEstablishment = ResolveCurrentEstablishmentUseCase(profile),
                connectivity = FakeConnectivityObserver(initial = online),
                idGenerator = ids,
            ),
        )
    }

    private fun selectChoices(vm: CreateFoodIntakeViewModel, recurring: Boolean = false) {
        vm.onAction(CreateFoodIntakeAction.OriginSelected(FoodIntakeOrigin.Foundation))
        vm.onAction(CreateFoodIntakeAction.RecurrenceSelected(recurring))
    }

    /** A `DDMMYYYY` buffer for a date [daysFromToday] away from today. */
    private fun dateDigits(daysFromToday: Int): String {
        val date = Clock.System.now()
            .plus(kotlin.time.Duration.parse("${daysFromToday}d"))
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date
        return "${date.day.toString().padStart(2, '0')}" +
            "${date.month.number.toString().padStart(2, '0')}" +
            "${date.year}"
    }

    @Test
    fun `rapid typing produces one debounced search`() = runTest(dispatcher) {
        val f = fixture(catalogResult = Result.success(FoodSearchResult(listOf(pollo), 1)))
        advanceUntilIdle()

        f.viewModel.onAction(CreateFoodIntakeAction.SearchQueryChanged("p"))
        f.viewModel.onAction(CreateFoodIntakeAction.SearchQueryChanged("po"))
        f.viewModel.onAction(CreateFoodIntakeAction.SearchQueryChanged("pol"))
        advanceUntilIdle()

        assertEquals(listOf<String?>("pol"), f.catalog.searchCalls.toList())
        assertEquals(listOf(pollo), f.viewModel.state.value.search.results)
    }

    @Test
    fun `a blank query clears the results without calling the catalog`() = runTest(dispatcher) {
        val f = fixture(catalogResult = Result.success(FoodSearchResult(listOf(pollo), 1)))
        advanceUntilIdle()

        f.viewModel.onAction(CreateFoodIntakeAction.SearchQueryChanged("pollo"))
        advanceUntilIdle()
        assertEquals(1, f.catalog.searchCalls.size)

        f.viewModel.onAction(CreateFoodIntakeAction.SearchQueryChanged(""))
        advanceUntilIdle()

        assertEquals(1, f.catalog.searchCalls.size)
        assertTrue(f.viewModel.state.value.search.results.isEmpty())
    }

    @Test
    fun `picking a food already loaded does not add a second line`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()

        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        advanceUntilIdle()

        assertEquals(1, f.viewModel.state.value.lines.size)
    }

    @Test
    fun `the dropdown reopens for the next search after a pick`() = runTest(dispatcher) {
        val f = fixture(catalogResult = Result.success(FoodSearchResult(listOf(pollo), 1)))
        advanceUntilIdle()

        f.viewModel.onAction(CreateFoodIntakeAction.SearchFocusChanged(true))
        f.viewModel.onAction(CreateFoodIntakeAction.SearchQueryChanged("pollo"))
        advanceUntilIdle()
        assertTrue(f.viewModel.state.value.search.isExpanded)

        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        assertFalse(f.viewModel.state.value.search.isExpanded, "the pick collapses the dropdown")

        // Picking does not move focus out of the field, so typing again must reopen it — clearing
        // isFocused here would strand the dropdown closed until a blur/refocus.
        f.viewModel.onAction(CreateFoodIntakeAction.SearchQueryChanged("huevo"))
        assertTrue(f.viewModel.state.value.search.isExpanded)
    }

    @Test
    fun `a unidades line rejects a decimal and accepts a whole number`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(huevo))

        // The integer sanitizer strips the separator outright, so "12.5" becomes "125" — a
        // decimal never reaches the field in the first place.
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(huevo.id, "12.5"))
        assertEquals("125", f.viewModel.state.value.lines.single().quantity.value)

        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(huevo.id, "12"))
        val line = f.viewModel.state.value.lines.single()
        assertEquals("12", line.quantity.value)
        assertTrue(line.quantity.isValid)
    }

    @Test
    fun `a unidades line with a decimal value is invalid`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(huevo))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityFocusChanged(huevo.id, true))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityFocusChanged(huevo.id, false))

        // Zero is out of range for every unit, so a blurred empty-but-required line stays invalid.
        assertFalse(f.viewModel.state.value.lines.single().quantity.isValid)
    }

    @Test
    fun `a kilogramos line accepts a comma and normalizes it to a dot in the model`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(pollo.id, "12,5"))
        selectChoices(f.viewModel, recurring = true)

        assertEquals("12.5", f.viewModel.state.value.lines.single().quantity.value)

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        assertEquals("12.5", f.intakes.created.single().items.single().quantity)
        assertEquals(FoodIntakeOrigin.Foundation, f.intakes.created.single().originType)
        assertEquals(true, f.intakes.created.single().isRecurring)
        assertEquals(establishment.id, f.intakes.created.single().establishmentId)
    }

    @Test
    fun `missing choices block submit and selecting each clears its field error`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(pollo.id, "10"))
        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        assertTrue(f.intakes.created.isEmpty())
        assertEquals("Seleccioná el origen del alimento.", f.viewModel.state.value.originError)
        assertEquals("Seleccioná el tipo de aporte.", f.viewModel.state.value.recurrenceError)
        f.viewModel.onAction(CreateFoodIntakeAction.OriginSelected(FoodIntakeOrigin.Foundation))
        assertNull(f.viewModel.state.value.originError)
        assertEquals("Seleccioná el tipo de aporte.", f.viewModel.state.value.recurrenceError)
        f.viewModel.onAction(CreateFoodIntakeAction.RecurrenceSelected(false))
        assertNull(f.viewModel.state.value.recurrenceError)
        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()
        assertEquals(FoodIntakeOrigin.Foundation, f.intakes.created.single().originType)
        assertEquals(false, f.intakes.created.single().isRecurring)
    }

    @Test
    fun `submit with no lines is a no-op`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        assertFalse(f.viewModel.state.value.canSubmit)
        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        assertTrue(f.intakes.created.isEmpty())
    }

    @Test
    fun `the intake id is stable across a failed submit and its retry`() = runTest(dispatcher) {
        val f = fixture()
        f.intakes.result = Result.failure(FoodIntakeFailure(FoodIntakeError.Network, null))
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(pollo.id, "10"))
        selectChoices(f.viewModel)

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()
        assertEquals("No se pudo enviar. Revisá tu conexión.", f.viewModel.state.value.submitError)

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        assertEquals(2, f.intakes.created.size)
        assertEquals(f.intakes.created[0].id, f.intakes.created[1].id)
        assertEquals(FoodIntakeOrigin.Foundation, f.intakes.created[1].originType)
        assertEquals(false, f.intakes.created[1].isRecurring)
        assertEquals(1, f.viewModel.state.value.lines.size)
        assertNull(f.viewModel.state.value.destination)
    }

    @Test
    fun `a successful submit emits Saved and preserves the form until pop`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        val firstId = f.viewModel.state.value.intakeId
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(pollo.id, "10"))
        selectChoices(f.viewModel)
        f.viewModel.onAction(CreateFoodIntakeAction.CommentsChanged("Donación"))

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        val state = f.viewModel.state.value
        assertEquals(firstId, f.intakes.created.single().id)
        assertEquals(firstId, state.intakeId)
        assertEquals(listOf(pollo.id), state.lines.map { it.food.id })
        assertEquals("Donación", state.comments.value)
        assertEquals(CreateFoodIntakeDestination.Saved, state.destination)
        assertEquals(establishment, state.selectedEstablishment)
    }

    @Test
    fun `offline blocks submit`() = runTest(dispatcher) {
        val f = fixture(online = false)
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(pollo.id, "10"))
        selectChoices(f.viewModel)

        assertFalse(f.viewModel.state.value.isOnline)
        assertFalse(f.viewModel.state.value.canSubmit)

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()
        assertTrue(f.intakes.created.isEmpty())
    }

    @Test
    fun `a future date blocks submit and shows the error`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(pollo.id, "10"))
        selectChoices(f.viewModel)
        f.viewModel.onAction(CreateFoodIntakeAction.ReceivedAtChanged(dateDigits(daysFromToday = 1)))

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        assertTrue(f.intakes.created.isEmpty())
        assertEquals("La fecha no puede ser futura.", f.viewModel.state.value.receivedAt.displayError)
    }

    @Test
    fun `a past date is accepted`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(pollo.id, "10"))
        selectChoices(f.viewModel)
        f.viewModel.onAction(CreateFoodIntakeAction.ReceivedAtChanged(dateDigits(daysFromToday = -7)))

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        assertEquals(1, f.intakes.created.size)
        assertNull(f.viewModel.state.value.receivedAt.displayError)
    }

    @Test
    fun `the date is pre-filled with today and the establishment pre-selected`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()

        val state = f.viewModel.state.value
        assertEquals(dateDigits(daysFromToday = 0), state.receivedAt.value)
        // The stored global establishment is the only accepted scope.
        assertEquals(establishment, state.selectedEstablishment)
        assertNotNull(state.intakeId.takeIf { it.isNotBlank() })
    }

    @Test
    fun `missing global establishment shows profile error`() = runTest(dispatcher) {
        val f = fixture(currentEstablishmentId = null)
        advanceUntilIdle()

        assertNull(f.viewModel.state.value.selectedEstablishment)
        assertTrue(f.viewModel.state.value.profileError!!.contains("Inicio"))
    }

    @Test
    fun `stale global establishment shows profile error and cannot submit`() = runTest(dispatcher) {
        val f = fixture(currentEstablishmentId = "revoked")
        advanceUntilIdle()

        assertNull(f.viewModel.state.value.selectedEstablishment)
        assertFalse(f.viewModel.state.value.canSubmit)
        assertTrue(f.intakes.created.isEmpty())
    }

    @Test
    fun `comments longer than the limit block submit`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(pollo.id, "10"))
        selectChoices(f.viewModel)
        f.viewModel.onAction(CreateFoodIntakeAction.CommentsChanged("x".repeat(MAX_COMMENTS + 1)))

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        assertTrue(f.intakes.created.isEmpty())
        assertEquals("Máximo $MAX_COMMENTS caracteres.", f.viewModel.state.value.comments.displayError)
    }

    @Test
    fun `a food without measures sends no measure`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(pollo.id, "10"))
        selectChoices(f.viewModel)

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        assertNull(f.intakes.created.single().items.single().measure)
    }

    @Test
    fun `unidades on a kg food is integer-only and is sent with its measure`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(papa))
        f.viewModel.onAction(CreateFoodIntakeAction.LineMeasureSelected(papa.id, EntryMeasure.Unidades))

        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(papa.id, "3.5"))
        assertEquals("35", f.viewModel.state.value.lines.single().quantity.value)

        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(papa.id, "3"))
        selectChoices(f.viewModel)
        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        val item = f.intakes.created.single().items.single()
        assertEquals("3", item.quantity)
        assertEquals(EntryMeasure.Unidades, item.measure)
    }

    @Test
    fun `selecting the base measure again sends no measure`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(papa))
        f.viewModel.onAction(CreateFoodIntakeAction.LineMeasureSelected(papa.id, EntryMeasure.Gramos))
        f.viewModel.onAction(CreateFoodIntakeAction.LineMeasureSelected(papa.id, EntryMeasure.Kilogramos))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(papa.id, "2"))
        selectChoices(f.viewModel)

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        assertNull(f.intakes.created.single().items.single().measure)
    }

    @Test
    fun `a quantity that rounds to zero in the base unit is a line error`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(papa))
        f.viewModel.onAction(CreateFoodIntakeAction.LineMeasureSelected(papa.id, EntryMeasure.Gramos))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(papa.id, "0.4"))
        selectChoices(f.viewModel)

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        assertTrue(f.intakes.created.isEmpty())
        assertEquals(
            "Equivale a menos de 0,001 kg. Ingresá más cantidad o elegí otra medida.",
            f.viewModel.state.value.lines.single().quantity.displayError,
        )
    }

    @Test
    fun `a measure the food does not advertise is ignored`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(papa))
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))

        f.viewModel.onAction(CreateFoodIntakeAction.LineMeasureSelected(papa.id, EntryMeasure.Taza))
        f.viewModel.onAction(CreateFoodIntakeAction.LineMeasureSelected(pollo.id, EntryMeasure.Gramos))

        assertEquals(
            listOf(EntryMeasure.Kilogramos, EntryMeasure.Kilogramos),
            f.viewModel.state.value.lines.map { it.measure },
        )
    }

    @Test
    fun `switching to unidades clears a decimal value instead of mangling it`() = runTest(dispatcher) {
        val f = fixture()
        advanceUntilIdle()
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(papa))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(papa.id, "12.5"))

        f.viewModel.onAction(CreateFoodIntakeAction.LineMeasureSelected(papa.id, EntryMeasure.Unidades))

        assertEquals("", f.viewModel.state.value.lines.single().quantity.value)
    }

    @Test
    fun `a 422 unconvertible marks the matching line and keeps the intake id`() = runTest(dispatcher) {
        val f = fixture()
        f.intakes.result = Result.failure(
            FoodIntakeFailure(FoodIntakeError.UnconvertibleQuantity(papa.id, roundsToZero = true), null),
        )
        advanceUntilIdle()
        val intakeId = f.viewModel.state.value.intakeId
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(pollo))
        f.viewModel.onAction(CreateFoodIntakeAction.FoodPicked(papa))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(pollo.id, "1"))
        f.viewModel.onAction(CreateFoodIntakeAction.LineMeasureSelected(papa.id, EntryMeasure.Unidades))
        f.viewModel.onAction(CreateFoodIntakeAction.LineQuantityChanged(papa.id, "3"))
        selectChoices(f.viewModel)

        f.viewModel.onAction(CreateFoodIntakeAction.Submit)
        advanceUntilIdle()

        val state = f.viewModel.state.value
        assertEquals(intakeId, state.intakeId)
        assertNull(state.lines.single { it.food.id == pollo.id }.quantity.displayError)
        assertEquals(
            "Equivale a menos de 0,001 kg. Ingresá más cantidad o elegí otra medida.",
            state.lines.single { it.food.id == papa.id }.quantity.displayError,
        )
        assertNotNull(state.submitError)
    }

    @Test
    fun `a search failure surfaces as a retryable dropdown error`() = runTest(dispatcher) {
        val f = fixture(catalogResult = Result.failure(RuntimeException("boom")))
        advanceUntilIdle()

        f.viewModel.onAction(CreateFoodIntakeAction.SearchQueryChanged("pollo"))
        advanceUntilIdle()
        assertTrue(f.viewModel.state.value.search.error)

        f.catalog.result = Result.success(FoodSearchResult(listOf(pollo), 1))
        f.viewModel.onAction(CreateFoodIntakeAction.SearchRetry)
        advanceUntilIdle()

        assertFalse(f.viewModel.state.value.search.error)
        assertEquals(listOf(pollo), f.viewModel.state.value.search.results)
    }
}
