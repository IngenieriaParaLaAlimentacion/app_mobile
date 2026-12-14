package ar.com.ingenieriaalimentacion.data.food.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

/**
 * One `measures[]` entry on a catalog or stock row: `{measure, base_per_measure}`. [measure] is a
 * raw string, not an enum, so a value this build does not know is dropped by the mapper instead of
 * failing the page. [basePerMeasure] is a JSON string or number; its literal text is kept.
 */
@Serializable
data class FoodMeasureDto(
    val measure: String? = null,
    @SerialName("base_per_measure") val basePerMeasure: JsonPrimitive? = null,
)

/** `entered` on a persisted movement line: what the user typed, `{quantity, measure}`. */
@Serializable
data class EnteredQuantityDto(
    val quantity: JsonPrimitive? = null,
    val measure: String? = null,
)
