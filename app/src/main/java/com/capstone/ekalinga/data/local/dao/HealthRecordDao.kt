package com.capstone.ekalinga.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.capstone.ekalinga.data.model.HealthRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthRecordDao {
    @Query("SELECT * FROM health_records WHERE userId = :userId ORDER BY date DESC")
    fun getRecordsForUser(userId: String): Flow<List<HealthRecord>>

    @Query("SELECT * FROM health_records WHERE id = :id LIMIT 1")
    suspend fun getRecordById(id: String): HealthRecord?

    @Query("SELECT * FROM health_records WHERE userId = :userId")
    suspend fun getRecordsSnapshotForUser(userId: String): List<HealthRecord>

    @Query("SELECT * FROM health_records WHERE userId = :userId AND isSynced = 0")
    suspend fun getUnsyncedRecordsForUser(userId: String): List<HealthRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: HealthRecord)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<HealthRecord>)

    @Query("DELETE FROM health_records WHERE id = :id")
    suspend fun deleteRecordById(id: String)

    @Query("DELETE FROM health_records WHERE userId = :userId")
    suspend fun clearRecordsForUser(userId: String)
}
