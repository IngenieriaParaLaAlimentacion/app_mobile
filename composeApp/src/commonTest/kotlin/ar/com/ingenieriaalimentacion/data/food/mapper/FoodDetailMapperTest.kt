package ar.com.ingenieriaalimentacion.data.food.mapper

import ar.com.ingenieriaalimentacion.data.food.dto.FoodDetailDto
import ar.com.ingenieriaalimentacion.data.food.dto.FoodMeasureDto
import ar.com.ingenieriaalimentacion.data.food.dto.IdentifierRefDto
import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FoodDetailMapperTest {
    private val category = IdentifierRefDto("c1", "Cereales")

    @Test fun detailUsesStrictBaseUnit() {
        assertEquals(FoodUnit.Litros, FoodDetailDto("f1", "A1", "Aceite", "litros", category).toDomain().unit)
        assertFailsWith<IllegalStateException> {
            FoodDetailDto("f1", "A1", "Aceite", "bultos", category).toDomain()
        }
    }

    @Test fun detailMapsAdvertisedMeasures() {
        val food = FoodDetailDto(
            "f1", "A1", "Aceite", "litros", category,
            measures = listOf(FoodMeasureDto("cucharada", JsonPrimitive("0.015"))),
        ).toDomain()

        assertEquals(
            listOf(FoodMeasure(EntryMeasure.Litros, "1"), FoodMeasure(EntryMeasure.Cucharada, "0.015")),
            food.measures,
        )
        assertEquals(emptyList(), FoodDetailDto("f1", "A1", "Aceite", "litros", category).toDomain().measures)
    }
}
