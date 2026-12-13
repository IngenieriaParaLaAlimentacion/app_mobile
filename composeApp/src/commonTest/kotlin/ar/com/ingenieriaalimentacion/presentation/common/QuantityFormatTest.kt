package ar.com.ingenieriaalimentacion.presentation.common

import ar.com.ingenieriaalimentacion.domain.model.food.EnteredQuantity
import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class QuantityFormatTest {

    @Test
    fun `trims trailing zeros and uses a comma decimal separator`() {
        assertEquals("0,75", formatQuantity("0.750"))
        assertEquals("12", formatQuantity("12.000"))
        assertEquals("1,005", formatQuantity("1.005"))
        assertEquals("7", formatQuantity("7"))
        assertEquals("0", formatQuantity("0.000"))
    }

    @Test
    fun `keeps the full numeric(10,3) range without a thousands separator`() {
        assertEquals("9999999,999", formatQuantity("9999999.999"))
    }

    @Test
    fun `never rounds to one decimal the way formatMeasure would`() {
        // The regression this formatter exists for: 0,750 kg must not render as 0,8 kg.
        assertEquals("0,75", formatQuantity("0.750"))
        assertEquals("0,749", formatQuantity("0.7499"))
    }

    @Test
    fun `an unparseable value is returned unchanged`() {
        assertEquals("abc", formatQuantity("abc"))
        assertEquals("1.2.3", formatQuantity("1.2.3"))
    }

    @Test
    fun `a negative zero loses its sign`() {
        assertEquals("0", formatQuantity("-0.000"))
        assertEquals("-1,5", formatQuantity("-1.500"))
    }

    @Test
    fun `the unit suffix comes from shortLabel`() {
        assertEquals("0,75 kg", formatQuantityWithUnit("0.750", FoodUnit.Kilogramos))
        assertEquals("12 unidades", formatQuantityWithUnit("12.000", FoodUnit.Unidades))
        assertEquals("1 unidad", formatQuantityWithUnit("1.000", FoodUnit.Unidades))
        assertEquals("1,5 L", formatQuantityWithUnit("1.5", FoodUnit.Litros))
    }

    @Test
    fun `a line typed in another measure shows the typed amount then the base amount`() {
        assertEquals(
            "3 unidades (0,6 kg)",
            formatLineQuantity("0.600", FoodUnit.Kilogramos, EnteredQuantity("3", EntryMeasure.Unidades)),
        )
        assertEquals(
            "2 tazas (0,5 kg)",
            formatLineQuantity("0.500", FoodUnit.Kilogramos, EnteredQuantity("2", EntryMeasure.Taza)),
        )
        assertEquals(
            "1 cucharada (0,015 kg)",
            formatLineQuantity("0.015", FoodUnit.Kilogramos, EnteredQuantity("1", EntryMeasure.Cucharada)),
        )
        assertEquals(
            "500 g (0,5 kg)",
            formatLineQuantity("0.500", FoodUnit.Kilogramos, EnteredQuantity("500", EntryMeasure.Gramos)),
        )
    }

    @Test
    fun `a line without entered, or entered in the base measure, shows only the base amount`() {
        assertEquals("0,6 kg", formatLineQuantity("0.600", FoodUnit.Kilogramos, null))
        assertEquals(
            "0,6 kg",
            formatLineQuantity("0.600", FoodUnit.Kilogramos, EnteredQuantity("0.6", EntryMeasure.Kilogramos)),
        )
    }
}
