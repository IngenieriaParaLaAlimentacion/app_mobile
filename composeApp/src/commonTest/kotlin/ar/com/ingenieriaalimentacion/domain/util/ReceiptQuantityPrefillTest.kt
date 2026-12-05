package ar.com.ingenieriaalimentacion.domain.util

import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReceiptQuantityPrefillTest {
    @Test fun convertsExactPrintedUnits() {
        assertEquals("0.5", exactReceiptPrefill("500", "g", FoodUnit.Kilogramos))
        assertEquals("0.75", exactReceiptPrefill("750", "ml", FoodUnit.Litros))
        assertEquals("3", exactReceiptPrefill("3.000", "un", FoodUnit.Unidades))
        assertEquals("9999999.999", exactReceiptPrefill("9999999.999", "kg", FoodUnit.Kilogramos))
    }

    @Test fun leavesAmbiguousOrInvalidValuesBlank() {
        assertNull(exactReceiptPrefill("2", null, FoodUnit.Unidades))
        assertNull(exactReceiptPrefill("2", "x3", FoodUnit.Unidades))
        assertNull(exactReceiptPrefill("0.5", "g", FoodUnit.Kilogramos))
        assertNull(exactReceiptPrefill("500", "g", FoodUnit.Litros))
        assertNull(exactReceiptPrefill("10000000", "kg", FoodUnit.Kilogramos))
        assertNull(exactReceiptPrefill("0", "kg", FoodUnit.Kilogramos))
        assertNull(exactReceiptPrefill("1.5", "un", FoodUnit.Unidades))
    }

    private val flour = listOf(
        FoodMeasure(EntryMeasure.Kilogramos, "1"),
        FoodMeasure(EntryMeasure.Gramos, "0.001"),
    )
    private val potato = listOf(
        FoodMeasure(EntryMeasure.Kilogramos, "1"),
        FoodMeasure(EntryMeasure.Unidades, "0.2"),
    )

    @Test fun keepsThePrintedMeasureWhenTheFoodAdvertisesIt() {
        assertEquals(
            ReceiptMeasurePrefill(EntryMeasure.Gramos, "500"),
            receiptMeasurePrefill("500", "g", FoodUnit.Kilogramos, flour),
        )
        assertEquals(
            ReceiptMeasurePrefill(EntryMeasure.Unidades, "3"),
            receiptMeasurePrefill("3", "u", FoodUnit.Kilogramos, potato),
        )
        assertEquals(
            ReceiptMeasurePrefill(EntryMeasure.Gramos, "500"),
            receiptMeasurePrefill("0500.0", "gr.", FoodUnit.Kilogramos, flour),
        )
    }

    @Test fun fallsBackToTheExactBasePrefill() {
        assertEquals(
            ReceiptMeasurePrefill(EntryMeasure.Kilogramos, "0.5"),
            receiptMeasurePrefill("500", "g", FoodUnit.Kilogramos, emptyList()),
        )
        assertNull(receiptMeasurePrefill("3", "u", FoodUnit.Kilogramos, emptyList()))
        // Unidades must be whole, and 0.4 g rounds to zero kilograms.
        assertNull(receiptMeasurePrefill("1.5", "u", FoodUnit.Kilogramos, potato))
        assertNull(receiptMeasurePrefill("0.4", "g", FoodUnit.Kilogramos, flour))
        assertEquals(
            ReceiptMeasurePrefill(EntryMeasure.Kilogramos, "2"),
            receiptMeasurePrefill("2", "kg", FoodUnit.Kilogramos, flour),
        )
        assertNull(receiptMeasurePrefill("2", null, FoodUnit.Kilogramos, flour))
    }

    @Test fun readsEveryPrintedUnitToken() {
        mapOf(
            EntryMeasure.Kilogramos to listOf("kg", "kilo", "kilos", "kilogramo", "kilogramos", "KG."),
            EntryMeasure.Gramos to listOf("g", "gr", "gramo", "gramos"),
            EntryMeasure.Litros to listOf("l", "lt", "lts", "litro", "litros"),
            EntryMeasure.Mililitros to listOf("ml", "mililitro", "mililitros"),
            EntryMeasure.Unidades to listOf("u", "un", "unidad", "unidades"),
        ).forEach { (measure, tokens) ->
            tokens.forEach { assertEquals(measure, printedEntryMeasure(it), it) }
        }
        assertNull(printedEntryMeasure("taza"))
        assertNull(printedEntryMeasure(null))
    }
}
