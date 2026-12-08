package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AssetCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "DigiAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand",
    "resource exhausted", "resource_exhausted", "quota",
    "rate limit", "too many requests", "deadline exceeded"
)

data class GeneratedDigitalAsset(
    val title: String,
    val description: String,
    val previewSummary: String,
    val fullContent: String,
    val suggestedPriceCents: Long,
    val bpm: Int = 118,
    val musicalKey: String = "D Minor",
    val melodyFrequencies: List<Double> = emptyList(),
    val coverArtBitmap: Bitmap? = null
)

/**
 * Firebase AI Logic generation engine for Digi Marketplace.
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic failover to gemini-3.5-flash-lite
 * (ThinkingLevel.MINIMAL) for structured digital assets, and gemini-nano-banana-2.1 for
 * album covers, digital artworks, and watermarked visual thumbnails.
 */
class DigiAiEngine {

    private val structuredAssetSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy commercial title (4-60 chars)"),
            "description" to Schema.string(description = "Marketplace sales description (30-450 chars)"),
            "previewSummary" to Schema.string(description = "Public 30s preview teaser, storyboard summary, or excerpt"),
            "fullContent" to Schema.string(description = "Complete digital product deliverable: full essay, prompt pack, video script, music liner notes/score, or self-contained playable HTML5/Canvas game code"),
            "suggestedPriceCents" to Schema.integer(description = "Suggested price in US cents between 299 and 9900"),
            "bpm" to Schema.integer(description = "Musical tempo in BPM (80-156) for music tracks"),
            "musicalKey" to Schema.string(description = "Musical key e.g. C Minor for music tracks"),
            "melodyFrequencies" to Schema.array(
                items = Schema.double(),
                description = "16 musical note frequencies in Hz between 196.0 and 880.0 for synthesizer playback"
            )
        ),
        optionalProperties = listOf("bpm", "musicalKey", "melodyFrequencies")
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = structuredAssetSchema
        maxOutputTokens = 6144
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateDigitalProduct(
        category: AssetCategory,
        userPrompt: String
    ): GeneratedDigitalAsset {
        val instruction = when (category) {
            AssetCategory.MUSIC ->
                """Create an original sellable music track concept and synth score based on: "$userPrompt".
                Include bpm (80-156), musicalKey, and exactly 16 harmonious melodyFrequencies in Hz (e.g. 261.63, 293.66, 329.63, 392.0, 440.0, 523.25) that sound musical when synthesized.
                Put verse/chorus lyrics, production notes, and chord progression in fullContent, and a crisp 30-second hook breakdown in previewSummary."""

            AssetCategory.DOCUMENT ->
                """Write a publication-ready digital document / essay / PDF guide based on: "$userPrompt".
                Put an engaging 2-paragraph excerpt in previewSummary and the full structured multi-section document (title, introduction, 4 detailed sections, actionable conclusion) in fullContent."""

            AssetCategory.IMAGE ->
                """Create a digital artwork listing metadata based on: "$userPrompt".
                Put art direction, resolution spec, and commercial license summary in previewSummary, and full collector provenance + prompt engineering recipe in fullContent."""

            AssetCategory.VIDEO ->
                """Create a 30-second commercial video concept, shot-by-shot storyboard, and voiceover script based on: "$userPrompt".
                Put a 5-beat 30-second scene breakdown (0-6s, 6-12s, 12-18s, 18-24s, 24-30s) in previewSummary and the complete production script + camera cues in fullContent."""

            AssetCategory.GAME_2D ->
                """Create a complete, self-contained playable 2D HTML5 Canvas mini-game based on: "$userPrompt".
                Put controls and gameplay overview in previewSummary.
                Put a single self-contained HTML5 document (<!DOCTYPE html> with inline CSS and touch/click-friendly JavaScript Canvas game loop with score counter and restart button) in fullContent."""

            AssetCategory.GAME_3D ->
                """Create a complete, self-contained interactive 3D wireframe/isometric perspective HTML5 Canvas mini-game based on: "$userPrompt".
                Put 3D mechanics and controls overview in previewSummary.
                Put a single self-contained HTML5 document (<!DOCTYPE html> with inline CSS and touch/click-friendly JavaScript 3D projection Canvas game loop with score and restart) in fullContent."""

            AssetCategory.AI_PROMPT ->
                """Create a high-value commercial AI prompt pack based on: "$userPrompt".
                Put a teaser sample prompt in previewSummary and a comprehensive 5-prompt engineered pack with system roles, input variables, and expected outputs in fullContent."""
        }

        val jsonText = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(instruction).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI model returned an empty response.")
        }

        val json = JSONObject(jsonText)
        val freqArray = json.optJSONArray("melodyFrequencies")
        val frequencies = buildList {
            if (freqArray != null) {
                for (i in 0 until freqArray.length()) {
                    val v = freqArray.optDouble(i, 0.0)
                    if (v in 110.0..1760.0) add(v)
                }
            }
        }

        return GeneratedDigitalAsset(
            title = json.optString("title", "AI Digital Creation").trim().take(95).ifBlank { "AI Digital Creation" },
            description = json.optString("description", "Generated in Digi Marketplace AI Studio.").trim().take(950),
            previewSummary = json.optString("previewSummary", "").trim().take(3800),
            fullContent = json.optString("fullContent", "").trim().take(48000),
            suggestedPriceCents = json.optLong("suggestedPriceCents", 1499L).coerceIn(199L, 99900L),
            bpm = json.optInt("bpm", 120).coerceIn(72, 168),
            musicalKey = json.optString("musicalKey", "D Minor").take(24),
            melodyFrequencies = frequencies
        )
    }

    suspend fun generateVisualAsset(prompt: String): Bitmap {
        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            imageModel.generateContent(prompt)
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        return imagePart?.image
            ?: throw IllegalStateException("Image generation completed without returning an image.")
    }
}
