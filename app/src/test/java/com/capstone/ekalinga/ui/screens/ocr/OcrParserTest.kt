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
        assertTrue(med.recommendedTimes.isEmpty())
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
    fun `parsePrescription does not invent missing dose schedule or quantity`() {
        val result = OcrParser.parsePrescription("Losartan")

        val med = result.medications.first()
        assertEquals("", med.dosage)
        assertEquals("", med.frequency)
        assertTrue(med.recommendedTimes.isEmpty())
        assertEquals("", med.quantity)
    }

    @Test
    fun `parsePrescription extracts quantity only when it is written`() {
        val result = OcrParser.parsePrescription(
            "Losartan 50mg\nDispense 30"
        )

        assertEquals("30", result.medications.single().quantity)
        assertEquals(
            "",
            OcrParser.parsePrescription("Losartan 50mg").medications.single().quantity
        )
    }

    @Test
    fun `parsePrescription keeps explicit dose without inventing schedule`() {
        val result = OcrParser.parsePrescription("Losartan 50mg")

        val med = result.medications.first()
        assertEquals("50mg", med.dosage)
        assertEquals("", med.frequency)
        assertTrue(med.recommendedTimes.isEmpty())
    }

    @Test
    fun `parsePrescription identifies twice daily frequency`() {
        val text = "Metformin 500mg\nTake twice daily after meals"
        val result = OcrParser.parsePrescription(text)
        
        val med = result.medications.first()
        assertTrue(med.frequency.startsWith("Twice Daily"))
        assertTrue(med.recommendedTimes.isEmpty())
    }

    @Test
    fun `parsePrescription extracts clock times only when written`() {
        val result = OcrParser.parsePrescription(
            "Metformin 500mg\nTake twice daily at 8:00 AM and 8:00 PM"
        )

        assertEquals(
            listOf("08:00 AM", "08:00 PM"),
            result.medications.first().recommendedTimes
        )
    }

    @Test
    fun `parsePrescription identifies thrice daily frequency with latin abbreviation`() {
        val text = "Paracetamol 500mg\n1 tab t.i.d"
        val result = OcrParser.parsePrescription(text)
        
        val med = result.medications.first()
        assertTrue(med.frequency.startsWith("3 Times Daily"))
        assertTrue(med.recommendedTimes.isEmpty())
    }

    @Test
    fun `parsePrescription recognizes common bd and tds shorthand`() {
        val bdResult = OcrParser.parsePrescription("Amlodipine 5mg\n1 tablet bd")
        val tdsResult = OcrParser.parsePrescription("Paracetamol 500mg\n1 tab t.d.s")

        assertTrue(bdResult.medications.first().frequency.startsWith("Twice Daily"))
        assertTrue(tdsResult.medications.first().frequency.startsWith("3 Times Daily"))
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
