package ar.com.ingenieriaalimentacion.domain.usecase.measurement

import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementAssessment
import ar.com.ingenieriaalimentacion.domain.model.measurement.NewMeasurement
import kotlinx.datetime.LocalDate

private val bundledEvaluator by lazy {
    GrowthAssessmentEvaluator(growthReferenceJson.decodeFromString<GrowthReference>(BundledGrowthReference.referenceJson))
}

/** Evaluates a measurement offline against the WHO reference bundled from the backend. */
class MeasurementAlertEvaluator internal constructor(private val growth: GrowthAssessmentEvaluator) {
    constructor() : this(bundledEvaluator)

    internal fun evaluate(measurement: NewMeasurement, measuredDate: LocalDate): List<MeasurementAssessment> =
        growth.evaluate(measurement, measuredDate)
}
