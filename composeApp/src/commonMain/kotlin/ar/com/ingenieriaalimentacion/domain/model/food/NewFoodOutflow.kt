package ar.com.ingenieriaalimentacion.domain.model.food

data class NewFoodOutflow(
    val id: String,
    val establishmentId: String,
    val occurredAtEpochMillis: Long,
    val category: FoodOutflowCategory,
    val comments: String?,
    val items: List<NewFoodOutflowLine>,
)

/** Same contract as [NewFoodIntakeLine]. */
data class NewFoodOutflowLine(
    val foodId: String,
    val quantity: String,
    val measure: EntryMeasure? = null,
)
