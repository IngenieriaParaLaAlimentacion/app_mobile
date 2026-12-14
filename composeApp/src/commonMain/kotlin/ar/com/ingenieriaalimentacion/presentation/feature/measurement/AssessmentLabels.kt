package ar.com.ingenieriaalimentacion.presentation.feature.measurement

import ar.com.ingenieriaalimentacion.domain.model.measurement.AssessmentStatus
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementAssessment
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementIndicator

internal fun assessmentIndicatorLabel(indicator: MeasurementIndicator): String = when (indicator) {
    MeasurementIndicator.LengthForAge -> "Longitud para la edad"
    MeasurementIndicator.WeightForAge -> "Peso para la edad"
    MeasurementIndicator.BmiForAge -> "IMC para la edad"
    MeasurementIndicator.HeightForAge -> "Talla para la edad"
    MeasurementIndicator.AdultBmi -> "IMC adulto"
    MeasurementIndicator.Unknown -> "Indicador no disponible"
}

internal fun MeasurementAssessment.resultLabel(): String = when (status) {
    AssessmentStatus.InsufficientData -> "Sin datos suficientes"
    AssessmentStatus.NotApplicable -> "No aplica"
    AssessmentStatus.Unknown -> "Resultado no disponible"
    AssessmentStatus.Evaluated -> classificationLabel
        ?: classification?.let(::alertTypeLabel)
        ?: "Resultado no disponible"
}

internal fun List<MeasurementAssessment>.hasApplicableBmi(): Boolean = any {
    (it.indicator == MeasurementIndicator.BmiForAge || it.indicator == MeasurementIndicator.AdultBmi) &&
        it.status != AssessmentStatus.NotApplicable
}

/**
 * Canonical backend classification or `alert_type` (lowercase enum .value) → Spanish label, for
 * results without a reference-provided label (legacy alerts and results stored before labels).
 */
internal fun alertTypeLabel(raw: String): String = when (raw.trim().lowercase()) {
    "normal" -> "Normal"
    "severely_wasted" -> "Emaciación grave"
    "wasted" -> "Emaciación"
    "overweight_risk" -> "Posible riesgo de sobrepeso"
    "overweight" -> "Sobrepeso"
    "obese" -> "Obesidad"
    "severe_underweight" -> "Bajo peso severo"
    "underweight" -> "Bajo peso"
    "severely_stunted" -> "Baja talla severa"
    "stunted" -> "Baja talla"
    "severely_low_weight_for_age" -> "Bajo peso severo"
    "low_weight_for_age" -> "Bajo peso"
    // Defensive: future/unknown codes render readably instead of leaking raw enums.
    else -> raw.trim().replace('_', ' ').replaceFirstChar { it.uppercase() }
}
