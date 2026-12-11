package com.farmdecor.app

import android.content.Context
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MultipartBody
import java.net.URLEncoder
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Serializable
data class PlantCandidateDto(
    @SerialName("scientific_name") val scientificName: String? = null,
    @SerialName("common_name") val commonName: String? = null,
    val confidence: Double? = null
)

@Serializable
data class PlantIdentificationDto(
    @SerialName("scientific_name") val scientificName: String? = null,
    @SerialName("common_name") val commonName: String? = null,
    val confidence: Double? = null,
    val candidates: List<PlantCandidateDto> = emptyList()
)

@Serializable
data class FarmDecorPlantDto(
    val id: Long,
    val name: String,
    @SerialName("guide_available") val guideAvailable: Boolean = false
)

@Serializable
data class GuideSummaryDto(
    val id: Long,
    val title: String,
    @SerialName("short_description") val shortDescription: String = "",
    @SerialName("cover_photo_url") val coverPhotoUrl: String? = null
)

@Serializable
data class IdentifyResponseDto(
    val success: Boolean,
    @SerialName("request_id") val requestId: String? = null,
    val identification: PlantIdentificationDto? = null,
    @SerialName("farm_decor_plant") val farmDecorPlant: FarmDecorPlantDto? = null,
    val guides: List<GuideSummaryDto> = emptyList(),
    val message: String? = null,
    val error: JsonElement? = null
)

@Serializable
data class DiseaseCandidateDto(
    @SerialName("eppo_code") val eppoCode: String,
    val name: String,
    val confidence: Double
)

@Serializable
data class DiseaseIdentificationDto(
    val success: Boolean,
    @SerialName("request_id") val requestId: String? = null,
    @SerialName("assessment_status") val assessmentStatus: String = "inconclusive",
    @SerialName("crop_name") val cropName: String? = null,
    val results: List<DiseaseCandidateDto> = emptyList(),
    val message: String? = null,
    val disclaimer: String? = null,
    @SerialName("provider_version") val providerVersion: String? = null
)

@Serializable
data class GuideCategoryDto(
    val id: Long,
    val name: String,
    val slug: String
)

@Serializable
data class GuideCategoriesResponseDto(
    val success: Boolean,
    val categories: List<GuideCategoryDto> = emptyList(),
    val message: String? = null
)

@Serializable
data class GuideSearchResponseDto(
    val success: Boolean,
    val guides: List<GuideSummaryDto> = emptyList(),
    val message: String? = null
)

@Serializable
data class GuideContentBlockDto(
    val type: String,
    val heading: String? = null,
    val text: String? = null,
    val items: List<String> = emptyList(),
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("video_url") val videoUrl: String? = null,
    @SerialName("video_platform") val videoPlatform: String? = null,
    @SerialName("video_id") val videoId: String? = null,
    @SerialName("video_embed_url") val videoEmbedUrl: String? = null,
    val caption: String? = null,
    @SerialName("image_caption") val imageCaption: String? = null,
    @SerialName("alt_text") val altText: String? = null,
    val alignment: String? = null,
    val url: String? = null,
    @SerialName("link_text") val linkText: String? = null,
    val quote: String? = null,
    val attribution: String? = null,
    val description: String? = null,
    val html: String? = null
)

@Serializable
data class GuideDetailDto(
    val id: Long,
    val title: String,
    @SerialName("short_description") val shortDescription: String = "",
    val content: List<GuideContentBlockDto> = emptyList(),
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class GuideDetailResponseDto(
    val success: Boolean,
    val guide: GuideDetailDto? = null,
    val message: String? = null
)

@Serializable
private data class ApiErrorDto(
    val message: String? = null,
    val error: JsonElement? = null
)

class GrowAssistantApiException(message: String, val statusCode: Int? = null) : Exception(message)

internal const val MAX_GROW_IMAGE_BYTES = 9 * 1024 * 1024
internal const val MAX_GROW_REQUEST_BYTES = 45 * 1024 * 1024

/** Reads an image stream with a hard limit so oversized content cannot exhaust app memory. */
internal fun readBoundedGrowPhoto(input: InputStream, maxBytes: Int = MAX_GROW_IMAGE_BYTES): ByteArray {
    require(maxBytes > 0) { "The photo size limit must be positive." }
    val output = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
    val buffer = ByteArray(8 * 1024)
    var total = 0
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        if (total > maxBytes - count) {
            throw IllegalArgumentException("A photo is too large to upload. Please choose a smaller image.")
        }
        output.write(buffer, 0, count)
        total += count
    }
    if (total == 0) throw IllegalArgumentException("One of the selected plant photos is empty.")
    return output.toByteArray()
}

object GrowAssistantJson {
    val instance = Json { ignoreUnknownKeys = true }
}

/**
 * All Grow Assistant traffic goes to Farm Decor's API. The app never calls Pl@ntNet directly.
 * API keys and provider credentials remain on the server.
 */
