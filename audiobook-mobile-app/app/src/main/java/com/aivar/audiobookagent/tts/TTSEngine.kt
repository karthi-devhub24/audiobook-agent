package com.aivar.audiobookagent.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

class TTSEngine(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var sentences: List<String> = emptyList()
    private var currentIndex: Int = 0
    private var isActive: Boolean = false
    private var isPaused: Boolean = false
    private var isInitialized: Boolean = false
    // Incremented on every play/stop/seek so onDone callbacks from a previous session are ignored.
    private var playSessionId: Int = 0

    var onSentenceStart: ((Int) -> Unit)? = null
    var onEnd: (() -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    var speechRate: Float = 1.0f
        set(value) {
            field = value
            tts?.setSpeechRate(value)
        }

    var pitch: Float = 1.0f
        set(value) {
            field = value
            tts?.setPitch(value)
        }

    var volume: Float = 1.0f

    var voiceName: String? = null
        set(value) {
            field = value
            applyVoice(value)
        }

    fun initialize(onReady: () -> Unit) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.setSpeechRate(speechRate)
                tts?.setPitch(pitch)
                applyVoice(voiceName)

                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        // onSentenceStart is called before speak() in speakCurrent() to avoid
                        // the onStart latency that causes visible highlight lag at higher speeds.
                    }

                    override fun onDone(utteranceId: String?) {
                        // utteranceId format: "s_<sessionId>_<index>"
                        val parts = utteranceId?.split("_") ?: return
                        if (parts.size != 3) return
                        val sid = parts[1].toIntOrNull() ?: return
                        val index = parts[2].toIntOrNull() ?: return
                        // Ignore callbacks from a previous play/stop/seek session
                        if (sid != playSessionId) return
                        if (!isActive || isPaused) return

                        val nextIndex = index + 1
                        if (nextIndex < sentences.size) {
                            currentIndex = nextIndex
                            speakCurrent()
                        } else {
                            isActive = false
                            onEnd?.invoke()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onError?.invoke("TTS error on utterance: $utteranceId")
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        onError?.invoke("TTS error $errorCode on utterance: $utteranceId")
                    }
                })

                isInitialized = true
                onReady()
            } else {
                onError?.invoke("TextToSpeech initialization failed with status $status")
            }
        }
    }

    fun play(sentences: List<String>, startIndex: Int = 0) {
        if (!isInitialized) return
        playSessionId++
        tts?.stop()
        this.sentences = sentences
        this.currentIndex = startIndex.coerceIn(0, (sentences.size - 1).coerceAtLeast(0))
        this.isActive = true
        this.isPaused = false
        speakCurrent()
    }

    fun pause() {
        if (!isActive || isPaused) return
        isPaused = true
        tts?.stop()
    }

    fun resume() {
        if (!isActive || !isPaused) return
        isPaused = false
        speakCurrent()
    }

    fun stop() {
        playSessionId++
        isActive = false
        isPaused = false
        tts?.stop()
        currentIndex = 0
        sentences = emptyList()
    }

    fun seekTo(index: Int) {
        playSessionId++
        val wasPlaying = isActive && !isPaused
        tts?.stop()
        currentIndex = index.coerceIn(0, (sentences.size - 1).coerceAtLeast(0))
        if (wasPlaying) {
            speakCurrent()
        } else {
            onSentenceStart?.invoke(currentIndex)
        }
    }

    fun updateSettings(rate: Float? = null, pitch: Float? = null, voiceName: String? = null) {
        rate?.let { speechRate = it }
        pitch?.let { this.pitch = it }
        voiceName?.let { this.voiceName = it }
    }

    fun getAvailableVoices(): List<Voice> {
        return tts?.voices
            ?.filter { it.locale.language == "en" }
            ?.distinctBy { it.name }
            ?: emptyList()
    }

    fun getCurrentIndex(): Int = currentIndex

    fun isPlaying(): Boolean = isActive && !isPaused

    fun isPaused(): Boolean = isPaused

    fun destroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isInitialized = false
    }

    private fun speakCurrent() {
        if (currentIndex >= sentences.size || sentences.isEmpty()) {
            isActive = false
            onEnd?.invoke()
            return
        }

        val text = sentences[currentIndex]
        // Embed session ID so onDone can reject callbacks from a previous session.
        val utteranceId = "s_${playSessionId}_$currentIndex"

        // Fire highlight update before speak() — onStart fires late on Android
        // (after audio begins), causing visible lag at speeds above 1x.
        onSentenceStart?.invoke(currentIndex)

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
        }

        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    private fun applyVoice(name: String?) {
        if (name.isNullOrBlank()) return
        val voice = tts?.voices?.find { it.name == name }
        if (voice != null) {
            tts?.voice = voice
        }
    }
}
