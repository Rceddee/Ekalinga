package com.capstone.ekalinga.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.capstone.ekalinga.data.local.dao.AppointmentDao
import com.capstone.ekalinga.data.local.dao.ChatMessageDao
import com.capstone.ekalinga.data.local.dao.EmergencyContactDao
import com.capstone.ekalinga.data.local.dao.FamilyDao
import com.capstone.ekalinga.data.local.dao.HealthRecordDao
import com.capstone.ekalinga.data.local.dao.MedicationDao
import com.capstone.ekalinga.data.local.dao.PrescriptionDao
import com.capstone.ekalinga.data.model.AppNotification
import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.data.model.ChatMessage
import com.capstone.ekalinga.data.model.EmergencyContact
import com.capstone.ekalinga.data.model.FamilyMember
import com.capstone.ekalinga.data.model.FamilyNotification
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.model.Prescription

@Database(
    entities = [
        HealthRecord::class, 
        Medication::class, 
        ChatMessage::class, 
        Appointment::class, 
        EmergencyContact::class,
        Prescription::class,
        FamilyMember::class,
        FamilyNotification::class,
        AppNotification::class
    ],
    version = 10,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun healthRecordDao(): HealthRecordDao
    abstract fun medicationDao(): MedicationDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun appointmentDao(): AppointmentDao
    abstract fun emergencyContactDao(): EmergencyContactDao
    abstract fun prescriptionDao(): PrescriptionDao
    abstract fun familyDao(): FamilyDao
    abstract fun notificationDao(): com.capstone.ekalinga.data.local.dao.NotificationDao

    companion object {
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medications ADD COLUMN rxCui TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE family_members ADD COLUMN canAccessAppointments INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE appointments ADD COLUMN reminderMinutesBefore INTEGER NOT NULL DEFAULT 30"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medications ADD COLUMN timeZoneId TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
