package com.nosmith.nova.assistant

import android.service.voice.VoiceInteractionService
import com.nosmith.nova.NovaApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Registers NOVA as a selectable Android system digital assistant.
 * Initializes assistant infrastructure on system bind/boot without requiring MainActivity.
 */
class NovaVoiceInteractionService : VoiceInteractionService() {

    override fun onReady() {
        super.onReady()
        val app = applicationContext as? NovaApplication ?: return
        app.announcer.warmup()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { app.onnxNlu }
            runCatching { app.repository.reconcileAllPending() }
        }
    }
}
