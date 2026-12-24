package com.example.ui.study

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ui.theme.containsEthiopicScript
import java.util.Locale

enum class TtsVoiceStatus {
    INITIALIZING,
    AVAILABLE,
    MISSING_VOICE,
    UNAVAILABLE
}

@Stable
class StudyTtsController(context: Context) {
    var voiceStatus by mutableStateOf(TtsVoiceStatus.INITIALIZING)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var isPaused by mutableStateOf(false)
        private set
    var speechRate by mutableFloatStateOf(1.0f)
        private set
    var activeLanguageLabel by mutableStateOf("English")
        private set

    private var currentLocale: Locale = Locale.ENGLISH
    private var chunks: List<String> = emptyList()
    private var currentChunkIndex by mutableIntStateOf(0)
    private var ttsReady by mutableStateOf(false)

    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        val next = currentChunkIndex + 1
                        if (isPlaying && !isPaused && next < chunks.size) {
                            currentChunkIndex = next
                            speakCurrentChunk()
                        } else if (next >= chunks.size) {
                            isPlaying = false
                            isPaused = false
                            currentChunkIndex = 0
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isPlaying = false
                    }
                })
                checkVoiceFor(currentLocale, activeLanguageLabel)
            } else {
                voiceStatus = TtsVoiceStatus.UNAVAILABLE
            }
        }
    }

    fun prepareFor(subjectId: String, sampleText: String) {
        val (locale, label) = resolveLocale(subjectId, sampleText)
        if (locale != currentLocale || label != activeLanguageLabel) {
            stop()
            currentLocale = locale
            activeLanguageLabel = label
        }
        if (ttsReady) {
            checkVoiceFor(currentLocale, activeLanguageLabel)
        }
    }

    private fun resolveLocale(subjectId: String, text: String): Pair<Locale, String> {
        if (containsEthiopicScript(text) || subjectId == "amharic") {
            return Locale.Builder().setLanguage("am").setRegion("ET").build() to "Amharic"
        }
        if (subjectId == "afaan_oromoo") {
            return Locale.Builder().setLanguage("om").setRegion("ET").build() to "Afaan Oromoo"
        }
        return Locale.ENGLISH to "English"
    }

    private fun checkVoiceFor(locale: Locale, @Suppress("UNUSED_PARAMETER") label: String) {
        val engine = tts ?: run {
            voiceStatus = TtsVoiceStatus.UNAVAILABLE
            return
        }
        val langAvail = engine.isLanguageAvailable(locale)
        val hasLanguageVoice = try {
            val langCode = locale.language.lowercase(Locale.ROOT)
            engine.voices.orEmpty().any { voice ->
                voice.locale.language.lowercase(Locale.ROOT) == langCode &&
                    !voice.isNetworkConnectionRequired
            } || engine.voices.orEmpty().any { voice ->
                voice.locale.language.lowercase(Locale.ROOT) == langCode
            }
        } catch (_: Exception) {
            false
        }

        val supported = langAvail == TextToSpeech.LANG_AVAILABLE ||
            langAvail == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            langAvail == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE

        // On Android, Afaan Oromoo ("om") and Amharic ("am") are frequently absent on stock TTS engines.
        // Require a real matching voice or LANG_COUNTRY/LANG_AVAILABLE confirmation.
        voiceStatus = if (supported && (locale.language == "en" || hasLanguageVoice)) {
            engine.language = locale
            TtsVoiceStatus.AVAILABLE
        } else {
            TtsVoiceStatus.MISSING_VOICE
        }
    }

    fun play(fullText: String, subjectId: String) {
        prepareFor(subjectId, fullText)
        if (!ttsReady || voiceStatus != TtsVoiceStatus.AVAILABLE) return
        if (!isPaused || chunks.isEmpty()) {
            chunks = splitIntoSentences(fullText)
            currentChunkIndex = 0
        }
        if (chunks.isEmpty()) return
        isPlaying = true
        isPaused = false
        tts?.setSpeechRate(speechRate)
        speakCurrentChunk()
    }

    fun pause() {
        if (!isPlaying) return
        isPaused = true
        isPlaying = false
        tts?.stop()
    }

    fun stop() {
        isPlaying = false
        isPaused = false
        currentChunkIndex = 0
        chunks = emptyList()
        tts?.stop()
    }

    fun updateSpeed(rate: Float) {
        speechRate = rate
        tts?.setSpeechRate(rate)
        if (isPlaying && !isPaused) {
            tts?.stop()
            speakCurrentChunk()
        }
    }

    private fun speakCurrentChunk() {
        val text = chunks.getOrNull(currentChunkIndex) ?: return
        tts?.language = currentLocale
        tts?.setSpeechRate(speechRate)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "chunk_$currentChunkIndex")
    }

    private fun splitIntoSentences(text: String): List<String> {
        return text.split(Regex("(?<=[.!?\\n።])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

@Composable
fun rememberStudyTtsController(context: Context, initialSpeed: Float = 1.0f): StudyTtsController {
    val controller = remember(context) {
        StudyTtsController(context).apply { updateSpeed(initialSpeed) }
    }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }
    return controller
}
