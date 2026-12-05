package ar.com.ingenieriaalimentacion.presentation.feature.food.create_food_outflow

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.ingenieriaalimentacion.core.validation.Rules
import ar.com.ingenieriaalimentacion.core.validation.TextFieldState
import ar.com.ingenieriaalimentacion.core.validation.Validator
import ar.com.ingenieriaalimentacion.core.validation.onChange
import ar.com.ingenieriaalimentacion.core.validation.onFocus
import ar.com.ingenieriaalimentacion.core.validation.showError
import ar.com.ingenieriaalimentacion.data.network.connectivity.ConnectivityObserver
import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodOutflowError
import ar.com.ingenieriaalimentacion.domain.model.food.FoodOutflowFailure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodStockFilters
import ar.com.ingenieriaalimentacion.domain.model.food.FoodStockItem
import ar.com.ingenieriaalimentacion.domain.model.food.NewFoodOutflow
import ar.com.ingenieriaalimentacion.domain.model.food.NewFoodOutflowLine
import ar.com.ingenieriaalimentacion.domain.model.food.StockSortOrder
import ar.com.ingenieriaalimentacion.domain.model.food.baseMeasure
import ar.com.ingenieriaalimentacion.domain.model.profile.CurrentEstablishmentResult
import ar.com.ingenieriaalimentacion.domain.usecase.food.CreateFoodOutflowUseCase
import ar.com.ingenieriaalimentacion.domain.usecase.food.GetFoodCategoriesUseCase
import ar.com.ingenieriaalimentacion.domain.usecase.food.GetFoodStockPageUseCase
import ar.com.ingenieriaalimentacion.domain.usecase.profile.ResolveCurrentEstablishmentUseCase
import ar.com.ingenieriaalimentacion.domain.util.BaseQuantityPreview
import ar.com.ingenieriaalimentacion.domain.util.IdGenerator
import ar.com.ingenieriaalimentacion.presentation.common.formatQuantity
import ar.com.ingenieriaalimentacion.presentation.common.formatQuantityWithUnit
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.carryQuantityAcross
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.conversionRule
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.isSelectable
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.previewFor
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.sanitizeForMeasure
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.unconvertibleLineMessage
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.wireMeasure
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.withServerError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

