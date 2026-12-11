package com.farmdecor.app

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantHealthCheckContractTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun possibleDiseaseResultsDecodeUsingTheBackendContract() {
        val payload = """
            {
              "success": true,
              "request_id": "health-123",
              "assessment_status": "possible_matches",
              "crop_name": "Tomato",
              "results": [
                {"eppo_code": "APHISP", "name": "Aphis sp.", "confidence": 0.91427}
              ],
              "message": "These are possible plant health conditions, not a confirmed diagnosis.",
              "disclaimer": "Image-based suggestions are preliminary.",
              "provider_version": "2025-08-08 (7.4)",
              "future_field": "ignored"
            }
        """.trimIndent()

        val response = json.decodeFromString<DiseaseIdentificationDto>(payload)

        assertTrue(response.success)
        assertEquals("health-123", response.requestId)
        assertEquals("possible_matches", response.assessmentStatus)
        assertEquals("Tomato", response.cropName)
        assertEquals("APHISP", response.results.single().eppoCode)
        assertEquals("Aphis sp.", response.results.single().name)
        assertEquals(0.91427, response.results.single().confidence, 0.00001)
        assertTrue(response.disclaimer!!.contains("preliminary"))
    }

    @Test
    fun inconclusiveResultIsNotInterpretedAsHealthyPlant() {
        val payload = """
            {
              "success": true,
              "assessment_status": "inconclusive",
              "results": [],
              "message": "We could not identify a likely condition from these photographs."
            }
        """.trimIndent()

        val response = json.decodeFromString<DiseaseIdentificationDto>(payload)

        assertTrue(response.success)
        assertEquals("inconclusive", response.assessmentStatus)
        assertTrue(response.results.isEmpty())
        assertFalse(response.message!!.contains("healthy", ignoreCase = true))
    }
}
