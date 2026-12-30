package com.nosmith.nova.voice

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.nosmith.nova.NovaApplication
import com.nosmith.nova.notification.NovaNotificationManager
import com.nosmith.nova.ui.MainActivity
import com.nosmith.nova.ui.overlay.FloatingVoiceOverlayService

/**
 * User-controlled foreground service for on-device wake-word standby.
 * Stage 1: Low-power acoustic gate (WakeWordEngine).
 * Stage 2: Strict on-device SpeechRecognizer verification requiring "Nova" / "Hey Nova"
 *          so unrelated speech (e.g. "hey hi bob") is silently ignored.
 */
class WakeWordService : Service() {

    private var wakeEngine: WakeWordEngine? = null
    private var verifierRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var isVerifying = false
    @Volatile
    private var isStopping = false

    private fun buildStrictWakeRegex(): Regex {
        val app = applicationContext as NovaApplication
        val wake = Regex.escape(app.preferences.getWakePhrase().trim()).replace("\\ ", "\\s+")
        val name = Regex.escape(app.preferences.getAssistantName().trim()).replace("\\ ", "\\s+")
        val defaultAliases = if (app.preferences.getAssistantName().equals("NOVA", ignoreCase = true)) {
            "|nova|innova|in\\s+nova"
        } else {
            ""
        }
        return Regex(
            pattern = """\b(?:$wake|(?:hey|ok|okay|hi)[\s,]+$name|$name$defaultAliases)\b""",
            options = setOf(RegexOption.IGNORE_CASE)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                isStopping = true
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_MIC -> {
                mainHandler.removeCallbacksAndMessages(null)
                runCatching { verifierRecognizer?.destroy() }
                verifierRecognizer = null
                isVerifying = true
                wakeEngine?.stop()
                return START_STICKY
            }
            ACTION_RESUME_MIC -> {
                isVerifying = false
                if (!isStopping) {
                    wakeEngine?.start()
                }
                return START_STICKY
            }
        }

        isStopping = false
        val app = applicationContext as NovaApplication
        val notification = app.notifications.buildStandbyNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NovaNotificationManager.STANDBY_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NovaNotificationManager.STANDBY_NOTIFICATION_ID, notification)
        }

        if (wakeEngine == null) {
            wakeEngine = WakeWordEngine(this) {
                if (!isVerifying && !isStopping) {
                    mainHandler.post { verifyStrictWakeWord() }
                }
            }
        }
        if (!isVerifying) {
            wakeEngine?.start()
        }
        return START_STICKY
    }

    private fun verifyStrictWakeWord() {
        if (isVerifying || isStopping) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            return
        }
        isVerifying = true
        wakeEngine?.stop()

        runCatching { verifierRecognizer?.destroy() }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        verifierRecognizer = recognizer

        val timeoutRunnable = Runnable {
            Log.d("NovaWakeWord", "Wake verification timed out; resuming standby.")
            finishVerificationAndResume()
        }
        mainHandler.postDelayed(timeoutRunnable, 3_600L)

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                mainHandler.removeCallbacks(timeoutRunnable)
                finishVerificationAndResume()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val regex = buildStrictWakeRegex()
                if (matches.any { regex.containsMatchIn(it) }) {
                    mainHandler.removeCallbacks(timeoutRunnable)
                    Log.i("NovaWakeWord", "Strict wake word verified on partial: ${matches.firstOrNull()}")
                    triggerActivatedOverlay()
                }
            }

            override fun onResults(results: Bundle?) {
                mainHandler.removeCallbacks(timeoutRunnable)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val regex = buildStrictWakeRegex()
                if (matches.any { regex.containsMatchIn(it) }) {
                    Log.i("NovaWakeWord", "Strict wake word verified: ${matches.firstOrNull()}")
                    triggerActivatedOverlay()
                } else {
                    Log.d("NovaWakeWord", "Rejected non-matching speech: ${matches.firstOrNull()}")
                    finishVerificationAndResume()
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching { recognizer.startListening(intent) }.onFailure {
            mainHandler.removeCallbacks(timeoutRunnable)
            finishVerificationAndResume()
        }
    }

    private fun triggerActivatedOverlay() {
        runCatching { verifierRecognizer?.destroy() }
        verifierRecognizer = null
        if (Settings.canDrawOverlays(this)) {
            FloatingVoiceOverlayService.start(this)
        } else {
            val launch = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_START_LISTENING, true)
            }
            startActivity(launch)
        }
        // Cooldown before re-arming acoustic gate so overlay has the mic
        mainHandler.postDelayed({
            isVerifying = false
            if (!isStopping) {
                wakeEngine?.start()
            }
        }, 5_000L)
    }

    private fun finishVerificationAndResume() {
        runCatching { verifierRecognizer?.destroy() }
        verifierRecognizer = null
        isVerifying = false
        if (!isStopping) {
            wakeEngine?.start()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep wake-word standby alive when user swipes NOVA from Recent Apps
        val app = applicationContext as? NovaApplication
        if (app != null && !isStopping && app.preferences.isMasterEnabled() && app.preferences.isWakeWordEnabled()) {
            runCatching { start(applicationContext) }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isStopping = true
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { verifierRecognizer?.destroy() }
        verifierRecognizer = null
        wakeEngine?.stop()
        wakeEngine = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.nosmith.nova.action.WAKE_START"
        const val ACTION_STOP = "com.nosmith.nova.action.WAKE_STOP"
        const val ACTION_PAUSE_MIC = "com.nosmith.nova.action.WAKE_PAUSE_MIC"
        const val ACTION_RESUME_MIC = "com.nosmith.nova.action.WAKE_RESUME_MIC"
        const val EXTRA_START_LISTENING = "extra_start_listening"

        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun pauseMic(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_PAUSE_MIC
            }
            runCatching { context.startService(intent) }
        }

        fun resumeMic(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_RESUME_MIC
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
