package com.example.ai

import android.util.Log
import com.example.data.*
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.APINotConfiguredException
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnsupportedUserLocationException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import kotlin.math.roundToInt

private const val TAG = "TutorService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

data class TutorChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val contextTag: String? = null
)

/**
 * Ensures Gemini chat history always alternates cleanly user -> model, starts with a user turn,
 * and ends with a model turn so the next sendMessageStream(userQuestion) never fails with HTTP 400
 * after an earlier failed turn or a truncated history window.
 */
fun buildSanitizedChatHistory(
    history: List<TutorChatMessage>,
    maxMessages: Int = 12
): List<TutorChatMessage> {
    val nonBlank = history.filter { it.text.isNotBlank() }
    val normalized = mutableListOf<TutorChatMessage>()
    for (msg in nonBlank) {
        if (normalized.isEmpty()) {
            // Gemini chat history must start with a user message
            if (msg.isUser) normalized.add(msg)
        } else {
            val prev = normalized.last()
            if (prev.isUser == msg.isUser) {
                // Keep the latest message when two consecutive turns share the same role
                normalized[normalized.lastIndex] = msg
            } else {
                normalized.add(msg)
            }
        }
    }
    // Drop any trailing unanswered user turn before appending the new userQuestion
    while (normalized.isNotEmpty() && normalized.last().isUser) {
        normalized.removeAt(normalized.lastIndex)
    }
    val sliced = if (normalized.size > maxMessages) {
        normalized.takeLast(maxMessages).toMutableList()
    } else {
        normalized
    }
    while (sliced.isNotEmpty() && !sliced.first().isUser) {
        sliced.removeAt(0)
    }
    return sliced
}

data class TutorContextPayload(
    val regionTitle: String,
    val modeLabel: String,
    val movementTitle: String,
    val movementDescription: String,
    val romText: String,
    val cyclePercent: Int,
    val isPlaying: Boolean,
    val selectedStructure: StructureInvolvement?,
    val selectedMuscleDef: MuscleDef?,
    val activeStructures: List<StructureInvolvement>
) {
    val badgeSummary: String
        get() = if (selectedStructure != null) {
            "Context: $movementTitle · ${selectedStructure.displayName} selected"
        } else if (movementTitle.isNotBlank() && movementTitle != "Overview") {
            "Context: $movementTitle · $modeLabel"
        } else {
            "Context: $regionTitle · $modeLabel"
        }

    fun toSystemInstruction(): String = buildString {
        appendLine("You are a concise, clinically accurate orthopedic biomechanics and human anatomy professor inside a mobile 3D anatomy atlas.")
        appendLine("Rules:")
        appendLine("- Always ground answers in the currently visible 3D movement and tapped muscle.")
        appendLine("- Strictly distinguish COMPRESSIVE load/overload (e.g., medial tibiofemoral compartment in genu varum, medial meniscus and cartilage wear) from TENSILE stretch/strain (e.g., lateral collateral ligament, iliotibial tract, biceps femoris). Never conflate compression and tension.")
        appendLine("- Keep responses crisp: 3–6 bullet points or short structured paragraphs tailored for a mobile bottom sheet.")
        appendLine("- Bold key clinical terms (**Origin**, **Insertion**, **Innervation**, **Blood supply**, **Action**, **Clinical signs**) using **double asterisks**.")
        appendLine()
        appendLine("LIVE 3D SIMULATION CONTEXT:")
        appendLine("- Active Region: $regionTitle")
        appendLine("- Mode: $modeLabel")
        appendLine("- Active Movement: $movementTitle")
        if (movementDescription.isNotBlank()) {
            appendLine("- Clinical Summary: $movementDescription")
        }
        if (romText.isNotBlank()) {
            appendLine("- Range / Highlight: $romText")
        }
        appendLine("- Animation Cycle: $cyclePercent% (${if (isPlaying) "playing" else "paused"})")
        if (selectedStructure != null) {
            appendLine("- Selected/Tapped Structure in 3D: ${selectedStructure.displayName} [${selectedStructure.state.label}]")
            appendLine("  - Clinical Note: ${selectedStructure.detail}")
            if (selectedMuscleDef != null) {
                appendLine("  - Origin: ${selectedMuscleDef.origin}")
                appendLine("  - Insertion: ${selectedMuscleDef.insertion}")
                appendLine("  - Action: ${selectedMuscleDef.action}")
                appendLine("  - Architecture: ${selectedMuscleDef.architecture.label}")
            }
        } else {
            appendLine("- Selected/Tapped Structure in 3D: None selected")
        }
        if (activeStructures.isNotEmpty()) {
            appendLine("- Active / Overloaded Structures:")
            activeStructures.forEach { st ->
                val role = if (st.isPrimary) " [PRIMARY]" else ""
                val named = if (st.namedOnly) " (named only, no mesh)" else ""
                appendLine("  * ${st.displayName}$role — state: ${st.state.label}$named — ${st.detail}")
            }
        }
    }
}

fun buildQuickAskChips(ctx: TutorContextPayload): List<String> {
    val sel = ctx.selectedStructure
    if (sel != null) {
        val name = sel.displayName.substringBefore(" (")
        return listOf(
            "Innervation & blood supply of $name",
            "Palpation & clinical test for $name",
            "Why is $name ${sel.state.label} here?"
        )
    }
    return if (ctx.modeLabel.equals("Pathokinematics", ignoreCase = true)) {
        listOf(
            "Compression vs. tension forces here",
            "Key rehab exercises & bracing",
            "Gait compensations to watch for"
        )
    } else {
        listOf(
            "Prime mover vs. synergists",
            "Joint axis, plane & arthrokinematics",
            "Common injury mechanisms"
        )
    }
}

