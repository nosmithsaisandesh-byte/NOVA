package com.nosmith.nova.assistant

import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

/**
 * Creates NOVA's VoiceInteractionSession when invoked via Android assistant gesture
 * (including long-press power button on HyperOS when NOVA is the default digital assistant).
 */
class NovaVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return NovaVoiceInteractionSession(this)
    }
}
