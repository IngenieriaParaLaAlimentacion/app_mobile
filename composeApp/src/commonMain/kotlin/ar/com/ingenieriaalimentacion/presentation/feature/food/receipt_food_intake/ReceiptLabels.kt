package ar.com.ingenieriaalimentacion.presentation.feature.food.receipt_food_intake

import ar.com.ingenieriaalimentacion.domain.model.food.EnteredQuantity
import ar.com.ingenieriaalimentacion.domain.util.printedEntryMeasure
import ar.com.ingenieriaalimentacion.presentation.common.formatEnteredQuantity
import ar.com.ingenieriaalimentacion.presentation.common.formatQuantity

internal fun ReceiptReviewLine.quantityLabel(): String? {
    val raw = rawQuantity?.trim().orEmpty()
    val unit = rawUnitText?.trim().orEmpty()
    val printed = printedEntryMeasure(unit)
    val original = when {
        raw.isBlank() -> unit
        printed != null -> formatEnteredQuantity(EnteredQuantity(raw, printed))
        else -> "${formatQuantity(raw)} $unit".trim()
    }
    val entered = food?.takeIf { quantity.isValid && quantity.value.isNotBlank() }?.let {
        formatEnteredQuantity(EnteredQuantity(quantity.value, measureFor(it)))
    }
    return when {
        original.isBlank() -> if (reviewed) entered else null
        entered != null && entered != original -> "Recibo $original → Ingreso $entered"
        reviewed -> entered
        else -> "Recibo $original"
    }
}
