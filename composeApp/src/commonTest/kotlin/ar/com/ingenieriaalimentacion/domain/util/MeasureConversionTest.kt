package ar.com.ingenieriaalimentacion.domain.util

import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class MeasureConversionTest {
    private val sixtieth = "0.01666666666666666666666666667"

    @Test fun convertsExactlyToKilogramThousandths() {
        assertEquals(
            BaseQuantityPreview.Converted("0.600", 600),
            previewBaseQuantity("3", "0.2", FoodUnit.Kilogramos),
        )
        assertEquals(
            BaseQuantityPreview.Converted("0.500", 500),
            previewBaseQuantity("500", "0.001", FoodUnit.Kilogramos),
        )
        assertEquals(
            BaseQuantityPreview.Converted("1.250", 1250),
            previewBaseQuantity("5", "0.25", FoodUnit.Litros),
        )
    }

    @Test fun roundsHalfToEven() {
        assertEquals(BaseQuantityPreview.RoundsToZero, previewBaseQuantity("1", "0.0005", FoodUnit.Kilogramos))
        assertEquals(BaseQuantityPreview.Converted("0.002", 2), previewBaseQuantity("3", "0.0005", FoodUnit.Kilogramos))
        assertEquals(BaseQuantityPreview.Converted("0.002", 2), previewBaseQuantity("5", "0.0005", FoodUnit.Kilogramos))
        assertEquals(BaseQuantityPreview.Converted("0.004", 4), previewBaseQuantity("7", "0.0005", FoodUnit.Kilogramos))
        // A non-zero digit past the tie always rounds up.
        assertEquals(BaseQuantityPreview.Converted("0.001", 1), previewBaseQuantity("1", "0.00050001", FoodUnit.Kilogramos))
    }

    @Test fun roundsToWholeUnitsForUnidades() {
        assertEquals(BaseQuantityPreview.Converted("2", 2000), previewBaseQuantity("120", sixtieth, FoodUnit.Unidades))
        assertEquals(BaseQuantityPreview.Converted("1", 1000), previewBaseQuantity("30", sixtieth, FoodUnit.Unidades))
        // 10 g of egg (1 u = 60 g) is a sixth of an egg.
        assertEquals(BaseQuantityPreview.RoundsToZero, previewBaseQuantity("10", sixtieth, FoodUnit.Unidades))
    }

    @Test fun boundsTheResultByTheBackendMaximum() {
        assertEquals(BaseQuantityPreview.OverMax, previewBaseQuantity("9999999", "2", FoodUnit.Kilogramos))
        assertEquals(
            BaseQuantityPreview.Converted("9999999.999", MAX_BASE_QUANTITY_THOUSANDTHS),
            previewBaseQuantity("9999999.999", "1", FoodUnit.Kilogramos),
        )
        assertEquals(BaseQuantityPreview.OverMax, previewBaseQuantity("9999999", "2", FoodUnit.Unidades))
        assertEquals(
            BaseQuantityPreview.OverMax,
            previewBaseQuantity("9999999999", "99999999999999999999", FoodUnit.Kilogramos),
        )
    }

    @Test fun ignoresDanglingDecimalSeparators() {
        assertEquals(
            previewBaseQuantity("12", "0.2", FoodUnit.Kilogramos),
            previewBaseQuantity("12.", "0.2", FoodUnit.Kilogramos),
        )
        assertEquals(
            previewBaseQuantity("0.5", "1", FoodUnit.Kilogramos),
            previewBaseQuantity(".5", "1", FoodUnit.Kilogramos),
        )
    }

    @Test fun rejectsMalformedOrNonPositiveInput() {
        listOf("", "abc", "0", "0.000", "-1", "1e3", "1,5", "1".repeat(65)).forEach {
            assertEquals(BaseQuantityPreview.Invalid, previewBaseQuantity(it, "0.2", FoodUnit.Kilogramos), it)
        }
        listOf("0", "", "-0.2", "abc").forEach {
            assertEquals(BaseQuantityPreview.Invalid, previewBaseQuantity("3", it, FoodUnit.Kilogramos), it)
        }
    }

    @Test fun multipliesTwentyEightDigitFactorsWithoutOverflow() {
        val preview = previewBaseQuantity("9999999.999", "1.234567890123456789012345678", FoodUnit.Kilogramos)
        assertEquals(BaseQuantityPreview.OverMax, preview)

        val small = previewBaseQuantity("999", "0.3333333333333333333333333333", FoodUnit.Kilogramos)
        assertIs<BaseQuantityPreview.Converted>(small)
        assertEquals("333.000", small.quantity)
        assertEquals(333_000L, small.thousandths)
    }
}
