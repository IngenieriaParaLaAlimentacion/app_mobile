package ar.com.ingenieriaalimentacion.domain.util

import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import ar.com.ingenieriaalimentacion.domain.model.food.baseMeasure

private data class PrintedUnit(val base: FoodUnit, val extraScale: Int)
private val decimalText = Regex("^[0-9]+(\\.[0-9]+)?$")

/** Entry measure a receipt's printed unit text names, or null for any token not in the table. */
fun printedEntryMeasure(rawUnitText: String?): EntryMeasure? =
    when (rawUnitText?.trim()?.lowercase()?.removeSuffix(".")) {
        "kg", "kilo", "kilos", "kilogramo", "kilogramos" -> EntryMeasure.Kilogramos
        "g", "gr", "gramo", "gramos" -> EntryMeasure.Gramos
        "l", "lt", "lts", "litro", "litros" -> EntryMeasure.Litros
        "ml", "mililitro", "mililitros" -> EntryMeasure.Mililitros
        "u", "un", "unidad", "unidades" -> EntryMeasure.Unidades
        else -> null
    }

/** Returns a suggestion only when the printed measurement converts exactly into the food's base unit. */
fun exactReceiptPrefill(rawQuantity: String?, rawUnitText: String?, baseUnit: FoodUnit): String? {
    val raw = rawQuantity?.trim() ?: return null
    if (raw.length > 64 || !decimalText.matches(raw)) return null
    val printed = when (printedEntryMeasure(rawUnitText)) {
        EntryMeasure.Kilogramos -> PrintedUnit(FoodUnit.Kilogramos, 0)
        EntryMeasure.Gramos -> PrintedUnit(FoodUnit.Kilogramos, 3)
        EntryMeasure.Litros -> PrintedUnit(FoodUnit.Litros, 0)
        EntryMeasure.Mililitros -> PrintedUnit(FoodUnit.Litros, 3)
        EntryMeasure.Unidades -> PrintedUnit(FoodUnit.Unidades, 0)
        else -> return null
    }
    if (printed.base != baseUnit) return null

    val fractional = raw.substringAfter('.', "")
    var digits = (raw.substringBefore('.') + fractional).trimStart('0')
    if (digits.isEmpty()) return null
    var scale = fractional.length + printed.extraScale
    while (scale > 0 && digits.endsWith('0')) {
        digits = digits.dropLast(1)
        scale--
    }
    if (scale > 3 || (baseUnit == FoodUnit.Unidades && scale != 0)) return null
    val wholeLength = digits.length - scale
    val whole = if (wholeLength > 0) digits.take(wholeLength) else "0"
    if (whole.length > 7) return null
    val remainder = when {
        scale == 0 -> ""
        wholeLength > 0 -> digits.drop(wholeLength)
        else -> digits.padStart(scale, '0')
    }
    return if (scale == 0) whole else "$whole.$remainder"
}

/** A receipt line's suggested entry: the [quantity] to show and the [measure] it is typed in. */
data class ReceiptMeasurePrefill(val measure: EntryMeasure, val quantity: String)

/**
 * Suggests the entry for a receipt line whose food is known.
 *
 * When the printed unit is a measure the food advertises in [measures] (other than its base), the
 * printed number is kept verbatim in that measure ("500 g" stays 500 gramos), provided it is a valid
 * entry and converts to a registrable amount. Otherwise it falls back to [exactReceiptPrefill] in
 * the base measure; null when neither applies.
 */
fun receiptMeasurePrefill(
    rawQuantity: String?,
    rawUnitText: String?,
    baseUnit: FoodUnit,
    measures: List<FoodMeasure>,
): ReceiptMeasurePrefill? {
    val printed = printedEntryMeasure(rawUnitText)
    val raw = rawQuantity?.trim()
    if (printed != null && printed != baseUnit.baseMeasure && raw != null) {
        val factor = measures.firstOrNull { it.measure == printed }?.basePerMeasure
        val quantity = normalizedEntryQuantity(raw, printed)
        if (factor != null && quantity != null &&
            previewBaseQuantity(quantity, factor, baseUnit) is BaseQuantityPreview.Converted
        ) {
            return ReceiptMeasurePrefill(printed, quantity)
        }
    }
    return exactReceiptPrefill(rawQuantity, rawUnitText, baseUnit)
        ?.let { ReceiptMeasurePrefill(baseUnit.baseMeasure, it) }
}

/** [raw] normalized as the quantity sanitizer would accept it for [measure], or null. */
private fun normalizedEntryQuantity(raw: String, measure: EntryMeasure): String? {
    if (raw.length > 64 || !decimalText.matches(raw)) return null
    val whole = raw.substringBefore('.').trimStart('0').ifEmpty { "0" }
    val fraction = raw.substringAfter('.', "").trimEnd('0')
    if (whole.length > MAX_QUANTITY_INTEGER_DIGITS || fraction.length > MAX_QUANTITY_DECIMALS) return null
    if (measure == EntryMeasure.Unidades && fraction.isNotEmpty()) return null
    if (whole == "0" && fraction.isEmpty()) return null
    return if (fraction.isEmpty()) whole else "$whole.$fraction"
}
