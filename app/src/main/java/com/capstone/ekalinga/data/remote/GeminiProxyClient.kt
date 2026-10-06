package com.capstone.ekalinga.data.remote

import com.capstone.ekalinga.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class GeminiProxyMessage(
    val role: String,
    val text: String
)

@Singleton
class GeminiProxyClient @Inject constructor(
    private val firebaseAuth: FirebaseAuth
) {
    suspend fun generateChat(contents: List<GeminiProxyMessage>): String {
        val messages = JSONArray().apply {
            contents.forEach { message ->
                put(
                    JSONObject()
                        .put("role", message.role)
                        .put("text", message.text)
                )
            }
        }
        return post(JSONObject().put("feature", "chat").put("contents", messages))
    }

    suspend fun analyzePrescription(
        prompt: String,
        imageBase64: String?
    ): String {
        val request = JSONObject()
            .put("feature", "prescription")
            .put("prompt", prompt)

        if (imageBase64 != null) {
            request
                .put("imageMimeType", "image/jpeg")
                .put("imageBase64", imageBase64)
        }

        return post(request)
    }

    private suspend fun post(request: JSONObject): String {
        val endpoint = BuildConfig.GEMINI_PROXY_URL
            .takeIf(String::isNotBlank)
            ?: throw IOException("The AI service is not configured for this build.")
        if (!endpoint.startsWith("https://")) {
            throw IOException("The AI service endpoint must use HTTPS.")
        }

        val idToken = firebaseAuth.currentUser
            ?.getIdToken(false)
            ?.await()
            ?.token
            ?: throw IOException("Sign in to use the AI service.")

        return withContext(Dispatchers.IO) {
            val connection = URL(endpoint).openConnection() as? HttpURLConnection
                ?: throw IOException("Could not connect to the AI service.")

            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 60_000
                connection.doOutput = true
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("Authorization", "Bearer $idToken")
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use {
                    it.write(request.toString())
                }

                val status = connection.responseCode
                val responseStream = if (status in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                }.orEmpty()

                if (status !in 200..299) {
                    val serviceMessage = try {
                        JSONObject(responseBody).optString("error").takeIf(String::isNotBlank)
                    } catch (_: org.json.JSONException) {
                        null
                    }
                    val message = serviceMessage?.take(240)
                        ?: "The AI service returned HTTP $status."
                    throw IOException(message)
                }

                JSONObject(responseBody).optString("text")
                    .takeIf(String::isNotBlank)
                    ?: throw IOException("The AI service returned an empty response.")
            } finally {
                connection.disconnect()
            }
        }
    }
}
