package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.repository.AppointmentRepository
import com.capstone.ekalinga.data.repository.AuthRepository
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar

class AppointmentControllerTest {

    private lateinit var appointmentRepository: AppointmentRepository
    private lateinit var authRepository: AuthRepository
    private lateinit var appointmentController: AppointmentController

    @Before
    fun setUp() {
        appointmentRepository = mockk()
        authRepository = mockk()
        appointmentController = AppointmentController(appointmentRepository, authRepository)
    }

    @Test
    fun `parseDateInput with valid date returns correct timestamp`() {
        val dateInput = "2024-12-25 10:30 AM"
        val timestamp = appointmentController.parseDateInput(dateInput)
        assertNotNull(timestamp)
        
        val calendar = Calendar.getInstance().apply {
            timeInMillis = requireNotNull(timestamp)
        }
        
        assertEquals(2024, calendar.get(Calendar.YEAR))
        assertEquals(11, calendar.get(Calendar.MONTH)) // 0-indexed
        assertEquals(25, calendar.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, calendar.get(Calendar.HOUR))
        assertEquals(30, calendar.get(Calendar.MINUTE))
        assertEquals(Calendar.AM, calendar.get(Calendar.AM_PM))
    }

    @Test
    fun `parseDateInput rejects invalid dates and trailing text`() {
        assertEquals(null, appointmentController.parseDateInput("2024-02-30 10:30 AM"))
        assertEquals(null, appointmentController.parseDateInput("2024-12-25 10:30 AM invalid"))
    }

    @Test
    fun `addAppointment with empty doctorName returns failure`() = runTest {
        val result = appointmentController.addAppointment("u1", "", "Heart", "Manila", 123L, "Note")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }
}
