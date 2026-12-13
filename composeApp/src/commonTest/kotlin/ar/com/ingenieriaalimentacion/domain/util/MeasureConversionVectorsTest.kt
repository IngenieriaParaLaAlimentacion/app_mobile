package ar.com.ingenieriaalimentacion.domain.util

import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Runs the backend's shared conversion vectors through [previewBaseQuantity], so the
 * preview always matches the quantity the server stores.
 */
class MeasureConversionVectorsTest {
    @Test fun previewMatchesEveryBackendVector() {
        val vectors = Json.parseToJsonElement(VECTORS_JSON).jsonObject.getValue("vectors").jsonArray
        assertTrue(vectors.isNotEmpty())
        vectors.forEach { element ->
            val row = element.jsonObject.mapValues { it.value.jsonPrimitive.content }
            val unit = when (val baseUnit = row.getValue("base_unit")) {
                "kilogramos" -> FoodUnit.Kilogramos
                "litros" -> FoodUnit.Litros
                "unidades" -> FoodUnit.Unidades
                else -> error("Unknown base unit $baseUnit")
            }
            val actual = previewBaseQuantity(row.getValue("quantity"), row.getValue("base_per_measure"), unit)
            val expected = row.getValue("expected")
            val label = "vector $row"
            when (expected) {
                "rounds_to_zero" -> assertEquals(BaseQuantityPreview.RoundsToZero, actual, label)
                "exceeds_max_quantity" -> assertEquals(BaseQuantityPreview.OverMax, actual, label)
                else -> {
                    val converted = actual as? BaseQuantityPreview.Converted
                        ?: error("$label: expected $expected, got $actual")
                    assertEquals(thousandthsOf(expected), converted.thousandths, label)
                }
            }
        }
    }

    /** Exact amount × 1000 of a plain decimal string with at most three decimals. */
    private fun thousandthsOf(decimal: String): Long {
        val whole = decimal.substringBefore('.')
        val fraction = decimal.substringAfter('.', "").padEnd(3, '0')
        require(fraction.length == 3) { "More than three decimals: $decimal" }
        return (whole + fraction).toLong()
    }
}

