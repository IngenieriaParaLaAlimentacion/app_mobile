package ar.com.ingenieriaalimentacion.presentation.feature.food.components

import ar.com.ingenieriaalimentacion.core.validation.TextFieldState
import ar.com.ingenieriaalimentacion.core.validation.Validator
import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import ar.com.ingenieriaalimentacion.domain.model.food.baseMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.basePerMeasure
import ar.com.ingenieriaalimentacion.domain.util.BaseQuantityPreview
import ar.com.ingenieriaalimentacion.domain.util.previewBaseQuantity
import ar.com.ingenieriaalimentacion.domain.util.sanitizeIntegerInput
import ar.com.ingenieriaalimentacion.domain.util.sanitizeQuantityInput
import ar.com.ingenieriaalimentacion.presentation.common.formatQuantityWithUnit

/** Sanitizes a keystroke for [measure]: digits only for `unidades`, else a 7+3 decimal. */
internal fun sanitizeForMeasure(raw: String, measure: EntryMeasure): String =
    if (measure == EntryMeasure.Unidades) sanitizeIntegerInput(raw) else sanitizeQuantityInput(raw)

/**
 * The value a line keeps when its measure changes to [measure]: unchanged if it is already a valid
 * entry for it, else cleared (a "12.5" switched to `unidades` is not silently turned into "125").
 */
internal fun carryQuantityAcross(value: String, measure: EntryMeasure): String =
    if (sanitizeForMeasure(value, measure) == value) value else ""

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
    val factor = measures.basePerMeasure(measure, baseUnit) ?: return BaseQuantityPreview.Invalid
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

/** The smallest registrable amount of [baseUnit], as copy: "1 u", "0,001 kg". */
private fun quantumLabel(baseUnit: FoodUnit): String =
    if (baseUnit == FoodUnit.Unidades) "1 ${baseUnit.shortLabel}" else "0,001 ${baseUnit.shortLabel}"

/** Copy for a conversion that rounds to zero, client- or server-detected. */
internal fun roundsToZeroMessage(baseUnit: FoodUnit): String =
    "Equivale a menos de ${quantumLabel(baseUnit)}. Ingresá más cantidad o elegí otra medida."

/** Copy for a server 422 unconvertible-quantity on a line. */
internal fun unconvertibleLineMessage(baseUnit: FoodUnit, roundsToZero: Boolean): String =
    if (roundsToZero) {
        roundsToZeroMessage(baseUnit)
    } else {
        "No se puede registrar esta cantidad en esa medida. Elegí otra medida."
    }

/**
 * Validates the conversion of a non-base measure. Runs after the flow's own quantity rule, so a
 * blank or malformed value is that rule's to report; passes for the base unit.
 */
internal fun conversionRule(
    measure: EntryMeasure,
    baseUnit: FoodUnit,
    measures: List<FoodMeasure>,
): Validator = { raw ->
    when (previewFor(raw, measure, baseUnit, measures)) {
        BaseQuantityPreview.RoundsToZero -> roundsToZeroMessage(baseUnit)
        BaseQuantityPreview.OverMax -> "Equivale a más de 9.999.999,999 ${baseUnit.shortLabel}."
        null, is BaseQuantityPreview.Converted, BaseQuantityPreview.Invalid -> null
    }
}

/** Forces a server-reported [message] onto a field until its next change, blur or submit. */
internal fun TextFieldState.withServerError(message: String): TextFieldState =
    copy(error = message, forceShow = true, isFocused = false)
