package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CaGasAiViewModel"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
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
    "deadline exceeded",
)

data class CaGasOperationalSnapshot(
    val selectedDate: String = "",
    val roleLabel: String = "Admin",
    val userName: String = "",
    val storeFullCount: Int = 0,
    val storeEmptyCount: Int = 0,
    val fleetFullCount: Int = 0,
    val fleetEmptyCount: Int = 0,
    val activeVehicleCount: Int = 0,
    val todaySalesCount: Int = 0,
    val pendingTransfersCount: Int = 0,
    val arabGasEmptyPending: Int = 0,
    val emiratesGasEmptyPending: Int = 0,
    val otherEmptyPending: Int = 0,
    val onlineGpsDrivers: Int = 0,
    val lowStockItemNames: List<String> = emptyList()
) {
    fun toPromptContext(): String = buildString {
        appendLine("Live C&A GAS Operational Context ($selectedDate):")
        appendLine("- Active User: $userName ($roleLabel)")
        appendLine("- Main Store Stock: $storeFullCount Full / $storeEmptyCount Empty cylinders")
        appendLine("- Fleet Stock ($activeVehicleCount vehicles): $fleetFullCount Full / $fleetEmptyCount Empty cylinders")
        appendLine("- Today's Sales: $todaySalesCount")
        appendLine("- Pending Store Transfer Approvals: $pendingTransfersCount")
        appendLine("- Customer Empty Pending (strictly brand-separated): Arab Gas = $arabGasEmptyPending, Emirates Gas = $emiratesGasEmptyPending, Other/Industrial = $otherEmptyPending")
        appendLine("- Live GPS Drivers Online: $onlineGpsDrivers")
        if (lowStockItemNames.isNotEmpty()) {
            appendLine("- Low Stock Alerts: ${lowStockItemNames.joinToString(", ")}")
        } else {
            appendLine("- Low Stock Alerts: None")
        }
    }
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface AiChatUiState {
    data object Idle : AiChatUiState
    data object Loading : AiChatUiState
    data class Streaming(val partialText: String) : AiChatUiState
    data class Error(val message: String) : AiChatUiState
}

data class ExecutiveAiBrief(
    val headline: String,
    val riskLevel: String,
    val summary: String,
    val topPriorities: List<String>,
    val recommendedActions: List<String>
)

sealed interface AiBriefUiState {
    data object Idle : AiBriefUiState
    data object Loading : AiBriefUiState
    data class Success(val brief: ExecutiveAiBrief) : AiBriefUiState
    data class Error(val message: String) : AiBriefUiState
}

class CaGasAiViewModel : ViewModel() {

    private val systemPrompt: Content = content {
        text(
            """
            You are the C&A GAS Enterprise Operations AI Assistant for Concord & AtoZ Gas Trading LLC (UAE).
            Help Admin, Owner, and Staff users analyze real-time LPG and Industrial Gas stock, Arab Gas vs Emirates Gas cylinder balances, empty cylinder recovery, store transfer queues, fleet GPS efficiency, and daily checklists.
            Rules:
            1. Always keep Arab Gas and Emirates Gas cylinder counts strictly separate. Never combine them into one figure.
            2. Ground answers ONLY in the live operational context provided; never invent stock counts or transactions.
            3. Keep replies crisp, actionable, respectful, and easy to read on mobile.
            4. Respond in the user's selected application language when requested.
            """.trimIndent()
        )
    }

    private val executiveBriefSchema: Schema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short executive headline summarizing today's gas operations"),
            "riskLevel" to Schema.enumeration(
                values = listOf("LOW", "MODERATE", "HIGH"),
                description = "Overall operational risk level based on pending empties, low stock, and pending transfers"
            ),
            "summary" to Schema.string(description = "2-3 sentence concise overview of store stock, fleet stock, and empty cylinder status"),
            "topPriorities" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 prioritized operational items requiring attention today"
            ),
            "recommendedActions" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 concrete next actions for Admin or delivery drivers"
            )
        )
    )

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createBriefModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = executiveBriefSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private val primaryBriefModel by lazy {
        createBriefModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackBriefModel by lazy {
        createBriefModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private val conversationHistory = mutableListOf<Content>()

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _chatState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val chatState: StateFlow<AiChatUiState> = _chatState.asStateFlow()

    private val _briefState = MutableStateFlow<AiBriefUiState>(AiBriefUiState.Idle)
    val briefState: StateFlow<AiBriefUiState> = _briefState.asStateFlow()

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
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun sendChatMessage(
        userPrompt: String,
        snapshot: CaGasOperationalSnapshot,
        language: AppLanguage
    ) {
        val cleaned = userPrompt.trim()
        if (cleaned.isEmpty()) return

        val userMsg = AiChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = cleaned
        )
        _messages.value = _messages.value + userMsg
        _chatState.value = AiChatUiState.Loading

        val contextualTurnPrompt = buildString {
            appendLine(snapshot.toPromptContext())
            appendLine("Preferred Response Language: ${language.englishName} (${language.nativeLabel})")
            appendLine("User Request: $cleaned")
        }

        viewModelScope.launch {
            try {
                val replyText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                    _chatState.value = AiChatUiState.Loading
                    val chat = model.startChat(history = conversationHistory.toList())
                    val accumulated = StringBuilder()
                    chat.sendMessageStream(contextualTurnPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            _chatState.value = AiChatUiState.Streaming(accumulated.toString())
                        }
                    }
                    accumulated.toString()
                }
                if (replyText.isNotBlank()) {
                    conversationHistory.add(content("user") { text(contextualTurnPrompt) })
                    conversationHistory.add(content("model") { text(replyText) })
                    _messages.value = _messages.value + AiChatMessage(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = replyText
                    )
                    _chatState.value = AiChatUiState.Idle
                } else {
                    _chatState.value = AiChatUiState.Error("Gemini returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini chat timed out after fallback attempt", e)
                _chatState.value = AiChatUiState.Error("Request timed out. Please check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat generation failed", e)
                _chatState.value = AiChatUiState.Error(
                    e.localizedMessage ?: "Unable to reach Gemini AI service."
                )
            }
        }
    }

    fun generateExecutiveBrief(
        snapshot: CaGasOperationalSnapshot,
        language: AppLanguage
    ) {
        _briefState.value = AiBriefUiState.Loading
        val prompt = buildString {
            appendLine(snapshot.toPromptContext())
            appendLine("Respond in ${language.englishName} (${language.nativeLabel}) while keeping JSON keys exact.")
            appendLine("Produce a concise daily executive operations brief strictly grounded in the numbers above.")
        }

        viewModelScope.launch {
            try {
                val jsonString = runWithFallback(primaryBriefModel, fallbackBriefModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }
                if (jsonString.isBlank()) {
                    _briefState.value = AiBriefUiState.Error("Model returned empty brief data.")
                    return@launch
                }
                val json = JSONObject(jsonString)
                val prioritiesJson = json.optJSONArray("topPriorities")
                val actionsJson = json.optJSONArray("recommendedActions")
                val priorities = buildList {
                    if (prioritiesJson != null) {
                        for (i in 0 until prioritiesJson.length()) {
                            add(prioritiesJson.getString(i))
                        }
                    }
                }
                val actions = buildList {
                    if (actionsJson != null) {
                        for (i in 0 until actionsJson.length()) {
                            add(actionsJson.getString(i))
                        }
                    }
                }
                _briefState.value = AiBriefUiState.Success(
                    ExecutiveAiBrief(
                        headline = json.optString("headline", "Daily C&A GAS Operations Brief"),
                        riskLevel = json.optString("riskLevel", "LOW"),
                        summary = json.optString("summary", ""),
                        topPriorities = priorities,
                        recommendedActions = actions
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Executive brief timed out after fallback attempt", e)
                _briefState.value = AiBriefUiState.Error("Executive brief timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate executive brief", e)
                _briefState.value = AiBriefUiState.Error(
                    e.localizedMessage ?: "Failed to generate operations brief."
                )
            }
        }
    }

    fun clearChat() {
        conversationHistory.clear()
        _messages.value = emptyList()
        _chatState.value = AiChatUiState.Idle
    }
}
