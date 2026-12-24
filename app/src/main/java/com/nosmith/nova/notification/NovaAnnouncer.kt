package com.nosmith.nova.notification

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Local TextToSpeech announcer for NOVA.
 * Speaks strictly: "Reminder: <task>." — no conversational speech.
 */
class NovaAnnouncer(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private val isReady = AtomicBoolean(false)
    private var pendingMessage: String? = null

    fun announceReminder(taskTitle: String, onFinished: (() -> Unit)? = null) {
        val phrase = "Reminder: $taskTitle."
        if (tts == null) {
            pendingMessage = phrase
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.getDefault()
                    tts?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    isReady.set(true)
                    pendingMessage?.let { queued ->
                        pendingMessage = null
                        speakNow(queued, onFinished)
                    }
                } else {
                    onFinished?.invoke()
                }
            }
        } else if (isReady.get()) {
            speakNow(phrase, onFinished)
        } else {
            pendingMessage = phrase
        }
    }

    private fun speakNow(phrase: String, onFinished: (() -> Unit)?) {
        val engine = tts ?: run {
            onFinished?.invoke()
            return
        }
        val utteranceId = "nova_${System.currentTimeMillis()}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) {
                if (id == utteranceId) onFinished?.invoke()
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) onFinished?.invoke()
            }
        })
        engine.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady.set(false)
    }
}
