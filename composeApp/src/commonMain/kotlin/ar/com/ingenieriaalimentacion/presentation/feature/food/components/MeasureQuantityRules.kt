package ar.com.ingenieriaalimentacion.presentation.feature.food.components

import ar.com.ingenieriaalimentacion.core.validation.Rules
import ar.com.ingenieriaalimentacion.core.validation.TextFieldState
import ar.com.ingenieriaalimentacion.core.validation.Validator
import ar.com.ingenieriaalimentacion.core.validation.onChange
import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import ar.com.ingenieriaalimentacion.domain.model.food.baseMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.basePerMeasure
import ar.com.ingenieriaalimentacion.domain.util.BaseQuantityPreview
import ar.com.ingenieriaalimentacion.domain.util.previewBaseQuantity
import ar.com.ingenieriaalimentacion.domain.util.sanitizeForMeasure
import ar.com.ingenieriaalimentacion.presentation.common.formatQuantityWithUnit

/**
 * The field after its line switches to [measure]: the value is kept if it is already a valid entry
 * for it, else cleared (a "12.5" switched to `unidades` is not silently turned into "125").
 */
internal fun TextFieldState.switchedTo(measure: EntryMeasure, validator: Validator): TextFieldState =
    onChange(if (sanitizeForMeasure(value, measure) == value) value else "", validator)

/** `true` when [measure] is one the line may use: the base, or one [measures] advertises. */
internal fun isSelectable(measure: EntryMeasure, baseUnit: FoodUnit, measures: List<FoodMeasure>): Boolean =
    measure == baseUnit.baseMeasure || measures.any { it.measure == measure }

/**
 * The measure the request carries: null when the line is in its base unit, or when the backend did
 * not advertise measures for the food (an old backend would ignore the key and read the quantity
 * as base units).
 */
internal fun wireMeasure(
    selected: EntryMeasure,
    baseUnit: FoodUnit,
    measures: List<FoodMeasure>,
): EntryMeasure? = selected.takeIf { measures.isNotEmpty() && it != baseUnit.baseMeasure }

/** Conversion of [quantity] typed in [measure]; null when [measure] is the base unit. */
internal fun previewFor(
    quantity: String,
    measure: EntryMeasure,
    baseUnit: FoodUnit,
    measures: List<FoodMeasure>,
): BaseQuantityPreview? {
    if (measure == baseUnit.baseMeasure) return null
    val factor = measures.basePerMeasure(measure) ?: return BaseQuantityPreview.Invalid
    return previewBaseQuantity(quantity, factor, baseUnit)
}

/** "≈ 0,6 kg" under the field, or null when there is nothing to preview. */
internal fun previewLabel(
    quantity: String,
    measure: EntryMeasure,
    baseUnit: FoodUnit,
    measures: List<FoodMeasure>,
): String? = (previewFor(quantity, measure, baseUnit, measures) as? BaseQuantityPreview.Converted)
    ?.let { "≈ ${formatQuantityWithUnit(it.quantity, baseUnit)}" }

/** Copy for a conversion that rounds to zero, client- or server-detected. */
private fun roundsToZeroMessage(baseUnit: FoodUnit): String {
    val quantum = if (baseUnit == FoodUnit.Unidades) "1" else "0,001"
    return "Equivale a menos de $quantum ${baseUnit.baseMeasure.unitTextFor(quantum)}. " +
        "Ingresá más cantidad o elegí otra medida."
}

/** Copy for a conversion [preview] that cannot be registered; null when it can (or is not one). */
internal fun conversionMessage(preview: BaseQuantityPreview?, baseUnit: FoodUnit): String? =
    when (preview) {
        BaseQuantityPreview.RoundsToZero -> roundsToZeroMessage(baseUnit)
        BaseQuantityPreview.OverMax ->
            "Equivale a más de 9.999.999,999 ${baseUnit.baseMeasure.unitTextFor("9.999.999,999")}."
        null, is BaseQuantityPreview.Converted, BaseQuantityPreview.Invalid -> null
    }

/**
 * Quantity rule for a line typed in [measure]: [integer] for `unidades`, else [decimal], then the
 * conversion check of a non-base measure. A blank or malformed value is the first rule's to report.
 */
internal fun measureQuantityValidator(
    measure: EntryMeasure,
    baseUnit: FoodUnit,
    measures: List<FoodMeasure>,
    integer: Validator,
    decimal: Validator,
): Validator = Rules.of(
    if (measure == EntryMeasure.Unidades) integer else decimal,
    { raw -> conversionMessage(previewFor(raw, measure, baseUnit, measures), baseUnit) },
)

/**
 * Forces the server's 422 unconvertible-quantity copy onto a line's field until its next change,
 * blur or submit.
 */
internal fun TextFieldState.withUnconvertibleError(baseUnit: FoodUnit, roundsToZero: Boolean): TextFieldState {
    val message = if (roundsToZero) {
        roundsToZeroMessage(baseUnit)
    } else {
        "No se puede registrar esta cantidad en esa medida. Elegí otra medida."
    }
    return copy(error = message, forceShow = true, isFocused = false)
}
