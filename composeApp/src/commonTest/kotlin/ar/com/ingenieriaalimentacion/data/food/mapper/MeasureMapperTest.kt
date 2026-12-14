package ar.com.ingenieriaalimentacion.data.food.mapper

import ar.com.ingenieriaalimentacion.data.food.dto.EnteredQuantityDto
import ar.com.ingenieriaalimentacion.data.food.dto.FoodMeasureDto
import ar.com.ingenieriaalimentacion.domain.model.food.EnteredQuantity
import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MeasureMapperTest {
    private fun dto(measure: String?, factor: String?) =
        FoodMeasureDto(measure, factor?.let(::JsonPrimitive))

    @Test fun absentMeasuresMapToAnEmptyList() {
        assertTrue((null as List<FoodMeasureDto>?).toDomainMeasures(FoodUnit.Kilogramos).isEmpty())
        assertTrue(emptyList<FoodMeasureDto>().toDomainMeasures(FoodUnit.Kilogramos).isEmpty())
    }

    @Test fun keepsUsableEntriesInOrder() {
        val measures = listOf(
            dto("kilogramos", "1"),
            dto("unidades", "0.2"),
            dto("taza", "0.25"),
        ).toDomainMeasures(FoodUnit.Kilogramos)

        assertEquals(
            listOf(
                FoodMeasure(EntryMeasure.Kilogramos, "1"),
                FoodMeasure(EntryMeasure.Unidades, "0.2"),
                FoodMeasure(EntryMeasure.Taza, "0.25"),
            ),
            measures,
        )
    }

    @Test fun dropsUnknownMeasuresAndBadFactors() {
        val measures = listOf(
            dto("kilogramos", "1"),
            dto("puñado", "0.05"),
            dto(null, "0.05"),
            dto("taza", "abc"),
            dto("vaso", "-1"),
            dto("cucharada", "0"),
            dto("cucharadita", "0.000"),
            dto("cucharon", "1e3"),
            dto("gramos", null),
            FoodMeasureDto("mililitros", JsonNull),
        ).toDomainMeasures(FoodUnit.Kilogramos)

        assertEquals(listOf(FoodMeasure(EntryMeasure.Kilogramos, "1")), measures)
    }

    @Test fun aDuplicateKeepsTheFirstEntry() {
        val measures = listOf(
            dto("kilogramos", "1"),
            dto("unidades", "0.2"),
            dto("unidades", "0.3"),
        ).toDomainMeasures(FoodUnit.Kilogramos)

        assertEquals(FoodMeasure(EntryMeasure.Unidades, "0.2"), measures.last())
        assertEquals(2, measures.size)
    }

    @Test fun aMissingBaseMeasureIsPrepended() {
        val measures = listOf(dto("gramos", "0.001")).toDomainMeasures(FoodUnit.Kilogramos)

        assertEquals(
            listOf(FoodMeasure(EntryMeasure.Kilogramos, "1"), FoodMeasure(EntryMeasure.Gramos, "0.001")),
            measures,
        )
    }

    @Test fun allInvalidEntriesMapToAnEmptyList() {
        val measures = listOf(dto("puñado", "1"), dto("taza", "0")).toDomainMeasures(FoodUnit.Litros)

        assertTrue(measures.isEmpty())
    }

    @Test fun aNumberFactorKeepsItsLiteralText() {
        val decoded = Json.decodeFromString<List<FoodMeasureDto>>(
            """[{"measure":"unidades","base_per_measure":0.2},""" +
                """{"measure":"gramos","base_per_measure":"0.01666666666666666666666666667"}]""",
        )

        assertEquals(
            listOf(
                FoodMeasure(EntryMeasure.Kilogramos, "1"),
                FoodMeasure(EntryMeasure.Unidades, "0.2"),
                FoodMeasure(EntryMeasure.Gramos, "0.01666666666666666666666666667"),
            ),
            decoded.toDomainMeasures(FoodUnit.Kilogramos),
        )
    }

    @Test fun enteredMapsOnlyWhenUsable() {
        assertNull((null as EnteredQuantityDto?).toDomain())
        assertNull(EnteredQuantityDto(JsonPrimitive("3"), "puñado").toDomain())
        assertNull(EnteredQuantityDto(JsonPrimitive("abc"), "unidades").toDomain())
        assertNull(EnteredQuantityDto(null, "unidades").toDomain())
        assertEquals(
            EnteredQuantity("3", EntryMeasure.Unidades),
            EnteredQuantityDto(JsonPrimitive("3"), "unidades").toDomain(),
        )
        assertEquals(
            EnteredQuantity("2.5", EntryMeasure.Taza),
            Json.decodeFromString<EnteredQuantityDto>("""{"quantity":2.5,"measure":"taza"}""").toDomain(),
        )
    }
}
