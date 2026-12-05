package ar.com.ingenieriaalimentacion.presentation.feature.food.create_food_outflow

import ar.com.ingenieriaalimentacion.domain.model.food.FoodOutflowError
import ar.com.ingenieriaalimentacion.domain.model.food.baseMeasure
import ar.com.ingenieriaalimentacion.presentation.common.formatQuantity
import ar.com.ingenieriaalimentacion.presentation.common.formatQuantityWithUnit

/**
 * A base-unit stock [quantity] as copy for this line: bare when the line is typed in the base unit
 * (its field suffix already names it), with the base unit otherwise ("0,3 kg" next to a "g" field).
 */
internal fun FoodOutflowLine.availableLabel(quantity: String = stock.quantity): String =
    if (measure == stock.unit.baseMeasure) formatQuantity(quantity) else formatQuantityWithUnit(quantity, stock.unit)

internal fun FoodOutflowError.toUserMessage(lines: List<FoodOutflowLine>): String = when (this) {
    is FoodOutflowError.InsufficientStock -> {
        val line = lines.firstOrNull { it.stock.foodId == foodId }
        val name = line?.stock?.foodName ?: "Ese alimento"
        val amount = line?.availableLabel(available) ?: formatQuantity(available)
        "$name ya no tiene stock suficiente. Disponible: $amount."
    }
    FoodOutflowError.EstablishmentAccessDenied -> "No tenés acceso a ese establecimiento."
    FoodOutflowError.EstablishmentNotFound -> "El establecimiento no existe."
    FoodOutflowError.FoodNotFound -> "Un alimento del egreso ya no está en el catálogo."
    FoodOutflowError.InvalidData -> "Revisá los datos del egreso e intentá nuevamente."
    is FoodOutflowError.UnconvertibleQuantity -> {
        val name = lines.firstOrNull { it.stock.foodId == foodId }?.stock?.foodName ?: "Un alimento"
        "Revisá la cantidad de $name: no se pudo convertir a la unidad del alimento."
    }
    FoodOutflowError.Network -> "No se pudo enviar. Revisá tu conexión."
    FoodOutflowError.Unauthorized -> "Tu sesión expiró. Iniciá sesión nuevamente."
    is FoodOutflowError.Unknown -> "Ocurrió un error inesperado. Intentá nuevamente."
}