// Verbatim copy of backend tests/unit/food/measure_conversion_vectors.json.
// Refresh it whenever that file changes.
private const val VECTORS_JSON = """{
  "source": "backend tests/unit/food/measure_conversion_vectors.json. Copy verbatim; refresh every copy whenever this file changes.",
  "rule": "expected = quantity * base_per_measure, multiplied exactly, rounded once half-to-even to 0.001 (kilogramos, litros) or 1 (unidades); rounds_to_zero when the result is 0, exceeds_max_quantity when it is above 9999999.999",
  "vectors": [
    {"base_per_measure": "0.0005", "quantity": "1", "base_unit": "kilogramos", "expected": "rounds_to_zero"},
    {"base_per_measure": "0.0005", "quantity": "3", "base_unit": "kilogramos", "expected": "0.002"},
    {"base_per_measure": "0.0005", "quantity": "5", "base_unit": "kilogramos", "expected": "0.002"},
    {"base_per_measure": "0.0005", "quantity": "3", "base_unit": "litros", "expected": "0.002"},
    {"base_per_measure": "0.0005", "quantity": "5", "base_unit": "litros", "expected": "0.002"},
    {"base_per_measure": "0.5", "quantity": "1", "base_unit": "unidades", "expected": "rounds_to_zero"},
    {"base_per_measure": "0.5", "quantity": "3", "base_unit": "unidades", "expected": "2"},
    {"base_per_measure": "0.5", "quantity": "5", "base_unit": "unidades", "expected": "2"},
    {"base_per_measure": "0.01666666666666666666666666667", "quantity": "10", "base_unit": "unidades", "expected": "rounds_to_zero"},
    {"base_per_measure": "0.01666666666666666666666666667", "quantity": "30", "base_unit": "unidades", "expected": "1"},
    {"base_per_measure": "0.01666666666666666666666666667", "quantity": "60", "base_unit": "unidades", "expected": "1"},
    {"base_per_measure": "0.01666666666666666666666666667", "quantity": "90", "base_unit": "unidades", "expected": "2"},
    {"base_per_measure": "0.01666666666666666666666666667", "quantity": "150", "base_unit": "unidades", "expected": "3"},
    {"base_per_measure": "16.66666666666666666666666667", "quantity": "1", "base_unit": "unidades", "expected": "17"},
    {"base_per_measure": "16.66666666666666666666666667", "quantity": "0.03", "base_unit": "unidades", "expected": "1"},
    {"base_per_measure": "16.66666666666666666666666667", "quantity": "0.09", "base_unit": "unidades", "expected": "2"},
    {"base_per_measure": "0.0009708737864077669902912621359", "quantity": "0.5", "base_unit": "litros", "expected": "rounds_to_zero"},
    {"base_per_measure": "0.0009708737864077669902912621359", "quantity": "1", "base_unit": "litros", "expected": "0.001"},
    {"base_per_measure": "0.0009708737864077669902912621359", "quantity": "515", "base_unit": "litros", "expected": "0.500"},
    {"base_per_measure": "0.0009708737864077669902912621359", "quantity": "1030", "base_unit": "litros", "expected": "1.000"},
    {"base_per_measure": "0.0009708737864077669902912621359", "quantity": "1545", "base_unit": "litros", "expected": "1.500"},
    {"base_per_measure": "0.9708737864077669902912621359", "quantity": "1", "base_unit": "litros", "expected": "0.971"},
    {"base_per_measure": "0.9708737864077669902912621359", "quantity": "2.06", "base_unit": "litros", "expected": "2.000"},
    {"base_per_measure": "0.9708737864077669902912621359", "quantity": "9999999.999", "base_unit": "litros", "expected": "9708737.863"},
    {"base_per_measure": "1", "quantity": "9999999.999", "base_unit": "kilogramos", "expected": "9999999.999"},
    {"base_per_measure": "1", "quantity": "10000000", "base_unit": "kilogramos", "expected": "exceeds_max_quantity"},
    {"base_per_measure": "0.001", "quantity": "9999999999", "base_unit": "kilogramos", "expected": "9999999.999"},
    {"base_per_measure": "1", "quantity": "9999999.999", "base_unit": "litros", "expected": "9999999.999"},
    {"base_per_measure": "1", "quantity": "10000000", "base_unit": "litros", "expected": "exceeds_max_quantity"},
    {"base_per_measure": "20", "quantity": "499999.97", "base_unit": "unidades", "expected": "9999999"},
    {"base_per_measure": "20", "quantity": "500000", "base_unit": "unidades", "expected": "exceeds_max_quantity"},
    {"base_per_measure": "1", "quantity": "9999999", "base_unit": "unidades", "expected": "9999999"},
    {"base_per_measure": "1", "quantity": "9999999.5", "base_unit": "unidades", "expected": "exceeds_max_quantity"},
    {"base_per_measure": "1", "quantity": "10000000", "base_unit": "unidades", "expected": "exceeds_max_quantity"},
    {"base_per_measure": "0.001", "quantity": "0.499", "base_unit": "kilogramos", "expected": "rounds_to_zero"},
    {"base_per_measure": "0.001", "quantity": "0.5", "base_unit": "kilogramos", "expected": "rounds_to_zero"},
    {"base_per_measure": "0.001", "quantity": "0.501", "base_unit": "kilogramos", "expected": "0.001"},
    {"base_per_measure": "0.001", "quantity": "1.5", "base_unit": "kilogramos", "expected": "0.002"},
    {"base_per_measure": "0.001", "quantity": "2.5", "base_unit": "kilogramos", "expected": "0.002"},
    {"base_per_measure": "0.02", "quantity": "25", "base_unit": "unidades", "expected": "rounds_to_zero"},
    {"base_per_measure": "0.02", "quantity": "26", "base_unit": "unidades", "expected": "1"},
    {"base_per_measure": "0.01666666666666666666666666667", "quantity": "1234567.891", "base_unit": "unidades", "expected": "20576"},
    {"base_per_measure": "0.9708737864077669902912621359", "quantity": "1234567.891", "base_unit": "litros", "expected": "1198609.603"},
    {"base_per_measure": "0.0009708737864077669902912621359", "quantity": "9999999.999", "base_unit": "litros", "expected": "9708.738"},
    {"base_per_measure": "0.2", "quantity": "9999999.999", "base_unit": "kilogramos", "expected": "2000000.000"},
    {"base_per_measure": "1", "quantity": "2.5", "base_unit": "kilogramos", "expected": "2.500"},
    {"base_per_measure": "0.001", "quantity": "500", "base_unit": "kilogramos", "expected": "0.500"},
    {"base_per_measure": "0.2", "quantity": "3", "base_unit": "kilogramos", "expected": "0.600"},
    {"base_per_measure": "1", "quantity": "1.5", "base_unit": "litros", "expected": "1.500"},
    {"base_per_measure": "0.0009708737864077669902912621359", "quantity": "250", "base_unit": "litros", "expected": "0.243"},
    {"base_per_measure": "0.9708737864077669902912621359", "quantity": "0.5", "base_unit": "litros", "expected": "0.485"},
    {"base_per_measure": "0.001", "quantity": "750", "base_unit": "litros", "expected": "0.750"},
    {"base_per_measure": "0.25", "quantity": "2", "base_unit": "litros", "expected": "0.500"},
    {"base_per_measure": "0.2", "quantity": "1", "base_unit": "litros", "expected": "0.200"},
    {"base_per_measure": "0.1", "quantity": "3", "base_unit": "litros", "expected": "0.300"},
    {"base_per_measure": "0.015", "quantity": "2", "base_unit": "litros", "expected": "0.030"},
    {"base_per_measure": "0.01", "quantity": "3", "base_unit": "litros", "expected": "0.030"},
    {"base_per_measure": "0.005", "quantity": "1", "base_unit": "litros", "expected": "0.005"},
    {"base_per_measure": "0.01", "quantity": "2", "base_unit": "kilogramos", "expected": "0.020"},
    {"base_per_measure": "0.004", "quantity": "3", "base_unit": "kilogramos", "expected": "0.012"},
    {"base_per_measure": "1", "quantity": "6", "base_unit": "unidades", "expected": "6"},
    {"base_per_measure": "0.02", "quantity": "600", "base_unit": "unidades", "expected": "12"},
    {"base_per_measure": "0.02", "quantity": "125", "base_unit": "unidades", "expected": "2"},
    {"base_per_measure": "20", "quantity": "1.5", "base_unit": "unidades", "expected": "30"}
  ]
}
"""
