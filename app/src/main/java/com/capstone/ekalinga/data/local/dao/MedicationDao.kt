package com.capstone.ekalinga.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.capstone.ekalinga.data.model.Medication
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications WHERE userId = :userId ORDER BY startDate DESC")
    fun getMedicationsForUser(userId: String): Flow<List<Medication>>

    @Query("SELECT * FROM medications WHERE id = :id LIMIT 1")
    suspend fun getMedicationById(id: String): Medication?

    @Query("SELECT * FROM medications WHERE userId = :userId")
    suspend fun getMedicationsSnapshotForUser(userId: String): List<Medication>

    @Query("SELECT * FROM medications WHERE userId = :userId AND isSynced = 0")
    suspend fun getUnsyncedMedicationsForUser(userId: String): List<Medication>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedication(medication: Medication)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedications(medications: List<Medication>)

    @Update
    suspend fun updateMedication(medication: Medication)

    @Query("UPDATE medications SET isTakenToday = :isTaken, quantityRemaining = MAX(0, quantityRemaining + :quantityChange) WHERE id = :id")
    suspend fun toggleMedicationTaken(id: String, isTaken: Boolean, quantityChange: Int)

    @Query("DELETE FROM medications WHERE id = :id")
    suspend fun deleteMedicationById(id: String)

    @Query("DELETE FROM medications WHERE userId = :userId")
    suspend fun clearMedicationsForUser(userId: String)
}