fun buildTutorContext(
    screen: AppScreen,
    activeMovement: MovementDef?,
    progress: Float,
    isPlaying: Boolean,
    selectedStructureId: String?
): TutorContextPayload {
    val region = when (screen) {
        AppScreen.Home -> null
        is AppScreen.RegionHub -> screen.region
        is AppScreen.MovementList -> screen.region
        is AppScreen.Simulation -> screen.movement.region
        AppScreen.PreviewDorsalInterossei -> JointRegion.TOES
        AppScreen.PreviewSartorius -> JointRegion.HIP
    }
    val modeLabel = when (screen) {
        is AppScreen.MovementList -> screen.mode.label
        is AppScreen.Simulation -> screen.movement.mode.label
        is AppScreen.RegionHub -> "Region Hub"
        AppScreen.PreviewDorsalInterossei, AppScreen.PreviewSartorius -> "Architecture Preview"
        AppScreen.Home -> "Atlas Overview"
    }
    val selectedStruct = activeMovement?.structures?.firstOrNull { it.id == selectedStructureId }
    val selectedMuscle = selectedStruct?.muscleId?.let { MUSCLE_BY_ID[it] }

    return TutorContextPayload(
        regionTitle = region?.title ?: "Lower Extremity & Pelvic Floor",
        modeLabel = modeLabel,
        movementTitle = activeMovement?.title ?: region?.title ?: "Overview",
        movementDescription = activeMovement?.description ?: region?.subtitle.orEmpty(),
        romText = activeMovement?.romText.orEmpty(),
        cyclePercent = (progress * 100f).roundToInt().coerceIn(0, 100),
        isPlaying = isPlaying,
        selectedStructure = selectedStruct,
        selectedMuscleDef = selectedMuscle,
        activeStructures = activeMovement?.structures.orEmpty()
    )
}

interface TutorRepository {
    fun streamReply(
        contextPayload: TutorContextPayload,
        history: List<TutorChatMessage>,
        userQuestion: String
    ): Flow<String>
}

fun formatTutorErrorMessage(error: Throwable): String = when (error) {
    is TimeoutCancellationException, is RequestTimeoutException ->
        "The tutor request timed out. Tap Retry to try again."
    is QuotaExceededException ->
        "AI quota reached temporarily. Please wait a moment and tap Retry."
    is ServiceDisabledException, is APINotConfiguredException ->
        "Firebase AI Logic is not enabled yet for this app. Approve Firebase setup to enable Ask Tutor (no API key needed)."
    is PermissionMissingException ->
        "App Check attestation was rejected (HTTP 403). Approve Firebase setup to refresh App Check debug tokens (no API key needed)."
    is InvalidAPIKeyException ->
        "Firebase configuration is invalid or out of date. Approve Firebase setup to refresh configuration."
    is UnsupportedUserLocationException ->
        "Gemini is not currently available in your region."
    is PromptBlockedException, is ContentBlockedException ->
        "That prompt could not be answered due to safety filters. Try rephrasing."
    is ResponseStoppedException ->
        "The response stopped early. Please try asking a more specific question."
    is ServerException -> {
        val raw = error.message.orEmpty()
        val lower = raw.lowercase()
        when {
            "app check" in lower || "403" in lower ->
                "App Check verification failed (HTTP 403). Approve Firebase setup to register debug tokens (no API key needed)."
            "401" in lower ->
                "Firebase AI authentication failed (HTTP 401). Approve Firebase setup to refresh configuration."
            raw.isNotBlank() -> raw
            else -> "Tutor service returned an error. Tap Retry to try again."
        }
    }
    else -> error.localizedMessage?.takeIf { it.isNotBlank() }
        ?: "Unable to reach the Tutor right now. Check your connection and tap Retry."
}

class FirebaseTutorService : TutorRepository {

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    override fun streamReply(
        contextPayload: TutorContextPayload,
        history: List<TutorChatMessage>,
        userQuestion: String
    ): Flow<String> = flow {
        val systemPrompt = contextPayload.toSystemInstruction()
        val chatHistory: List<Content> = buildSanitizedChatHistory(history, maxMessages = 12)
            .map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        suspend fun streamWithModel(modelName: String, level: ThinkingLevel, timeoutMs: Long): Boolean {
            var emittedAny = false
            withTimeout(timeoutMs) {
                val model = createModel(modelName, level, systemPrompt)
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(userQuestion).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        buffer.append(delta)
                        emit(buffer.toString())
                    }
                }
            }
            return emittedAny
        }

        try {
            val gotText = streamWithModel("gemini-4-hydrogen", ThinkingLevel.LOW, PRIMARY_TIMEOUT_MS)
            if (!gotText) {
                throw IllegalStateException("Tutor returned an empty response.")
            }
            return@flow
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary tutor model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Primary tutor model failed with non-transient error", e)
                throw e
            }
            Log.w(TAG, "Primary tutor model hit transient error; falling back to flash-lite", e)
        }

        val fallbackGotText = streamWithModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, FALLBACK_TIMEOUT_MS)
        if (!fallbackGotText) {
            throw IllegalStateException("Tutor returned an empty response.")
        }
    }
}
