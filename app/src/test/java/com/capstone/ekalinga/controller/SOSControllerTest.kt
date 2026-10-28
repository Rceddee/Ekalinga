package com.capstone.ekalinga.controller

import android.content.Context
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.EmergencyRepository
import com.capstone.ekalinga.data.repository.SOSIncidentRepository
import com.capstone.ekalinga.data.remote.SOSPushClient
import com.google.android.gms.location.FusedLocationProviderClient
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SOSControllerTest {

    private lateinit var emergencyRepository: EmergencyRepository
    private lateinit var authRepository: AuthRepository
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var context: Context
    private lateinit var sosController: SOSController

    @Before
    fun setUp() {
        emergencyRepository = mockk()
        authRepository = mockk()
        fusedLocationClient = mockk()
        context = mockk()
        sosController = SOSController(
            emergencyRepository,
            authRepository,
            fusedLocationClient,
            context,
            mockk<SOSIncidentRepository>(),
            mockk<SOSPushClient>()
        )
    }

    @Test
    fun `buildSOSMessage is concise and contains no map link`() {
        val message = sosController.buildSOSMessage("Juan")
        
        assertTrue(message.contains("SOS: Juan needs urgent help"))
        assertTrue(message.contains("Please call now"))
        assertTrue(!message.contains("http"))
        assertTrue(message.length < 160)
    }

    @Test
    fun `buildSOSMessage does not include location details`() {
        val message = sosController.buildSOSMessage("Juan")

        assertTrue(message.contains("SOS: Juan needs urgent help"))
        assertTrue(!message.contains("Location unavailable"))
    }

    @Test
    fun `addContact returns failure for empty name`() = runTest {
        val result = sosController.addContact("u1", "", "09123", "Son")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }
}
