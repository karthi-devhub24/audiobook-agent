package com.aivar.audiobookagent.utils

import android.os.Build
import android.speech.tts.Voice
import java.util.Locale

/**
 * Human-readable TTS labels (language + region like the web SpeechSynthesisVoice.name UX),
 * using [Voice.locale] and short tags instead of engine ids such as `en-us-x-sfg-network`.
 */
object VoiceUi {

    fun optionsForVoices(voices: List<Voice>, uiLocale: Locale): List<Pair<String, String>> {
        if (voices.isEmpty()) return emptyList()

        val preliminary = voices.map { voice ->
            val base = localeDisplay(voice, uiLocale)
            val withConnection = appendConnectionTag(base, voice)
            voice.name to withConnection
        }

        val labelCounts = preliminary.groupingBy { it.second }.eachCount()

        return preliminary.map { (name, label) ->
            if ((labelCounts[label] ?: 0) <= 1) {
                name to label
            } else {
                name to "$label · ${tailDisambiguator(name)}"
            }
        }.sortedBy { it.second.lowercase(uiLocale) }
    }

    private fun localeDisplay(voice: Voice, uiLocale: Locale): String {
        val loc = voice.locale
        val language = loc.getDisplayLanguage(uiLocale).replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(uiLocale) else it.toString()
        }
        val country = loc.getDisplayCountry(uiLocale).trim()
        return if (country.isNotEmpty()) "$language ($country)" else language
    }

    private fun appendConnectionTag(base: String, voice: Voice): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return base
        val tag = if (voice.isNetworkConnectionRequired) "online" else "on-device"
        return "$base ($tag)"
    }

    /** Last path segment of engine id, e.g. `en-us-x-sfg-network` → `Network`. */
    private fun tailDisambiguator(engineName: String): String {
        val tail = engineName.substringAfterLast('-', missingDelimiterValue = engineName)
        return tail.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
        }
    }
}
