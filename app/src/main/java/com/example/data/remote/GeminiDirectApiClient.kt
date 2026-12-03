package com.example.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.core.MaxErrors
import com.example.core.MaxResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private const val DIRECT_API_TAG = "GeminiDirectApi"

const val DEFAULT_GEMINI_MODEL = "gemini-3.8-flash"
const val DEFAULT_GEMINI_IMAGE_MODEL = "gemini-nano-banana-2.1"

val SUPPORTED_CUSTOM_GEMINI_MODELS = listOf(
    "gemini-3.8-flash",
    "gemini-3.5-flash-lite",
    "gemini-4-argon"
)

data class AiBackendConfig(
    val useCustomApiKey: Boolean = false,
    val apiKey: String = "",
    val modelName: String = DEFAULT_GEMINI_MODEL
) {
    val resolvedModelName: String
        get() = modelName.trim().takeIf { it.isNotBlank() } ?: DEFAULT_GEMINI_MODEL

    val isCustomKeyActive: Boolean
        get() = useCustomApiKey && apiKey.trim().isNotBlank()

    val activeBackendLabel: String
        get() = if (isCustomKeyActive) "API KEY" else "FIREBASE AI"
}

/**
 * Direct REST client for the user's own optional Gemini API key stored strictly on-device.
 * Allows MAX to run all AI features without relying on Google Sign-In or Firebase Auth.
 * The API key is passed exclusively via the `x-goog-api-key` HTTP header and is never logged.
 */
object GeminiDirectApiClient {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

    suspend fun generateJson(
        config: AiBackendConfig,
        systemInstruction: String? = null,
        historyTurns: List<Pair<String, String>> = emptyList(),
        userPrompt: String,
        temperature: Double = 0.25
    ): MaxResult<String> = withContext(Dispatchers.IO) {
        val cleanKey = config.apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext MaxResult.Failure(
                MaxErrors.validationFailed("Personal Gemini API key is empty. Enter it in Settings or switch to Firebase AI.")
            )
        }

