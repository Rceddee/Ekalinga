package com.capstone.ekalinga.ui.screens.ocr

import android.content.Context
import com.capstone.ekalinga.data.remote.GeminiProxyClient
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class PrescriptionAnalyzerTest {

    private val geminiProxyClient = mockk<GeminiProxyClient>()
    private val analyzer = PrescriptionAnalyzer(geminiProxyClient, mockk<Context>(relaxed = true))

    @Test
    fun `analyze sends valid JSON instructions for prescription analysis`() = runTest {
        coEvery { geminiProxyClient.analyzePrescription(any(), null) } returns """
            {"doctor":"Dr Example","date":"","clinic":"","medications":[{"name":"Medicine A","dosage":"5 mg","frequency":"Daily","times":["08:00 AM"],"quantity":"30"}]}
        """.trimIndent()

        analyzer.analyze("Medicine A 5 mg")

        coVerify {
            geminiProxyClient.analyzePrescription(
                match {
                    it.contains("{\"doctor\":\"\",\"date\":\"\",\"clinic\":\"\",\"medications\":") &&
                        it.contains("OCR text:")
                },
                null
            )
        }
    }

    @Test
    fun `analyze preserves the OCR fallback and reports proxy errors`() = runTest {
        coEvery { geminiProxyClient.analyzePrescription(any(), null) } throws IOException(
            "The AI service is not configured."
        )

        val result = analyzer.analyze("unrecognized prescription text")

        assertTrue(result.aiDecodedNotice.contains("The AI service is not configured."))
        assertTrue(result.aiDecodedNotice.contains("Enter medication details manually."))
    }
}
