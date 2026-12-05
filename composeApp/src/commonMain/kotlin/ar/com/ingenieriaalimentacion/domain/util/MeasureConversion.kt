package ar.com.ingenieriaalimentacion.domain.util

import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit

/** Outcome of converting a quantity typed in an entry measure into the food's base unit. */
sealed interface BaseQuantityPreview {
    /**
     * [quantity] is the base-unit amount as a normalized decimal string ("0.600" for kg/L, "3" for
     * unidades); [thousandths] is the same amount × 1000, comparable with a stock balance.
     */
    data class Converted(val quantity: String, val thousandths: Long) : BaseQuantityPreview

    /** The amount rounds to 0 in the base quantum (backend reason `rounds_to_zero`). */
    data object RoundsToZero : BaseQuantityPreview

    /** The amount is above 9.999.999,999 in the base unit. */
    data object OverMax : BaseQuantityPreview

    /** The quantity or the factor is blank, malformed, or not positive. */
    data object Invalid : BaseQuantityPreview
}

/** Largest base-unit line quantity, × 1000 (backend `MAX_LINE_QUANTITY`). */
const val MAX_BASE_QUANTITY_THOUSANDTHS: Long = 9_999_999_999L

private const val MAX_DECIMAL_TEXT_LENGTH = 64
private const val MAX_LONG_SAFE_DIGITS = 18
private val plainDecimal = Regex("^[0-9]+(\\.[0-9]+)?$")

/**
 * Multiplies [quantity] by [basePerMeasure] exactly and rounds half-to-even to the quantum of
 * [baseUnit]: 0.001 for kilogramos and litros, 1 for unidades. A trailing "." on [quantity] is
 * ignored and a leading one reads as "0.", so a value mid-typing ("12.", ".5") previews like the
 * number it stands for.
 */
fun previewBaseQuantity(
    quantity: String,
    basePerMeasure: String,
    baseUnit: FoodUnit,
): BaseQuantityPreview {
    val typed = quantity.trim().trimEnd('.').let { if (it.startsWith('.')) "0$it" else it }
    val amount = parseDecimal(typed) ?: return BaseQuantityPreview.Invalid
    val factor = parseDecimal(basePerMeasure.trim()) ?: return BaseQuantityPreview.Invalid
    if (amount.isZero || factor.isZero) return BaseQuantityPreview.Invalid

    val targetScale = if (baseUnit == FoodUnit.Unidades) 0 else 3
    val unscaled = roundHalfEven(
        digits = multiply(amount.digits, factor.digits),
        scale = amount.scale + factor.scale,
        targetScale = targetScale,
    ) ?: return BaseQuantityPreview.OverMax

    val thousandths = if (targetScale == 3) {
        unscaled
    } else {
        if (unscaled > MAX_BASE_QUANTITY_THOUSANDTHS / 1000) return BaseQuantityPreview.OverMax
        unscaled * 1000
    }
    return when {
        thousandths == 0L -> BaseQuantityPreview.RoundsToZero
        thousandths > MAX_BASE_QUANTITY_THOUSANDTHS -> BaseQuantityPreview.OverMax
        else -> BaseQuantityPreview.Converted(format(unscaled, targetScale), thousandths)
    }
}

/** A non-negative decimal as most-significant-first digits and a count of fractional digits. */
private class ScaledDecimal(val digits: IntArray, val scale: Int) {
    val isZero: Boolean get() = digits.all { it == 0 }
}

private fun parseDecimal(raw: String): ScaledDecimal? {
    if (raw.isEmpty() || raw.length > MAX_DECIMAL_TEXT_LENGTH || !plainDecimal.matches(raw)) return null
    val whole = raw.substringBefore('.')
    val fraction = raw.substringAfter('.', "")
    return ScaledDecimal((whole + fraction).map { it - '0' }.toIntArray(), fraction.length)
}

/** Schoolbook product of two most-significant-first digit arrays. */
private fun multiply(a: IntArray, b: IntArray): IntArray {
    val out = IntArray(a.size + b.size)
    for (i in a.indices.reversed()) {
        for (j in b.indices.reversed()) {
            val sum = a[i] * b[j] + out[i + j + 1]
            out[i + j + 1] = sum % 10
            out[i + j] += sum / 10
        }
    }
    return out
}

/**
 * Rounds `digits × 10^-scale` half-to-even to [targetScale] fractional digits and returns the
 * result × 10^targetScale, or null when it has too many digits for a Long.
 */
private fun roundHalfEven(digits: IntArray, scale: Int, targetScale: Int): Long? {
    val drop = scale - targetScale
    val kept = if (drop > 0) digits.copyOfRange(0, digits.size - drop) else digits + IntArray(-drop)
    val keptText = kept.joinToString("").trimStart('0')
    if (keptText.length > MAX_LONG_SAFE_DIGITS) return null
    var unscaled = keptText.ifEmpty { "0" }.toLong()
    if (drop > 0) {
        val firstDropped = digits[digits.size - drop]
        val sticky = (digits.size - drop + 1 until digits.size).any { digits[it] != 0 }
        val roundUp = firstDropped > 5 ||
            (firstDropped == 5 && (sticky || unscaled % 2 == 1L))
        if (roundUp) unscaled += 1
    }
    return unscaled
}

private fun format(unscaled: Long, scale: Int): String =
    if (scale == 0) {
        unscaled.toString()
    } else {
        "${unscaled / 1000}.${(unscaled % 1000).toString().padStart(3, '0')}"
    }
