package com.tango.app.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Offline pronunciation through the device's TextToSpeech engine. */
class Speaker(context: Context) {
    enum class Status { INITIALIZING, READY, NO_ENGINE, NO_ENGLISH }

    private val _status = MutableStateFlow(Status.INITIALIZING)
    val status: StateFlow<Status> = _status.asStateFlow()

    private var rate = 1.0f
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { result ->
        _status.value = if (result != TextToSpeech.SUCCESS) Status.NO_ENGINE else configure()
    }

    private fun configure(): Status {
        val lang = tts.setLanguage(Locale.US)
        tts.setSpeechRate(rate)
        return when (lang) {
            TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED -> Status.NO_ENGLISH
            else -> Status.READY
        }
    }

    fun setRate(value: Float) {
        rate = value
        if (_status.value == Status.READY) tts.setSpeechRate(value)
    }

    fun speak(text: String) {
        if (_status.value == Status.NO_ENGLISH) configure().also { _status.value = it }
        if (_status.value != Status.READY) return
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word")
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
