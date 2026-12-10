package ar.com.ingenieriaalimentacion.domain.usecase.measurement

import ar.com.ingenieriaalimentacion.domain.model.measurement.AssessmentAlert
import ar.com.ingenieriaalimentacion.domain.model.measurement.AssessmentStatus
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementAssessment
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementIndicator
import ar.com.ingenieriaalimentacion.domain.model.measurement.NewMeasurement
import ar.com.ingenieriaalimentacion.domain.model.subject.Sex
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.expm1
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.ln1p
import kotlin.math.pow

// Mirrors app/services/measurements/assessment_service.py and app/reference_data/growth_reference.py
// of the backend. The bundled reference and its parity cases are generated from the backend export
// by scripts/generate_anthropometry_reference.py.

internal val growthReferenceJson = Json { ignoreUnknownKeys = true }
internal const val INFANT_AGE_LIMIT_MONTHS = 24

/** Last month rated on the WHO length/height-for-age tables, the only indicators the posture changes. */
internal const val STATURE_METHOD_MAX_MONTHS = 228
private const val LMS_TAIL_LIMIT = 3.0
private const val LAMBDA_ZERO_TOLERANCE = 1e-10

private val INDICATOR_LABELS = mapOf(
    MeasurementIndicator.LengthForAge to "Longitud para la edad",
    MeasurementIndicator.WeightForAge to "Peso para la edad",
    MeasurementIndicator.BmiForAge to "IMC para la edad",
    MeasurementIndicator.HeightForAge to "Talla para la edad",
    MeasurementIndicator.AdultBmi to "IMC adulto",
)

private val ADULT_CLASSIFICATION_LABELS = mapOf(
    "severe_underweight" to "Bajo peso severo",
    "underweight" to "Bajo peso",
    "normal" to "Normal",
    "overweight" to "Sobrepeso",
    "obese" to "Obesidad",
)

internal fun completedMonthsAt(birth: LocalDate, measured: LocalDate): Int? {
    if (measured < birth) return null
    return (measured.year - birth.year) * 12 + measured.month.number - birth.month.number -
        if (measured.day < birth.day) 1 else 0
}

@Serializable
internal data class GrowthReference(
    @SerialName("schema_version") val schemaVersion: Int,
    val version: String,
    @SerialName("pediatric_max_month") val pediatricMaxMonth: Int,
    val references: List<IndicatorReference>,
) {
    fun referenceFor(indicator: MeasurementIndicator, months: Int): IndicatorReference? =
        references.firstOrNull { it.indicator == indicator.wire && months in it.firstMonth..it.lastMonth }
}

@Serializable
internal data class IndicatorReference(
    val indicator: String,
    @SerialName("first_month") val firstMonth: Int,
    @SerialName("last_month") val lastMonth: Int,
    val formula: String,
    @SerialName("stature_method") val statureMethod: String? = null,
    @SerialName("alternate_method_offset_cm") val alternateMethodOffsetCm: Double? = null,
    val bands: List<ScoreBand>,
    val rows: List<ReferenceRow>,
) {
    private val rowsByAge = rows.associateBy { it.sex to it.age }

    fun row(sex: Sex, months: Int): ReferenceRow? = rowsByAge[sex.name.lowercase() to months]
}

@Serializable
internal data class ReferenceRow(val sex: String, val age: Int, val lambda: Double, val median: Double, val sigma: Double)

@Serializable
internal data class ScoreBand(
    val lower: Double?,
    val upper: Double?,
    @SerialName("include_lower") val includeLower: Boolean,
    @SerialName("include_upper") val includeUpper: Boolean,
    val classification: String,
    val severity: String?,
    val label: String,
) {
    fun contains(z: Double): Boolean =
        (lower == null || z > lower || includeLower && z == lower) &&
            (upper == null || z < upper || includeUpper && z == upper)
}

internal class GrowthAssessmentEvaluator(private val reference: GrowthReference) {
    /** Every indicator, in the backend's order; [measuredDate] is the Argentina calendar day. */
    fun evaluate(measurement: NewMeasurement, measuredDate: LocalDate): List<MeasurementAssessment> {
        val birthDate = measurement.subject.birthDate
        val months = birthDate?.let { completedMonthsAt(it, measuredDate) }
        return INDICATORS.map { indicator ->
            val applicable = when {
                months == null -> return@map indicator.result(AssessmentStatus.InsufficientData)
                months < INFANT_AGE_LIMIT_MONTHS ->
                    indicator == MeasurementIndicator.LengthForAge || indicator == MeasurementIndicator.WeightForAge
                months <= reference.pediatricMaxMonth ->
                    indicator == MeasurementIndicator.BmiForAge || indicator == MeasurementIndicator.HeightForAge
                else -> indicator == MeasurementIndicator.AdultBmi
            }
            when {
                !applicable -> indicator.result(AssessmentStatus.NotApplicable)
                indicator == MeasurementIndicator.AdultBmi -> adultAssessment(measurement)
                else -> pediatricAssessment(indicator, measurement, months)
            }
        }
    }

