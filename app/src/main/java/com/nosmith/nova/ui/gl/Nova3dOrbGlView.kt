package com.nosmith.nova.ui.gl

import android.graphics.PixelFormat
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import com.nosmith.nova.ui.components.NovaOrbState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Live OpenGL ES 2.0 Cyberpunk AI Reactor Core for NOVA's power-button / assistant overlay.
 * - 5.5-second deliberate cinematic assembly:
 *   0.0-0.8s Ignition -> 0.8-1.8s Progressive 3D orbital rings -> 1.8-3.6s Multi-axis 3D rotation
 *   + directional motion blur -> 3.6-4.6s Contraction & core merge -> 4.6-5.5s Stabilise into live core.
 * - Engineered gunmetal segmented gimbals + deep obsidian/crimson plasma core + restrained micro-particles.
 */
@Composable
fun Nova3dIntroGlView(
    accentArgb: Long,
    deepArgb: Long,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember {
        Nova3dAssistantOrbRenderer(
            accentArgb = accentArgb,
            deepArgb = deepArgb,
            reducedMotion = false,
            introDurationSec = 3.50f,
            onIntroFinished = onFinished
        )
    }
    renderer.updateState(
        orbState = NovaOrbState.SUMMONING,
        rmsLevel = 0f,
        accentArgb = accentArgb,
        deepArgb = deepArgb,
        reducedMotion = false
    )

    val glView = remember(context) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            holder.setFormat(PixelFormat.TRANSLUCENT)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(glView) {
        glView.onResume()
        onDispose { glView.onPause() }
    }

    AndroidView(factory = { glView }, modifier = modifier)
}

@Composable
fun Nova3dAssistantOrbGlView(
    summonToken: Int,
    orbState: NovaOrbState,
    rmsLevel: Float,
    assistantName: String,
    accentArgb: Long,
    deepArgb: Long,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    wordPulse: Float = 0f
) {
    val context = LocalContext.current
    val renderer = remember {
        Nova3dAssistantOrbRenderer(
            accentArgb = accentArgb,
            deepArgb = deepArgb,
            reducedMotion = reducedMotion,
            introDurationSec = 2.00f
        )
    }

    LaunchedEffect(summonToken) {
        renderer.triggerSummon()
    }

    renderer.updateState(
        orbState = orbState,
        rmsLevel = rmsLevel,
        accentArgb = accentArgb,
        deepArgb = deepArgb,
        reducedMotion = reducedMotion,
        wordPulse = wordPulse
    )

    val glView = remember(context) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            holder.setFormat(PixelFormat.TRANSLUCENT)
            setZOrderOnTop(true)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(glView) {
        glView.onResume()
        onDispose {
            glView.onPause()
        }
    }

    val desc = when (orbState) {
        NovaOrbState.LISTENING -> "$assistantName listening"
        NovaOrbState.PROCESSING -> "$assistantName processing"
        NovaOrbState.SPEAKING -> "$assistantName speaking"
        NovaOrbState.SUCCESS -> "$assistantName confirmed"
        NovaOrbState.ERROR -> "$assistantName voice error, tap to retry"
        else -> "Activate $assistantName"
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
            .semantics { contentDescription = desc }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    )
}

private data class RingSpec(
    val baseTiltX: Float,
    val baseTiltY: Float,
    val baseTiltZ: Float,
    val axisX: Float,
    val axisY: Float,
    val axisZ: Float,
    val speedDegPerSec: Float,
    val direction: Float,
    val radiusScale: Float,
    val ellipseRatio: Float,
    val staggerDelaySec: Float
)

