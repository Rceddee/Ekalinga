package com.capstone.ekalinga.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.capstone.ekalinga.data.model.Prescription
import kotlinx.coroutines.flow.Flow

@Dao
interface PrescriptionDao {

    @Query("SELECT * FROM prescriptions WHERE userId = :userId ORDER BY dateTimestamp DESC")
    fun getPrescriptionsForUser(userId: String): Flow<List<Prescription>>

    @Query("SELECT * FROM prescriptions WHERE id = :id LIMIT 1")
    suspend fun getPrescriptionById(id: String): Prescription?

    @Query("SELECT * FROM prescriptions WHERE userId = :userId AND isSynced = 0")
    suspend fun getUnsyncedPrescriptionsForUser(userId: String): List<Prescription>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrescription(prescription: Prescription)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrescriptions(prescriptions: List<Prescription>)

    @Query("DELETE FROM prescriptions WHERE id = :id")
    suspend fun deletePrescriptionById(id: String)

    @Query("DELETE FROM prescriptions WHERE userId = :userId")
    suspend fun clearPrescriptionsForUser(userId: String)
}
