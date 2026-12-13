package ar.com.ingenieriaalimentacion.domain.usecase.measurement

import ar.com.ingenieriaalimentacion.data.measurement.dto.AssessmentDto
import ar.com.ingenieriaalimentacion.data.measurement.mapper.toDomain
import ar.com.ingenieriaalimentacion.domain.model.measurement.AssessmentAlert
import ar.com.ingenieriaalimentacion.domain.model.measurement.AssessmentStatus
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementIndicator
import ar.com.ingenieriaalimentacion.domain.model.measurement.NewMeasurement
import ar.com.ingenieriaalimentacion.domain.model.measurement.StatureMethod
import ar.com.ingenieriaalimentacion.domain.model.subject.Sex
import ar.com.ingenieriaalimentacion.domain.model.subject.SubjectSummary
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.math.abs
import kotlin.time.Instant

class GrowthAssessmentEvaluatorTest {
    private val reference = GrowthReference(
        schemaVersion = 1,
        version = "synthetic-test",
        pediatricMaxMonth = 24,
        references = listOf(
            testReference(MeasurementIndicator.LengthForAge, 23, 80.0, "recumbent", 1.0),
            testReference(MeasurementIndicator.WeightForAge, 23, 8.0),
            testReference(MeasurementIndicator.BmiForAge, 24, 16.0),
            testReference(MeasurementIndicator.HeightForAge, 24, 90.0, "standing"),
        ),
    )
    private val evaluator = GrowthAssessmentEvaluator(reference)

    @Test
    fun separatesInfantIndicatorsAndFlagsBothWhenAppropriate() {
        val measured = Instant.parse("2026-06-12T02:59:00Z")
        val prepare = PrepareMeasurementUseCase(MeasurementAlertEvaluator(evaluator)) { measured }
        val result = prepare(
            subject = subject(LocalDate(2024, 6, 12)),
            establishmentId = "establishment",
            establishmentName = "Escuela",
            weightKg = 5.0,
            heightCm = 55.0,
            statureMethod = StatureMethod.Standing,
        )
        assertEquals(
            listOf(MeasurementIndicator.LengthForAge, MeasurementIndicator.WeightForAge),
            result.reviewIndicators,
        )
        assertEquals(StatureMethod.Standing, result.measurement.statureMethod)
    }

    @Test
    fun switchesIndicatorsAtArgentinaMidnight() {
        val after = Instant.parse("2026-06-12T03:00:00Z")
        val measurement = measurement(
            subject(LocalDate(2024, 6, 12)), after, weight = 10.0, height = 90.0,
        )
        val results = evaluator.evaluate(measurement, after.argentinaDay()).associateBy { it.indicator }
        assertEquals(AssessmentStatus.NotApplicable, results.getValue(MeasurementIndicator.WeightForAge).status)
        assertEquals(AssessmentStatus.Evaluated, results.getValue(MeasurementIndicator.BmiForAge).status)
        assertEquals(AssessmentStatus.Evaluated, results.getValue(MeasurementIndicator.HeightForAge).status)
    }

    @Test
    fun unknownHistoricalPostureUsesTheAgeReference() {
        val before = Instant.parse("2026-06-12T02:59:00Z")
        val original = measurement(subject(LocalDate(2024, 6, 12)), before, weight = 5.9, height = 80.0)
        val results = evaluator.evaluate(original, before.argentinaDay()).associateBy { it.indicator }
        val length = results.getValue(MeasurementIndicator.LengthForAge)
        val weight = results.getValue(MeasurementIndicator.WeightForAge)
        assertEquals(AssessmentStatus.Evaluated, length.status)
        assertEquals(0.0, length.zScore)
        assertNull(length.alert)
        assertEquals(AssessmentStatus.Evaluated, weight.status)
        assertEquals(-2.1, assertNotNull(weight.zScore), 1e-9)
        assertNotNull(weight.alert)
        val aboveCutoff = evaluator.evaluate(original.copy(weightKg = 6.1), before.argentinaDay())
            .first { it.indicator == MeasurementIndicator.WeightForAge }
        assertNull(aboveCutoff.alert)
    }

    @Test
    fun matchesEveryExpectedResultInBundledBackendExamples() {
        val reference = growthReferenceJson.decodeFromString<GrowthReference>(BundledGrowthReference.referenceJson)
        val bundled = GrowthAssessmentEvaluator(reference)
        val cases = growthReferenceJson.decodeFromString<List<GrowthParityCase>>(bundledGrowthParityCasesJson)
        assertTrue(cases.size > 200)
        // The export probes each cut-off exactly. There, JVM and backend libm may disagree by an ulp
        // on log/expm1, which can flip the band; such scores are still compared, their band is not.
        val cutoffs = reference.references.flatMap { table -> table.bands.mapNotNull { it.lower } }.toSet()
        var comparedBands = 0
        for (example in cases) {
            val instant = Instant.parse(example.measuredAt)
            val posture = StatureMethod.entries.firstOrNull { it.wire == example.statureMethod }
            val input = measurement(
                subject(LocalDate.parse(example.birthDate), example.sex), instant, example.weightKg, example.heightCm,
            ).copy(statureMethod = posture)
            val actual = bundled.evaluate(input, instant.argentinaDay())
            assertEquals(example.assessments.map { it.indicator }, actual.map { it.indicator.wire }, "$example")
            for ((expectedDto, result) in example.assessments.zip(actual)) {
                val expected = expectedDto.toDomain()
                val context = "${expected.indicator} in $example"
                assertEquals(expected.status, result.status, context)
                assertEquals(expected.referenceVersion, result.referenceVersion, context)
                val z = expected.zScore
                if (z == null) assertNull(result.zScore, context) else assertEquals(z, assertNotNull(result.zScore), 1e-9, context)
                if (z != null && cutoffs.any { abs(z - it) < 1e-9 }) continue
                comparedBands++
                assertEquals(expected.classification, result.classification, context)
                assertEquals(expected.classificationLabel, result.classificationLabel, context)
                assertEquals(expected.alert, result.alert, context)
            }
        }
        assertTrue(comparedBands > 900, "only $comparedBands results compared their band")
    }