private class Nova3dAssistantOrbRenderer(
    @Volatile private var accentArgb: Long,
    @Volatile private var deepArgb: Long,
    @Volatile private var reducedMotion: Boolean,
    private val introDurationSec: Float = 2.00f,
    private val onIntroFinished: (() -> Unit)? = null
) : GLSurfaceView.Renderer {

    @Volatile private var currentOrbState: NovaOrbState = NovaOrbState.SUMMONING
    @Volatile private var targetRms: Float = 0f
    @Volatile private var wordPulse: Float = 0f
    @Volatile private var summonStartMs: Long = SystemClock.elapsedRealtime()
    @Volatile private var dismissStartMs: Long = -1L

    private var finishedDispatched = false
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private var smoothRms = 0f
    private var smoothListening = 0f
    private var smoothProcessing = 0f
    private var smoothSpeaking = 0f
    private var smoothError = 0f
    private var coreAngleDeg = 0f
    private var lastFrameMs = -1L

    private var programId = 0
    private var aPosLoc = 0
    private var aNormalLoc = 0
    private var uMvpLoc = 0
    private var uModelLoc = 0
    private var uColorLoc = 0
    private var uDeepColorLoc = 0
    private var uAlphaLoc = 0
    private var uModeLoc = 0
    private var uTimeLoc = 0
    private var uRmsLoc = 0
    private var uStateBoostLoc = 0

    private lateinit var ringMesh: MeshBuffers
    private lateinit var gimbalMesh: MeshBuffers
    private lateinit var sphereMesh: MeshBuffers
    private lateinit var eyeUnitMesh: MeshBuffers
    private lateinit var particleMesh: MeshBuffers

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // 6 fine orbital rings for the 0.8s–4.6s intro assembly
    private val rings = listOf(
        RingSpec(26f, -18f, 12f, 0.25f, 1.0f, 0.15f, 118f, 1f, 1.06f, 1.00f, 0.00f),
        RingSpec(-38f, 46f, -22f, 0.90f, 0.35f, -0.25f, 142f, -1f, 0.98f, 0.93f, 0.12f),
        RingSpec(68f, -24f, 40f, -0.30f, 0.65f, 0.70f, 105f, 1f, 0.91f, 0.96f, 0.24f),
        RingSpec(-62f, -52f, 15f, 0.55f, -0.75f, 0.35f, 156f, -1f, 0.85f, 0.89f, 0.36f),
        RingSpec(14f, 76f, -48f, -0.80f, 0.20f, 0.55f, 128f, 1f, 0.79f, 0.94f, 0.48f),
        RingSpec(-18f, 12f, 74f, 0.40f, 0.85f, -0.32f, 165f, -1f, 0.73f, 0.90f, 0.60f)
    )

    fun triggerSummon() {
        summonStartMs = SystemClock.elapsedRealtime()
        dismissStartMs = -1L
        coreAngleDeg = 0f
    }

    fun updateState(
        orbState: NovaOrbState,
        rmsLevel: Float,
        accentArgb: Long,
        deepArgb: Long,
        reducedMotion: Boolean,
        wordPulse: Float = 0f
    ) {
        if (orbState == NovaOrbState.DISMISS && currentOrbState != NovaOrbState.DISMISS) {
            dismissStartMs = SystemClock.elapsedRealtime()
        } else if (orbState != NovaOrbState.DISMISS) {
            dismissStartMs = -1L
        }
        this.currentOrbState = orbState
        this.targetRms = rmsLevel.coerceIn(0f, 1f)
        this.wordPulse = wordPulse.coerceIn(0f, 1f)
        this.accentArgb = accentArgb
        this.deepArgb = deepArgb
        this.reducedMotion = reducedMotion
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        programId = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormalLoc = GLES20.glGetAttribLocation(programId, "aNormal")
        uMvpLoc = GLES20.glGetUniformLocation(programId, "uMVPMatrix")
        uModelLoc = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uColorLoc = GLES20.glGetUniformLocation(programId, "uColor")
        uDeepColorLoc = GLES20.glGetUniformLocation(programId, "uDeepColor")
        uAlphaLoc = GLES20.glGetUniformLocation(programId, "uAlpha")
        uModeLoc = GLES20.glGetUniformLocation(programId, "uMode")
        uTimeLoc = GLES20.glGetUniformLocation(programId, "uTime")
        uRmsLoc = GLES20.glGetUniformLocation(programId, "uRms")
        uStateBoostLoc = GLES20.glGetUniformLocation(programId, "uStateBoost")

        ringMesh = buildTorusMesh(majorRadius = 1.0f, minorRadius = 0.013f, majorSegs = 80, minorSegs = 10)
        gimbalMesh = buildSegmentedArcMesh(majorRadius = 0.62f, minorRadius = 0.022f, segments = 4, arcDeg = 54f)
        sphereMesh = buildSphereMesh(radius = 0.52f, stacks = 44, slices = 52)
        eyeUnitMesh = buildSphereMesh(radius = 1.0f, stacks = 18, slices = 22)
        particleMesh = buildOrbitalParticlesMesh(count = 18, baseRadius = 0.72f)
        lastFrameMs = SystemClock.elapsedRealtime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = if (height > 0) width.toFloat() / height.toFloat() else 1f
        Matrix.perspectiveM(projMatrix, 0, 36f, aspect, 0.5f, 20f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, 0f, 4.6f,
            0f, 0f, 0f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val nowMs = SystemClock.elapsedRealtime()
        val dt = if (lastFrameMs > 0L) ((nowMs - lastFrameMs) / 1000f).coerceIn(0f, 0.05f) else 0.016f
        lastFrameMs = nowMs
        val elapsedSec = ((nowMs - summonStartMs) / 1000f).coerceAtLeast(0f)

        if (onIntroFinished != null && elapsedSec >= introDurationSec && !finishedDispatched) {
            finishedDispatched = true
            mainHandler.post { onIntroFinished.invoke() }
        }

        // Scale timeline proportionally to introDurationSec (2.0s for power-button orb, 3.5s for startup circles)
        val tScale = 5.50f / introDurationSec
        val tScaled = elapsedSec * tScale

        // Smooth interactive state transitions
        val tgtListen = if (currentOrbState == NovaOrbState.LISTENING) 1f else 0f
        val tgtProc = if (currentOrbState == NovaOrbState.PROCESSING) 1f else 0f
        val tgtSpeak = if (currentOrbState == NovaOrbState.SPEAKING) 1f else 0f
        val tgtErr = if (currentOrbState == NovaOrbState.ERROR) 1f else 0f
        smoothListening += (tgtListen - smoothListening) * 0.12f
        smoothProcessing += (tgtProc - smoothProcessing) * 0.12f
        smoothSpeaking += (tgtSpeak - smoothSpeaking) * 0.14f
        smoothError += (tgtErr - smoothError) * 0.16f

        val activeRms = if (currentOrbState == NovaOrbState.LISTENING || currentOrbState == NovaOrbState.SPEAKING) targetRms else 0f
        smoothRms += (activeRms - smoothRms) * 0.20f

        val coreSpeed = 12f + smoothListening * 14f + smoothProcessing * 58f + smoothSpeaking * 20f
        coreAngleDeg = (coreAngleDeg + coreSpeed * dt) % 3600f

        val speakPulse = smoothSpeaking * (0.5f + 0.5f * sin(elapsedSec * 6.5f))
        val errPulse = smoothError * (0.5f + 0.5f * sin(elapsedSec * 8.0f))
        val stateBoost = (smoothListening * (0.45f + smoothRms * 0.75f) + smoothProcessing * 0.55f + speakPulse * 0.65f + errPulse * 0.70f)
            .coerceIn(0f, 1.35f)

        GLES20.glUseProgram(programId)
        GLES20.glUniform1f(uTimeLoc, elapsedSec)
        GLES20.glUniform1f(uRmsLoc, smoothRms)
        GLES20.glUniform1f(uStateBoostLoc, stateBoost)

        val ar = ((accentArgb shr 16) and 0xFF) / 255f
        val ag = ((accentArgb shr 8) and 0xFF) / 255f
        val ab = (accentArgb and 0xFF) / 255f
        val dr = ((deepArgb shr 16) and 0xFF) / 255f
        val dg = ((deepArgb shr 8) and 0xFF) / 255f
        val db = (deepArgb and 0xFF) / 255f
        GLES20.glUniform3f(uDeepColorLoc, dr, dg, db)

        val dismissP = if (dismissStartMs > 0L) ((nowMs - dismissStartMs) / 240f).coerceIn(0f, 1f) else 0f
        val dismissScale = 1f - 0.55f * dismissP
        val dismissAlpha = 1f - dismissP

        if (reducedMotion) {
            val fadeIn = smoothStep(0f, 0.20f, elapsedSec) * dismissAlpha
            drawReactorCore(ar, ag, ab, fadeIn, dismissScale, shellAlpha = fadeIn, elapsedSec = elapsedSec)
            return
        }

        // Exact 5.5-second deliberate cinematic timeline:
        // 0.0 - 0.8s: Subtle crimson energy pulse ignites at the centre
        // 0.8 - 1.8s: Fine 3D orbital rings materialise progressively
        // 1.8 - 3.6s: Independent 3D axes rotation with smooth acceleration & directional motion blur
        // 3.6 - 4.6s: Rings contract and merge into the core
        // 4.6 - 5.5s: Cyberpunk AI reactor core stabilises and enters listening mode
        val ignitionAlpha = smoothStep(0.00f, 0.75f, tScaled)
        val merge = smoothStep(3.60f, 4.65f, tScaled)
        val ringFadeOut = 1f - smoothStep(4.35f, 4.85f, tScaled)
        val coreExpand = smoothStep(3.90f, 5.10f, tScaled)
        val shellReveal = smoothStep(4.20f, 5.30f, tScaled)

        // 1. Ignition core / Engineered Cyberpunk AI Reactor Core
        val ignitionPulse = 0.11f * ignitionAlpha * (0.85f + 0.15f * sin(elapsedSec * 5f))
        val baseCoreScale = if (tScaled < 3.90f) ignitionPulse else (0.11f + 0.89f * coreExpand)
        val liveScale = 1f + smoothRms * 0.11f + wordPulse * 0.07f + speakPulse * 0.05f + 0.015f * sin(elapsedSec * 1.8f)
        val coreAlpha = (if (tScaled < 3.90f) ignitionAlpha else 1f) * dismissAlpha

        if (coreAlpha > 0.01f) {
            drawReactorCore(
                ar, ag, ab,
                alpha = coreAlpha,
                scale = baseCoreScale * liveScale * dismissScale,
                shellAlpha = shellReveal * dismissAlpha,
                elapsedSec = elapsedSec
            )
        }

        // 2. Subtle internal micro-particles (only after core stabilises)
        if (shellReveal > 0.1f && dismissAlpha > 0.05f) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.rotateM(modelMatrix, 0, coreAngleDeg * 0.65f, 0.25f, 1f, 0.15f)
            Matrix.scaleM(modelMatrix, 0, dismissScale * liveScale, dismissScale * liveScale, dismissScale * liveScale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glDepthMask(false)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            GLES20.glUniform1i(uModeLoc, 3)
            GLES20.glUniform3f(uColorLoc, ar, ag, ab)
            GLES20.glUniform1f(uAlphaLoc, 0.55f * shellReveal * dismissAlpha)
            GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glDrawArrays(GLES20.GL_POINTS, 0, particleMesh.indexCount)
            GLES20.glDepthMask(true)
        }

        // 3. 6 Progressive 3D Orbital Rings (intro only)
        if (tScaled >= 0.78f && ringFadeOut > 0.01f && dismissAlpha > 0.01f) {
            val accelRamp = smoothStep(1.80f, 4.50f, tScaled)
            val accelBoost = 1f + 2.2f * accelRamp
            val rotTime = (tScaled - 0.80f).coerceAtLeast(0f)

            GLES20.glUniform1i(uModeLoc, 0)

            rings.forEachIndexed { idx, spec ->
                val ringStart = 0.80f + spec.staggerDelaySec
                val ringMaterialise = smoothStep(ringStart, ringStart + 0.55f, tScaled)
                if (ringMaterialise <= 0.01f) return@forEachIndexed

                val ringAlpha = ringMaterialise * ringFadeOut * dismissAlpha
                val scaleFactor = (0.14f + 0.86f * ringMaterialise) * (1f - 0.68f * merge) * dismissScale

                val omega = spec.speedDegPerSec * accelBoost * spec.direction
                val currentAngle = (spec.speedDegPerSec * rotTime + 190f * accelRamp * accelRamp) * spec.direction
                val precess = rotTime * 18f * (if (idx % 2 == 0) 1f else -1f)

                val speedNorm = (abs(omega) / 360f).coerceIn(0f, 1.5f)
                val blurSamples = if (tScaled < 1.80f) 2 else (4 + (speedNorm * 4f).toInt()).coerceIn(4, 8)
                val trailStepDeg = omega * 0.013f

                // Directional velocity motion blur samples
                GLES20.glDepthMask(false)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                for (k in blurSamples downTo 1) {
                    val sampleAngle = currentAngle - k * trailStepDeg
                    val decay = 1f - (k.toFloat() / (blurSamples + 1f))
                    val trailAlpha = ringAlpha * decay * 0.25f * speedNorm.coerceAtMost(1.25f)
                    if (trailAlpha > 0.01f) {
                        drawRingWithTransform(spec, scaleFactor, precess, sampleAngle, ar, ag, ab, trailAlpha)
                    }
                }

                // Leading crisp 3D ring
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glDepthMask(true)
                drawRingWithTransform(spec, scaleFactor, precess, currentAngle, ar, ag, ab, ringAlpha)
            }
            GLES20.glDepthMask(true)
        }
    }

    private fun drawReactorCore(
        ar: Float,
        ag: Float,
        ab: Float,
        alpha: Float,
        scale: Float,
        shellAlpha: Float,
        elapsedSec: Float
    ) {
        // Inner deep obsidian + crimson energy core
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, coreAngleDeg, 0.15f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glDepthMask(true)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUniform1i(uModeLoc, 1)
        GLES20.glUniform3f(uColorLoc, ar, ag, ab)
        GLES20.glUniform1f(uAlphaLoc, alpha)
        GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        drawMesh(sphereMesh)

        // Engineered metallic gunmetal segmented gimbals hugging the core
        if (shellAlpha > 0.01f) {
            GLES20.glUniform1i(uModeLoc, 2)
            GLES20.glUniform3f(uColorLoc, ar, ag, ab)
            GLES20.glUniform1f(uAlphaLoc, shellAlpha)

            // Outer gimbal A
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.rotateM(modelMatrix, 0, 24f + sin(elapsedSec * 0.7f) * 8f, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, coreAngleDeg * 1.15f, 0f, 1f, 0.2f)
            Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
            drawMesh(gimbalMesh)

            // Counter-rotating inner gimbal B
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.rotateM(modelMatrix, 0, -58f, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, -coreAngleDeg * 0.85f, 0.2f, 1f, -0.15f)
            Matrix.scaleM(modelMatrix, 0, scale * 0.94f, scale * 0.94f, scale * 0.94f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
            drawMesh(gimbalMesh)

            // Embedded cylindrical robotic eyes on the front hemisphere of the orb
            drawEmbeddedGlEyes(ar, ag, ab, scale = scale, alpha = shellAlpha, elapsedSec = elapsedSec)
        }
    }

    private fun drawEmbeddedGlEyes(
        ar: Float,
        ag: Float,
        ab: Float,
        scale: Float,
        alpha: Float,
        elapsedSec: Float
    ) {
        // Smooth cosine blink every ~3.4s
        val blinkPhase = (elapsedSec % 3.4f)
        val blinkSquint = if (!reducedMotion && blinkPhase > 3.16f) {
            val t = (blinkPhase - 3.16f) / 0.24f
            1f - sin(t * PI.toFloat()) * 0.90f
        } else 1f
        val lidOpen = if (currentOrbState == NovaOrbState.DISMISS) 0.14f else blinkSquint.coerceIn(0.10f, 1f)

        // Smooth dynamic looking animation across left/right/up/center
        val focusFactor = (1f - smoothListening * 0.85f).coerceIn(0.15f, 1f)
        val lookCycle = elapsedSec * (if (smoothProcessing > 0.4f) 2.8f else 0.75f)
        val trackX = if (reducedMotion) 0f else (
            sin(lookCycle) * 0.048f * focusFactor + sin(lookCycle * 2.1f) * 0.014f * focusFactor
        )
        val trackY = if (reducedMotion) 0f else (
            cos(lookCycle * 0.85f) * 0.026f * focusFactor
        )

        val eyeSpacing = 0.138f * scale
        val eyeY = 0.010f * scale
        val eyeZ = 0.470f * scale
        val cylW = 0.074f * scale * (1f + wordPulse * 0.08f)
        val cylH = (0.152f + smoothSpeaking * 0.014f * sin(elapsedSec * 9f) + smoothListening * 0.012f + wordPulse * 0.018f) * lidOpen * scale

        GLES20.glDepthMask(true)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUniform1i(uModeLoc, 5)
        GLES20.glUniform3f(uColorLoc, ar, ag, ab)

        val isSmile = currentOrbState == NovaOrbState.SUCCESS
        val velX = if (reducedMotion) 0f else cos(lookCycle) * 0.036f * focusFactor

        for (side in -1..1 step 2) {
            val ex = side * eyeSpacing + trackX * scale
            val ey = eyeY + trackY * scale
            val parallaxW = cylW * (1f - side * (trackX / 0.06f) * 0.10f).coerceIn(0.86f, 1.12f)

            if (isSmile) {
                // Happy bent semi-circle smile arch (3 curved segments per eye)
                GLES20.glUniform1f(uAlphaLoc, alpha)
                for (seg in -1..1) {
                    val sx = ex + seg * 0.044f * scale
                    val sy = ey + (if (seg == 0) 0.022f else -0.008f) * scale
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, sx, sy, eyeZ)
                    Matrix.rotateM(modelMatrix, 0, -seg * 28f, 0f, 0f, 1f)
                    Matrix.scaleM(modelMatrix, 0, 0.036f * scale, 0.022f * scale, 0.030f * scale)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                    GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
                    GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
                    drawMesh(eyeUnitMesh)
                }
            } else {
                // Directional motion blur trail when eyes saccade
                if (abs(velX) > 0.008f) {
                    for (k in 2 downTo 1) {
                        GLES20.glUniform1f(uAlphaLoc, alpha * (0.24f - k * 0.08f))
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, ex - velX * k * 0.35f * scale, ey, eyeZ - 0.005f * scale)
                        Matrix.rotateM(modelMatrix, 0, side * 10f, 0f, 1f, 0f)
                        Matrix.scaleM(modelMatrix, 0, parallaxW, cylH, 0.040f * scale)
                        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                        GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
                        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
                        drawMesh(eyeUnitMesh)
                    }
                }

                GLES20.glUniform1f(uAlphaLoc, alpha)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, ex, ey, eyeZ)
                Matrix.rotateM(modelMatrix, 0, side * 10f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, parallaxW, cylH, 0.042f * scale)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
                drawMesh(eyeUnitMesh)
            }
        }
    }

    private fun drawRingWithTransform(
        spec: RingSpec,
        scaleFactor: Float,
        precessDeg: Float,
        spinAngleDeg: Float,
        r: Float,
        g: Float,
        b: Float,
        alpha: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, spec.baseTiltX + precessDeg * 0.35f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, spec.baseTiltY + precessDeg * 0.55f, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, spec.baseTiltZ, 0f, 0f, 1f)
        Matrix.rotateM(modelMatrix, 0, spinAngleDeg, spec.axisX, spec.axisY, spec.axisZ)
        val sx = spec.radiusScale * scaleFactor
        val sy = spec.radiusScale * spec.ellipseRatio * scaleFactor
        val sz = spec.radiusScale * scaleFactor
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniform3f(uColorLoc, r, g, b)
        GLES20.glUniform1f(uAlphaLoc, alpha)
        GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        drawMesh(ringMesh)
    }

    private fun drawMesh(mesh: MeshBuffers) {
        mesh.vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, 24, mesh.vertexBuffer)

        mesh.vertexBuffer.position(3)
        GLES20.glEnableVertexAttribArray(aNormalLoc)
        GLES20.glVertexAttribPointer(aNormalLoc, 3, GLES20.GL_FLOAT, false, 24, mesh.vertexBuffer)

        GLES20.glDrawElements(GLES20.GL_TRIANGLES, mesh.indexCount, GLES20.GL_UNSIGNED_SHORT, mesh.indexBuffer)
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private class MeshBuffers(
        val vertexBuffer: FloatBuffer,
        val indexBuffer: ShortBuffer,
        val indexCount: Int
    )

    private fun buildSegmentedArcMesh(
        majorRadius: Float,
        minorRadius: Float,
        segments: Int,
        arcDeg: Float
    ): MeshBuffers {
        val arcSteps = 12
        val minorSegs = 8
        val vertsPerSeg = (arcSteps + 1) * (minorSegs + 1)
        val verts = FloatArray(segments * vertsPerSeg * 6)
        val indices = ShortArray(segments * arcSteps * minorSegs * 6)
        var vi = 0
        var ii = 0
        val stride = minorSegs + 1
        for (s in 0 until segments) {
            val baseU = (s.toFloat() / segments) * (2f * PI.toFloat())
            val arcRad = Math.toRadians(arcDeg.toDouble()).toFloat()
            val vBase = s * vertsPerSeg
            for (i in 0..arcSteps) {
                val u = baseU + (i.toFloat() / arcSteps) * arcRad
                val cosU = cos(u)
                val sinU = sin(u)
                for (j in 0..minorSegs) {
                    val v = (j.toFloat() / minorSegs) * (2f * PI.toFloat())
                    val cosV = cos(v)
                    val sinV = sin(v)
                    verts[vi++] = (majorRadius + minorRadius * cosV) * cosU
                    verts[vi++] = (majorRadius + minorRadius * cosV) * sinU
                    verts[vi++] = minorRadius * sinV
                    verts[vi++] = cosV * cosU
                    verts[vi++] = cosV * sinU
                    verts[vi++] = sinV
                }
            }
            for (i in 0 until arcSteps) {
                for (j in 0 until minorSegs) {
                    val a = (vBase + i * stride + j).toShort()
                    val b = (vBase + (i + 1) * stride + j).toShort()
                    val c = (vBase + (i + 1) * stride + j + 1).toShort()
                    val d = (vBase + i * stride + j + 1).toShort()
                    indices[ii++] = a; indices[ii++] = b; indices[ii++] = d
                    indices[ii++] = b; indices[ii++] = c; indices[ii++] = d
                }
            }
        }
        return toBuffers(verts, indices)
    }

    private fun buildOrbitalParticlesMesh(count: Int, baseRadius: Float): MeshBuffers {
        val verts = FloatArray(count * 6)
        var vi = 0
        for (i in 0 until count) {
            val theta = i * 2.39996f // golden angle
            val phi = ((i + 0.5f) / count) * PI.toFloat()
            val r = baseRadius * (0.90f + (i % 3) * 0.08f)
            val x = r * sin(phi) * cos(theta)
            val y = r * cos(phi)
            val z = r * sin(phi) * sin(theta)
            verts[vi++] = x; verts[vi++] = y; verts[vi++] = z
            verts[vi++] = x; verts[vi++] = y; verts[vi++] = z
        }
        val vb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vb.put(verts).position(0)
        val ib = ByteBuffer.allocateDirect(2).order(ByteOrder.nativeOrder()).asShortBuffer()
        return MeshBuffers(vb, ib, count)
    }

    private fun buildTorusMesh(
        majorRadius: Float,
        minorRadius: Float,
        majorSegs: Int,
        minorSegs: Int
    ): MeshBuffers {
        val verts = FloatArray((majorSegs + 1) * (minorSegs + 1) * 6)
        var vi = 0
        for (i in 0..majorSegs) {
            val u = (i.toFloat() / majorSegs) * (2f * PI.toFloat())
            val cosU = cos(u)
            val sinU = sin(u)
            for (j in 0..minorSegs) {
                val v = (j.toFloat() / minorSegs) * (2f * PI.toFloat())
                val cosV = cos(v)
                val sinV = sin(v)
                verts[vi++] = (majorRadius + minorRadius * cosV) * cosU
                verts[vi++] = (majorRadius + minorRadius * cosV) * sinU
                verts[vi++] = minorRadius * sinV
                verts[vi++] = cosV * cosU
                verts[vi++] = cosV * sinU
                verts[vi++] = sinV
            }
        }
        val indices = ShortArray(majorSegs * minorSegs * 6)
        var ii = 0
        val stride = minorSegs + 1
        for (i in 0 until majorSegs) {
            for (j in 0 until minorSegs) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                indices[ii++] = a; indices[ii++] = b; indices[ii++] = d
                indices[ii++] = b; indices[ii++] = c; indices[ii++] = d
            }
        }
        return toBuffers(verts, indices)
    }

    private fun buildSphereMesh(radius: Float, stacks: Int, slices: Int): MeshBuffers {
        val verts = FloatArray((stacks + 1) * (slices + 1) * 6)
        var vi = 0
        for (i in 0..stacks) {
            val phi = (i.toFloat() / stacks) * PI.toFloat()
            val sinP = sin(phi)
            val cosP = cos(phi)
            for (j in 0..slices) {
                val theta = (j.toFloat() / slices) * (2f * PI.toFloat())
                val nx = sinP * cos(theta)
                val ny = cosP
                val nz = sinP * sin(theta)
                verts[vi++] = radius * nx
                verts[vi++] = radius * ny
                verts[vi++] = radius * nz
                verts[vi++] = nx
                verts[vi++] = ny
                verts[vi++] = nz
            }
        }
        val indices = ShortArray(stacks * slices * 6)
        var ii = 0
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                indices[ii++] = a; indices[ii++] = b; indices[ii++] = d
                indices[ii++] = b; indices[ii++] = c; indices[ii++] = d
            }
        }
        return toBuffers(verts, indices)
    }

    private fun toBuffers(verts: FloatArray, indices: ShortArray): MeshBuffers {
        val vb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vb.put(verts).position(0)
        val ib = ByteBuffer.allocateDirect(indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        ib.put(indices).position(0)
        return MeshBuffers(vb, ib, indices.size)
    }

    private fun createProgram(vsSource: String, fsSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSource)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
                gl_PointSize = 3.5;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uColor;
            uniform vec3 uDeepColor;
            uniform float uAlpha;
            uniform int uMode;
            uniform float uTime;
            uniform float uRms;
            uniform float uStateBoost;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            void main() {
                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(vec3(0.0, 0.0, 4.6) - vWorldPos);
                vec3 L = normalize(vec3(-0.6, 0.75, 0.9));
                float ndotv = clamp(dot(N, V), 0.0, 1.0);

                if (uMode == 0) {
                    // 3D Orbital Ring: front/rear depth occlusion + luminous edge
                    float facing = smoothstep(-0.25, 0.85, N.z);
                    float diff = max(dot(N, L), 0.0) * 0.65 + 0.35;
                    vec3 col = mix(uDeepColor * 0.70, uColor * 1.15, facing * diff);
                    float alpha = uAlpha * mix(0.28, 1.0, facing);
                    gl_FragColor = vec4(col, alpha);
                } else if (uMode == 2) {
                    // Engineered Metallic Gunmetal Gimbal Segments
                    vec3 R = reflect(-L, N);
                    float diff = max(dot(N, L), 0.0);
                    float spec = pow(max(dot(R, V), 0.0), 56.0);
                    float rim = pow(1.0 - ndotv, 2.2);
                    vec3 gunmetal = vec3(0.14, 0.15, 0.18);
                    vec3 col = gunmetal * (0.35 + 0.85 * diff)
                        + vec3(0.65, 0.68, 0.72) * (0.65 * spec)
                        + uColor * (0.28 * rim * (0.5 + uStateBoost * 0.5));
                    gl_FragColor = vec4(col, uAlpha);
                } else if (uMode == 3) {
                    // Fine controlled micro-particles
                    gl_FragColor = vec4(mix(uColor, vec3(0.95), 0.25), uAlpha);
                } else if (uMode == 5) {
                    // Crisp white 3D cylindrical robotic eye
                    float edge = pow(ndotv, 0.55);
                    vec3 R = reflect(-L, N);
                    float spec = pow(max(dot(R, V), 0.0), 32.0);
                    vec3 eyeCol = mix(vec3(0.84, 0.87, 0.92), vec3(1.0, 1.0, 1.0), edge)
                        + vec3(1.0) * (0.30 * spec);
                    gl_FragColor = vec4(eyeCol, uAlpha);
                } else {
                    // Luminous theme-aware Siri-style fluid gradient sphere (zero hardcoded red)
                    float fresnel = pow(1.0 - ndotv, 2.0);
                    vec3 R = reflect(-L, N);
                    float spec = pow(max(dot(R, V), 0.0), 42.0);
                    float core = pow(ndotv, 1.35);
                    float waveA = 0.5 + 0.5 * sin(vWorldPos.y * 3.8 + uTime * (1.4 + uRms * 2.5) + vWorldPos.x * 2.8);
                    float waveB = 0.5 + 0.5 * cos(vWorldPos.x * 3.2 - uTime * 1.1 + vWorldPos.z * 2.6);
                    float fluid = waveA * 0.55 + waveB * 0.45;
                    vec3 baseCol = uDeepColor * 0.92 + uColor * 0.14;
                    vec3 col = baseCol
                        + uDeepColor * (0.65 * core + 0.45 * fluid)
                        + uColor * ((0.65 + uStateBoost * 0.55) * fluid + (0.72 + uStateBoost * 0.25) * fresnel)
                        + mix(uColor, vec3(1.0), 0.65) * (0.48 * spec);
                    gl_FragColor = vec4(col, uAlpha);
                }
            }
        """
    }
}