        val body = JSONObject().apply {
            if (!systemInstruction.isNullOrBlank()) {
                put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction))
                    )
                )
            }
            val contents = JSONArray()
            historyTurns.forEach { (role, text) ->
                val trimmed = text.trim()
                if (trimmed.isNotBlank()) {
                    val normalizedRole = if (role.equals("model", ignoreCase = true) || role.equals("assistant", ignoreCase = true)) {
                        "model"
                    } else {
                        "user"
                    }
                    contents.put(
                        JSONObject()
                            .put("role", normalizedRole)
                            .put("parts", JSONArray().put(JSONObject().put("text", trimmed)))
                    )
                }
            }
            contents.put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
            )
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", temperature)
                    .put("responseMimeType", "application/json")
            )
        }

        when (val rawResult = postGenerateContent(cleanKey, config.resolvedModelName, body)) {
            is MaxResult.Failure -> rawResult
            is MaxResult.Success -> {
                val text = extractCandidateText(rawResult.data)
                if (text.isBlank()) {
                    MaxResult.Failure(MaxErrors.aiOfflineOrFailed("Gemini API returned an empty response."))
                } else {
                    MaxResult.Success(stripJsonCodeFences(text))
                }
            }
        }
    }

    suspend fun generateJsonWithAudio(
        config: AiBackendConfig,
        audioBytes: ByteArray,
        mimeType: String,
        userPrompt: String,
        temperature: Double = 0.2
    ): MaxResult<String> = withContext(Dispatchers.IO) {
        val cleanKey = config.apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext MaxResult.Failure(
                MaxErrors.validationFailed("Personal Gemini API key is empty. Enter it in Settings or switch to Firebase AI.")
            )
        }
        val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        val parts = JSONArray()
            .put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", mimeType)
                        .put("data", base64Audio)
                )
            )
            .put(JSONObject().put("text", userPrompt))

        val body = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", parts)
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", temperature)
                    .put("responseMimeType", "application/json")
            )
        }

        when (val rawResult = postGenerateContent(cleanKey, config.resolvedModelName, body)) {
            is MaxResult.Failure -> rawResult
            is MaxResult.Success -> {
                val text = extractCandidateText(rawResult.data)
                if (text.isBlank()) {
                    MaxResult.Failure(MaxErrors.aiOfflineOrFailed("Gemini API returned an empty audio response."))
                } else {
                    MaxResult.Success(stripJsonCodeFences(text))
                }
            }
        }
    }

    suspend fun generateGroundedSearch(
        config: AiBackendConfig,
        query: String,
        prompt: String
    ): MaxResult<GroundedSearchResult> = withContext(Dispatchers.IO) {
        val cleanKey = config.apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext MaxResult.Failure(
                MaxErrors.validationFailed("Personal Gemini API key is empty.")
            )
        }

        val modelsToTry = buildList {
            add(config.resolvedModelName)
            if (DEFAULT_GEMINI_MODEL !in this) add(DEFAULT_GEMINI_MODEL)
            if ("gemini-3.5-flash-lite" !in this) add("gemini-3.5-flash-lite")
        }

        var lastFailure: MaxResult.Failure? = null
        for (modelName in modelsToTry) {
            val groundedBody = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                    )
                )
                put(
                    "tools",
                    JSONArray().put(JSONObject().put("google_search", JSONObject()))
                )
            }

            val groundedRes = postGenerateContent(cleanKey, modelName, groundedBody)
            if (groundedRes is MaxResult.Success) {
                val parsed = parseGroundedSearchResponse(query, groundedRes.data)
                if (parsed != null) return@withContext MaxResult.Success(parsed)
            } else if (groundedRes is MaxResult.Failure) {
                lastFailure = groundedRes
                val msg = groundedRes.error.userMessage.lowercase()
                // If key is unauthorized or quota exhausted, fail immediately
                if (msg.contains("invalid gemini api key") || msg.contains("unauthorized") || msg.contains("429")) {
                    return@withContext groundedRes
                }
                // If grounding tool itself was rejected, retry this model without google_search tool
                if (!msg.contains("not found")) {
                    val plainBody = JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject()
                                    .put("role", "user")
                                    .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                            )
                        )
                    }
                    val plainRes = postGenerateContent(cleanKey, modelName, plainBody)
                    if (plainRes is MaxResult.Success) {
                        val parsed = parseGroundedSearchResponse(query, plainRes.data)
                        if (parsed != null) return@withContext MaxResult.Success(parsed)
                    } else if (plainRes is MaxResult.Failure) {
                        lastFailure = plainRes
                    }
                }
            }
        }

        lastFailure ?: MaxResult.Failure(MaxErrors.aiOfflineOrFailed("No search answer returned."))
    }

    private fun parseGroundedSearchResponse(query: String, root: JSONObject): GroundedSearchResult? {
        val answerText = extractCandidateText(root)
        if (answerText.isBlank()) return null
        val candidate = root.optJSONArray("candidates")?.optJSONObject(0)
        val groundingMeta = candidate?.optJSONObject("groundingMetadata")
        val chunks = groundingMeta?.optJSONArray("groundingChunks")
        val sources = mutableListOf<WebSource>()
        if (chunks != null) {
            for (i in 0 until chunks.length()) {
                val web = chunks.optJSONObject(i)?.optJSONObject("web")
                val uri = web?.optString("uri", "")?.takeIf { it.isNotBlank() }
                if (uri != null) {
                    val title = web.optString("title", "").takeIf { it.isNotBlank() } ?: uri
                    sources.add(WebSource(title = title, uri = uri))
                }
            }
        }
        val queriesArr = groundingMeta?.optJSONArray("webSearchQueries")
        val queries = mutableListOf<String>()
        if (queriesArr != null) {
            for (i in 0 until queriesArr.length()) {
                val q = queriesArr.optString(i, "").trim()
                if (q.isNotBlank()) queries.add(q)
            }
        }
        return GroundedSearchResult(
            query = query,
            answerText = answerText,
            sources = sources.distinctBy { it.uri },
            searchQueries = queries
        )
    }

    suspend fun generateImage(
        config: AiBackendConfig,
        prompt: String,
        sourceBitmap: Bitmap? = null,
        imageModelName: String = DEFAULT_GEMINI_IMAGE_MODEL
    ): MaxResult<Bitmap> = withContext(Dispatchers.IO) {
        val cleanKey = config.apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext MaxResult.Failure(
                MaxErrors.validationFailed("Personal Gemini API key is empty. Enter it in Settings or switch to Firebase AI.")
            )
        }

        val parts = JSONArray()
        if (sourceBitmap != null) {
            val safeBitmap = if (sourceBitmap.config != Bitmap.Config.ARGB_8888) {
                sourceBitmap.copy(Bitmap.Config.ARGB_8888, false) ?: sourceBitmap
            } else {
                sourceBitmap
            }
            val baos = ByteArrayOutputStream()
            safeBitmap.compress(Bitmap.CompressFormat.JPEG, 90, baos)
            val base64Image = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", base64Image)
                )
            )
        }
        parts.put(JSONObject().put("text", prompt))

        val imageModelsToTry = buildList {
            add(imageModelName)
            if (DEFAULT_GEMINI_IMAGE_MODEL !in this) add(DEFAULT_GEMINI_IMAGE_MODEL)
            if ("gemini-3-pro-image" !in this) add("gemini-3-pro-image")
            if ("gemini-3.1-flash-lite-image" !in this) add("gemini-3.1-flash-lite-image")
        }

        val modalityVariants = listOf(
            JSONArray().put("IMAGE"),
            JSONArray().put("TEXT").put("IMAGE")
        )

        var lastError: MaxResult.Failure? = null
        for (modelName in imageModelsToTry) {
            for (modalities in modalityVariants) {
                val body = JSONObject().apply {
                    put(
                        "contents",
                        JSONArray().put(
                            JSONObject()
                                .put("role", "user")
                                .put("parts", parts)
                        )
                    )
                    put(
                        "generationConfig",
                        JSONObject().put("responseModalities", modalities)
                    )
                }

                when (val res = postGenerateContent(cleanKey, modelName, body)) {
                    is MaxResult.Success -> {
                        val decoded = extractCandidateBitmap(res.data)
                        if (decoded != null) {
                            return@withContext MaxResult.Success(decoded)
                        }
                        val fallbackText = extractCandidateText(res.data)
                        lastError = MaxResult.Failure(
                            MaxErrors.aiOfflineOrFailed(
                                fallbackText.ifBlank { "The image model returned no image. Try rephrasing your prompt." }
                            )
                        )
                    }
                    is MaxResult.Failure -> {
                        lastError = res
                        val msg = res.error.userMessage.lowercase()
                        if (msg.contains("invalid gemini api key") || msg.contains("unauthorized")) {
                            return@withContext res
                        }
                        if (msg.contains("not found") || msg.contains("429")) {
                            // Skip second modality variant and try next supported model
                            break
                        }
                    }
                }
            }
        }

        lastError ?: MaxResult.Failure(
            MaxErrors.aiOfflineOrFailed("Could not generate an image right now. Check your connection or API key in Settings.")
        )
    }

    suspend fun verifyApiKey(config: AiBackendConfig): MaxResult<String> =
        verifyApiKey(apiKey = config.apiKey, modelName = config.resolvedModelName)

    suspend fun verifyApiKey(
        apiKey: String,
        modelName: String = DEFAULT_GEMINI_MODEL
    ): MaxResult<String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.length < 16) {
            return MaxResult.Failure(MaxErrors.validationFailed("That doesn't look like a valid Gemini API key."))
        }
        val config = AiBackendConfig(
            useCustomApiKey = true,
            apiKey = cleanKey,
            modelName = modelName
        )
        return when (
            val result = generateJson(
                config = config,
                userPrompt = "Return valid JSON {\"ok\": true, \"status\": \"ready\"}",
                temperature = 0.0
            )
        ) {
            is MaxResult.Success -> MaxResult.Success("Connected to ${config.resolvedModelName}")
            is MaxResult.Failure -> result
        }
    }

    private fun extractCandidateBitmap(root: JSONObject): Bitmap? {
        val candidates = root.optJSONArray("candidates") ?: return null
        val first = candidates.optJSONObject(0) ?: return null
        val parts = first.optJSONObject("content")?.optJSONArray("parts") ?: return null
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val inlineData = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
            val b64 = inlineData.optString("data", "").trim()
            if (b64.isNotBlank()) {
                val bytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: continue
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) return bmp
            }
        }
        return null
    }

    internal fun stripJsonCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutOpen = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        return withoutOpen.trim().removeSuffix("```").trim()
    }

    private fun extractCandidateText(root: JSONObject): String {
        val candidates = root.optJSONArray("candidates") ?: return ""
        val first = candidates.optJSONObject(0) ?: return ""
        val parts = first.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val partText = parts.optJSONObject(i)?.optString("text", "").orEmpty()
            if (partText.isNotBlank()) {
                if (sb.isNotEmpty()) sb.append("\n")
                sb.append(partText)
            }
        }
        return sb.toString().trim()
    }

    private fun postGenerateContent(
        apiKey: String,
        modelName: String,
        payload: JSONObject
    ): MaxResult<JSONObject> {
        var connection: HttpURLConnection? = null
        return try {
            val endpoint = URL("$BASE_URL/$modelName:generateContent")
            connection = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val bodyText = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()

            if (code in 200..299) {
                MaxResult.Success(JSONObject(bodyText))
            } else {
                val apiMsg = runCatching {
                    JSONObject(bodyText).optJSONObject("error")?.optString("message", "").orEmpty()
                }.getOrDefault("")
                val friendly = when (code) {
                    400 -> if (apiMsg.contains("API key", ignoreCase = true)) {
                        "Invalid Gemini API key. Double-check your key in Settings."
                    } else {
                        apiMsg.ifBlank { "Gemini API rejected the request (HTTP 400)." }
                    }
                    401, 403 -> "Unauthorized Gemini API key (HTTP $code). Verify your key permissions in Settings."
                    404 -> "Model '$modelName' was not found for this API key. Try selecting gemini-3.8-flash."
                    429 -> "API key rate limit or quota reached (HTTP 429). Wait a moment or switch to Firebase AI."
                    else -> apiMsg.ifBlank { "Gemini API request failed (HTTP $code)." }
                }
                Log.w(DIRECT_API_TAG, "Gemini direct API error HTTP $code for model $modelName")
                MaxResult.Failure(MaxErrors.aiOfflineOrFailed(friendly))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(DIRECT_API_TAG, "Gemini direct API network error", e)
            MaxResult.Failure(MaxErrors.aiOfflineOrFailed(e.localizedMessage ?: "Network error contacting Gemini API."))
        } finally {
            connection?.disconnect()
        }
    }
}
