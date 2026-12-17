package com.example.ai

import android.graphics.Bitmap
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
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
class ReXTerAiService {

    companion object {
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val IMAGE_TIMEOUT_MS = 60_000L
    }

    private val primaryModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val imageModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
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
            val msg = error.message.orEmpty()
            return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
                msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                msg.contains("UNAVAILABLE", ignoreCase = true)
        }
        return false
    }

    private suspend fun generateTextWithFailover(prompt: String): String {
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryModel.generateContent(prompt).text.orEmpty()
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackModel.generateContent(prompt).text.orEmpty()
                }
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (isTransientFailoverEligible(e)) {
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackModel.generateContent(prompt).text.orEmpty()
                }
            } else {
                throw e
            }
        }
    }

    fun streamBotCode(userPrompt: String): Flow<String> = flow {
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
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        receivedAny = true
                        emit(piece)
                    }
                }
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException && !receivedAny) {
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackModel.generateContentStream(fullPrompt).collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) emit(piece)
                    }
                }
            } else if (e !is TimeoutCancellationException) {
                throw e
            }
        } catch (e: Exception) {
            if (!receivedAny && isTransientFailoverEligible(e)) {
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackModel.generateContentStream(fullPrompt).collect { chunk ->
                        val piece = chunk.text.orEmpty()
                        if (piece.isNotEmpty()) emit(piece)
                    }
                }
            } else {
                throw e
            }
        }
    }

    suspend fun extractDeployableBlueprint(userPrompt: String, generatedJs: String): AiGeneratedBotBlueprint {
        val cleanJs = stripCodeFences(generatedJs)
        val extractPrompt = """
Analyze this Discord bot prompt and discord.js v14 code, and return ONLY a raw JSON object (no markdown):
Prompt: "$userPrompt"
Code snippet:
${cleanJs.take(2500)}

JSON schema:
{
  "botStyle": "ONE OF: GAMING, MUSIC, STUDY, COMMUNITY, FUN, MODERATION, ALL_IN_ONE",
  "embedColorHex": "#00FFFF",
  "previewTitle": "Short Discord embed title for the bot",
  "previewBody": "2-line preview showing how this bot responds in Discord",
  "commands": [
    {
      "name": "lowercase_command_name",
      "description": "Short command description",
      "category": "ONE OF: General, Fun, Games, Music, Moderation, Economy, Levels, Utility, AI, Setup",
      "responseBody": "Clean reply template with {user} placeholder"
    }
  ]
}
        """.trimIndent()

        val rawJson = generateTextWithFailover(extractPrompt)
        val parsed = runCatching {
            val start = rawJson.indexOf('{')
            val end = rawJson.lastIndexOf('}')
            val slice = if (start >= 0 && end > start) rawJson.substring(start, end + 1) else rawJson
            JSONObject(slice)
        }.getOrNull()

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
            val response = withTimeout(IMAGE_TIMEOUT_MS) {
                imageModel.generateContent("Generate a high-quality digital illustration: $cleanPrompt")
            }
            val bitmap: Bitmap? = response.candidates.firstOrNull()
                ?.content
                ?.parts
                ?.firstNotNullOfOrNull { part ->
                    (part as? com.google.firebase.ai.type.ImagePart)?.image
                }
            if (bitmap == null) {
                AiImageResult.Error("Image model completed without returning image bytes. Try a different prompt.")
            } else {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
                AiImageResult.Success(out.toByteArray(), IMAGE_MODEL)
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                AiImageResult.Error("Image generation timed out after 60s. Please retry.")
            } else {
                throw e
            }
        } catch (e: Exception) {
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
