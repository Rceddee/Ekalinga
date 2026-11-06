package com.capstone.ekalinga.data.repository

import android.util.Log
import com.capstone.ekalinga.data.local.dao.MedicationDao
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.remote.SOSPushClient
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MedicationDoseRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val medicationDao: MedicationDao,
    private val firebaseAuth: FirebaseAuth,
    private val sosPushClient: SOSPushClient
) {
    fun observeTakenDoseIds(userId: String, doseDate: String): Flow<Set<String>> = callbackFlow {
        val registration = firestore.collection("users")
            .document(userId)
            .collection(DOSE_LOGS)
            .whereEqualTo("doseDate", doseDate)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                } else {
                    trySend(snapshot?.documents?.map { it.id }?.toSet().orEmpty())
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun markDoseTaken(
        userId: String,
        medication: Medication,
        scheduledTime: String,
        doseDate: String
    ): Result<Unit> = runCatching {
        require(userId.isNotBlank() && userId == medication.userId) {
            "Only the medication owner's account can mark this dose."
        }
        val uid = firebaseAuth.currentUser?.uid
            ?: throw IllegalStateException("Sign in again before recording a dose.")
        val doseId = doseDocumentId(medication.id, doseDate, scheduledTime)
        val userRef = firestore.collection("users").document(userId)
        val doseRef = userRef.collection(DOSE_LOGS).document(doseId)
        val medicationRef = userRef.collection("medications").document(medication.id)
        val now = System.currentTimeMillis()

        var alreadyTaken = false
        var becameOutOfStock = false
        firestore.runTransaction { transaction ->
            val existingDose = transaction.get(doseRef)
            if (existingDose.exists()) {
                alreadyTaken = true
                return@runTransaction Unit
            }
            val remoteMedication = transaction.get(medicationRef)
            check(remoteMedication.exists()) { "Medication could not be found in the account." }
            val currentQuantity = (remoteMedication.getLong("quantityRemaining") ?: 0L).toInt()
            val newQuantity = (currentQuantity - 1).coerceAtLeast(0)
            becameOutOfStock = currentQuantity > 0 && newQuantity == 0
            transaction.set(
                doseRef,
                mapOf(
                    "id" to doseId,
                    "userId" to userId,
                    "medicationId" to medication.id,
                    "doseDate" to doseDate,
                    "scheduledTime" to scheduledTime,
                    "takenAt" to FieldValue.serverTimestamp(),
                    "takenByUid" to uid
                )
            )
            transaction.update(
                medicationRef,
                mapOf(
                    "quantityRemaining" to newQuantity,
                    "isTakenToday" to true,
                    "lastTakenTimestamp" to now,
                    "isSynced" to true
                )
            )
            Unit
        }.await()

        if (!alreadyTaken) {
            medicationDao.getMedicationById(medication.id)?.let { local ->
                medicationDao.updateMedication(
                    local.copy(
                        isTakenToday = true,
                        quantityRemaining = (local.quantityRemaining - 1).coerceAtLeast(0),
                        lastTakenTimestamp = now,
                        isSynced = true
                    )
                )
            }
        }
        if (!alreadyTaken && becameOutOfStock) {
            try {
                sosPushClient.dispatchMedicationOutOfStockAlert(medication.id)
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                Log.e(
                    "MedicationDoseRepo",
                    "Could not notify linked family that medication ${medication.id} is out of stock",
                    error
                )
            }
        }
    }.onFailure { error ->
        if (error is kotlinx.coroutines.CancellationException) throw error
        Log.e("MedicationDoseRepo", "Failed to mark dose taken", error)
    }

    companion object {
        private const val DOSE_LOGS = "medicationDoseLogs"

        fun todayDoseDate(
            now: Long = System.currentTimeMillis(),
            timeZoneId: String = TimeZone.getDefault().id
        ): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = resolveTimeZone(timeZoneId)
            }.format(Date(now))

        fun isScheduledToday(
            frequency: String,
            now: Long = System.currentTimeMillis(),
            timeZoneId: String = TimeZone.getDefault().id
        ): Boolean {
            val normalized = frequency.lowercase(Locale.US).replace(" ", "")
            val day = SimpleDateFormat("EEE", Locale.US).apply {
                timeZone = resolveTimeZone(timeZoneId)
            }.format(Date(now)).lowercase(Locale.US)
            return when {
                normalized.contains("daily") ||
                    normalized.contains("everyday") || normalized.contains("mon-sun") -> true
                normalized.contains("weekday") || normalized.contains("mon-fri") -> day !in setOf("sat", "sun")
                normalized.contains("weekend") || normalized.contains("sat-sun") -> day in setOf("sat", "sun")
                else -> normalized.contains(day)
            }
        }

        fun doseDocumentId(medicationId: String, doseDate: String, scheduledTime: String): String {
            val normalizedTime = scheduledTime.trim().uppercase(Locale.US)
                .replace(":", "-")
                .replace(" ", "")
            return "${medicationId}_${doseDate}_$normalizedTime"
        }

        fun scheduledDoseTimeMillis(doseDate: String, scheduledTime: String): Long? {
            val date = runCatching {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
                    .parse(doseDate)
            }.getOrNull() ?: return null
            val parsedTime = parseTime(scheduledTime) ?: return null
            return Calendar.getInstance().apply {
                this.time = date
                set(Calendar.HOUR_OF_DAY, parsedTime.first)
                set(Calendar.MINUTE, parsedTime.second)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        private fun parseTime(value: String): Pair<Int, Int>? {
            val cleaned = value.trim().replace("\\s+".toRegex(), " ")
            listOf("hh:mm a", "h:mm a", "HH:mm", "H:mm").forEach { pattern ->
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(cleaned)
                }.getOrNull()
                if (parsed != null) {
                    val calendar = Calendar.getInstance().apply { time = parsed }
                    return calendar.get(Calendar.HOUR_OF_DAY) to calendar.get(Calendar.MINUTE)
                }
            }
            return null
        }

        private fun resolveTimeZone(timeZoneId: String): TimeZone =
            TimeZone.getTimeZone(
                timeZoneId.takeIf { id ->
                    id.isNotBlank() && TimeZone.getAvailableIDs().contains(id)
                } ?: TimeZone.getDefault().id
            )
    }
}
