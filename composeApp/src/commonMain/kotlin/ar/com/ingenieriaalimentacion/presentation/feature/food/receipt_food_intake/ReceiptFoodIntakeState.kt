package ar.com.ingenieriaalimentacion.presentation.feature.food.receipt_food_intake

import ar.com.ingenieriaalimentacion.core.validation.TextFieldState
import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.Food
import ar.com.ingenieriaalimentacion.domain.model.food.FoodIntakeOrigin
import ar.com.ingenieriaalimentacion.domain.model.food.ReceiptError
import ar.com.ingenieriaalimentacion.domain.model.food.ReceiptSource
import ar.com.ingenieriaalimentacion.domain.model.food.baseMeasure
import ar.com.ingenieriaalimentacion.domain.model.profile.EstablishmentWithStatus
import ar.com.ingenieriaalimentacion.presentation.feature.food.create_food_intake.FoodSearchState

enum class ReceiptStep { Choose, Preview, Processing, Review }

/** [measure] is what [quantity] is typed in; null only while no [food] is resolved. */
data class ReceiptReviewLine(
    val id: Int,
    val description: String?,
    val rawQuantity: String?,
    val rawUnitText: String?,
    val food: Food? = null,
    val quantity: TextFieldState = TextFieldState(),
    val reviewed: Boolean = false,
    val resolutionError: String? = null,
    val measure: EntryMeasure? = null,
) {
    /** The measure [quantity] is typed in once [food] is resolved. */
    fun measureFor(food: Food): EntryMeasure = measure ?: food.unit.baseMeasure
}

data class ReceiptFoodIntakeState(
    val destination: ReceiptFoodIntakeDestination? = null,
    val intakeId: String,
    val step: ReceiptStep = ReceiptStep.Choose,
    val photoToken: Int = 0,
    val photoName: String? = null,
    val photoSize: Int = 0,
    val isLoadingProfile: Boolean = true,
    val selectedEstablishment: EstablishmentWithStatus? = null,
    val profileError: String? = null,
    val source: ReceiptSource = ReceiptSource.Photo,
    val proposalMessage: String? = null,
    val lines: List<ReceiptReviewLine> = emptyList(),
    val search: FoodSearchState = FoodSearchState(),
    val searchLineId: Int? = null,
    val date: TextFieldState = TextFieldState(),
    val comments: TextFieldState = TextFieldState(),
    val originType: FoodIntakeOrigin? = null,
    val isRecurring: Boolean? = null,
    val originError: String? = null,
    val recurrenceError: String? = null,
    val isOnline: Boolean = true,
    val isSubmitting: Boolean = false,
    val submissionLocked: Boolean = false,
    val submitFailureKind: ReceiptError? = null,
    val showDiscardDialog: Boolean = false,
    val error: String? = null,
) {
    val reviewedCount get() = lines.count { it.reviewed }

    val reviewHint: String?
        get() = when {
            !isOnline -> "Necesitás conexión para guardar"
            selectedEstablishment == null -> "Falta el establecimiento"
            !date.isValid || date.value.isBlank() -> "Revisá la fecha de recepción"
            originType == null -> "Elegí el origen del alimento"
            isRecurring == null -> "Elegí el tipo de aporte"
            lines.isEmpty() -> "Agregá un alimento"
            reviewedCount < lines.size -> {
                val pending = lines.first { !it.reviewed }
                val name = pending.description ?: pending.food?.name
                if (name.isNullOrBlank()) "Revisá los alimentos" else "Falta revisar $name"
            }
            !comments.isValid -> "Revisá los comentarios"
            else -> null
        }

    val saved get() = submissionLocked && !isSubmitting && submitFailureKind == null

    val readyToSave get() = canSubmit && reviewHint == null

    val canSubmit get() = step == ReceiptStep.Review && !isSubmitting && isOnline &&
        selectedEstablishment != null && lines.isNotEmpty() && !submissionLocked
}
