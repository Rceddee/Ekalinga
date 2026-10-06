package com.capstone.ekalinga.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.capstone.ekalinga.data.model.Appointment
import kotlinx.coroutines.flow.Flow

@Dao
interface AppointmentDao {
    @Query("SELECT * FROM appointments WHERE userId = :userId ORDER BY dateTime ASC")
    fun getAppointmentsForUser(userId: String): Flow<List<Appointment>>

    @Query("SELECT * FROM appointments WHERE id = :id LIMIT 1")
    suspend fun getAppointmentById(id: String): Appointment?

    @Query("SELECT * FROM appointments WHERE userId = :userId")
    suspend fun getAppointmentsSnapshotForUser(userId: String): List<Appointment>

    @Query("SELECT * FROM appointments WHERE userId = :userId AND isSynced = 0")
    suspend fun getUnsyncedAppointmentsForUser(userId: String): List<Appointment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppointment(appointment: Appointment)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppointments(appointments: List<Appointment>)

    @Query("DELETE FROM appointments WHERE id = :id")
    suspend fun deleteAppointmentById(id: String)

    @Query("DELETE FROM appointments WHERE userId = :userId")
    suspend fun clearAppointmentsForUser(userId: String)
}
