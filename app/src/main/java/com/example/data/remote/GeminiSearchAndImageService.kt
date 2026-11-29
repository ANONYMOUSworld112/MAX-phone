package com.example.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.core.graphics.scale
import com.example.core.MaxErrors
import com.example.core.MaxResult
import com.example.core.UserSessionContext
import com.example.data.history.IntentHistoryManager
import com.example.data.history.IntentSummary
import com.example.data.local.ConversationTurnEntity
import com.example.data.local.UserMemoryEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val SEARCH_IMAGE_TAG = "GeminiSearchImage"
private const val SEARCH_MODEL_NAME = "gemini-3.8-flash"
private const val IMAGE_MODEL_PRIMARY = "gemini-nano-banana-2.1"
private const val IMAGE_MODEL_FALLBACK = "gemini-3.1-flash-lite-image"

data class WebSource(
    val title: String,
    val uri: String
)

data class GroundedSearchResult(
    val query: String,
    val answerText: String,
    val sources: List<WebSource>,
    val searchQueries: List<String>
)

/**
 * Provides real-time Google Search Grounding (`gemini-3.8-flash` + `Tool.googleSearch()` with
 * automatic resilient fallback) and runtime Image Creation & Editing (`gemini-nano-banana-2.1`
 * with `ImagePart` + `InlineDataPart` extraction) via Firebase AI Logic or an optional on-device
 * Personal Gemini API Key.
 */
class GeminiSearchAndImageService {