class CreateFoodOutflowViewModel(
    private val createFoodOutflow: CreateFoodOutflowUseCase,
    private val getFoodStockPage: GetFoodStockPageUseCase,
    private val getFoodCategories: GetFoodCategoriesUseCase,
    private val resolveCurrentEstablishment: ResolveCurrentEstablishmentUseCase,
    connectivity: ConnectivityObserver,
    private val idGenerator: IdGenerator,
) : ViewModel() {
    private val _state = MutableStateFlow(
        CreateFoodOutflowState(
            outflowId = idGenerator.newId(),
            occurredAt = TextFieldState(value = todayDigits()),
        ),
    )
    val state = _state.asStateFlow()
    private var stockJob: Job? = null
    private var pendingOutflow: NewFoodOutflow? = null

    init {
        viewModelScope.launch {
            connectivity.isOnline.collect { online ->
                _state.update { it.copy(isOnline = online) }
                if (online && _state.value.selectedEstablishment != null && _state.value.stock.items.isEmpty()) {
                    refreshStock()
                }
            }
        }
        viewModelScope.launch {
            getFoodCategories().onSuccess { categories ->
                _state.update { it.copy(stock = it.stock.copy(categories = categories)) }
            }
        }
        loadEstablishment()
    }

    fun onAction(action: CreateFoodOutflowAction) {
        when (action) {
            CreateFoodOutflowAction.BackClick ->
                _state.update { it.copy(destination = CreateFoodOutflowDestination.Back) }
            CreateFoodOutflowAction.RetryProfile -> loadEstablishment()
            is CreateFoodOutflowAction.OccurredAtChanged -> _state.update {
                it.copy(
                    occurredAt = it.occurredAt.onChange(dateDigits(action.value), occurredAtValidator),
                )
            }
            is CreateFoodOutflowAction.OccurredAtFocusChanged -> _state.update {
                it.copy(occurredAt = it.occurredAt.onFocus(action.focused, occurredAtValidator))
            }
            is CreateFoodOutflowAction.CommentsChanged -> _state.update {
                it.copy(
                    comments = it.comments.onChange(action.value, commentsValidator),
                )
            }
            is CreateFoodOutflowAction.CommentsFocusChanged -> _state.update {
                it.copy(comments = it.comments.onFocus(action.focused, commentsValidator))
            }
            CreateFoodOutflowAction.OutflowCategoryPickerOpen ->
                _state.update { it.copy(showOutflowCategoryPicker = true) }
            CreateFoodOutflowAction.OutflowCategoryPickerDismiss ->
                _state.update { it.copy(showOutflowCategoryPicker = false) }
            is CreateFoodOutflowAction.OutflowCategorySelected -> _state.update { current ->
                current.copy(
                    outflowCategory = action.category,
                    outflowCategoryError = null,
                    showOutflowCategoryPicker = false,
                )
            }
            CreateFoodOutflowAction.StockPickerOpen -> {
                _state.update { it.copy(stock = it.stock.copy(showPicker = true)) }
                if (_state.value.stock.items.isEmpty()) refreshStock()
            }
            CreateFoodOutflowAction.StockPickerDismiss ->
                _state.update { it.copy(stock = it.stock.copy(showPicker = false)) }
            CreateFoodOutflowAction.CategoryPickerOpen ->
                _state.update {
                    it.copy(stock = it.stock.copy(showPicker = false, showCategoryPicker = true))
                }
            CreateFoodOutflowAction.CategoryPickerDismiss ->
                _state.update {
                    it.copy(stock = it.stock.copy(showPicker = true, showCategoryPicker = false))
                }
            is CreateFoodOutflowAction.CategorySelected -> {
                if (action.id != _state.value.stock.selectedCategoryId) {
                    _state.update {
                        it.copy(
                            stock = it.stock.copy(
                                selectedCategoryId = action.id,
                                showPicker = true,
                                showCategoryPicker = false,
                            ),
                        )
                    }
                    refreshStock()
                } else {
                    _state.update {
                        it.copy(stock = it.stock.copy(showPicker = true, showCategoryPicker = false))
                    }
                }
            }
            CreateFoodOutflowAction.RetryStock -> refreshStock()
            CreateFoodOutflowAction.LoadMoreStock -> loadMoreStock()
            is CreateFoodOutflowAction.FoodPicked -> pickFood(action.item)
            is CreateFoodOutflowAction.LineQuantityChanged -> updateLine(action.foodId) { line ->
                val value = sanitizeForMeasure(action.value, line.measure)
                line.copy(quantity = line.quantity.onChange(value, validatorFor(line)))
            }
            is CreateFoodOutflowAction.LineMeasureSelected -> updateLine(action.foodId) { line ->
                if (!isSelectable(action.measure, line.stock.unit, line.stock.measures)) {
                    line
                } else {
                    val next = line.copy(measure = action.measure)
                    next.copy(
                        quantity = next.quantity.onChange(
                            carryQuantityAcross(line.quantity.value, action.measure),
                            validatorFor(next),
                        ),
                    )
                }
            }
            is CreateFoodOutflowAction.LineQuantityFocusChanged -> updateLine(action.foodId) { line ->
                line.copy(quantity = line.quantity.onFocus(action.focused, validatorFor(line)))
            }
            is CreateFoodOutflowAction.LineRemoved -> _state.update {
                it.copy(lines = it.lines.filterNot { line -> line.stock.foodId == action.foodId })
            }
            CreateFoodOutflowAction.Submit -> submit()
        }
    }

    fun clearDestination() = _state.update { it.copy(destination = null) }

    private fun loadEstablishment() {
        _state.update { it.copy(isLoadingProfile = true, profileError = null) }
        viewModelScope.launch {
            when (val result = resolveCurrentEstablishment()) {
                is CurrentEstablishmentResult.Selected -> {
                    _state.update {
                        it.copy(
                            isLoadingProfile = false,
                            selectedEstablishment = result.establishment,
                            profileError = null,
                        )
                    }
                    if (_state.value.isOnline) refreshStock()
                }
                is CurrentEstablishmentResult.NoneSelected,
                is CurrentEstablishmentResult.StaleSelection ->
                    _state.update {
                        it.copy(
                            isLoadingProfile = false,
                            selectedEstablishment = null,
                            profileError = "Elegí un establecimiento en Inicio para registrar un egreso.",
                        )
                    }
                is CurrentEstablishmentResult.LoadFailed ->
                    _state.update {
                        it.copy(
                            isLoadingProfile = false,
                            selectedEstablishment = null,
                            profileError = "No se pudo cargar el establecimiento. Intentá nuevamente.",
                        )
                    }
            }
        }
    }

    private fun refreshStock() {
        val establishment = _state.value.selectedEstablishment ?: return
        if (!_state.value.isOnline) return
        val category = _state.value.stock.selectedCategoryId
        stockJob?.cancel()
        _state.update {
            it.copy(
                stock = it.stock.copy(
                    items = emptyList(),
                    page = 1,
                    hasMore = false,
                    isLoading = true,
                    isLoadingMore = false,
                    error = null,
                ),
            )
        }
        stockJob = viewModelScope.launch {
            getFoodStockPage(
                establishment.id,
                FoodStockFilters(
                    onlyAvailable = true,
                    categoryId = category,
                    sortOrder = StockSortOrder.NameAsc,
                ),
                page = 1,
                pageSize = PAGE_SIZE,
            ).fold(
                onSuccess = { page ->
                    _state.update { current ->
                        if (
                            current.selectedEstablishment?.id == establishment.id &&
                            current.stock.selectedCategoryId == category
                        ) current.copy(
                            stock = current.stock.copy(
                                items = page.items,
                                page = 1,
                                hasMore = page.hasMore,
                                isLoading = false,
                                error = null,
                            ),
                        ) else current
                    }
                },
                onFailure = {
                    _state.update { current ->
                        if (
                            current.selectedEstablishment?.id == establishment.id &&
                            current.stock.selectedCategoryId == category
                        ) current.copy(
                            stock = current.stock.copy(
                                isLoading = false,
                                error = "No pudimos cargar los alimentos disponibles.",
                            ),
                        ) else current
                    }
                },
            )
        }
    }

    private fun loadMoreStock() {
        val current = _state.value
        val establishment = current.selectedEstablishment ?: return
        if (
            !current.isOnline || current.stock.isLoading || current.stock.isLoadingMore ||
            !current.stock.hasMore || current.stock.error != null
        ) return
        val next = current.stock.page + 1
        val category = current.stock.selectedCategoryId
        _state.update { it.copy(stock = it.stock.copy(isLoadingMore = true)) }
        stockJob = viewModelScope.launch {
            getFoodStockPage(
                establishment.id,
                FoodStockFilters(
                    onlyAvailable = true,
                    categoryId = category,
                    sortOrder = StockSortOrder.NameAsc,
                ),
                next,
                PAGE_SIZE,
            ).fold(
                onSuccess = { page ->
                    _state.update { latest ->
                        if (
                            latest.selectedEstablishment?.id == establishment.id &&
                            latest.stock.selectedCategoryId == category &&
                            latest.stock.page == next - 1
                        ) latest.copy(
                            stock = latest.stock.copy(
                                items = latest.stock.items + page.items,
                                page = next,
                                hasMore = page.hasMore,
                                isLoadingMore = false,
                            ),
                        ) else latest
                    }
                },
                onFailure = {
                    _state.update { latest ->
                        if (
                            latest.selectedEstablishment?.id == establishment.id &&
                            latest.stock.selectedCategoryId == category
                        ) latest.copy(stock = latest.stock.copy(isLoadingMore = false)) else latest
                    }
                },
            )
        }
    }

    private fun pickFood(item: FoodStockItem) = _state.update { current ->
        val exists = current.lines.any { it.stock.foodId == item.foodId }
        current.copy(
            lines = if (exists) current.lines else current.lines + FoodOutflowLine(item),
            stock = current.stock.copy(showPicker = false),
        )
    }

    private inline fun updateLine(
        foodId: String,
        crossinline transform: (FoodOutflowLine) -> FoodOutflowLine,
    ) {
        _state.update { current ->
            current.copy(
                lines = current.lines.map { if (it.stock.foodId == foodId) transform(it) else it },
            )
        }
    }

    private fun submit() {
        val current = _state.value
        if (!current.canSubmit) return
        val validated = current.copy(
            occurredAt = current.occurredAt.showError(occurredAtValidator),
            outflowCategoryError = if (current.outflowCategory == null) {
                "Elegí el destino del egreso."
            } else null,
            comments = current.comments.showError(commentsValidator),
            lines = current.lines.map { it.copy(quantity = it.quantity.showError(validatorFor(it))) },
        )
        val outflow = pendingOutflow ?: buildOutflow(validated)
        if (outflow == null) {
            _state.value = validated
            return
        }
        _state.value = validated.copy(isSubmitting = true, submitError = null)
        viewModelScope.launch {
            createFoodOutflow(outflow).fold(
                onSuccess = {
                    pendingOutflow = null
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            isRetryPending = false,
                            submitError = null,
                            destination = CreateFoodOutflowDestination.Saved,
                        )
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    val error = (throwable as? FoodOutflowFailure)?.error
                        ?: FoodOutflowError.Unknown(throwable)
                    val uncertain = error is FoodOutflowError.Network || error is FoodOutflowError.Unknown
                    pendingOutflow = if (uncertain) outflow else null
                    if (error is FoodOutflowError.InsufficientStock) {
                        _state.update { state ->
                            state.copy(
                                lines = state.lines.map { line ->
                                    if (line.stock.foodId == error.foodId) {
                                        line.copy(stock = line.stock.copy(quantity = error.available))
                                    } else {
                                        line
                                    }
                                },
                            )
                        }
                        refreshStock()
                    }
                    if (error is FoodOutflowError.UnconvertibleQuantity) {
                        _state.update { state ->
                            state.copy(
                                lines = state.lines.map { line ->
                                    if (line.stock.foodId != error.foodId) {
                                        line
                                    } else {
                                        line.copy(
                                            quantity = line.quantity.withServerError(
                                                unconvertibleLineMessage(line.stock.unit, error.roundsToZero),
                                            ),
                                        )
                                    }
                                },
                            )
                        }
                    }
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            isRetryPending = uncertain,
                            submitError = error.toUserMessage(it.lines),
                        )
                    }
                },
            )
        }
    }

    private fun buildOutflow(state: CreateFoodOutflowState): NewFoodOutflow? {
        val establishment = state.selectedEstablishment ?: return null
        val date = parseDate(state.occurredAt.value) ?: return null
        val category = state.outflowCategory ?: return null
        if (
            !state.occurredAt.isValid ||
            !state.comments.isValid ||
            state.lines.isEmpty() || state.lines.any { !it.quantity.isValid }
        ) return null
        return NewFoodOutflow(
            id = state.outflowId,
            establishmentId = establishment.id,
            occurredAtEpochMillis = occurredAtMillis(date),
            category = category,
            comments = state.comments.value.trim().takeIf(String::isNotBlank),
            items = state.lines.map {
                NewFoodOutflowLine(
                    foodId = it.stock.foodId,
                    quantity = it.quantity.value.trimEnd('.'),
                    measure = wireMeasure(it.measure, it.stock.unit, it.stock.measures),
                )
            },
        )
    }

    // The stock check compares *base-unit* thousandths: the typed amount itself for a base-unit
    // line, the converted preview (rounded exactly as the server will) for any other measure.
    private fun validatorFor(line: FoodOutflowLine): Validator = { raw ->
        val normalized = raw.trimEnd('.')
        val baseUnit = line.stock.unit
        val typed = decimalThousandths(normalized)
        val available = decimalThousandths(line.stock.quantity)
        val inBase: Long? = when (
            val preview = previewFor(normalized, line.measure, baseUnit, line.stock.measures)
        ) {
            null -> typed
            is BaseQuantityPreview.Converted -> preview.thousandths
            else -> null
        }
        val availableLabel = if (line.measure == baseUnit.baseMeasure) {
            formatQuantity(line.stock.quantity)
        } else {
            formatQuantityWithUnit(line.stock.quantity, baseUnit)
        }
        when {
            raw.isBlank() -> "Ingresá la cantidad."
            line.measure == EntryMeasure.Unidades && normalized.toLongOrNull() == null ->
                "Ingresá una cantidad entera mayor a 0."
            typed == null || typed <= 0L -> "Ingresá una cantidad mayor a 0."
            else -> conversionRule(line.measure, baseUnit, line.stock.measures)(normalized)
                ?: if (available == null || inBase == null || inBase > available) {
                    "Disponible: $availableLabel."
                } else {
                    null
                }
        }
    }

    private fun decimalThousandths(raw: String): Long? {
        val parts = raw.split('.', limit = 2)
        val whole = parts.getOrNull(0)?.toLongOrNull() ?: return null
        val fraction = parts.getOrNull(1).orEmpty().padEnd(3, '0').take(3)
        if (fraction.any { !it.isDigit() }) return null
        return whole * 1_000 + fraction.ifEmpty { "0" }.toLong()
    }

    private val commentsValidator = Rules.of(
        Rules.maxLength(MAX_OUTFLOW_COMMENTS, "Máximo $MAX_OUTFLOW_COMMENTS caracteres."),
    )
    private val occurredAtValidator: Validator = { raw ->
        val date = parseDate(raw)
        when {
            raw.isBlank() -> "Ingresá la fecha."
            raw.length != DATE_DIGITS -> "Formato esperado DD/MM/AAAA."
            date == null -> "Fecha inválida."
            date > today() -> "La fecha no puede ser futura."
            else -> null
        }
    }

    private fun occurredAtMillis(date: LocalDate): Long {
        val zone = TimeZone.currentSystemDefault()
        val now = Clock.System.now()
        return if (date == now.toLocalDateTime(zone).date) {
            now.toEpochMilliseconds()
        } else {
            date.atStartOfDayIn(zone).toEpochMilliseconds()
        }
    }

    private fun today() = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

    private companion object {
        const val PAGE_SIZE = 20
        const val DATE_DIGITS = 8

        fun dateDigits(raw: String) = raw.filter(Char::isDigit).take(DATE_DIGITS)

        fun todayDigits(): String {
            val date = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            return date.day.toString().padStart(2, '0') +
                date.month.number.toString().padStart(2, '0') + date.year
        }

        fun parseDate(raw: String): LocalDate? =
            if (raw.length != DATE_DIGITS || !raw.all(Char::isDigit)) {
                null
            } else {
                runCatching {
                    LocalDate(
                        raw.substring(4).toInt(),
                        raw.substring(2, 4).toInt(),
                        raw.substring(0, 2).toInt(),
                    )
                }.getOrNull()
            }
    }
}
