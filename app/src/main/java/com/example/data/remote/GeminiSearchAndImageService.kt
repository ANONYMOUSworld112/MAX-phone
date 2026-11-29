package com.example.data.remote

import android.graphics.Bitmap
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
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val SEARCH_IMAGE_TAG = "GeminiSearchImage"
private const val SEARCH_MODEL_NAME = "gemini-3.8-flash"
private const val IMAGE_MODEL_NAME = "gemini-nano-banana-2.1"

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
 * Provides real-time Google Search Grounding (`gemini-3.8-flash` + `Tool.googleSearch()`)
 * and runtime Image Creation & Editing (`gemini-nano-banana-2.1`) via Firebase AI Logic
 * or an optional on-device Personal Gemini API Key.
 */
class GeminiSearchAndImageService {

    private val searchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = SEARCH_MODEL_NAME,
            tools = listOf(Tool.googleSearch())
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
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
            val lines = memories.take(8).joinToString("\n") { "- [${it.category}] ${it.fact}" }
            "\nPersonalization context learned from past conversations (adapt tone/currency/relevance subtly without forcing it):\n$lines\n"
        }

        val intentContext = if (recentIntentSummaries.isEmpty()) {
            ""
        } else {
            val formatted = IntentHistoryManager.formatForGeminiContext(recentIntentSummaries, maxItems = 6)
            "\nRecent user intent history (use to resolve follow-up questions referencing prior commands or searches):\n$formatted\n"
        }

        val recentContext = if (recentTurns.isEmpty()) {
            ""
        } else {
            val lines = recentTurns.take(4).reversed().joinToString("\n") { "${it.speaker}: ${it.text.take(180)}" }
            "\nRecent conversation continuity:\n$lines\n"
        }

        val prompt = """
            You are MAX, a crisp, accurate personal assistant with live Google Search access.
            $sessionContext$profileBlock
            Use Google Search grounding to answer with up-to-date, verified facts.
            Keep the answer well-structured, concise, and easy to scan on mobile.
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
            val response = withTimeout(60_000L) {
                searchModel.generateContent(prompt)
            }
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

            MaxResult.Success(
                GroundedSearchResult(
                    query = cleanQuery,
                    answerText = answerText,
                    sources = webSources,
                    searchQueries = queriesUsed
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(SEARCH_IMAGE_TAG, "Google Search grounding timed out", e)
            MaxResult.Failure(MaxErrors.aiTimeout())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(SEARCH_IMAGE_TAG, "Google Search grounding failed", e)
            MaxResult.Failure(MaxErrors.aiOfflineOrFailed(e.localizedMessage ?: "Google Search grounding failed"))
        }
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
                        imageModelName = IMAGE_MODEL_NAME
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(SEARCH_IMAGE_TAG, "Direct API image generation timed out", e)
                MaxResult.Failure(MaxErrors.aiTimeout())
            } catch (ce: CancellationException) {
                throw ce
            }
        }

        return try {
            val response = withTimeout(60_000L) {
                imageModel.generateContent(fullPrompt)
            }
            val bitmap = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image

            if (bitmap == null) {
                MaxResult.Failure(MaxErrors.aiOfflineOrFailed("The image model returned no image. Try rephrasing your prompt."))
            } else {
                MaxResult.Success(bitmap)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(SEARCH_IMAGE_TAG, "Image generation timed out", e)
            MaxResult.Failure(MaxErrors.aiTimeout())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(SEARCH_IMAGE_TAG, "Image generation failed", e)
            MaxResult.Failure(MaxErrors.aiOfflineOrFailed(e.localizedMessage ?: "Image generation failed"))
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
                        imageModelName = IMAGE_MODEL_NAME
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(SEARCH_IMAGE_TAG, "Direct API image editing timed out", e)
                MaxResult.Failure(MaxErrors.aiTimeout())
            } catch (ce: CancellationException) {
                throw ce
            }
        }

        return try {
            val promptContent = content {
                image(scaledBitmap)
                text(cleanInstruction)
            }
            val response = withTimeout(60_000L) {
                imageModel.generateContent(promptContent)
            }
            val edited = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image

            if (edited == null) {
                MaxResult.Failure(MaxErrors.aiOfflineOrFailed("The image model could not produce an edited image. Try a clearer edit instruction."))
            } else {
                MaxResult.Success(edited)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(SEARCH_IMAGE_TAG, "Image editing timed out", e)
            MaxResult.Failure(MaxErrors.aiTimeout())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(SEARCH_IMAGE_TAG, "Image editing failed", e)
            MaxResult.Failure(MaxErrors.aiOfflineOrFailed(e.localizedMessage ?: "Image editing failed"))
        }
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
