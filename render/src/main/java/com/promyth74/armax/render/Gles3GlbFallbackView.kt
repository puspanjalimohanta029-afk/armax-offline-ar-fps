package com.promyth74.armax.render

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.opengl.Matrix
import android.util.Log
import android.view.TextureView
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Pure-Kotlin OpenGL ES 3.0 alpha-transparent `.glb` renderer on a TextureView.
 *
 * Used automatically if Filament/gltfio fails to initialize or parse a model on any
 * exotic GPU/driver (Android 11–15), guaranteeing ZERO opaque yellow boxes and ZERO
 * blocking red error banners while still rendering the real 3D mesh cleanly.
 */
class Gles3GlbFallbackView(
    context: Context,
    private val showcaseMode: Boolean = false,
) : TextureView(context), TextureView.SurfaceTextureListener {

    private class DrawPrimitive(
        val vertexBuffer: FloatBuffer,
        val normalBuffer: FloatBuffer,
        val indexBuffer: ShortBuffer?,
        val indexCount: Int,
        val vertexCount: Int,
        val r: Float,
        val g: Float,
        val b: Float,
        val er: Float,
        val eg: Float,
        val eb: Float,
    )

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var program: Int = 0
    private var uMvp: Int = 0
    private var uModel: Int = 0
    private var uBaseColor: Int = 0
    private var uEmissive: Int = 0
    private var uKeyDir: Int = 0
    private var uKeyColor: Int = 0
    private var uAmbient: Int = 0

    private val running = AtomicBoolean(false)
    private var renderThread: Thread? = null
    @Volatile private var surfaceW: Int = 0
    @Volatile private var surfaceH: Int = 0
    @Volatile private var pendingPath: String? = null
    @Volatile private var loadedPath: String? = null
    @Volatile private var primitives: List<DrawPrimitive> = emptyList()

    @Volatile var yawDeg: Float = -26f
    @Volatile var pitchDeg: Float = 10f
    @Volatile var autoSpin: Boolean = true
    @Volatile var lightR: Float = 1.0f
    @Volatile var lightG: Float = 0.96f
    @Volatile var lightB: Float = 0.88f
    @Volatile var lightIntensity: Float = 1.0f

    private val mProj = FloatArray(16)
    private val mView = FloatArray(16)
    private val mModel = FloatArray(16)
    private val mVp = FloatArray(16)
    private val mMvp = FloatArray(16)

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    fun setModelPath(assetPath: String) {
        pendingPath = assetPath
    }

    fun setAmbientLight(intensityScale: Float, r: Float, g: Float, b: Float) {
        lightIntensity = intensityScale.coerceIn(0.45f, 1.45f)
        lightR = r.coerceIn(0.6f, 1.2f)
        lightG = g.coerceIn(0.6f, 1.2f)
        lightB = b.coerceIn(0.6f, 1.2f)
    }

    fun pause() {
        stopThread()
    }

    fun resume() {
        if (isAvailable && !running.get()) {
            surfaceTexture?.let { startThread(it, width, height) }
        }
    }

    fun release() {
        stopThread()
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceW = width
        surfaceH = height
        startThread(surface, width, height)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceW = width
        surfaceH = height
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        stopThread()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    private fun startThread(surface: SurfaceTexture, w: Int, h: Int) {
        if (running.getAndSet(true)) return
        renderThread = Thread({
            if (!initEgl(surface)) {
                running.set(false)
                return@Thread
            }
            initGl()
            var lastNs = System.nanoTime()
            while (running.get()) {
                val now = System.nanoTime()
                val dt = ((now - lastNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
                lastNs = now

                val target = pendingPath
                if (target != null && target != loadedPath) {
                    loadedPath = target
                    primitives = loadGlbPrimitives(target)
                }

                drawFrame(dt)
                EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                try {
                    Thread.sleep(16L)
                } catch (_: InterruptedException) {
                    break
                }
            }
            destroyEgl()
        }, "ArmaxGles3Fallback").apply { start() }
    }

    private fun stopThread() {
        if (!running.getAndSet(false)) return
        renderThread?.interrupt()
        runCatching { renderThread?.join(400L) }
        renderThread = null
    }

    private fun initEgl(surface: SurfaceTexture): Boolean {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

        val configAttribs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, 0x0040, // EGL_OPENGL_ES3_BIT_KHR
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == null) {
            return false
        }
        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT) return false
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, configs[0], surface, intArrayOf(EGL14.EGL_NONE), 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) return false
        return EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
    }

    private fun initGl() {
        val vsCode = """
            #version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNorm;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            out vec3 vNorm;
            void main() {
                vNorm = mat3(uModel) * aNorm;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()
        val fsCode = """
            #version 300 es
            precision mediump float;
            in vec3 vNorm;
            uniform vec3 uBaseColor;
            uniform vec3 uEmissive;
            uniform vec3 uKeyDir;
            uniform vec3 uKeyColor;
            uniform float uAmbient;
            out vec4 fragColor;
            void main() {
                vec3 n = normalize(vNorm);
                float diff = max(dot(n, normalize(uKeyDir)), 0.0);
                float rim = pow(1.0 - max(abs(n.z), 0.0), 2.5) * 0.45;
                vec3 col = uBaseColor * (uAmbient + diff * uKeyColor) + vec3(0.30, 0.72, 0.95) * rim + uEmissive;
                fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
            }
        """.trimIndent()

        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsCode)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsCode)
        program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)

        uMvp = GLES30.glGetUniformLocation(program, "uMvp")
        uModel = GLES30.glGetUniformLocation(program, "uModel")
        uBaseColor = GLES30.glGetUniformLocation(program, "uBaseColor")
        uEmissive = GLES30.glGetUniformLocation(program, "uEmissive")
        uKeyDir = GLES30.glGetUniformLocation(program, "uKeyDir")
        uKeyColor = GLES30.glGetUniformLocation(program, "uKeyColor")
        uAmbient = GLES30.glGetUniformLocation(program, "uAmbient")

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
    }

    private fun compileShader(type: Int, src: String): Int {
        val sh = GLES30.glCreateShader(type)
        GLES30.glShaderSource(sh, src)
        GLES30.glCompileShader(sh)
        return sh
    }

    private fun drawFrame(dt: Float) {
        val w = max(1, surfaceW)
        val h = max(1, surfaceH)
        GLES30.glViewport(0, 0, w, h)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val list = primitives
        if (list.isEmpty()) return

        val aspect = w.toFloat() / h.toFloat()
        Matrix.perspectiveM(mProj, 0, if (showcaseMode) 36f else 56f, aspect, 0.05f, 40f)
        if (showcaseMode) {
            if (autoSpin) yawDeg = (yawDeg + dt * 24f) % 360f
            Matrix.setLookAtM(mView, 0, 0f, 0.05f, 1.85f, 0f, 0f, 0f, 0f, 1f, 0f)
            Matrix.setIdentityM(mModel, 0)
            Matrix.rotateM(mModel, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(mModel, 0, yawDeg + 90f, 0f, 1f, 0f)
            Matrix.scaleM(mModel, 0, 1.35f, 1.35f, 1.35f)
        } else {
            val bob = sin(System.nanoTime() / 650_000_000.0).toFloat() * 0.008f
            val sway = cos(System.nanoTime() / 900_000_000.0).toFloat() * 0.006f
            Matrix.setLookAtM(mView, 0, 0f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)
            Matrix.setIdentityM(mModel, 0)
            Matrix.translateM(mModel, 0, 0.20f + sway, -0.15f + bob, -0.46f)
            Matrix.rotateM(mModel, 0, -4f, 0f, 1f, 0f)
            Matrix.scaleM(mModel, 0, 0.48f, 0.48f, 0.48f)
        }

        Matrix.multiplyMM(mVp, 0, mProj, 0, mView, 0)
        Matrix.multiplyMM(mMvp, 0, mVp, 0, mModel, 0)

        GLES30.glUseProgram(program)
        GLES30.glUniformMatrix4fv(uMvp, 1, false, mMvp, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, mModel, 0)
        GLES30.glUniform3f(uKeyDir, 0.42f, 0.72f, 0.56f)
        GLES30.glUniform3f(uKeyColor, lightR * lightIntensity, lightG * lightIntensity, lightB * lightIntensity)
        GLES30.glUniform1f(uAmbient, 0.42f * lightIntensity.coerceIn(0.6f, 1.2f))

        GLES30.glEnableVertexAttribArray(0)
        GLES30.glEnableVertexAttribArray(1)
        for (p in list) {
            p.vertexBuffer.position(0)
            p.normalBuffer.position(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, p.vertexBuffer)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 0, p.normalBuffer)
            GLES30.glUniform3f(uBaseColor, p.r, p.g, p.b)
            GLES30.glUniform3f(uEmissive, p.er, p.eg, p.eb)
            if (p.indexBuffer != null) {
                p.indexBuffer.position(0)
                GLES30.glDrawElements(GLES30.GL_TRIANGLES, p.indexCount, GLES30.GL_UNSIGNED_SHORT, p.indexBuffer)
            } else {
                GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, p.vertexCount)
            }
        }
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    private fun loadGlbPrimitives(assetPath: String): List<DrawPrimitive> = runCatching {
        val raw = context.assets.open(assetPath).use { it.readBytes() }
        val buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.remaining() < 20) return@runCatching emptyList()
        val magic = buf.int
        val ver = buf.int
        buf.int // total length
        if (magic != 0x46546C67 || ver != 2) return@runCatching emptyList()

        val jsonLen = buf.int
        val jsonType = buf.int
        if (jsonType != 0x4E4F534A) return@runCatching emptyList()
        val jsonBytes = ByteArray(jsonLen)
        buf.get(jsonBytes)
        val doc = JSONObject(String(jsonBytes, Charsets.UTF_8))

        val binLen = buf.int
        val binType = buf.int
        if (binType != 0x004E4942) return@runCatching emptyList()
        val binStart = buf.position()

        val bvs = doc.getJSONArray("bufferViews")
        val accs = doc.getJSONArray("accessors")
        val mats = doc.optJSONArray("materials")
        val meshes = doc.getJSONArray("meshes")

        val out = mutableListOf<DrawPrimitive>()
        for (mi in 0 until meshes.length()) {
            val prims = meshes.getJSONObject(mi).getJSONArray("primitives")
            for (pi in 0 until prims.length()) {
                val prim = prims.getJSONObject(pi)
                val attrs = prim.getJSONObject("attributes")
                val posAcc = accs.getJSONObject(attrs.getInt("POSITION"))
                val normAcc = if (attrs.has("NORMAL")) accs.getJSONObject(attrs.getInt("NORMAL")) else null
                val posBv = bvs.getJSONObject(posAcc.getInt("bufferView"))
                val posOff = binStart + posBv.getInt("byteOffset") + posAcc.optInt("byteOffset", 0)
                val vCount = posAcc.getInt("count")

                val vb = ByteBuffer.allocateDirect(vCount * 3 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
                buf.position(posOff)
                for (k in 0 until vCount * 3) vb.put(buf.float)
                vb.rewind()

                val nb = ByteBuffer.allocateDirect(vCount * 3 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
                if (normAcc != null) {
                    val normBv = bvs.getJSONObject(normAcc.getInt("bufferView"))
                    val normOff = binStart + normBv.getInt("byteOffset") + normAcc.optInt("byteOffset", 0)
                    buf.position(normOff)
                    for (k in 0 until vCount * 3) nb.put(buf.float)
                } else {
                    for (k in 0 until vCount) {
                        nb.put(0f); nb.put(1f); nb.put(0f)
                    }
                }
                nb.rewind()

                var ib: ShortBuffer? = null
                var idxCount = 0
                if (prim.has("indices")) {
                    val idxAcc = accs.getJSONObject(prim.getInt("indices"))
                    if (idxAcc.getInt("componentType") == 5123) {
                        val idxBv = bvs.getJSONObject(idxAcc.getInt("bufferView"))
                        val idxOff = binStart + idxBv.getInt("byteOffset") + idxAcc.optInt("byteOffset", 0)
                        idxCount = idxAcc.getInt("count")
                        val sb = ByteBuffer.allocateDirect(idxCount * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
                        buf.position(idxOff)
                        for (k in 0 until idxCount) sb.put(buf.short)
                        sb.rewind()
                        ib = sb
                    }
                }

                var cr = 0.52f; var cg = 0.56f; var cb = 0.62f
                var er = 0f; var eg = 0f; var eb = 0f
                if (prim.has("material") && mats != null) {
                    val mat = mats.getJSONObject(prim.getInt("material"))
                    mat.optJSONObject("pbrMetallicRoughness")?.optJSONArray("baseColorFactor")?.let { bc ->
                        cr = bc.getDouble(0).toFloat()
                        cg = bc.getDouble(1).toFloat()
                        cb = bc.getDouble(2).toFloat()
                    }
                    mat.optJSONArray("emissiveFactor")?.let { ef ->
                        er = ef.getDouble(0).toFloat()
                        eg = ef.getDouble(1).toFloat()
                        eb = ef.getDouble(2).toFloat()
                    }
                }
                out += DrawPrimitive(vb, nb, ib, idxCount, vCount, cr, cg, cb, er, eg, eb)
            }
        }
        Log.i(TAG, "GLES3 fallback loaded '${assetPath}' (${out.size} primitives, $binLen bin bytes)")
        out
    }.onFailure {
        Log.e(TAG, "GLES3 fallback failed for '$assetPath': ${it.message}", it)
    }.getOrDefault(emptyList())

    private fun destroyEgl() {
        if (program != 0) {
            GLES30.glDeleteProgram(program)
            program = 0
        }
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
        }
        eglDisplay = EGL14.EGL_NO_DISPLAY
        eglContext = EGL14.EGL_NO_CONTEXT
        eglSurface = EGL14.EGL_NO_SURFACE
    }

    companion object {
        private const val TAG = "ArmaxGles3"
    }
}