    private val searchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = SEARCH_MODEL_NAME,
            tools = listOf(Tool.googleSearch())
        )
    }

    private val plainAnswerModel by lazy {
        Firebase.ai.generativeModel(modelName = SEARCH_MODEL_NAME)
    }

    private val primaryImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL_PRIMARY,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
            }
        )
    }

    private val primaryImageOnlyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL_PRIMARY,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val fallbackImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL_FALLBACK,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
            }
        )
    }

    suspend fun groundedSearch(
        query: String,
        memories: List<UserMemoryEntity> = emptyList(),
        recentTurns: List<ConversationTurnEntity> = emptyList(),
        recentIntentSummaries: List<IntentSummary> = emptyList(),
        userSession: UserSessionContext = UserSessionContext(),
        apiConfig: AiBackendConfig = AiBackendConfig(),
        userProfilePrompt: String = ""
    ): MaxResult<GroundedSearchResult> {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return MaxResult.Failure(MaxErrors.validationFailed("Enter a question to search the web."))
        }

        val sessionContext = userSession.toAiConversationContext()
        val profileBlock = if (userProfilePrompt.isBlank()) "" else "\n$userProfilePrompt\n"

        val memoryContext = if (memories.isEmpty()) {
            ""
        } else {
            val lines = memories.take(6).joinToString("\n") { "- [${it.category}] ${it.fact}" }
            "\nPersonalization context:\n$lines\n"
        }

        val intentContext = if (recentIntentSummaries.isEmpty()) {
            ""
        } else {
            val formatted = IntentHistoryManager.formatForGeminiContext(recentIntentSummaries, maxItems = 4)
            "\nRecent context:\n$formatted\n"
        }

        val recentContext = if (recentTurns.isEmpty()) {
            ""
        } else {
            val lines = recentTurns.take(3).reversed().joinToString("\n") { "${it.speaker}: ${it.text.take(160)}" }
            "\nRecent conversation:\n$lines\n"
        }

        val prompt = """
            You are MAX, a clear, accurate personal assistant with live Google Search access.
            $sessionContext$profileBlock
            Use Google Search grounding to answer with up-to-date, verified facts.
            Keep the answer well-structured, concise, and easy to read on mobile.
            $memoryContext$intentContext$recentContext
            Question: $cleanQuery
        """.trimIndent()

        if (apiConfig.isCustomKeyActive) {
            return try {
                withTimeout(55_000L) {
                    GeminiDirectApiClient.generateGroundedSearch(
                        config = apiConfig,
                        query = cleanQuery,
                        prompt = prompt
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(SEARCH_IMAGE_TAG, "Direct API search timed out", e)
                MaxResult.Failure(MaxErrors.aiTimeout())
            } catch (ce: CancellationException) {
                throw ce
            }
        }

        return try {
            val response = withTimeout(55_000L) {
                searchModel.generateContent(prompt)
            }
            parseFirebaseSearchResponse(cleanQuery, response)
        } catch (e: TimeoutCancellationException) {
            Log.e(SEARCH_IMAGE_TAG, "Google Search grounding timed out", e)
            MaxResult.Failure(MaxErrors.aiTimeout())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(SEARCH_IMAGE_TAG, "Google Search tool failed (${e.localizedMessage}); retrying with standard Gemini answer", e)
            // Graceful resilience: if the grounding tool itself fails on the project tier, retry with standard Gemini
            try {
                val fallbackResponse = withTimeout(45_000L) {
                    plainAnswerModel.generateContent(prompt)
                }
                val answer = fallbackResponse.text?.trim().orEmpty()
                if (answer.isNotBlank()) {
                    MaxResult.Success(
                        GroundedSearchResult(
                            query = cleanQuery,
                            answerText = answer,
                            sources = emptyList(),
                            searchQueries = listOf(cleanQuery)
                        )
                    )
                } else {
                    MaxResult.Failure(
                        MaxErrors.aiOfflineOrFailed(
                            e.localizedMessage ?: "Google Search could not complete right now. Try again or add a Personal API Key in Settings."
                        )
                    )
                }
            } catch (ce2: CancellationException) {
                throw ce2
            } catch (e2: Exception) {
                Log.e(SEARCH_IMAGE_TAG, "Fallback search also failed", e2)
                MaxResult.Failure(
                    MaxErrors.aiOfflineOrFailed(
                        e.localizedMessage ?: e2.localizedMessage ?: "Search failed. Check internet connection or configure your API key in Settings."
                    )
                )
            }
        }
    }

    private fun parseFirebaseSearchResponse(
        cleanQuery: String,
        response: GenerateContentResponse
    ): MaxResult<GroundedSearchResult> {
        val answerText = response.text?.trim().orEmpty()
        if (answerText.isBlank()) {
            return MaxResult.Failure(MaxErrors.aiOfflineOrFailed("No search answer returned."))
        }

        val groundingMeta = response.candidates.firstOrNull()?.groundingMetadata
        val webSources = groundingMeta?.groundingChunks
            ?.mapNotNull { chunk ->
                val web = chunk.web
                val uri = web?.uri?.takeIf { it.isNotBlank() }
                if (uri != null) {
                    WebSource(
                        title = web.title?.takeIf { it.isNotBlank() } ?: uri,
                        uri = uri
                    )
                } else null
            }
            ?.distinctBy { it.uri }
            .orEmpty()

        val queriesUsed = groundingMeta?.webSearchQueries.orEmpty()

        return MaxResult.Success(
            GroundedSearchResult(
                query = cleanQuery,
                answerText = answerText,
                sources = webSources,
                searchQueries = queriesUsed
            )
        )
    }

    suspend fun generateImage(
        prompt: String,
        styleHints: List<UserMemoryEntity> = emptyList(),
        apiConfig: AiBackendConfig = AiBackendConfig()
    ): MaxResult<Bitmap> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return MaxResult.Failure(MaxErrors.validationFailed("Describe the image you want to create."))
        }

        val tasteHint = styleHints
            .filter { it.category == "STYLE" || it.category == "PREFERENCE" }
            .take(3)
            .joinToString("; ") { it.fact }

        val fullPrompt = if (tasteHint.isNotBlank()) {
            "$cleanPrompt. Subtle user preference context if relevant: $tasteHint"
        } else {
            cleanPrompt
        }

        if (apiConfig.isCustomKeyActive) {
            return try {
                withTimeout(60_000L) {
                    GeminiDirectApiClient.generateImage(
                        config = apiConfig,
                        prompt = fullPrompt,
                        sourceBitmap = null,
                        imageModelName = IMAGE_MODEL_PRIMARY
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(SEARCH_IMAGE_TAG, "Direct API image generation timed out", e)
                MaxResult.Failure(MaxErrors.aiTimeout())
            } catch (ce: CancellationException) {
                throw ce
            }
        }

        return generateWithFirebaseImageModels { model ->
            model.generateContent(fullPrompt)
        }
    }

    suspend fun editImage(
        sourceBitmap: Bitmap,
        instruction: String,
        apiConfig: AiBackendConfig = AiBackendConfig()
    ): MaxResult<Bitmap> {
        val cleanInstruction = instruction.trim()
        if (cleanInstruction.isBlank()) {
            return MaxResult.Failure(MaxErrors.validationFailed("Describe how you want to edit the selected image."))
        }

        val scaledBitmap = scaleBitmapSafely(sourceBitmap, maxEdgePx = 1280)

        if (apiConfig.isCustomKeyActive) {
            return try {
                withTimeout(60_000L) {
                    GeminiDirectApiClient.generateImage(
                        config = apiConfig,
                        prompt = cleanInstruction,
                        sourceBitmap = scaledBitmap,
                        imageModelName = IMAGE_MODEL_PRIMARY
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(SEARCH_IMAGE_TAG, "Direct API image editing timed out", e)
                MaxResult.Failure(MaxErrors.aiTimeout())
            } catch (ce: CancellationException) {
                throw ce
            }
        }

        val promptContent = content {
            image(scaledBitmap)
            text(cleanInstruction)
        }
        return generateWithFirebaseImageModels { model ->
            model.generateContent(promptContent)
        }
    }

    private suspend fun generateWithFirebaseImageModels(
        invoke: suspend (com.google.firebase.ai.GenerativeModel) -> GenerateContentResponse
    ): MaxResult<Bitmap> {
        val candidates = listOf(
            "gemini-nano-banana-2.1 (TEXT+IMAGE)" to primaryImageModel,
            "gemini-nano-banana-2.1 (IMAGE)" to primaryImageOnlyModel,
            "gemini-3.1-flash-lite-image (TEXT+IMAGE)" to fallbackImageModel
        )
        var lastErrorMsg: String? = null

        for ((label, model) in candidates) {
            try {
                val response = withTimeout(60_000L) {
                    invoke(model)
                }
                val bitmap = extractBitmapFromResponse(response)
                if (bitmap != null) {
                    return MaxResult.Success(bitmap)
                }
                val explanation = response.text?.trim().orEmpty()
                lastErrorMsg = explanation.ifBlank {
                    "The image model returned no image. Try describing the scene more clearly."
                }
                Log.w(SEARCH_IMAGE_TAG, "$label returned no bitmap part; text=${explanation.take(120)}")
            } catch (e: TimeoutCancellationException) {
                Log.e(SEARCH_IMAGE_TAG, "$label timed out", e)
                return MaxResult.Failure(MaxErrors.aiTimeout())
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(SEARCH_IMAGE_TAG, "$label failed: ${e.localizedMessage}", e)
                lastErrorMsg = e.localizedMessage ?: "Image generation failed."
                // If App Check / Auth / Network failed completely, no need to keep retrying every variant
                val lower = lastErrorMsg.lowercase()
                if (lower.contains("unable to resolve host") || lower.contains("failed to connect")) {
                    break
                }
            }
        }

        return MaxResult.Failure(
            MaxErrors.aiOfflineOrFailed(
                lastErrorMsg ?: "Image generation failed. You can also add a Personal Gemini API Key in Settings."
            )
        )
    }

    private fun extractBitmapFromResponse(response: GenerateContentResponse): Bitmap? {
        val parts = response.candidates.firstOrNull()?.content?.parts ?: return null
        // 1. Standard ImagePart (Bitmap decoded by SDK)
        val directImage = parts.filterIsInstance<ImagePart>().firstOrNull()?.image
        if (directImage != null) return directImage

        // 2. Fallback: InlineDataPart containing raw PNG/JPEG/WEBP bytes
        for (part in parts.filterIsInstance<InlineDataPart>()) {
            if (part.mimeType.startsWith("image/", ignoreCase = true) && part.inlineData.isNotEmpty()) {
                val decoded = runCatching {
                    BitmapFactory.decodeByteArray(part.inlineData, 0, part.inlineData.size)
                }.getOrNull()
                if (decoded != null) return decoded
            }
        }
        return null
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxEdgePx: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val maxDim = maxOf(w, h)
        if (maxDim <= maxEdgePx || maxDim <= 0) return bitmap
        val scale = maxEdgePx.toFloat() / maxDim.toFloat()
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        return bitmap.scale(targetW, targetH, true)
    }
}
