package com.capstone.ekalinga.data.remote

import com.capstone.ekalinga.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SOSPushClient @Inject constructor(
    private val firebaseAuth: FirebaseAuth
) {
    suspend fun dispatchFamilyAlert(incidentId: String): Int =
        post(
            JSONObject()
                .put("action", "sos-dispatch")
                .put("incidentId", incidentId)
        ).optInt("sent")

    suspend fun dispatchFamilyAcknowledgement(seniorUserId: String, incidentId: String): Int =
        post(
            JSONObject()
                .put("action", "sos-ack")
                .put("seniorUserId", seniorUserId)
                .put("incidentId", incidentId)
        ).optInt("sent")

    suspend fun dispatchMedicationOutOfStockAlert(medicationId: String): Int =
        post(
            JSONObject()
                .put("action", "medication-stock-alert")
                .put("medicationId", medicationId)
        ).optInt("sent")

    suspend fun resetMedicationOutOfStockAlert(medicationId: String) {
        post(
            JSONObject()
                .put("action", "medication-stock-reset")
                .put("medicationId", medicationId)
        )
    }

    private suspend fun post(request: JSONObject): JSONObject {
        val endpoint = BuildConfig.GEMINI_PROXY_URL
            .takeIf(String::isNotBlank)
            ?: throw IOException("The family alert service is not configured for this build.")
        if (!endpoint.startsWith("https://")) {
            throw IOException("The family alert service must use HTTPS.")
        }

        val idToken = firebaseAuth.currentUser
            ?.getIdToken(true)
            ?.await()
            ?.token
            ?: throw IOException("Sign in to send the family SOS alert.")

        return withContext(Dispatchers.IO) {
            val connection = URL(endpoint).openConnection() as? HttpURLConnection
                ?: throw IOException("Could not connect to the family alert service.")
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.doOutput = true
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("Authorization", "Bearer $idToken")
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use {
                    it.write(request.toString())
                }

                val status = connection.responseCode
                val responseStream = if (status in 200..299) connection.inputStream else connection.errorStream
                val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val response = try {
                    JSONObject(responseBody)
                } catch (_: org.json.JSONException) {
                    throw IOException("The family alert service returned an invalid response.")
                }
                if (status !in 200..299) {
                    val message = response.optString("error")
                        .takeIf(String::isNotBlank)
                        ?.take(240)
                        ?: "The family alert service returned HTTP $status."
                    throw IOException(message)
                }
                response
            } finally {
                connection.disconnect()
            }
        }
    }
}