class GrowAssistantApi(
    private val baseUrl: String = BuildConfig.GROW_ASSISTANT_BASE_URL,
    private val client: OkHttpClient = defaultClient
) {
    suspend fun identify(context: Context, jpegBytes: ByteArray): IdentifyResponseDto =
        identify(context, listOf(jpegBytes))

    suspend fun identify(context: Context, images: List<ByteArray>): IdentifyResponseDto = withContext(Dispatchers.IO) {
        require(images.isNotEmpty() && images.size <= 5) { "Choose between one and five plant photos." }
        require(images.all { it.isNotEmpty() }) { "One of the selected plant photos is empty." }
        require(images.all { it.size <= MAX_GROW_IMAGE_BYTES }) { "A photo is too large to upload. Please choose a smaller image." }
        require(images.sumOf { it.size.toLong() } <= MAX_GROW_REQUEST_BYTES) { "The selected photos are too large. Choose fewer or smaller images." }
        val multipartBuilder = MultipartBody.Builder().setType(MultipartBody.FORM)
        images.forEachIndexed { index, bytes ->
            multipartBuilder.addFormDataPart(
                "images[]",
                "plant-${index + 1}.jpg",
                bytes.toRequestBody("image/jpeg".toMediaType())
            )
        }
        executeAuthenticatedJson(
            Request.Builder().url(endpoint("grow/identify"))
                .header("Accept", "application/json")
                .post(multipartBuilder.build())
                .build(),
            context
        )
    }

    suspend fun identifyDisease(
        context: Context,
        images: List<ByteArray>,
        cropName: String = ""
    ): DiseaseIdentificationDto = withContext(Dispatchers.IO) {
        require(images.isNotEmpty() && images.size <= 5) { "Choose between one and five photos of the same plant." }
        require(images.all { it.isNotEmpty() }) { "One of the selected photos is empty." }
        require(images.all { it.size <= MAX_GROW_IMAGE_BYTES }) { "A photo is too large to upload. Please choose a smaller image." }
        require(images.sumOf { it.size.toLong() } <= MAX_GROW_REQUEST_BYTES) { "The selected photos are too large. Choose fewer or smaller images." }
        val multipartBuilder = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("crop_name", cropName.trim().take(120))
        images.forEachIndexed { index, bytes ->
            multipartBuilder.addFormDataPart("images[]", "plant-health-" + (index + 1) + ".jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
            multipartBuilder.addFormDataPart("organs[]", "auto")
        }
        executeAuthenticatedJson(
            Request.Builder().url(endpoint("grow/disease-identify"))
                .header("Accept", "application/json")
                .post(multipartBuilder.build())
                .build(),
            context
        )
    }

    suspend fun fetchGuideCategories(): GuideCategoriesResponseDto = withContext(Dispatchers.IO) {
        executeJson(
            Request.Builder().url(endpoint("guides/categories")).header("Accept", "application/json").get().build(),
            client.newBuilder().callTimeout(12, TimeUnit.SECONDS).build()
        )
    }

    suspend fun searchGuides(query: String = ""): GuideSearchResponseDto = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        executeJson(
            Request.Builder().url(endpoint("guides/search") + if (query.isBlank()) "" else "?q=$encoded")
                .header("Accept", "application/json").get().build(),
            client.newBuilder().callTimeout(12, TimeUnit.SECONDS).build()
        )
    }

    suspend fun fetchGuide(guideId: Long): GuideDetailResponseDto = withContext(Dispatchers.IO) {
        require(guideId > 0) { "Guide ID must be positive." }
        executeJson(
            Request.Builder().url(endpoint("guides/$guideId")).header("Accept", "application/json").get().build(),
            client.newBuilder().callTimeout(20, TimeUnit.SECONDS).build()
        )
    }

    private fun endpoint(path: String): String {
        val normalized = baseUrl.trim()
        require(normalized.startsWith("https://")) { "Grow Assistant requires a secure HTTPS API address." }
        return normalized.trimEnd('/') + "/" + path.trimStart('/')
    }

    private inline fun <reified T> executeAuthenticatedJson(request: Request, context: Context): T {
        val auth = GrowAssistantAuth(context, baseUrl, client)
        val firstToken = auth.accessToken()
        val firstRequest = request.newBuilder().header("Authorization", "Bearer $firstToken").build()
        val firstResponse = client.newCall(firstRequest).execute()
        if (firstResponse.code == 401) {
            firstResponse.close()
            // Refresh (or re-register if the refresh token is no longer valid) once only.
            val replacementToken = auth.accessToken(forceRefresh = true)
            val retry = request.newBuilder().header("Authorization", "Bearer $replacementToken").build()
            return executeJson(retry)
        }
        return parseResponse(firstResponse)
    }

    private inline fun <reified T> executeJson(request: Request, httpClient: OkHttpClient = client): T {
        return parseResponse(httpClient.newCall(request).execute())
    }

    private inline fun <reified T> parseResponse(response: okhttp3.Response): T {
        response.use {
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching { json.decodeFromString<ApiErrorDto>(body) }.getOrNull()
                val nestedMessage = when (val error = detail?.error) {
                    is JsonObject -> error["message"]?.jsonPrimitive?.contentOrNull
                    is JsonPrimitive -> error.contentOrNull
                    else -> null
                }
                throw GrowAssistantApiException(
                    detail?.message ?: nestedMessage ?: "Farm Decor could not complete the request. Please try again.",
                    response.code
                )
            }
            if (body.isBlank()) throw GrowAssistantApiException("The Farm Decor server returned an empty response.", response.code)
            return runCatching { json.decodeFromString<T>(body) }
                .getOrElse { throw GrowAssistantApiException("The Farm Decor server returned an unexpected response.", response.code) }
        }
    }

    companion object {
        private val json = GrowAssistantJson.instance
        private val defaultClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(35, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .build()
    }
}
