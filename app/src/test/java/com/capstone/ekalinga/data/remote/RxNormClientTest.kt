package com.capstone.ekalinga.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RxNormClientTest {

    private val client = RxNormClient()

    @Test
    fun `parseCandidates keeps valid distinct concepts`() {
        val response = """
            {
              "approximateGroup": {
                "candidate": [
                  {"rxcui":"6809","name":"metformin 500 MG Oral Tablet","score":"100"},
                  {"rxcui":"6809","name":"duplicate","score":"99"},
                  {"rxcui":"83367","name":"Metformin hydrochloride \u0026 derivatives","score":92},
                  {"rxcui":"","name":"missing code","score":"80"},
                  {"rxcui":"123","name":"","score":"70"}
                ]
              }
            }
        """.trimIndent()

        val candidates = client.parseCandidates(response)

        assertEquals(2, candidates.size)
        assertEquals("6809", candidates[0].rxcui)
        assertEquals("metformin 500 MG Oral Tablet", candidates[0].name)
        assertEquals("83367", candidates[1].rxcui)
        assertEquals("Metformin hydrochloride & derivatives", candidates[1].name)
        assertEquals("92", candidates[1].score)
    }

    @Test
    fun `parseCandidates returns empty list when there are no matches`() {
        assertTrue(client.parseCandidates("""{"approximateGroup":{}}""").isEmpty())
    }
}
