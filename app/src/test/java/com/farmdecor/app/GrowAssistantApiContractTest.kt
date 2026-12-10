package com.farmdecor.app

import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GrowAssistantApiContractTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun identificationResponseUsesDocumentedSnakeCaseFields() {
        val payload = """
            {
              "success": true,
              "request_id": "req-123",
              "identification": {
                "scientific_name": "Solanum lycopersicum",
                "common_name": "Tomato",
                "confidence": 0.91,
                "candidates": [
                  {"scientific_name": "Solanum lycopersicum", "common_name": "Tomato", "confidence": 0.91}
                ]
              },
              "farm_decor_plant": {"id": 12, "name": "Tomato", "guide_available": true},
              "guides": [{"id": 101, "title": "Growing tomatoes", "short_description": "A starter guide"}],
              "future_server_field": "ignored"
            }
        """.trimIndent()

        val response = json.decodeFromString<IdentifyResponseDto>(payload)

        assertTrue(response.success)
        assertEquals("req-123", response.requestId)
        assertEquals("Solanum lycopersicum", response.identification?.scientificName)
        assertEquals(0.91, response.identification?.confidence ?: 0.0, 0.0001)
        assertEquals(12L, response.farmDecorPlant?.id)
        assertTrue(response.farmDecorPlant?.guideAvailable == true)
        assertEquals(101L, response.guides.first().id)
    }

    @Test
    fun guideContentBlocksAreParsedAndUnknownFieldsAreIgnored() {
        val payload = """
            {
              "success": true,
              "guide": {
                "id": 101,
                "title": "Growing tomatoes",
                "content": [
                  {"type": "paragraph", "text": "Prepare the soil.", "future_style": "callout"},
                  {
                    "type": "video",
                    "heading": "Planting demonstration",
                    "video_url": "https://youtu.be/abcdefghijk",
                    "video_platform": "youtube",
                    "video_id": "abcdefghijk",
                    "video_embed_url": "https://www.youtube-nocookie.com/embed/abcdefghijk"
                  }
                ]
              }
            }
        """.trimIndent()

        val response = json.decodeFromString<GuideDetailResponseDto>(payload)

        assertTrue(response.success)
        assertEquals("Prepare the soil.", response.guide?.content?.first()?.text)
        assertEquals("paragraph", response.guide?.content?.first()?.type)
        val video = response.guide?.content?.get(1)
        assertEquals("video", video?.type)
        assertEquals("youtube", video?.videoPlatform)
        assertEquals("abcdefghijk", video?.videoId)
        assertEquals("https://www.youtube-nocookie.com/embed/abcdefghijk", video?.videoEmbedUrl)
    }
}
