package com.capstone.ekalinga.data.local

import com.capstone.ekalinga.data.local.dao.AppointmentDao
import com.capstone.ekalinga.data.local.dao.EmergencyContactDao
import com.capstone.ekalinga.data.local.dao.FamilyDao
import com.capstone.ekalinga.data.local.dao.HealthRecordDao
import com.capstone.ekalinga.data.local.dao.MedicationDao
import com.capstone.ekalinga.data.local.dao.PrescriptionDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataSeeder @Inject constructor(
    private val medicationDao: MedicationDao,
    private val prescriptionDao: PrescriptionDao,
    private val appointmentDao: AppointmentDao,
    private val healthRecordDao: HealthRecordDao,
    private val emergencyContactDao: EmergencyContactDao,
    private val familyDao: FamilyDao
) {
    /**
     * Purges any old hardcoded mock/seed data from previous test runs
     * to guarantee that only actual user data is stored and displayed.
     */
    suspend fun purgeSeedData() = withContext(Dispatchers.IO) {
        try {
            medicationDao.clearMedicationsForUser("lolo_juan_default")
            prescriptionDao.clearPrescriptionsForUser("lolo_juan_default")
            appointmentDao.clearAppointmentsForUser("lolo_juan_default")
            healthRecordDao.clearRecordsForUser("lolo_juan_default")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * No longer injects fake seed data. Only real user data is used.
     */
    suspend fun seedIfEmpty(userId: String) = withContext(Dispatchers.IO) {
        // Automatically purge any stale dummy seed data
        purgeSeedData()
    }
}
