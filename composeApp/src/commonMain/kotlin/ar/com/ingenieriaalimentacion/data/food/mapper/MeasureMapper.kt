package ar.com.ingenieriaalimentacion.data.food.mapper

import ar.com.ingenieriaalimentacion.data.food.dto.EnteredQuantityDto
import ar.com.ingenieriaalimentacion.data.food.dto.FoodMeasureDto
import ar.com.ingenieriaalimentacion.domain.model.food.EnteredQuantity
import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import ar.com.ingenieriaalimentacion.domain.model.food.baseMeasure

private val positiveDecimal = Regex("^[0-9]+(\\.[0-9]+)?$")

private fun String.isPositiveDecimal(): Boolean =
    length <= 64 && positiveDecimal.matches(this) && any { it in '1'..'9' }

/**
 * Wire → domain for `measures`. Null (the backend does not ship the feature) and a list with no
 * usable entry both map to an empty list, which the UI reads as "no picker, never send `measure`".
 * Entries with an unknown measure or a non-positive / malformed factor are dropped; duplicates keep
 * the first. A non-empty result always contains [baseUnit]'s measure.
 */
internal fun List<FoodMeasureDto>?.toDomainMeasures(baseUnit: FoodUnit): List<FoodMeasure> {
    if (this == null) return emptyList()
    val parsed = mapNotNull { dto ->
        val measure = EntryMeasure.fromWire(dto.measure) ?: return@mapNotNull null
        val factor = dto.basePerMeasure?.content?.trim()
            ?.takeIf { it.isPositiveDecimal() } ?: return@mapNotNull null
        FoodMeasure(measure, factor)
    }.distinctBy { it.measure }
    if (parsed.isEmpty()) return emptyList()
    val base = baseUnit.baseMeasure
    return if (parsed.any { it.measure == base }) parsed else listOf(FoodMeasure(base, "1")) + parsed
}

/** Wire → domain for `entered`; null when absent, or when its measure or quantity is unusable. */
internal fun EnteredQuantityDto?.toDomain(): EnteredQuantity? {
    if (this == null) return null
    val measure = EntryMeasure.fromWire(measure) ?: return null
    val quantity = quantity?.content?.trim()?.takeIf { it.isPositiveDecimal() } ?: return null
    return EnteredQuantity(quantity = quantity, measure = measure)
}
