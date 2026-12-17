package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

data class AiGeneratedBotBlueprint(
    val jsCode: String,
    val botStyle: String,
    val embedColorHex: String,
    val previewTitle: String,
    val previewBody: String,
    val suggestedCommands: List<AiCommandDraft>
)

data class AiCommandDraft(
    val name: String,
    val description: String,
    val category: String,
    val responseBody: String
)

sealed interface AiImageResult {
    data class Success(val pngBytes: ByteArray, val modelUsed: String) : AiImageResult
    data class Error(val message: String) : AiImageResult
}

/**
 * Firebase AI Logic (Gemini API) service powering ReXTer AI Bot Builder, AI code fixer,
 * Discord slash AI commands (/ai, /ai-story, /ai-meme, /ai-quiz, /ai-code, /ai-translate),
 * and /imagine image generation with zero API keys stored in client code.
 */
class ReXTerAiService(private val appContext: Context) {

    companion object {
        private const val TAG = "ReXTerAiService"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val IMAGE_TIMEOUT_MS = 60_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }

    private fun ensureFirebaseReady() {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            val initialized = runCatching { FirebaseApp.initializeApp(appContext) }.getOrNull()
            if (initialized == null && FirebaseApp.getApps(appContext).isEmpty()) {
                Log.e(TAG, "FirebaseApp.initializeApp returned null — google_app_id missing from APK resources.")
                throw IllegalStateException(
                    "Firebase configuration is missing from this APK build. Rebuild the APK cleanly from AI Studio (with app/google-services.json included) and reinstall."
                )
            }
        }
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        ensureFirebaseReady()
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )
    }

    private val primaryModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val blueprintSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "botStyle" to Schema.enumeration(
                    values = listOf("GAMING", "MUSIC", "STUDY", "COMMUNITY", "FUN", "MODERATION", "ALL_IN_ONE"),
                    description = "Best matching ReXTer bot style"
                ),
                "embedColorHex" to Schema.string(description = "Hex accent color such as #00FFFF"),
                "previewTitle" to Schema.string(description = "Short Discord embed title for the bot"),
                "previewBody" to Schema.string(description = "Concise preview showing how this bot responds in Discord"),
                "commands" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "name" to Schema.string(description = "Lowercase Discord slash command name"),
                            "description" to Schema.string(description = "Short command description"),
                            "category" to Schema.enumeration(
                                values = listOf("General", "Fun", "Games", "Music", "Moderation", "Economy", "Levels", "Utility", "AI", "Setup"),
                                description = "Command category"
                            ),
                            "responseBody" to Schema.string(description = "Reply template supporting {user} placeholder")
                        )
                    ),
                    description = "Suggested slash commands to deploy"
                )
            )
        )
    }

    private fun blueprintConfig(level: ThinkingLevel): GenerationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = blueprintSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryBlueprintModel by lazy {
        ensureFirebaseReady()
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = blueprintConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackBlueprintModel by lazy {
        ensureFirebaseReady()
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = blueprintConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val imageModel by lazy {
        ensureFirebaseReady()
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientFailoverEligible(error: Throwable): Boolean {
        if (error is TimeoutCancellationException || error is RequestTimeoutException || error is QuotaExceededException) {
            return true
        }
        if (error is ServerException) {
            val msg = error.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        ensureFirebaseReady()
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailoverEligible(e)) {
                Log.e(TAG, "Non-transient Gemini error", e)
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun generateTextWithFailover(prompt: String): String {
        return runWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val piece = chunk.text
                if (!piece.isNullOrEmpty()) {
                    sb.append(piece)
                }
            }
            sb.toString()
        }
    }

    fun streamBotCode(userPrompt: String): Flow<String> = flow {
        ensureFirebaseReady()
        val fullPrompt = """
You are ReXTer AI, a senior discord.js v14 engineer.
Write complete, clean, runnable Node.js discord.js v14 JavaScript code for this user request:
"$userPrompt"

Requirements:
- Use `require('discord.js')` v14 (`Client`, `GatewayIntentBits`, `EmbedBuilder`, `REST`, `Routes`).
- Read token strictly from `process.env.DISCORD_BOT_TOKEN` (never hardcode tokens).
- Use cyan embed accent `#00FFFF` and footer `{ text: 'Made by ReXTer' }`.
- Include clear comments and error handling.
- Output ONLY valid JavaScript code (no markdown fences if possible, or clean JS).
        """.trimIndent()

        var receivedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryModel.generateContentStream(fullPrompt).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        receivedAny = true
                        emit(piece)
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (!receivedAny) {
                Log.w(TAG, "Primary stream timed out; falling back to $FALLBACK_MODEL", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackModel.generateContentStream(fullPrompt).collect { chunk ->
                        val piece = chunk.text
                        if (!piece.isNullOrEmpty()) emit(piece)
                    }
                }
            } else {
                throw e
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!receivedAny && isTransientFailoverEligible(e)) {
                Log.w(TAG, "Primary stream hit transient error; falling back to $FALLBACK_MODEL", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackModel.generateContentStream(fullPrompt).collect { chunk ->
                        val piece = chunk.text
                        if (!piece.isNullOrEmpty()) emit(piece)
                    }
                }
            } else {
                Log.e(TAG, "streamBotCode failed", e)
                throw e
            }
        }
    }

    suspend fun extractDeployableBlueprint(userPrompt: String, generatedJs: String): AiGeneratedBotBlueprint {
        val cleanJs = stripCodeFences(generatedJs)
        val extractPrompt = """
Analyze this Discord bot prompt and discord.js v14 code, and populate the JSON blueprint:
Prompt: "$userPrompt"
Code snippet:
${cleanJs.take(2500)}
        """.trimIndent()

        val rawJson = runWithFallback(
            primary = primaryBlueprintModel,
            fallback = fallbackBlueprintModel
        ) { model ->
            val sb = StringBuilder()
            model.generateContentStream(extractPrompt).collect { chunk ->
                val piece = chunk.text
                if (!piece.isNullOrEmpty()) sb.append(piece)
            }
            sb.toString()
        }

        val parsed = runCatching { JSONObject(rawJson) }.getOrNull()
        val cmds = mutableListOf<AiCommandDraft>()
        val arr: JSONArray? = parsed?.optJSONArray("commands")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val n = obj.optString("name").lowercase().replace(Regex("[^a-z0-9_-]"), "").take(32)
                if (n.isNotBlank()) {
                    cmds.add(
                        AiCommandDraft(
                            name = n,
                            description = obj.optString("description").ifBlank { "AI generated command" }.take(100),
                            category = obj.optString("category").ifBlank { "AI" },
                            responseBody = obj.optString("responseBody").ifBlank { "Executed /$n for {user}!" }
                        )
                    )
                }
            }
        }
        return AiGeneratedBotBlueprint(
            jsCode = cleanJs,
            botStyle = parsed?.optString("botStyle")?.ifBlank { "ALL_IN_ONE" } ?: "ALL_IN_ONE",
            embedColorHex = parsed?.optString("embedColorHex")?.ifBlank { "#00FFFF" } ?: "#00FFFF",
            previewTitle = parsed?.optString("previewTitle")?.ifBlank { "ReXTer AI Bot Ready" } ?: "ReXTer AI Bot Ready",
            previewBody = parsed?.optString("previewBody")?.ifBlank { "Commands deployed and ready on Discord." } ?: "Commands deployed and ready on Discord.",
            suggestedCommands = cmds
        )
    }

    suspend fun fixBotCode(brokenJs: String, errorDescription: String): String {
        val fixPrompt = """
Fix this discord.js v14 JavaScript code so there are zero syntax or runtime errors.
Reported issue: "${errorDescription.ifBlank { "General syntax, intents, or interaction reply fix" }}"

Code:
$brokenJs

Return ONLY the fixed valid JavaScript code without markdown fences.
        """.trimIndent()
        return stripCodeFences(generateTextWithFailover(fixPrompt))
    }

    suspend fun runDiscordAiCommand(commandName: String, inputText: String): String {
        val prompt = when (commandName.lowercase()) {
            "ai-story" -> "Write an engaging short Discord-friendly story (under 1200 characters) about: ${inputText.ifBlank { "a cyber T-Rex building a gaming server" }}"
            "ai-meme" -> "Write a hilarious, clever Discord meme caption + setup (under 400 characters) about: ${inputText.ifBlank { "Discord mods and music bots" }}"
            "ai-quiz" -> "Create 1 fun multiple-choice trivia question with 4 options (A, B, C, D) and reveal the answer at the bottom in spoiler tags ||like this||. Topic: ${inputText.ifBlank { "Gaming & Tech" }}"
            "ai-code" -> "Provide a concise, accurate code snippet with brief explanation (under 1500 characters) for: ${inputText.ifBlank { "discord.js v14 slash command" }}"
            "ai-translate" -> "Translate the following cleanly into natural English (or target language if specified at start like 'to Spanish: ...'): ${inputText.ifBlank { "Hola mundo" }}"
            else -> "Answer concisely and clearly for a Discord community channel (under 1500 characters): ${inputText.ifBlank { "Say hello and introduce yourself as ReXTer AI!" }}"
        }
        return generateTextWithFailover(prompt).take(1900).ifBlank {
            "Gemini returned an empty response. Try refining your prompt."
        }
    }

    suspend fun generateImagineImage(prompt: String): AiImageResult {
        val cleanPrompt = prompt.trim().ifBlank { "futuristic cyber T-Rex neon logo" }
        return try {
            ensureFirebaseReady()
            val response = withTimeout(IMAGE_TIMEOUT_MS) {
                imageModel.generateContent("Generate a high-quality digital illustration: $cleanPrompt")
            }
            val bitmap: Bitmap? = response.candidates.firstOrNull()
                ?.content
                ?.parts
                ?.firstNotNullOfOrNull { part ->
                    (part as? ImagePart)?.image
                }
            if (bitmap == null) {
                AiImageResult.Error("Image model completed without returning image bytes. Try a different prompt.")
            } else {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
                AiImageResult.Success(out.toByteArray(), IMAGE_MODEL)
            }
        } catch (e: TimeoutCancellationException) {
            AiImageResult.Error("Image generation timed out after 60s. Please retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            AiImageResult.Error(e.message ?: "Image generation failed.")
        }
    }

    private fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```javascript")
            .removePrefix("```js")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }
}
