package com.capstone.ekalinga.ui.screens.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.capstone.ekalinga.data.remote.GeminiProxyClient
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ViewModelScoped
import kotlinx.coroutines.CancellationException
import java.io.IOException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

@ViewModelScoped
class PrescriptionAnalyzer @Inject constructor(
    private val geminiProxyClient: GeminiProxyClient,
    @param:ApplicationContext private val context: Context
) {
    suspend fun analyze(ocrText: String, imageUri: Uri? = null): PrescriptionOcrResult {
        val localResult = OcrParser.parsePrescription(ocrText)
        if (ocrText.isBlank() && imageUri == null) return localResult.copy(
            aiDecodedNotice = "No text was recognized. Enter the prescription details manually."
        )

        return try {
            val prompt = """
                Analyze the prescription image and OCR text. Read handwriting only when reasonably clear.
                Do not prescribe, correct, or guess any medicine, strength, frequency, or time.
                If a value is unclear, return an empty string for that value.
                Return only JSON with this shape:
                {"doctor":"","date":"","clinic":"","medications":[{"name":"","dosage":"","frequency":"","times":[""],"quantity":""}]}

                OCR text:
                $ocrText
            """.trimIndent()
            val bitmap = imageUri?.let(::decodeScaledBitmap)
            val responseText = try {
                val imageBase64 = bitmap?.let { image ->
                    ByteArrayOutputStream().use { output ->
                        image.compress(Bitmap.CompressFormat.JPEG, 85, output)
                        Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                    }
                }
                geminiProxyClient.analyzePrescription(prompt, imageBase64)
            } finally {
                bitmap?.recycle()
                if (imageUri?.scheme == "file") {
                    imageUri.path?.let(::File)?.delete()
                }
            }
            val jsonStart = responseText.indexOf('{')
            val jsonEnd = responseText.lastIndexOf('}')
            if (jsonStart < 0 || jsonEnd < jsonStart) {
                return fallbackResult(localResult, "AI returned a response that could not be read.")
            }

            val json = JSONObject(responseText.substring(jsonStart, jsonEnd + 1))
            val medicationArray = json.optJSONArray("medications")
            val medications = buildList {
                if (medicationArray != null) {
                    for (index in 0 until medicationArray.length()) {
                        val item = medicationArray.optJSONObject(index) ?: continue
                        val name = item.optString("name").trim()
                        if (name.isBlank()) continue
                        val timesArray = item.optJSONArray("times")
                        val times = buildList {
                            if (timesArray != null) {
                                for (timeIndex in 0 until timesArray.length()) {
                                    timesArray.optString(timeIndex).trim()
                                        .takeIf(String::isNotBlank)?.let(::add)
                                }
                            }
                        }
                        add(
                            MedicationOcrResult(
                                name = name,
                                dosage = item.optString("dosage").trim(),
                                frequency = item.optString("frequency").trim(),
                                recommendedTimes = times,
                                quantity = item.optString("quantity").trim().ifBlank { "0" },
                                date = json.optString("date").ifBlank { localResult.date },
                                doctor = json.optString("doctor").ifBlank { localResult.doctor },
                                instructions = ""
                            )
                        )
                    }
                }
            }
            if (medications.isEmpty()) {
                return fallbackResult(localResult, "AI could not identify a medication with enough confidence.")
            }

            PrescriptionOcrResult(
                medications = medications,
                doctor = json.optString("doctor").ifBlank { localResult.doctor },
                date = json.optString("date").ifBlank { localResult.date },
                clinic = json.optString("clinic").ifBlank { localResult.clinic },
                specialty = localResult.specialty,
                rawText = ocrText,
                aiDecodedNotice = "AI transcription ready. Verify every detail against the original prescription."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (error: Exception) {
            val message = (error as? IOException)?.message
                ?.takeIf(String::isNotBlank)
                ?: "AI analysis failed. Check your connection and try again."
            fallbackResult(localResult, message)
        }
    }

    private fun fallbackResult(
        result: PrescriptionOcrResult,
        reason: String = "AI could not confirm the prescription."
    ): PrescriptionOcrResult {
        val guidance = if (result.medications.isEmpty()) {
            "Enter medication details manually."
        } else {
            "Treat these as suggestions and verify every detail manually."
        }
        return result.copy(aiDecodedNotice = "$reason $guidance")
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > 1600 || bounds.outHeight / sampleSize > 1600) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }
}
