package com.capstone.ekalinga.controller

import android.content.Context
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.EmergencyRepository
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
        sosController = SOSController(emergencyRepository, authRepository, fusedLocationClient, context)
    }

    @Test
    fun `buildSOSMessage returns correctly formatted string`() {
        val userName = "Juan"
        val lat = 14.5995
        val lng = 120.9842
        val address = "Manila, Philippines"
        val contactCount = 2
        
        val message = sosController.buildSOSMessage(userName, lat, lng, contactCount, address)
        
        assertTrue(message.contains("EMERGENCY ALERT: Juan"))
        assertTrue(message.contains("Manila, Philippines"))
        assertTrue(message.contains("maps.google.com/?q=14.5995,120.9842"))
        assertTrue(message.contains("2 emergency contacts"))
    }

    @Test
    fun `addContact returns failure for empty name`() = runTest {
        val result = sosController.addContact("u1", "", "09123", "Son")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }
}
