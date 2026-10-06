package com.capstone.ekalinga.ui.screens.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrParserTest {

    @Test
    fun `parsePrescription extracts name and dosage correctly from first line`() {
        val text = "Amoxicillin 500mg\nTake once daily"
        val result = OcrParser.parsePrescription(text)
        
        val med = result.medications.first()
        assertEquals("Amoxicillin", med.name)
        assertEquals("500mg", med.dosage)
        assertEquals("Mon-Sun", med.frequency)
    }

    @Test
    fun `parsePrescription extracts dosage from second line if missing from first`() {
        val text = "Losartan\n100 mg tab\nDaily"
        val result = OcrParser.parsePrescription(text)
        
        val med = result.medications.first()
        assertEquals("Losartan", med.name)
        assertEquals("100 mg", med.dosage)
    }

    @Test
    fun `parsePrescription identifies twice daily frequency`() {
        val text = "Metformin 500mg\nTake twice daily after meals"
        val result = OcrParser.parsePrescription(text)
        
        val med = result.medications.first()
        assertTrue(med.frequency.startsWith("Twice Daily"))
        assertEquals(2, med.recommendedTimes.size)
        assertEquals("08:00 AM", med.recommendedTimes[0])
        assertEquals("08:00 PM", med.recommendedTimes[1])
    }

    @Test
    fun `parsePrescription identifies thrice daily frequency with latin abbreviation`() {
        val text = "Paracetamol 500mg\n1 tab t.i.d"
        val result = OcrParser.parsePrescription(text)
        
        val med = result.medications.first()
        assertTrue(med.frequency.startsWith("3 Times Daily"))
        assertEquals(3, med.recommendedTimes.size)
    }

    @Test
    fun `parsePrescription extracts multiple medications from one prescription`() {
        val result = OcrParser.parsePrescription(
            "Metformin 500mg\nTake twice daily\nLosartan 50mg\nTake once daily"
        )

        assertEquals(2, result.medications.size)
        assertEquals(listOf("Metformin", "Losartan"), result.medications.map { it.name })
    }

    @Test
    fun `parsePrescription handles empty input gracefully`() {
        val result = OcrParser.parsePrescription("")
        assertTrue(result.medications.isEmpty())

        val single = OcrParser.parseSingle("")
        assertEquals("Unknown", single.name)
    }
}
