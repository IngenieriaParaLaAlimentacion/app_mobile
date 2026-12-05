package ar.com.ingenieriaalimentacion.domain.model.food

import kotlinx.serialization.Serializable

/**
 * Base unit of a food: the unit its stock balance and every persisted `quantity` are kept in. It
 * comes from the catalog's `base_unit`. A user may type a line in another [EntryMeasure] the food
 * advertises; the server converts it to this unit.
 *
 * `@Serializable` because it is reachable from [FoodMovement], whose JSON *is* the cached
 * `CachedActivityItem.payloadJson`.
 */
@Serializable
enum class FoodUnit {
    Unidades,
    Kilogramos,
    Litros,
    ;

    /** Short label of the base unit, as in "0,6 kg". */
    val shortLabel: String
        get() = when (this) {
            Unidades -> "u"
            Kilogramos -> "kg"
            Litros -> "L"
        }
}

/**
 * A catalog row as the typeahead needs it. [measures] lists the entry measures the food accepts,
 * base unit included; it is empty when the backend does not advertise measures, and then a line
 * can only be typed in [unit].
 */
data class Food(
    val id: String,
    val code: String,
    val name: String,
    val unit: FoodUnit,
    val categoryName: String,
    val measures: List<FoodMeasure> = emptyList(),
)

/**
 * One page of catalog matches. [total] drives the "8 de 143" hint — the dropdown never paginates
 * (the backend orders alphabetically, not by relevance), it asks the user to type more.
 */
data class FoodSearchResult(
    val items: List<Food>,
    val total: Int,
)

/**
 * One SARA 2 food group. The table is structurally bounded (24 rows), which is why the endpoint is
 * unpaginated and the whole list is loaded in one call for the stock filter.
 */
data class FoodCategory(
    val id: String,
    val name: String,
)
