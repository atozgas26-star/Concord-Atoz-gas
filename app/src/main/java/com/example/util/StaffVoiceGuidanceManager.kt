package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * Supported Staff QR-First visual & spoken guidance languages.
 * Easily extensible to Arabic, Hindi, Malayalam, or Urdu without altering workflow logic.
 */
enum class StaffGuideLanguage(
    val shortCode: String,
    val displayLabel: String,
    val locale: Locale
) {
    ENGLISH("EN", "English", Locale.US),
    TAMIL("தமிழ்", "தமிழ் (Tamil)", Locale("ta", "IN"))
}

enum class StaffVoicePrompt(
    val en: String,
    val ta: String
) {
    SCAN_CYLINDER("Scan cylinder", "சிலிண்டரை ஸ்கேன் செய்யவும்"),
    FULL_RECEIVED("Full cylinder received", "நிறைந்த சிலிண்டர் பெறப்பட்டது"),
    EMPTY_RECEIVED("Empty cylinder received", "காலி சிலிண்டர் பெறப்பட்டது"),
    SCAN_NEXT("Scan next cylinder", "அடுத்த சிலிண்டரை ஸ்கேன் செய்யவும்"),
    OPERATION_COMPLETED("Operation completed", "செயல் முடிந்தது"),
    PLEASE_SCAN_AGAIN("Please scan again", "தயவு செய்து மீண்டும் ஸ்கேன் செய்யவும்");

    fun textFor(language: StaffGuideLanguage): String = when (language) {
        StaffGuideLanguage.ENGLISH -> en
        StaffGuideLanguage.TAMIL -> ta
    }
}

/**
 * Optional, zero-permission on-device Text-to-Speech voice guidance helper for Staff QR-first workflows.
 * Safely no-ops if TTS is unavailable (e.g., emulators or headless JVM tests).
 */
class StaffVoiceGuidanceController(context: Context) {
    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady: Boolean = false

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                isReady = (status == TextToSpeech.SUCCESS)
            }
        }
    }

    fun speak(
        prompt: StaffVoicePrompt,
        language: StaffGuideLanguage,
        enabled: Boolean
    ) {
        if (!enabled) return
        speakRaw(prompt.textFor(language), language, enabled = true)
    }

    fun speakRaw(
        phrase: String,
        language: StaffGuideLanguage,
        enabled: Boolean
    ) {
        if (!enabled || !isReady || phrase.isBlank()) return
        runCatching {
            val engine = tts ?: return@runCatching
            val langResult = engine.setLanguage(language.locale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
            engine.setSpeechRate(0.95f)
            engine.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "cagas_voice_${System.currentTimeMillis()}")
        }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
            tts = null
            isReady = false
        }
    }
}

@Composable
fun rememberStaffVoiceGuidance(): StaffVoiceGuidanceController {
    val context = LocalContext.current
    val controller = remember(context) { StaffVoiceGuidanceController(context) }
    DisposableEffect(controller) {
        onDispose { controller.shutdown() }
    }
    return controller
}
