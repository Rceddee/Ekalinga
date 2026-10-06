package com.capstone.ekalinga.data

import com.capstone.ekalinga.data.repository.ClinicalKnowledgeEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClinicalKnowledgeEngineTest {

    @Test
    fun `evaluate detects chest pain as critical emergency`() {
        val result = ClinicalKnowledgeEngine.evaluate("I have sudden chest pain and can't breathe")
        assertTrue("Expected isEmergency to be true", result.isEmergency)
        assertTrue(result.responseText.contains("URGENT MEDICAL ATTENTION"))
        assertTrue(result.responseText.contains("SOS button"))
    }

    @Test
    fun `evaluate returns blood pressure advice for bp queries`() {
        val result = ClinicalKnowledgeEngine.evaluate("What is normal blood pressure for a 70 year old?")
        assertFalse("Blood pressure question should not be marked as immediate emergency", result.isEmergency)
        assertTrue(result.responseText.contains("Blood Pressure Guidance"))
        assertTrue(result.responseText.contains("130/80"))
    }

    @Test
    fun `evaluate returns medication advice for missed pill queries`() {
        val result = ClinicalKnowledgeEngine.evaluate("I missed my morning blood pressure medication pill")
        assertFalse(result.isEmergency)
        assertTrue(result.responseText.contains("Medication Safety"))
        assertTrue(result.responseText.contains("Never double up"))
    }

    @Test
    fun `evaluate returns general wellness advice for other queries`() {
        val result = ClinicalKnowledgeEngine.evaluate("How can I stay active today?")
        assertFalse(result.isEmergency)
        assertTrue(result.responseText.contains("Health Assistant Advice"))
    }
}