    @Test
    fun bandBoundsFollowTheirInclusionFlags() {
        val low = ScoreBand(null, -2.0, false, true, "low", "high", "Bajo")
        val normal = ScoreBand(-2.0, 1.0, false, false, "normal", null, "Normal")
        assertTrue(low.contains(-2.0))
        assertFalse(normal.contains(-2.0))
        assertTrue(normal.contains(-1.9999999999999998))
        assertFalse(normal.contains(1.0))
    }

    @Test
    fun adultResultCarriesBackendLabelAndDetail() {
        val measured = Instant.parse("2026-06-12T15:00:00Z")
        val adult = measurement(subject(LocalDate(1990, 1, 1)), measured, weight = 90.0, height = 170.0)
        val result = evaluator.evaluate(adult, measured.argentinaDay()).single { it.indicator == MeasurementIndicator.AdultBmi }
        assertEquals("obese", result.classification)
        assertEquals("Obesidad", result.classificationLabel)
        assertEquals("synthetic-test", result.referenceVersion)
        assertEquals(AssessmentAlert("high", "IMC 31.1 ≥ 30: obesidad."), result.alert)
    }

    @Test
    fun measurementBeforeBirthIsInsufficientForEveryIndicator() {
        val measured = Instant.parse("2024-06-11T15:00:00Z")
        val results = evaluator.evaluate(
            measurement(subject(LocalDate(2024, 6, 12)), measured, weight = 3.0, height = 50.0), measured.argentinaDay(),
        )
        assertEquals(MeasurementIndicator.entries - MeasurementIndicator.Unknown, results.map { it.indicator })
        results.forEach {
            assertEquals(AssessmentStatus.InsufficientData, it.status)
            assertEquals("synthetic-test", it.referenceVersion)
        }
    }

    @Test
    fun formatsLikePythonFixedPointFormatting() {
        // Expected values are Python's f"{value:.2f}" / f"{value:.1f}".
        assertEquals("-3.00", formatFixed(-3.0000100000000005, 2))
        assertEquals("2.67", formatFixed(2.675, 2)) // binary value is just below 2.675
        assertEquals("0.12", formatFixed(0.125, 2)) // exact tie rounds to even
        assertEquals("0.38", formatFixed(0.375, 2))
        assertEquals("-0.00", formatFixed(-0.001, 2))
        assertEquals("0.00", formatFixed(0.0, 2))
        assertEquals("24.9", formatFixed(24.94999, 1))
        assertEquals("24.9", formatFixed(24.95, 1)) // binary value is just below 24.95
        assertEquals("0.9", formatFixed(0.95, 1))
        assertEquals("31.1", formatFixed(90.0 / (1.7 * 1.7), 1))
    }

    private fun testReference(
        indicator: MeasurementIndicator,
        month: Int,
        median: Double,
        method: String? = null,
        offset: Double? = null,
    ) = IndicatorReference(
        indicator = indicator.wire,
        firstMonth = month,
        lastMonth = month,
        formula = "lms",
        statureMethod = method,
        alternateMethodOffsetCm = offset,
        bands = listOf(
            ScoreBand(null, -2.0, false, true, "test_low", "medium", "Bajo"),
            ScoreBand(-2.0, null, false, false, "test_expected", null, "Esperado"),
        ),
        // L = 1 makes the LMS score linear, z = (value / median - 1) / sigma; 0.125 keeps it exact.
        rows = listOf(ReferenceRow("female", month, 1.0, median, 0.125)),
    )

    private fun subject(birthDate: LocalDate, sex: String = "female") = SubjectSummary(
        id = "subject", dni = 42, name = "Ana", lastName = "García",
        sex = if (sex == "female") Sex.Female else Sex.Male, birthDate = birthDate,
    )

    private fun measurement(
        subject: SubjectSummary,
        measured: Instant,
        weight: Double,
        height: Double,
    ) = NewMeasurement(subject, "establishment", "Escuela", weight, height, measured)

    private fun Instant.argentinaDay() = toLocalDateTime(PrepareMeasurementUseCase.ARGENTINA_TIME_ZONE).date
}

@Serializable
private data class GrowthParityCase(
    val sex: String,
    @SerialName("birth_date") val birthDate: String,
    @SerialName("measured_at") val measuredAt: String,
    @SerialName("weight_kg") val weightKg: Double,
    @SerialName("height_cm") val heightCm: Double,
    @SerialName("stature_method") val statureMethod: String?,
    val assessments: List<AssessmentDto>,
)
