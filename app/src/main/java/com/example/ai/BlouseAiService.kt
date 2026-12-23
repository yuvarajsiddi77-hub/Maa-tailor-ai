package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.BlouseDesignConcept
import com.example.model.DesignOptions
import com.example.model.FabricAnalysis
import com.example.model.FabricColorSwatch
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "BlouseAiService"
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
    "deadline exceeded",
)

data class FabricDesignPlan(
    val analysis: FabricAnalysis,
    val concepts: List<BlouseDesignConcept>
)

class BlouseAiService {

    private val colorSwatchSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Human-friendly shade name such as Deep Maroon or Antique Gold"),
            "hex" to Schema.string(description = "6-digit hex color code starting with #, e.g. #7A1C33")
        )
    )

    private val designConceptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short attractive blouse design title (2 to 5 words)"),
            "shortDescription" to Schema.string(description = "Clear 1 to 2 sentence summary practical for the customer and tailor"),
            "neckDetail" to Schema.string(description = "Specific front and neckline finishing detail"),
            "sleeveDetail" to Schema.string(description = "Specific sleeve shape, pleat, or border cuff detail"),
            "backDesign" to Schema.string(description = "Back neck shape, tie-up, dori, buttons, or hook detail"),
            "borderUsage" to Schema.string(description = "How to place the actual saree border on sleeves, hem, or neckline"),
            "contrastTrim" to Schema.string(description = "Matching piping, tassel, or edging suggestion"),
            "tailorNotes" to Schema.string(description = "Practical stitching notes covering lining, darts/cups, opening side, and finishing"),
            "imagePrompt" to Schema.string(description = "Detailed fashion studio photography prompt describing this exact blouse stitched from the uploaded fabric")
        )
    )

    private val planSchema = Schema.obj(
        properties = mapOf(
            "mainColors" to Schema.array(
                items = colorSwatchSchema,
                description = "3 to 5 main colors visible in the uploaded fabric photo"
            ),
            "pattern" to Schema.string(description = "Motif/pattern type such as woven zari florals, temple border, checks, plain silk, or block print"),
            "texture" to Schema.string(description = "Fabric weave and texture such as Kanjeevaram silk, Banarasi brocade, cotton, organza, or georgette"),
            "border" to Schema.string(description = "Description of the visible border width, color, and zari/embroidery style"),
            "fabricSummary" to Schema.string(description = "Concise one-line overview of this fabric"),
            "designs" to Schema.array(
                items = designConceptSchema,
                description = "Exactly 4 distinct, practical Indian ladies blouse design concepts tailored to this exact fabric"
            )
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are a master Indian ladies tailor and couture blouse designer assisting Maa Tailor AI.
            Your job is to carefully examine the uploaded saree or blouse fabric photo and create
            EXACTLY 4 distinct, practical, stitchable blouse designs that faithfully complement the
            actual fabric's colors, woven motifs, texture, and border.
            Never invent random unrelated fabric colors or change the fabric's core appearance.
            Keep every suggestion clear, friendly, and directly useful for a tailor to cut and stitch.
            """.trimIndent()
        )
    }

    private fun buildPlanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = planSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPlanModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildPlanConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackPlanModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildPlanConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val imageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.PORTRAIT_3x4)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryPlanModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackPlanModel) }
    }

    suspend fun analyzeFabricAndPlanDesigns(
        fabricBitmap: Bitmap,
        options: DesignOptions
    ): FabricDesignPlan {
        val prompt = content {
            image(fabricBitmap)
            text(
                """
                Analyze this uploaded saree/blouse fabric photo and design EXACTLY 4 distinct, practical Indian ladies blouse options matching the user's preferences:
                - Occasion: ${options.occasion.label}
                - Blouse style: ${options.blouseStyle.label}
                - Sleeve style: ${options.sleeveStyle.label}
                - Neck style: ${options.neckStyle.label}

                Requirements:
                1. Preserve the uploaded fabric's true main colors, motifs, weave, and border. Do NOT substitute unrelated colors.
                2. Make all 4 options noticeably different in neck framing, border placement, back design, or sleeve detailing while honoring the chosen preferences.
                3. Each `imagePrompt` must explicitly tell the image generator to stitch the blouse using the exact same fabric colors, pattern, texture, and border from the attached reference photo, displayed cleanly on a wooden boutique mannequin against a soft warm ivory linen backdrop so a tailor can study every seam, border, neckline, and sleeve clearly.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty analysis. Please try again.")
        }

        return parsePlanJson(jsonText)
    }

    suspend fun generateBlouseImage(
        fabricBitmap: Bitmap,
        concept: BlouseDesignConcept,
        analysis: FabricAnalysis,
        options: DesignOptions
    ): Bitmap {
        val colorsDescription = analysis.mainColors.joinToString(", ") { "${it.name} (${it.hex})" }
        val prompt = content {
            image(fabricBitmap)
            text(
                """
                Using the EXACT saree/blouse fabric shown in the attached reference photo (keep its exact colors: $colorsDescription; exact pattern: ${analysis.pattern}; exact texture: ${analysis.texture}; exact border: ${analysis.border}), generate a crisp, realistic boutique studio photograph of a custom-stitched Indian ladies blouse displayed neatly on a minimal linen tailor's dress form against a clean soft warm cream background (#F8F3EC).

                CRITICAL FIDELITY RULES:
                - Do NOT change the fabric's main color, motif style, weave, or border appearance.
                - Use the actual border from the fabric accurately along the sleeves and/or neckline as specified.
                - Show the blouse clearly centered from chest to waist so a real tailor can copy the stitching cut, seams, piping, and border placement.
                - No text, no watermarks, no collages, no human faces, single blouse garment only.

                BLOUSE SPECIFICATION:
                - Design Title: ${concept.title}
                - Occasion & Style: ${options.occasion.label}, ${options.blouseStyle.label}
                - Sleeves: ${options.sleeveStyle.label} — ${concept.sleeveDetail}
                - Neckline: ${options.neckStyle.label} — ${concept.neckDetail}
                - Border Placement: ${concept.borderUsage}
                - Trim & Edging: ${concept.contrastTrim}
                - Extra Styling: ${concept.imagePrompt}
                """.trimIndent()
            )
        }

        val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(prompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image
        }

        return bitmap ?: throw IllegalStateException("No blouse image was returned. Please retry.")
    }

    private fun parsePlanJson(rawJson: String): FabricDesignPlan {
        val root = JSONObject(rawJson)

        val colorsArray = root.getJSONArray("mainColors")
        val colors = (0 until colorsArray.length()).map { idx ->
            val obj = colorsArray.getJSONObject(idx)
            FabricColorSwatch(
                name = obj.optString("name", "Fabric Shade"),
                hex = obj.optString("hex", "#7A1C33")
            )
        }

        val analysis = FabricAnalysis(
            mainColors = colors,
            pattern = root.optString("pattern", "Woven motif"),
            texture = root.optString("texture", "Silk blend"),
            border = root.optString("border", "Classic border"),
            fabricSummary = root.optString("fabricSummary", "Rich woven saree fabric")
        )

        val designsArray = root.getJSONArray("designs")
        val concepts = (0 until designsArray.length()).take(4).map { idx ->
            val obj = designsArray.getJSONObject(idx)
            BlouseDesignConcept(
                id = "design_${idx + 1}",
                title = obj.optString("title", "Classic Blouse ${idx + 1}"),
                shortDescription = obj.optString("shortDescription", ""),
                neckDetail = obj.optString("neckDetail", ""),
                sleeveDetail = obj.optString("sleeveDetail", ""),
                backDesign = obj.optString("backDesign", ""),
                borderUsage = obj.optString("borderUsage", ""),
                contrastTrim = obj.optString("contrastTrim", ""),
                tailorNotes = obj.optString("tailorNotes", ""),
                imagePrompt = obj.optString("imagePrompt", "")
            )
        }

        if (concepts.isEmpty()) {
            throw IllegalStateException("No blouse design options were generated.")
        }

        return FabricDesignPlan(analysis = analysis, concepts = concepts)
    }

    fun readableError(e: Exception): String {
        val message = e.message.orEmpty()
        return when {
            e is TimeoutCancellationException ->
                "The AI studio took too long to respond. Please check your connection and try again."
            e is QuotaExceededException || "429" in message || "quota" in message.lowercase() ->
                "AI request limit reached right now. Please wait a moment and try again."
            "403" in message || "app check" in message.lowercase() ->
                "Security check (App Check) failed. Please reopen the app or contact support."
            "billing" in message.lowercase() || "blaze" in message.lowercase() ->
                "AI image generation requires the Firebase Blaze plan on your connected project."
            message.isNotBlank() -> message
            else -> "Something went wrong while generating blouse designs."
        }
    }
}
