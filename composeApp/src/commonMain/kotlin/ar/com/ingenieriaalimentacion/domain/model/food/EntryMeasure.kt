package ar.com.ingenieriaalimentacion.domain.model.food

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A measure a quantity can be typed in: the three base units, their metric siblings, `unidades`,
 * and six household measures. [wireValue] is the backend `EntryMeasure` value.
 *
 * Labels are Spanish UI copy: [shortLabel] is the suffix inside the quantity field (a symbol for
 * metric measures, a word otherwise), [singular] /
 * [plural] are used when rendering a typed quantity, and [capacityMl] is the household capacity
 * shown in the picker (null for metric measures and `unidades`).
 *
 * `@Serializable` because it is reachable from [FoodMovement] through [EnteredQuantity], whose JSON
 * *is* the cached `CachedActivityItem.payloadJson`.
 */
@Serializable
enum class EntryMeasure(
    val wireValue: String,
    val shortLabel: String,
    val singular: String,
    val plural: String,
    val capacityMl: Int? = null,
) {
    @SerialName("gramos") Gramos("gramos", "g", "gramo", "gramos"),
    @SerialName("kilogramos") Kilogramos("kilogramos", "kg", "kilogramo", "kilogramos"),
    @SerialName("mililitros") Mililitros("mililitros", "ml", "mililitro", "mililitros"),
    @SerialName("litros") Litros("litros", "L", "litro", "litros"),
    @SerialName("unidades") Unidades("unidades", "unidades", "unidad", "unidades"),
    @SerialName("taza") Taza("taza", "taza", "taza", "tazas", 250),
    @SerialName("vaso") Vaso("vaso", "vaso", "vaso", "vasos", 200),
    @SerialName("cucharon") Cucharon("cucharon", "cucharón", "cucharón", "cucharones", 100),
    @SerialName("cucharada") Cucharada("cucharada", "cda.", "cucharada", "cucharadas", 15),
    @SerialName("cuchara_postre") CucharaPostre(
        "cuchara_postre", "c. postre", "cuchara de postre", "cucharas de postre", 10,
    ),
    @SerialName("cucharadita") Cucharadita("cucharadita", "cdta.", "cucharadita", "cucharaditas", 5),
    ;

    /** `true` for the six household measures. */
    val isHousehold: Boolean get() = capacityMl != null

    /** `true` for grams, kilograms, millilitres and litres, which are written as symbols. */
    val isMetric: Boolean get() = !isHousehold && this != Unidades

    /** Picker row title: "Gramos (g)", "Unidades", "Taza (250 ml)". */
    val optionLabel: String
        get() = when {
            capacityMl != null -> "${singular.capitalized()} ($capacityMl ml)"
            isMetric -> "${plural.capitalized()} ($shortLabel)"
            else -> plural.capitalized()
        }

    /**
     * Unit text after a quantity: the symbol for metric measures ("500 g"), the singular/plural
     * word otherwise ("1 unidad", "3 unidades", "2 tazas"). [formattedQuantity] is the already
     * formatted number ("1", "1,5").
     */
    fun unitTextFor(formattedQuantity: String): String = when {
        isMetric -> shortLabel
        formattedQuantity == "1" -> singular
        else -> plural
    }

    companion object {
        /** Lenient wire lookup: null for null or any value this build does not know. */
        fun fromWire(value: String?): EntryMeasure? = entries.firstOrNull { it.wireValue == value }
    }
}

private fun String.capitalized(): String = replaceFirstChar { it.uppercaseChar() }

/** The entry measure equivalent to a base unit. */
val FoodUnit.baseMeasure: EntryMeasure
    get() = when (this) {
        FoodUnit.Unidades -> EntryMeasure.Unidades
        FoodUnit.Kilogramos -> EntryMeasure.Kilogramos
        FoodUnit.Litros -> EntryMeasure.Litros
    }

/**
 * One measure a food accepts and the exact base-unit amount of one of it, as the backend's
 * `base_per_measure` decimal string (papa, `unidades` → "0.2" kg).
 */
data class FoodMeasure(
    val measure: EntryMeasure,
    val basePerMeasure: String,
)

/** Factor for [measure] in this list, or null when the list does not offer it. */
fun List<FoodMeasure>.basePerMeasure(measure: EntryMeasure): String? =
    firstOrNull { it.measure == measure }?.basePerMeasure

/**
 * What the user typed on a persisted movement line, as the server echoes it in `entered`.
 * [quantity] is an exact decimal string.
 */
@Serializable
data class EnteredQuantity(
    val quantity: String,
    val measure: EntryMeasure,
)
