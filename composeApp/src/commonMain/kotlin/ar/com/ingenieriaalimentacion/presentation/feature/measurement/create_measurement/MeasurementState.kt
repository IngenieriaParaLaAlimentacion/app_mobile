package ar.com.ingenieriaalimentacion.presentation.feature.measurement.create_measurement

import ar.com.ingenieriaalimentacion.core.validation.TextFieldState
import ar.com.ingenieriaalimentacion.domain.model.measurement.StatureMethod
import ar.com.ingenieriaalimentacion.domain.usecase.measurement.INFANT_AGE_LIMIT_MONTHS
import ar.com.ingenieriaalimentacion.domain.usecase.measurement.STATURE_METHOD_MAX_MONTHS
import ar.com.ingenieriaalimentacion.domain.usecase.measurement.completedMonthsAt
import ar.com.ingenieriaalimentacion.domain.model.profile.EstablishmentWithStatus
import ar.com.ingenieriaalimentacion.domain.model.subject.SubjectSummary
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

data class MeasurementState(
    val destination: MeasurementDestination? = null,
    val subject: SubjectSummary? = null,
    val establishmentOptions: List<EstablishmentWithStatus> = emptyList(),
    val selectedEstablishment: EstablishmentWithStatus? = null,
    val establishmentError: String? = null,
    val isLoadingProfile: Boolean = true,
    val profileError: String? = null,
    val showEstablishmentPicker: Boolean = false,
    val weight: TextFieldState = TextFieldState(),
    val height: TextFieldState = TextFieldState(),
    val statureMethod: StatureMethod? = null,
    val statureMethodError: String? = null,
    val observation: TextFieldState = TextFieldState(),
    val measuredDateTime: LocalDateTime? = null,
    val measurementDateError: String? = null,
    val latestAllowedMeasurementDate: LocalDate? = null,
    val showMeasurementDatePicker: Boolean = false,
    val showMeasurementTimePicker: Boolean = false,
    val isSubmitting: Boolean = false,
    val confirmation: MeasurementConfirmation? = null,
    val submitError: String? = null,
    val successMessage: String? = null,
) {
    private val ageMonths: Int?
        get() {
            val birthDate = subject?.birthDate ?: return null
            return measuredDateTime?.date?.let { completedMonthsAt(birthDate, it) }
        }

    val requiresStatureMethod: Boolean
        get() = ageMonths?.let { it < INFANT_AGE_LIMIT_MONTHS } == true

    /**
     * The posture only changes the length/height-for-age results, rated up to 19 years. Adults
     * and subjects without a birth date get no such result, so the field is hidden for them.
     */
    val showsStatureMethod: Boolean
        get() = ageMonths?.let { it <= STATURE_METHOD_MAX_MONTHS } == true

    /** The posture to save: a choice left over from a hidden field is never sent. */
    val effectiveStatureMethod: StatureMethod?
        get() = statureMethod.takeIf { showsStatureMethod }

    val statureLabel: String
        get() = when {
            requiresStatureMethod -> "Longitud"
            ageMonths == null -> "Longitud o talla"
            else -> "Talla"
        }

    val canSubmit: Boolean
        get() = subject != null && selectedEstablishment != null &&
            measuredDateTime != null && measurementDateError == null &&
            weight.value.isNotBlank() && height.value.isNotBlank() && !isSubmitting && confirmation == null &&
            !showMeasurementDatePicker && !showMeasurementTimePicker
}
