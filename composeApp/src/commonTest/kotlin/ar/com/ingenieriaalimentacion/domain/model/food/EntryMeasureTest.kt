package ar.com.ingenieriaalimentacion.domain.model.food

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntryMeasureTest {
    @Test fun resolvesEveryWireValue() {
        val wire = listOf(
            "gramos", "kilogramos", "mililitros", "litros", "unidades", "taza", "vaso", "cucharon",
            "cucharada", "cuchara_postre", "cucharadita",
        )
        assertEquals(EntryMeasure.entries.size, wire.size)
        wire.forEach { assertEquals(it, EntryMeasure.fromWire(it)?.wireValue) }
        assertEquals(EntryMeasure.CucharaPostre, EntryMeasure.fromWire("cuchara_postre"))
    }

    @Test fun unknownOrMissingWireValueIsNull() {
        assertNull(EntryMeasure.fromWire("puñado"))
        assertNull(EntryMeasure.fromWire("Gramos"))
        assertNull(EntryMeasure.fromWire(null))
    }

    @Test fun baseUnitsMapToTheirMeasure() {
        assertEquals(EntryMeasure.Kilogramos, FoodUnit.Kilogramos.baseMeasure)
        assertEquals(EntryMeasure.Litros, FoodUnit.Litros.baseMeasure)
        assertEquals(EntryMeasure.Unidades, FoodUnit.Unidades.baseMeasure)
    }

    @Test fun optionLabelsShowAbbreviationOrCapacity() {
        assertEquals("Taza (250 ml)", EntryMeasure.Taza.optionLabel)
        assertEquals("Cuchara de postre (10 ml)", EntryMeasure.CucharaPostre.optionLabel)
        assertEquals("Gramos (g)", EntryMeasure.Gramos.optionLabel)
        assertEquals("Unidades (u)", EntryMeasure.Unidades.optionLabel)
    }

    @Test fun householdMeasuresAgreeInNumber() {
        assertEquals("taza", EntryMeasure.Taza.unitTextFor("1"))
        assertEquals("tazas", EntryMeasure.Taza.unitTextFor("2"))
        assertEquals("tazas", EntryMeasure.Taza.unitTextFor("1,5"))
        assertEquals("kg", EntryMeasure.Kilogramos.unitTextFor("1"))
        assertEquals("g", EntryMeasure.Gramos.unitTextFor("500"))
        assertEquals("u", EntryMeasure.Unidades.unitTextFor("1"))
        assertTrue(EntryMeasure.Cucharadita.isHousehold)
        assertFalse(EntryMeasure.Mililitros.isHousehold)
    }

    @Test fun basePerMeasureDefaultsToOneForTheBaseMeasure() {
        val measures = listOf(FoodMeasure(EntryMeasure.Unidades, "0.2"))
        assertEquals("0.2", measures.basePerMeasure(EntryMeasure.Unidades, FoodUnit.Kilogramos))
        assertEquals("1", measures.basePerMeasure(EntryMeasure.Kilogramos, FoodUnit.Kilogramos))
        assertNull(measures.basePerMeasure(EntryMeasure.Taza, FoodUnit.Kilogramos))
        assertEquals("1", emptyList<FoodMeasure>().basePerMeasure(EntryMeasure.Litros, FoodUnit.Litros))
    }
}
