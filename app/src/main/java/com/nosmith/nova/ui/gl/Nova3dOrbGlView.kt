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
 * Live OpenGL ES 2.0 3D Orb for NOVA's power-button / assistant overlay:
 * - Translucent background so the underlying screen stays visible
 * - Face ID-inspired 3D ring formation, multi-axis rotation with directional motion blur,
 *   and convergence into the dimensional 3D glass/crimson sphere on every summon
 * - Stays alive in LISTENING / PROCESSING / SPEAKING / SUCCESS / ERROR driven by real mic RMS
 * - Smoothly collapses/fades out on DISMISS
 */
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember {
        Nova3dAssistantOrbRenderer(
            accentArgb = accentArgb,
            deepArgb = deepArgb,
            reducedMotion = reducedMotion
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
        reducedMotion = reducedMotion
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
    val isAccentWhite: Boolean
)

private class Nova3dAssistantOrbRenderer(
    @Volatile private var accentArgb: Long,
    @Volatile private var deepArgb: Long,
    @Volatile private var reducedMotion: Boolean
) : GLSurfaceView.Renderer {

    @Volatile private var currentOrbState: NovaOrbState = NovaOrbState.SUMMONING
    @Volatile private var targetRms: Float = 0f
    @Volatile private var summonStartMs: Long = SystemClock.elapsedRealtime()
    @Volatile private var dismissStartMs: Long = -1L

    private var smoothRms = 0f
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

    private lateinit var ringMesh: MeshBuffers
    private lateinit var sphereMesh: MeshBuffers

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private val rings = listOf(
        RingSpec(28f, -18f, 10f, 0.25f, 1.0f, 0.15f, 225f, 1f, 1.06f, 1.00f, false),
        RingSpec(-36f, 44f, -22f, 0.90f, 0.35f, -0.25f, 275f, -1f, 0.98f, 0.92f, true),
        RingSpec(68f, -24f, 40f, -0.30f, 0.65f, 0.70f, 195f, 1f, 0.91f, 0.96f, false),
        RingSpec(-62f, -52f, 15f, 0.55f, -0.75f, 0.35f, 295f, -1f, 0.85f, 0.88f, false),
        RingSpec(14f, 76f, -48f, -0.80f, 0.20f, 0.55f, 240f, 1f, 0.79f, 0.94f, false),
        RingSpec(-18f, 12f, 74f, 0.40f, 0.85f, -0.32f, 315f, -1f, 0.73f, 0.90f, true)
    )

    fun triggerSummon() {
        summonStartMs = SystemClock.elapsedRealtime()
        dismissStartMs = -1L
    }

    fun updateState(
        orbState: NovaOrbState,
        rmsLevel: Float,
        accentArgb: Long,
        deepArgb: Long,
        reducedMotion: Boolean
    ) {
        if (orbState == NovaOrbState.DISMISS && currentOrbState != NovaOrbState.DISMISS) {
            dismissStartMs = SystemClock.elapsedRealtime()
        } else if (orbState != NovaOrbState.DISMISS) {
            dismissStartMs = -1L
        }
        this.currentOrbState = orbState
        this.targetRms = rmsLevel.coerceIn(0f, 1f)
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

        ringMesh = buildTorusMesh(majorRadius = 1.0f, minorRadius = 0.019f, majorSegs = 76, minorSegs = 10)
        sphereMesh = buildSphereMesh(radius = 0.72f, stacks = 40, slices = 48)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = if (height > 0) width.toFloat() / height.toFloat() else 1f
        Matrix.perspectiveM(projMatrix, 0, 38f, aspect, 0.5f, 20f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, 0f, 4.7f,
            0f, 0f, 0f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val nowMs = SystemClock.elapsedRealtime()
        val elapsedSec = ((nowMs - summonStartMs) / 1000f).coerceAtLeast(0f)

        val activeTargetRms = if (currentOrbState == NovaOrbState.LISTENING || currentOrbState == NovaOrbState.SPEAKING) {
            targetRms
        } else {
            0f
        }
        smoothRms += (activeTargetRms - smoothRms) * 0.24f

        GLES20.glUseProgram(programId)
        GLES20.glUniform1f(uTimeLoc, elapsedSec)
        GLES20.glUniform1f(uRmsLoc, smoothRms)

        val ar = ((accentArgb shr 16) and 0xFF) / 255f
        val ag = ((accentArgb shr 8) and 0xFF) / 255f
        val ab = (accentArgb and 0xFF) / 255f
        val dr = ((deepArgb shr 16) and 0xFF) / 255f
        val dg = ((deepArgb shr 8) and 0xFF) / 255f
        val db = (deepArgb and 0xFF) / 255f
        GLES20.glUniform3f(uDeepColorLoc, dr, dg, db)

        val dismissP = if (dismissStartMs > 0L) {
            ((nowMs - dismissStartMs) / 200f).coerceIn(0f, 1f)
        } else {
            0f
        }
        val dismissScale = 1f - 0.55f * dismissP
        val dismissAlpha = 1f - dismissP

        if (reducedMotion) {
            val fadeIn = smoothStep(0f, 0.16f, elapsedSec) * dismissAlpha
            drawFinalSphere(ar, ag, ab, fadeIn, dismissScale, elapsedSec, settle = 1f)
            return
        }

        // Responsive assistant summon timeline (~2.45s total, mic already live from 0.00s):
        // 0.00 - 0.22: Ignition point
        // 0.22 - 0.70: 3D Ring formation
        // 0.70 - 1.55: Independent 3D rotation + directional motion blur
        // 1.55 - 2.05: Accelerating convergence + stronger motion blur
        // 2.05 - 2.45: Rings dissolve into 3D glass/crimson sphere -> live listening
        val ignitionAlpha = smoothStep(0.00f, 0.20f, elapsedSec)
        val ringExpand = smoothStep(0.22f, 0.70f, elapsedSec)
        val converge = smoothStep(1.55f, 2.08f, elapsedSec)
        val ringFadeOut = 1f - smoothStep(2.04f, 2.40f, elapsedSec)
        val sphereReveal = smoothStep(1.98f, 2.45f, elapsedSec)

        // 1. Ignition core / Live 3D Sphere
        val baseSphereScale = if (elapsedSec < 1.98f) {
            0.07f * ignitionAlpha * (1f - 0.2f * converge)
        } else {
            0.07f + 0.93f * sphereReveal
        }
        val liveStateScale = when (currentOrbState) {
            NovaOrbState.LISTENING -> 1f + smoothRms * 0.15f
            NovaOrbState.SPEAKING -> 1f + 0.04f * sin(elapsedSec * 5f) + smoothRms * 0.10f
            NovaOrbState.PROCESSING -> 0.95f
            NovaOrbState.SUCCESS -> 1.09f
            else -> 1f + 0.018f * sin(elapsedSec * 2.2f)
        }
        val sphereAlpha = (if (elapsedSec < 1.98f) ignitionAlpha else 1f) * dismissAlpha
        if (sphereAlpha > 0.01f) {
            drawFinalSphere(
                ar, ag, ab,
                alpha = sphereAlpha,
                scale = baseSphereScale * liveStateScale * dismissScale,
                elapsedSec = elapsedSec,
                settle = sphereReveal
            )
        }

        // 2. 3D Rings with real angular-velocity-based directional motion blur (intro only)
        if (elapsedSec >= 0.20f && ringFadeOut > 0.01f && dismissAlpha > 0.01f) {
            val baseRingAlpha = smoothStep(0.20f, 0.45f, elapsedSec) * ringFadeOut * dismissAlpha
            val scaleFactor = (0.08f + 0.92f * ringExpand) * (1f - 0.72f * converge) * dismissScale
            val accelBoost = 1f + 2.5f * converge
            val rotTime = (elapsedSec - 0.22f).coerceAtLeast(0f)

            GLES20.glUniform1i(uModeLoc, 0)

            rings.forEachIndexed { idx, spec ->
                val omega = spec.speedDegPerSec * accelBoost * spec.direction
                val currentAngle = (spec.speedDegPerSec * rotTime + 150f * converge * converge) * spec.direction
                val precess = rotTime * 26f * (if (idx % 2 == 0) 1f else -1f)

                val rr = if (spec.isAccentWhite) 0.96f else ar
                val rg = if (spec.isAccentWhite) 0.96f else ag
                val rb = if (spec.isAccentWhite) 0.98f else ab

                val speedNorm = (abs(omega) / 420f).coerceIn(0f, 1.5f)
                val blurSamples = if (elapsedSec < 0.65f) 2 else (3 + (speedNorm * 4f).toInt()).coerceIn(3, 7)
                val trailStepDeg = omega * 0.011f

                GLES20.glDepthMask(false)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                for (k in blurSamples downTo 1) {
                    val sampleAngle = currentAngle - k * trailStepDeg
                    val decay = 1f - (k.toFloat() / (blurSamples + 1f))
                    val trailAlpha = baseRingAlpha * decay * 0.26f * speedNorm.coerceAtMost(1.2f)
                    if (trailAlpha > 0.01f) {
                        drawRingWithTransform(spec, scaleFactor, precess, sampleAngle, rr, rg, rb, trailAlpha)
                    }
                }

                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glDepthMask(true)
                drawRingWithTransform(spec, scaleFactor, precess, currentAngle, rr, rg, rb, baseRingAlpha)
            }
            GLES20.glDepthMask(true)
        }
    }

    private fun drawFinalSphere(
        ar: Float,
        ag: Float,
        ab: Float,
        alpha: Float,
        scale: Float,
        elapsedSec: Float,
        settle: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        val rotSpeed = if (currentOrbState == NovaOrbState.PROCESSING) 48f else 14f
        Matrix.rotateM(modelMatrix, 0, elapsedSec * rotSpeed * (0.4f + 0.6f * settle), 0f, 1f, 0f)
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
        Matrix.rotateM(modelMatrix, 0, spec.baseTiltX + precessDeg * 0.4f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, spec.baseTiltY + precessDeg * 0.6f, 0f, 1f, 0f)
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
                val x = (majorRadius + minorRadius * cosV) * cosU
                val y = (majorRadius + minorRadius * cosV) * sinU
                val z = minorRadius * sinV
                val nx = cosV * cosU
                val ny = cosV * sinU
                val nz = sinV
                verts[vi++] = x; verts[vi++] = y; verts[vi++] = z
                verts[vi++] = nx; verts[vi++] = ny; verts[vi++] = nz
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
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            void main() {
                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(vec3(0.0, 0.0, 4.7) - vWorldPos);
                vec3 L = normalize(vec3(-0.6, 0.75, 0.9));
                float ndotv = clamp(dot(N, V), 0.0, 1.0);

                if (uMode == 0) {
                    float facing = smoothstep(-0.2, 0.85, N.z);
                    float diff = max(dot(N, L), 0.0) * 0.65 + 0.35;
                    vec3 col = mix(uDeepColor * 0.75, uColor * 1.15, facing * diff);
                    float alpha = uAlpha * mix(0.32, 1.0, facing);
                    gl_FragColor = vec4(col, alpha);
                } else {
                    float fresnel = pow(1.0 - ndotv, 2.6);
                    vec3 R = reflect(-L, N);
                    float spec = pow(max(dot(R, V), 0.0), 42.0);
                    float core = pow(ndotv, 2.0);
                    float ripple = 0.5 + 0.5 * sin(vWorldPos.y * (6.0 + uRms * 5.0) + uTime * (2.4 + uRms * 4.0) + vWorldPos.x * 4.0);
                    vec3 baseCol = vec3(0.015, 0.006, 0.008);
                    vec3 col = baseCol
                        + uDeepColor * (0.48 * core + 0.25 * ripple * (1.0 - fresnel))
                        + uColor * ((0.55 + uRms * 0.55) * pow(core, 2.2) + (0.85 + uRms * 0.25) * fresnel)
                        + vec3(1.0, 0.96, 0.97) * (0.68 * spec);
                    gl_FragColor = vec4(col, uAlpha);
                }
            }
        """
    }
}
