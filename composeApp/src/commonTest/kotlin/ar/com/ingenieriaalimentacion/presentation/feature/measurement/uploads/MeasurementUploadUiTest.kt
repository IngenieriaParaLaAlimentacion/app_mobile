package ar.com.ingenieriaalimentacion.presentation.feature.measurement.uploads

import ar.com.ingenieriaalimentacion.core.design_system.components.pill.AlPillTone
import ar.com.ingenieriaalimentacion.domain.model.measurement.AssessmentAlert
import ar.com.ingenieriaalimentacion.domain.model.measurement.AssessmentStatus
import ar.com.ingenieriaalimentacion.domain.model.measurement.ClinicalAlert
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementAssessment
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementIndicator
import ar.com.ingenieriaalimentacion.domain.model.measurement.MeasurementHistoryEntry
import ar.com.ingenieriaalimentacion.domain.model.subject.SyncState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class MeasurementUploadUiTest {

    private fun upload(
        syncState: SyncState,
        errorMessage: String? = null,
        bmi: Double? = null,
        alerts: List<ClinicalAlert> = emptyList(),
        weightKg: Double = 70.0,
        heightCm: Double = 172.0,
        measuredAt: String = "2026-06-21T18:30:00Z",
        isLocal: Boolean = true,
    ) = MeasurementHistoryEntry(
        id = "m1",
        subjectName = "Ana",
        subjectLastName = "García",
        subjectDni = 42,
        establishmentName = "Escuela 1",
        weightKg = weightKg,
        heightCm = heightCm,
        measuredAt = measuredAt,
        syncState = syncState,
        errorMessage = errorMessage,
        bmi = bmi,
        alerts = alerts,
        isLocal = isLocal,
        createdAt = 0L,
        updatedAt = 0L,
    )

    @Test
    fun `infant history displays available and insufficient assessment independently`() {
        val row = upload(SyncState.Synced, bmi = 22.0).copy(
            assessments = listOf(
                MeasurementAssessment(MeasurementIndicator.LengthForAge, AssessmentStatus.InsufficientData, null, null, "who-2006-2007", null),
                // No reference label (stored before labels existed): falls back to the code's label.
                MeasurementAssessment(MeasurementIndicator.WeightForAge, AssessmentStatus.Evaluated, "low_weight_for_age", -2.5,
                    "who-2006-2007", AssessmentAlert("high", "detail")),
                MeasurementAssessment(MeasurementIndicator.BmiForAge, AssessmentStatus.NotApplicable, null, null, null, null),
            ),
        ).toUi()
        assertEquals(listOf("Sin datos suficientes", "Bajo peso"), row.assessmentRows.map { it.result })
        assertEquals("Z -2,5", row.assessmentRows.last().z)
        assertEquals(AlPillTone.Danger, row.assessmentRows.last().tone)
        assertNull(row.bmiValue)
        assertNull(row.bmiCategory)
    }

    @Test
    fun `reference label wins over the classification code`() {
        val row = upload(SyncState.Synced, bmi = 14.0).copy(
            assessments = listOf(
                MeasurementAssessment(MeasurementIndicator.BmiForAge, AssessmentStatus.Evaluated, "wasted", -2.5,
                    "who-2006-2007", AssessmentAlert("high", "detail"), classificationLabel = "Emaciado"),
            ),
        ).toUi()
        assertEquals(listOf("Emaciado"), row.assessmentRows.map { it.result })
    }

    @Test
    fun `pending maps to warning pill with no actions but delete`() {
        val ui = upload(SyncState.Pending).toUi()
        assertEquals("Pendiente", ui.badgeLabel)
        assertEquals(AlPillTone.Warning, ui.badgeTone)
        assertFalse(ui.isSynced)
        assertFalse(ui.showSpinner)
        assertFalse(ui.canRetry)
        assertTrue(ui.canDelete)
    }

    @Test
    fun `syncing maps to neutral pill with spinner and no actions`() {
        val ui = upload(SyncState.Syncing).toUi()
        assertEquals("Sincronizando", ui.badgeLabel)
        assertEquals(AlPillTone.Neutral, ui.badgeTone)
        assertFalse(ui.isSynced)
        assertTrue(ui.showSpinner)
        assertFalse(ui.canRetry)
        assertFalse(ui.canDelete)
    }

    @Test
    fun `synced maps to success pill, allows delete, no retry`() {
        val ui = upload(SyncState.Synced, bmi = 23.7).toUi()
        assertEquals("Sincronizado", ui.badgeLabel)
        assertEquals(AlPillTone.Success, ui.badgeTone)
        assertTrue(ui.isSynced)
        assertFalse(ui.canRetry)
        assertTrue(ui.canDelete)
    }

    @Test
    fun `failed maps to danger pill, allows retry and delete`() {
        val ui = upload(SyncState.Failed, errorMessage = "422 Unprocessable").toUi()
        assertEquals("Error", ui.badgeLabel)
        assertEquals(AlPillTone.Danger, ui.badgeTone)
        assertTrue(ui.canRetry)
        assertTrue(ui.canDelete)
    }

    @Test
    fun `synced row surfaces only the primary alert as the category, localized and toned`() {
        val ui = upload(
            SyncState.Synced,
            bmi = 23.7,
            alerts = listOf(
                ClinicalAlert(alertType = "overweight", severity = "high", detail = "Sobrepeso"),
                ClinicalAlert(alertType = "underweight", severity = "medium", detail = "Vigilar"),
                ClinicalAlert(alertType = "obese", severity = "critical", detail = "Derivar"),
            ),
        ).toUi()
        assertEquals("23,7", ui.bmiValue)
        // Only the first alert is the clinical anchor; the rest no longer surface on the card.
        assertEquals("Sobrepeso", ui.bmiCategory)
        assertEquals(AlPillTone.Danger, ui.bmiCategoryTone)   // high
    }

    @Test
    fun `unknown alert type and severity fall back to a readable category and neutral tone`() {
        val ui = upload(
            SyncState.Synced,
            bmi = 23.7,
            alerts = listOf(ClinicalAlert(alertType = "future_code", severity = "weird", detail = "x")),
        ).toUi()
        assertEquals("Future code", ui.bmiCategory)
        assertEquals(AlPillTone.Neutral, ui.bmiCategoryTone)
    }

    @Test
    fun `synced row with no alert derives a Normal category with a success tone`() {
        val ui = upload(SyncState.Synced, bmi = 23.7).toUi()
        assertEquals("Normal", ui.bmiCategory)
        assertEquals(AlPillTone.Success, ui.bmiCategoryTone)
    }

    @Test
    fun `synced row with an alert uses the primary alert as category with its severity tone`() {
        val ui = upload(
            SyncState.Synced,
            bmi = 28.0,
            alerts = listOf(ClinicalAlert(alertType = "overweight", severity = "high", detail = "Sobrepeso")),
        ).toUi()
        assertEquals("Sobrepeso", ui.bmiCategory)
        assertEquals(AlPillTone.Danger, ui.bmiCategoryTone)
    }

    @Test
    fun `non-synced row never shows bmi or category even when present`() {
        val ui = upload(
            SyncState.Pending,
            bmi = 23.7,
            alerts = listOf(ClinicalAlert("overweight", "high", "Sobrepeso")),
        ).toUi()
        assertNull(ui.bmiValue)
        assertNull(ui.bmiCategory)
        assertNull(ui.bmiCategoryTone)
    }

    @Test
    fun `identity, measurements and time are split into discrete fields`() {
        val ui = upload(SyncState.Pending).toUi()
        assertEquals("DNI 42", ui.identity)
        assertEquals("70 kg · 172 cm", ui.measurements)
        // Time only — the day is carried by the list's date separator. The wall-clock value
        // depends on TZ, but the HH:mm shape is present.
        assertTrue(Regex("""\d{2}:\d{2}""").matches(ui.measuredAtLabel))
    }

    @Test
    fun `measuredAtMillis carries the instant the list groups and sorts by`() {
        val ui = upload(SyncState.Pending).toUi()
        assertEquals(Instant.parse("2026-06-21T18:30:00Z").toEpochMilliseconds(), ui.measuredAtMillis)
    }

    @Test
    fun `error message is populated only on failed rows`() {
        val failed = upload(SyncState.Failed, errorMessage = "boom").toUi()
        assertEquals("boom", failed.errorMessage)
        val syncedWithError = upload(SyncState.Synced, errorMessage = "boom").toUi()
        assertNull(syncedWithError.errorMessage)
    }

    @Test
    fun `decimal weights format with comma and drop trailing zeros`() {
        val ui = upload(SyncState.Pending, weightKg = 72.5, heightCm = 170.0).toUi()
        assertEquals("72,5 kg · 170 cm", ui.measurements)
    }

    @Test
    fun `garbage measuredAt falls back to the raw string and carries no grouping instant`() {
        val ui = upload(SyncState.Pending, measuredAt = "not-a-date").toUi()
        assertEquals("not-a-date", ui.measuredAtLabel)
        // Null rather than 0: the row groups under "Sin fecha" instead of being stamped 1970.
        assertNull(ui.measuredAtMillis)
    }

    @Test
    fun `a remote-sourced Synced entry never allows retry or delete regardless of syncState`() {
        val ui = upload(SyncState.Synced, bmi = 23.7, isLocal = false).toUi()
        assertFalse(ui.canRetry)
        assertFalse(ui.canDelete)
    }
}