    private fun pediatricAssessment(
        indicator: MeasurementIndicator,
        measurement: NewMeasurement,
        months: Int,
    ): MeasurementAssessment {
        val missing = indicator.result(AssessmentStatus.InsufficientData)
        val table = reference.referenceFor(indicator, months) ?: return missing
        val row = table.row(measurement.subject.sex, months) ?: return missing
        val value = when (indicator) {
            MeasurementIndicator.WeightForAge -> measurement.weightKg
            // WHO computes BMI-for-age from the stature converted to the posture of the same age's height table.
            MeasurementIndicator.BmiForAge -> reference.referenceFor(MeasurementIndicator.HeightForAge, months)
                ?.let { statureValue(measurement, it) }
                ?.takeIf { it > 0.0 }
                ?.let { measurement.weightKg / (it / 100.0).pow(2) }
            else -> statureValue(measurement, table)
        }
        if (value == null || !value.isFinite() || value <= 0.0) return missing
        val z = score(value, row, table.formula)
        if (!z.isFinite()) return missing
        val band = table.bands.firstOrNull { it.contains(z) } ?: return missing
        return MeasurementAssessment(
            indicator, AssessmentStatus.Evaluated, band.classification, z, reference.version,
            band.severity?.let {
                AssessmentAlert(it, "${INDICATOR_LABELS.getValue(indicator)}: ${band.label} (Z ${formatFixed(z, 2)})")
            },
            classificationLabel = band.label,
        )
    }

    private fun statureValue(measurement: NewMeasurement, table: IndicatorReference): Double? {
        val recorded = measurement.statureMethod?.wire
        if (recorded == null || recorded == table.statureMethod) return measurement.heightCm
        return table.alternateMethodOffsetCm?.let { measurement.heightCm + it }
    }

    private fun adultAssessment(measurement: NewMeasurement): MeasurementAssessment {
        val bmi = measurement.bmi()
        if (measurement.heightCm <= 0 || !bmi.isFinite() || bmi <= 0) {
            return MeasurementIndicator.AdultBmi.result(AssessmentStatus.InsufficientData)
        }
        val shown = formatFixed(bmi, 1)
        val (classification, alert) = when {
            bmi < 16.0 -> "severe_underweight" to AssessmentAlert("critical", "IMC $shown < 16: delgadez severa.")
            bmi < 18.5 -> "underweight" to AssessmentAlert("high", "IMC $shown < 18.5: delgadez.")
            bmi >= 30.0 -> "obese" to AssessmentAlert("high", "IMC $shown ≥ 30: obesidad.")
            bmi >= 25.0 -> "overweight" to AssessmentAlert("medium", "IMC $shown ≥ 25: sobrepeso.")
            else -> "normal" to null
        }
        return MeasurementAssessment(
            MeasurementIndicator.AdultBmi, AssessmentStatus.Evaluated, classification, null, reference.version, alert,
            classificationLabel = ADULT_CLASSIFICATION_LABELS.getValue(classification),
        )
    }

    private fun MeasurementIndicator.result(status: AssessmentStatus) =
        MeasurementAssessment(this, status, null, null, reference.version, null)

    private companion object {
        val INDICATORS = MeasurementIndicator.entries.filter { it != MeasurementIndicator.Unknown }
    }
}

internal fun NewMeasurement.bmi(): Double = weightKg / (heightCm / 100.0).pow(2)

private fun score(value: Double, row: ReferenceRow, formula: String): Double {
    val logRatio = ln(value / row.median)
    val z = if (abs(row.lambda) < LAMBDA_ZERO_TOLERANCE) {
        logRatio / row.sigma
    } else {
        expm1(row.lambda * logRatio) / (row.lambda * row.sigma)
    }
    if (formula != "lms_extended" || abs(z) <= LMS_TAIL_LIMIT) return z
    // WHO extends the tails linearly with the distance between the last two SD curves.
    val bound = if (z < 0) -LMS_TAIL_LIMIT else LMS_TAIL_LIMIT
    val inner = if (z < 0) -(LMS_TAIL_LIMIT - 1) else LMS_TAIL_LIMIT - 1
    val boundaryValue = row.valueAtZ(bound)
    return bound + (value - boundaryValue) / abs(boundaryValue - row.valueAtZ(inner))
}

private fun ReferenceRow.valueAtZ(z: Double): Double =
    median * if (abs(lambda) < LAMBDA_ZERO_TOLERANCE) exp(sigma * z) else exp(ln1p(lambda * sigma * z) / lambda)

/**
 * Formats like Python's `f"{value:.Nf}"`: the exact binary value correctly rounded, ties to even,
 * keeping the sign of negative values that round to zero. Common code has no `String.format`.
 */
internal fun formatFixed(value: Double, decimals: Int): String {
    require(value.isFinite() && decimals in 0..15)
    val scale = 10.0.pow(decimals)
    val magnitude = abs(value)
    // magnitude * scale == product + error exactly (Dekker), so the halfway test below is exact.
    val product = magnitude * scale
    val error = productError(magnitude, scale, product)
    val whole = floor(product)
    val distanceFromHalf = product - whole - 0.5
    val roundUp = when {
        distanceFromHalf > -error -> true
        distanceFromHalf < -error -> false
        else -> whole % 2.0 != 0.0
    }
    val digits = (if (roundUp) whole + 1 else whole).toLong().toString().padStart(decimals + 1, '0')
    val sign = if (value < 0 || 1.0 / value < 0) "-" else ""
    if (decimals == 0) return sign + digits
    return sign + digits.dropLast(decimals) + "." + digits.takeLast(decimals)
}

private fun productError(a: Double, b: Double, product: Double): Double {
    val (aHigh, aLow) = split(a)
    val (bHigh, bLow) = split(b)
    return ((aHigh * bHigh - product) + aHigh * bLow + aLow * bHigh) + aLow * bLow
}

private fun split(value: Double): Pair<Double, Double> {
    val scaled = 134_217_729.0 * value // 2^27 + 1
    val high = scaled - (scaled - value)
    return high to value - high
}
