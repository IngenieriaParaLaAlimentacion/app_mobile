package ar.com.ingenieriaalimentacion.presentation.feature.measurement.create_measurement

import ar.com.ingenieriaalimentacion.domain.model.measurement.StatureMethod
import ar.com.ingenieriaalimentacion.domain.model.subject.Sex
import ar.com.ingenieriaalimentacion.domain.model.subject.SubjectSummary
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MeasurementStateTest {
    private val measuredAt = LocalDateTime(2026, 12, 9, 10, 30)

    private fun stateFor(birthDate: LocalDate?, method: StatureMethod? = StatureMethod.Recumbent) = MeasurementState(
        subject = SubjectSummary("s", 1, "Ana", "García", Sex.Female, birthDate),
        statureMethod = method,
        measuredDateTime = measuredAt,
    )

    @Test
    fun `posture is required under 24 months`() {
        val state = stateFor(LocalDate(2025, 12, 10)) // 23 months
        assertTrue(state.showsStatureMethod)
        assertTrue(state.requiresStatureMethod)
        assertEquals(StatureMethod.Recumbent, state.effectiveStatureMethod)
        assertEquals("Longitud", state.statureLabel)
    }

    @Test
    fun `posture is optional from 24 months through 19 years`() {
        for (birth in listOf(LocalDate(2024, 12, 9), LocalDate(2007, 12, 9))) { // 24 and 228 months
            val state = stateFor(birth)
            assertTrue(state.showsStatureMethod, "$birth")
            assertFalse(state.requiresStatureMethod, "$birth")
            assertEquals(StatureMethod.Recumbent, state.effectiveStatureMethod)
        }
    }

    @Test
    fun `posture is hidden and never sent for adults or without a birth date`() {
        for (birth in listOf(LocalDate(2007, 11, 9), null)) { // 229 months, unknown age
            val state = stateFor(birth)
            assertFalse(state.showsStatureMethod, "$birth")
            assertFalse(state.requiresStatureMethod, "$birth")
            assertNull(state.effectiveStatureMethod)
        }
    }

    @Test
    fun `posture is hidden until a subject is chosen`() {
        assertFalse(MeasurementState(measuredDateTime = measuredAt).showsStatureMethod)
    }
}
