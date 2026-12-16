package com.smarttools.calendar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLUtils
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.time.LocalDateTime
import java.time.ZoneId
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * Native OpenGL ES mechanical-clock preview.
 * Geometry is built from actual 3D triangles (raised dial, beveled rings,
 * gear teeth and tapered hands); this is independent of the 2D wallpaper renderer.
 */
@Composable
internal fun MechanicalClock3DPreview(
    spec: ClockModelSpec,
    modifier: Modifier = Modifier,
    mode: String = "ANALOG",
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    AndroidView(
        modifier = modifier,
        factory = { context ->
            Clock3DGlSurface(context).apply {
                clockModel = spec
                clockMode = mode
                bindLifecycle(lifecycleOwner)
            }
        },
        update = {
            it.clockModel = spec
            it.clockMode = mode
            it.bindLifecycle(lifecycleOwner)
        }
    )
}

private class Clock3DGlSurface(context: Context) : GLSurfaceView(context) {
    @Volatile var clockModel: ClockModelSpec = ClockModelCatalog.models.first()
    @Volatile var clockMode: String = "ANALOG"
        set(value) { field = if (value == "DIGITAL") "DIGITAL" else "ANALOG"; clockRenderer.clockMode = field }
    private val clockRenderer = Clock3DRenderer { clockModel }
    private var attachedLifecycleOwner: LifecycleOwner? = null
    private var isGlResumed = false

    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_RESUME -> resumeGlSafely()
            Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> pauseGlSafely()
            else -> Unit
        }
    }

    init {
        setEGLContextClientVersion(2)
        setRenderer(clockRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }

    fun bindLifecycle(owner: LifecycleOwner) {
        if (attachedLifecycleOwner === owner) return
        attachedLifecycleOwner?.lifecycle?.removeObserver(lifecycleObserver)
        attachedLifecycleOwner = owner
        owner.lifecycle.addObserver(lifecycleObserver)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            resumeGlSafely()
        } else {
            pauseGlSafely()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attachedLifecycleOwner?.let { owner ->
            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                resumeGlSafely()
            } else {
                pauseGlSafely()
            }
        }
    }

    override fun onDetachedFromWindow() {
        attachedLifecycleOwner?.lifecycle?.removeObserver(lifecycleObserver)
        attachedLifecycleOwner = null
        pauseGlSafely()
        super.onDetachedFromWindow()
    }

    private fun resumeGlSafely() {
        if (!isGlResumed && isAttachedToWindow) {
            isGlResumed = true
            onResume()
        }
    }

    private fun pauseGlSafely() {
        if (isGlResumed) {
            isGlResumed = false
            onPause()
        }
    }
}

internal class Clock3DRenderer(private val modelProvider: () -> ClockModelSpec) : GLSurfaceView.Renderer {
    /** Display mode is shared by the interactive preview and native live wallpaper. */
    @Volatile var clockMode: String = "ANALOG"
    /** Set by the offline MP4 exporter; null keeps the live preview on device time. */
    @Volatile var exportTime: LocalDateTime? = null
    @Volatile var timeZoneId: String? = null
    @Volatile var preserveColorBuffer: Boolean = false
    @Volatile var exportScale: Float = 1f
    @Volatile var exportOffsetX: Float = 0f
    @Volatile var exportOffsetY: Float = 0f
    @Volatile var backgroundPhotoZoom: Float = 1f
    @Volatile var backgroundPhotoPanX: Float = 0f
    @Volatile var backgroundPhotoPanY: Float = 0f
    private data class Mesh(val buffer: FloatBuffer, val count: Int, val mode: Int = GLES20.GL_TRIANGLES)
    private val meshes = mutableMapOf<String, Mesh>()
    private var program = 0
    private var photoTextureProgram = 0
    private var photoTextureId = 0
    private var photoPositionHandle = -1
    private var photoTexCoordHandle = -1
    private var photoSamplerHandle = -1
    private var photoMvpHandle = -1
    private val photoVerticesBuffer: FloatBuffer = ByteBuffer.allocateDirect(16 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var digitalTextTextureId = 0
    private var digitalTextTextureInitialized = false
    private var digitalTextProgram = 0
    private var digitalTextMvpHandle = 0
    private var digitalTextBuffer: FloatBuffer? = null
    // Keep only image dimensions after upload; the decoded bitmap can be released.
    private var photoWidth = 0
    private var photoHeight = 0
    private var surfaceWidth = 1
    private var surfaceHeight = 1
    private var position = 0
    private var color = 0
    private var mvpHandle = 0
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val vp = FloatArray(16)
    private val mvp = FloatArray(16)
    private val accent = floatArrayOf(0.95f, 0.66f, 0.25f, 1f)
    private var lastStyle = ""
    private var lastDigitalSecond = -1L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // GL object names belong to their EGL context; recreate textures after context loss.
        photoTextureId = 0
        digitalTextTextureId = 0
        digitalTextTextureInitialized = false
        GLES20.glClearColor(0.025f, 0.035f, 0.055f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val vertex = """
            uniform mat4 uMvp;
            attribute vec3 aPosition;
            attribute vec4 aColor;
            varying vec4 vColor;
            varying float vLight;
            varying float vSpecular;
            varying float vEdge;
            void main(){
                gl_Position=uMvp*vec4(aPosition,1.0);
                vColor=aColor;
                // Two directional lights create a richer machined-metal response.
                vec3 fauxNormal=normalize(vec3(aPosition.xy*0.42,0.90));
                vec3 keyLight=normalize(vec3(-0.48,0.62,0.86));
                vec3 fillLight=normalize(vec3(0.58,-0.32,0.74));
                vec3 viewDir=vec3(0.0,0.0,1.0);
                vec3 halfVector=normalize(keyLight+viewDir);
                float diffuse=max(dot(fauxNormal,keyLight),0.0);
                float fill=max(dot(fauxNormal,fillLight),0.0);
                vLight=0.56+0.32*diffuse+0.12*fill;
                vSpecular=0.24*pow(max(dot(fauxNormal,halfVector),0.0),22.0);
                float radius=clamp(length(aPosition.xy),0.0,1.0);
                vEdge=0.065*pow(radius,14.0);
            }
        """.trimIndent()
        val fragment = """
            precision mediump float;
            varying vec4 vColor;
            varying float vLight;
            varying float vSpecular;
            varying float vEdge;
            void main(){
                vec3 warmSpecular=vec3(1.0,0.86,0.66)*vSpecular;
                vec3 edgeReflection=vec3(1.0,0.78,0.48)*vEdge;
                vec3 litColor=vColor.rgb*vLight+warmSpecular+edgeReflection;
                gl_FragColor=vec4(min(litColor,vec3(1.0)),vColor.a);
            }
        """.trimIndent()
        val vs = shader(GLES20.GL_VERTEX_SHADER, vertex)
        val fs = shader(GLES20.GL_FRAGMENT_SHADER, fragment)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs); GLES20.glAttachShader(it, fs); GLES20.glLinkProgram(it)
        }
        val photoVertex = """
            uniform mat4 uMvp;
            attribute vec2 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            varying vec2 vDialCoord;
            void main() {
                vDialCoord = aPosition;
                gl_Position = uMvp * vec4(aPosition * 0.615, 0.091, 1.0);
                vTexCoord = aTexCoord;
            }
        """.trimIndent()
        val photoFragment = """
            precision mediump float;
            uniform sampler2D uTexture;
            varying vec2 vTexCoord;
            varying vec2 vDialCoord;
            void main() {
                // Clip the gallery image to the circular inner watch dial.
                if (dot(vDialCoord, vDialCoord) > 1.0) discard;
                gl_FragColor = texture2D(uTexture, vTexCoord);
            }
        """.trimIndent()
        val photoVs = shader(GLES20.GL_VERTEX_SHADER, photoVertex)
        val photoFs = shader(GLES20.GL_FRAGMENT_SHADER, photoFragment)
        photoTextureProgram = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, photoVs)
            GLES20.glAttachShader(it, photoFs)
            GLES20.glLinkProgram(it)
        }
        photoPositionHandle = GLES20.glGetAttribLocation(photoTextureProgram, "aPosition")
        photoTexCoordHandle = GLES20.glGetAttribLocation(photoTextureProgram, "aTexCoord")
        photoSamplerHandle = GLES20.glGetUniformLocation(photoTextureProgram, "uTexture")
        photoMvpHandle = GLES20.glGetUniformLocation(photoTextureProgram, "uMvp")
        val textVertex = """
            uniform mat4 uMvp;
            attribute vec3 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() { gl_Position = uMvp * vec4(aPosition, 1.0); vTexCoord = aTexCoord; }
        """.trimIndent()
        val textFragment = """
            precision mediump float;
            uniform sampler2D uTexture;
            varying vec2 vTexCoord;
            void main() { gl_FragColor = texture2D(uTexture, vTexCoord); }
        """.trimIndent()
        val textVs = shader(GLES20.GL_VERTEX_SHADER, textVertex)
        val textFs = shader(GLES20.GL_FRAGMENT_SHADER, textFragment)
        digitalTextProgram = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, textVs)
            GLES20.glAttachShader(it, textFs)
            GLES20.glLinkProgram(it)
        }
        digitalTextMvpHandle = GLES20.glGetUniformLocation(digitalTextProgram, "uMvp")
        val textVertices = floatArrayOf(
            -.37f, -.46f, .205f, 0f, 1f,
             .37f, -.46f, .205f, 1f, 1f,
            -.37f, -.30f, .205f, 0f, 0f,
             .37f, -.30f, .205f, 1f, 0f
        )
        digitalTextBuffer = ByteBuffer.allocateDirect(textVertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(textVertices); position(0) }
        position = GLES20.glGetAttribLocation(program, "aPosition")
        color = GLES20.glGetAttribLocation(program, "aColor")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        buildMeshes(modelProvider())
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projection, 0, 35f, aspect, 1f, 20f)
        Matrix.setLookAtM(view, 0, 0f, 0f, 7.2f, 0f, 0f, 0f, 0f, 1f, 0f)
    }

    /** Upload the selected photo while the wallpaper EGL context is current. */
    fun setBackgroundPhoto(bitmap: Bitmap?) {
        if (photoTextureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(photoTextureId), 0)
            photoTextureId = 0
        }
        photoWidth = 0
        photoHeight = 0
        if (bitmap == null || bitmap.isRecycled) return

        photoWidth = bitmap.width
        photoHeight = bitmap.height
        try {
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            photoTextureId = ids[0]
            check(photoTextureId != 0) { "Unable to allocate wallpaper photo texture" }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, photoTextureId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        } catch (error: Throwable) {
            photoWidth = 0
            photoHeight = 0
            if (photoTextureId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(photoTextureId), 0)
                photoTextureId = 0
            }
            throw error
        } finally {
            // The GPU texture now owns the pixels needed for drawing; release the CPU copy.
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private fun drawDialPhoto() {
        if (photoTextureId == 0 || photoWidth <= 0 || photoHeight <= 0) return
        // The dial is circular, so crop the selected photo to a square before mapping it.
        val imageAspect = photoWidth.toFloat() / photoHeight.coerceAtLeast(1)
        var u0 = 0f
        var u1 = 1f
        var vTop = 0f
        var vBottom = 1f
        if (imageAspect > 1f) {
            val visible = (1f / imageAspect).coerceIn(0f, 1f)
            u0 = (1f - visible) / 2f
            u1 = 1f - u0
        } else {
            val visible = imageAspect.coerceIn(0f, 1f)
            vTop = (1f - visible) / 2f
            vBottom = 1f - vTop
        }
        val baseU0 = u0
        val baseU1 = u1
        val baseVTop = vTop
        val baseVBottom = vBottom
        val zoom = backgroundPhotoZoom.coerceIn(1f, 4f)
        val halfU = (baseU1 - baseU0) / (2f * zoom)
        val halfV = (baseVBottom - baseVTop) / (2f * zoom)
        val centerU = ((baseU0 + baseU1) * 0.5f - backgroundPhotoPanX.coerceIn(-1.5f, 1.5f) * (baseU1 - baseU0) * 0.5f)
            .coerceIn(baseU0 + halfU, baseU1 - halfU)
        val centerV = ((baseVTop + baseVBottom) * 0.5f - backgroundPhotoPanY.coerceIn(-1.5f, 1.5f) * (baseVBottom - baseVTop) * 0.5f)
            .coerceIn(baseVTop + halfV, baseVBottom - halfV)
        u0 = centerU - halfU
        u1 = centerU + halfU
        vTop = centerV - halfV
        vBottom = centerV + halfV
        photoVerticesBuffer.clear()
        photoVerticesBuffer.put(-1f).put(-1f).put(u0).put(vBottom)
        photoVerticesBuffer.put(1f).put(-1f).put(u1).put(vBottom)
        photoVerticesBuffer.put(-1f).put(1f).put(u0).put(vTop)
        photoVerticesBuffer.put(1f).put(1f).put(u1).put(vTop)
        photoVerticesBuffer.position(0)

        // Match the watch's exact position, scale and tilt; the photo stays inside its dial.
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, exportOffsetX, exportOffsetY, 0f)
        Matrix.scaleM(model, 0, exportScale, exportScale, exportScale)
        Matrix.rotateM(model, 0, -13f, 1f, 0f, 0f)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)

        GLES20.glUseProgram(photoTextureProgram)
        GLES20.glUniformMatrix4fv(photoMvpHandle, 1, false, mvp, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, photoTextureId)
        GLES20.glUniform1i(photoSamplerHandle, 0)
        GLES20.glEnableVertexAttribArray(photoPositionHandle)
        GLES20.glEnableVertexAttribArray(photoTexCoordHandle)
        photoVerticesBuffer.position(0)
        GLES20.glVertexAttribPointer(photoPositionHandle, 2, GLES20.GL_FLOAT, false, 16, photoVerticesBuffer)
        photoVerticesBuffer.position(2)
        GLES20.glVertexAttribPointer(photoTexCoordHandle, 2, GLES20.GL_FLOAT, false, 16, photoVerticesBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(photoPositionHandle)
        GLES20.glDisableVertexAttribArray(photoTexCoordHandle)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glUseProgram(program)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (preserveColorBuffer) GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        else GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val spec = modelProvider()
        val style = spec.paletteKey
        val palette = when {
            style.contains("JADE", true) || style.contains("EMERALD", true) -> floatArrayOf(.24f,.78f,.52f,1f)
            style.contains("SAPPHIRE", true) || style.contains("ICE", true) -> floatArrayOf(.35f,.68f,.98f,1f)
            style.contains("CRIMSON", true) || style.contains("RUBY", true) -> floatArrayOf(.94f,.25f,.34f,1f)
            style.contains("SILVER", true) || style.contains("PLATINUM", true) -> floatArrayOf(.72f,.82f,.91f,1f)
            style.contains("COPPER", true) -> floatArrayOf(.83f,.43f,.22f,1f)
            style.contains("VIOLET", true) -> floatArrayOf(.62f,.40f,.92f,1f)
            else -> floatArrayOf(.96f,.68f,.28f,1f)
        }
        if (spec.id != lastStyle) {
            System.arraycopy(palette, 0, accent, 0, 4)
            buildMeshes(spec)
            lastStyle = spec.id
        }
        Matrix.multiplyMM(vp, 0, projection, 0, view, 0)
        GLES20.glUseProgram(program)
        draw("shadow", 0f, 0f, 0f, 0f, 1f)
        draw("body", 0f, 0f, 0f, 0f, 1f)
        draw("caseSide", 0f, 0f, 0f, 0f, 1f)
        draw("bezelOuter", 0f, 0f, 0f, 0f, 1f)
        draw("bezelHighlight", 0f, 0f, 0f, 0f, 1f)
        draw("caseScrews", 0f, 0f, 0f, 0f, 1f)
        draw("caseScrewSlots", 0f, 0f, 0f, 0f, 1f)
        val frameTime = exportTime
        val zone = runCatching { ZoneId.of(timeZoneId ?: ZoneId.systemDefault().id) }
            .getOrDefault(ZoneId.systemDefault())
        val now = frameTime?.atZone(zone)?.toInstant()?.toEpochMilli() ?: System.currentTimeMillis()
        val elapsed = now / 1000f
        val motion = spec.motionProfile.coerceIn(0, 22) + 1
        val crown = crownPosition(spec)
        draw("modelCrown", elapsed * (if (spec.layoutCode % 2 == 0) 2.4f else -2.4f), crown.first, crown.second, .16f, 1f)
        draw("modelCrownHub", 0f, crown.first, crown.second, .18f, 1f)
        draw("outer", sin(elapsed * 0.025f) * 0.8f, 0f, 0f, 0f, 1f)
        draw("inner", -sin(elapsed * 0.035f) * 1.1f, 0f, 0f, 0f, 1f)
        draw("innerBevel", 0f, 0f, 0f, 0f, 1f)
        draw("gear", elapsed * (if (spec.layoutCode % 2 == 0) 7f else -7f), 0f, 0f, 0f, 1f)
        for (i in 0 until spec.ringCount.coerceIn(2, 6)) {
            val direction = if ((i + spec.layoutCode) % 2 == 0) 1f else -1f
            draw("catalogRing$i", elapsed * direction * (0.35f + i * 0.12f), 0f, 0f, 0f, 1f)
        }
        for (i in 0 until spec.orbitCount.coerceIn(1, 7)) {
            val direction = if ((i + motion) % 2 == 0) 1f else -1f
            val baseAngle = i * 360f / spec.orbitCount.coerceAtLeast(1)
            draw("orbit$i", baseAngle + spec.motionProfile * 3f + elapsed * direction * (0.6f + motion * 0.025f), 0f, 0f, 0f, 1f)
        }
        draw("innerDial", 0f, 0f, 0f, 0f, 1f)
        // Draw the gallery photo only inside the circular dial, beneath all dial details.
        drawDialPhoto()
        draw("dialEngraving", 0f, 0f, 0f, 0f, 1f)
        // Raised, individually seeded labyrinth walls make every catalogue model
        // visibly different beyond its outer case and decorative gear arrangement.
        draw("mazeLabyrinth", 0f, 0f, 0f, 0f, 1f)
        // Each design gets a family-specific gear arrangement and a model-specific
        // tooth train. Adjacent gears counter-rotate with ratios derived from tooth counts.
        val gearPositions = gearTrainPositions(spec)
        var gearSpeed = 9f
        var previousTeeth = gearTrainTeeth(spec, 0)
        for (i in gearPositions.indices) {
            val (gx, gy) = gearPositions[i]
            val teeth = gearTrainTeeth(spec, i)
            if (i > 0) gearSpeed = -gearSpeed * previousTeeth / teeth.toFloat()
            draw("modelTrainGear$i", elapsed * gearSpeed, gx, gy, .19f, 1f)
            draw("modelTrainHub$i", 0f, gx, gy, .205f, 1f)
            previousTeeth = teeth
        }
        // Fine guilloche engraving rotates slowly as a decorative mechanical dial detail.
        draw("guilloche", elapsed * (if (spec.layoutCode % 2 == 0) 0.18f else -0.18f), 0f, 0f, 0f, 1f)
        // Every catalogue entry receives its own family-specific 3D dial architecture.
        draw("modelSignature", 0f, 0f, 0f, 0f, 1f)
        val calendar = frameTime ?: LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), zone)
        if (clockMode == "DIGITAL") {
            // Digital mode uses the recessed HH:MM:SS display without analog hands or hour markers.
            val digitalSecond = calendar.toLocalDate().toEpochDay() * 86400L +
                calendar.hour * 3600L + calendar.minute * 60L + calendar.second
            if (digitalSecond != lastDigitalSecond) {
                updateDigitalTextTexture(calendar)
                lastDigitalSecond = digitalSecond
            }
            draw("digitalPanel", 0f, 0f, 0f, 0f, 1f)
            drawDigitalText()
        } else {
            // Analog mode shows the graduated dial and three continuously advancing hands.
            draw("markers", 0f, 0f, 0f, 0f, 1f)
            draw("gemMarkers", 0f, 0f, 0f, 0f, 1f)
            val sec = calendar.second + calendar.nano / 1_000_000_000f
            val minute = calendar.minute + sec / 60f
            val hour = calendar.hour % 12 + minute / 60f
            draw("hourHand", -hour * 30f, 0f, 0f, 0f, 1f)
            draw("minuteHand", -minute * 6f, 0f, 0f, 0f, 1f)
            draw("secondHand", -sec * 6f, 0f, 0f, 0f, 1f)
            draw("hub", 0f, 0f, 0f, 0f, 1f)
        }
    }

    private fun draw(name: String, rotation: Float, x: Float, y: Float, z: Float, scale: Float) {
        val mesh = meshes[name] ?: return
        Matrix.setIdentityM(model, 0)
        // Apply the saved wallpaper placement in both live wallpaper and export modes.
        Matrix.translateM(model, 0, exportOffsetX, exportOffsetY, 0f)
        Matrix.scaleM(model, 0, exportScale, exportScale, exportScale)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.rotateM(model, 0, -13f, 1f, 0f, 0f)
        Matrix.rotateM(model, 0, rotation, 0f, 0f, 1f)
        Matrix.scaleM(model, 0, scale, scale, scale)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glEnableVertexAttribArray(color)
        mesh.buffer.position(0)
        GLES20.glVertexAttribPointer(position, 3, GLES20.GL_FLOAT, false, 28, mesh.buffer)
        mesh.buffer.position(3)
        GLES20.glVertexAttribPointer(color, 4, GLES20.GL_FLOAT, false, 28, mesh.buffer)
        GLES20.glDrawArrays(mesh.mode, 0, mesh.count)
        GLES20.glDisableVertexAttribArray(position)
        GLES20.glDisableVertexAttribArray(color)
    }

    private fun buildMeshes(spec: ClockModelSpec) {
        meshes.clear()
        // Five visibly different case silhouettes: scale crest, lotus, predator,
        // gear-tooth and stellar profiles. Every catalogue index alters the profile.
        meshes["shadow"] = modelCaseDisc(spec, .99f, -.28f, floatArrayOf(.005f,.008f,.014f,1f))
        meshes["body"] = modelCaseDisc(spec, .94f, -.16f, floatArrayOf(.12f,.14f,.18f,1f))
        meshes["caseSide"] = modelCaseRing(spec, .985f, .925f, -.075f, floatArrayOf(.20f,.22f,.27f,1f))
        meshes["bezelOuter"] = modelCaseRing(spec, .965f, .925f, -.005f, floatArrayOf(.48f,.34f,.19f,1f))
        meshes["bezelHighlight"] = modelCaseRing(spec, .957f, .941f, .012f, floatArrayOf(.98f,.78f,.43f,1f))
        val screwMeshes = bezelScrews(spec.layoutCode)
        meshes["caseScrews"] = screwMeshes.first
        meshes["caseScrewSlots"] = screwMeshes.second
        val crownTeeth = 12 + (spec.layoutCode * 5 % 9)
        meshes["modelCrown"] = gearRing(.060f, .039f, .16f, crownTeeth)
        meshes["modelCrownHub"] = disc(.021f, .18f, floatArrayOf(.91f,.68f,.34f,1f))
        meshes["outer"] = ring(.91f, .82f, -.04f, accent)
        meshes["inner"] = ring(.78f, .73f, .015f, floatArrayOf(.58f,.39f,.17f,1f))
        meshes["innerBevel"] = ring(.738f, .718f, .052f, floatArrayOf(.91f,.75f,.48f,1f))
        meshes["gear"] = gearRing(.70f, .63f, .075f, spec.gearCount.coerceIn(6, 24))
        // Build the exact gear count, placement and tooth pattern for this model.
        val trainGold = floatArrayOf(.88f,.61f,.27f,1f)
        val trainDark = floatArrayOf(.25f,.16f,.075f,1f)
        val trainPositions = gearTrainPositions(spec)
        for (i in trainPositions.indices) {
            val teeth = gearTrainTeeth(spec, i)
            meshes["modelTrainGear$i"] = gearRing(.078f, .050f, .19f, teeth)
            meshes["modelTrainHub$i"] = disc(.023f, .205f, if (i % 2 == 0) trainGold else trainDark)
        }
        val extraRings = spec.ringCount.coerceIn(2, 6)
        for (i in 0 until extraRings) {
            val outerRadius = .88f - i * .105f
            val innerRadius = outerRadius - (.018f + (spec.layoutCode % 4) * .003f)
            val tint = if ((i + spec.layoutCode) % 2 == 0) accent else floatArrayOf(.58f,.39f,.17f,1f)
            meshes["catalogRing$i"] = ring(outerRadius, innerRadius, .025f + i * .012f, tint)
        }
        val orbitCount = spec.orbitCount.coerceIn(1, 7)
        for (i in 0 until orbitCount) {
            val radius = .47f - i * .045f
            val width = .009f + ((spec.mazeTopology + i) % 4) * .003f
            meshes["orbit$i"] = ring(radius, radius - width, .035f + i * .009f, if (i % 2 == 0) accent else floatArrayOf(.72f,.78f,.88f,1f))
        }
        meshes["innerDial"] = disc(.615f, .088f, floatArrayOf(.055f,.068f,.085f,1f))
        meshes["dialEngraving"] = dialEngraving(spec.layoutCode)
        meshes["mazeLabyrinth"] = mazeLabyrinth(spec)
        meshes["digitalPanel"] = digitalPanel()
        lastDigitalSecond = -1L
        meshes["guilloche"] = guillocheEngraving(spec.mazeTopology, spec.layoutCode)
        meshes["modelSignature"] = modelSignature(spec)
        meshes["markers"] = markers(spec.layoutCode, spec.mazeTopology)
        meshes["gemMarkers"] = gemMarkers(spec.layoutCode, spec.mazeTopology)
        meshes["hourHand"] = hand(.48f, .052f, .12f, .14f, floatArrayOf(.98f,.84f,.58f,1f))
        meshes["minuteHand"] = hand(.66f, .027f, .10f, .18f, floatArrayOf(.93f,.91f,.82f,1f))
        meshes["secondHand"] = hand(.73f, .010f, .06f, .22f, floatArrayOf(1f,.25f,.20f,1f))
        meshes["hub"] = disc(.075f, .25f, accent)
    }


    /** Hindi number names for 0–59, used by the spoken-style text clock. */
    private fun hindiNumber(value: Int): String {
        val names = arrayOf(
            "शून्य", "एक", "दो", "तीन", "चार", "पाँच", "छह", "सात", "आठ", "नौ",
            "दस", "ग्यारह", "बारह", "तेरह", "चौदह", "पंद्रह", "सोलह", "सत्रह", "अठारह", "उन्नीस",
            "बीस", "इक्कीस", "बाईस", "तेईस", "चौबीस", "पच्चीस", "छब्बीस", "सत्ताईस", "अट्ठाईस", "उनतीस",
            "तीस", "इकतीस", "बत्तीस", "तैंतीस", "चौंतीस", "पैंतीस", "छत्तीस", "सैंतीस", "अड़तीस", "उनतालीस",
            "चालीस", "इकतालीस", "बयालीस", "तैंतालीस", "चवालीस", "पैंतालीस", "छियालीस", "सैंतालीस", "अड़तालीस", "उनचास",
            "पचास", "इक्यावन", "बावन", "तिरपन", "चौवन", "पचपन", "छप्पन", "सत्तावन", "अट्ठावन", "उनसठ"
        )
        return names.getOrElse(value) { value.toString() }
    }

    /** Recessed HH:MM:SS seven-segment readout, refreshed once per second. */
    private fun digitalPanel(): Mesh {
        val v = ArrayList<Float>()
        val panel = floatArrayOf(.012f,.022f,.030f,1f)
        val edge = floatArrayOf(.72f,.48f,.20f,1f)
        fun rect(cx: Float, cy: Float, w: Float, h: Float, z: Float, color: FloatArray) {
            val l = cx - w / 2f; val r = cx + w / 2f
            val b = cy - h / 2f; val t = cy + h / 2f
            vertex(v,l,b,z,color); vertex(v,r,b,z,color); vertex(v,r,t,z,color)
            vertex(v,l,b,z,color); vertex(v,r,t,z,color); vertex(v,l,t,z,color)
        }
        rect(0f, -.38f, .795f, .190f, .188f, edge)
        rect(0f, -.38f, .783f, .178f, .195f, panel)
        return mesh(v)
    }

    /** Render numeric time plus a readable Hindi hours/minutes/seconds line on the same dial. */
    private fun updateDigitalTextTexture(time: LocalDateTime) {
        val bitmap = Bitmap.createBitmap(1024, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val numericPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(255, 184, 76)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textSize = 142f
            setShadowLayer(5f, 0f, 0f, android.graphics.Color.rgb(180, 100, 24))
        }
        val wordsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(255, 222, 170)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textSize = 31f
        }
        val numeric = "%02d:%02d:%02d".format(java.util.Locale.US, time.hour, time.minute, time.second)
        val hourUnit = if (time.hour == 1) "घंटा" else "घंटे"
        val words = "${hindiNumber(time.hour)} $hourUnit  •  ${hindiNumber(time.minute)} मिनट  •  ${hindiNumber(time.second)} सेकंड"
        // Fit the complete Hindi line inside the texture so long number names do not clip.
        val maxWordsWidth = 960f
        val measuredWordsWidth = wordsPaint.measureText(words)
        if (measuredWordsWidth > maxWordsWidth) {
            wordsPaint.textSize = (wordsPaint.textSize * maxWordsWidth / measuredWordsWidth).coerceAtLeast(20f)
        }
        canvas.drawText(numeric, 512f, 137f, numericPaint)
        canvas.drawText(words, 512f, 220f, wordsPaint)
        if (digitalTextTextureId == 0) {
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            digitalTextTextureId = ids[0]
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, digitalTextTextureId)
        if (!digitalTextTextureInitialized) {
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            digitalTextTextureInitialized = true
        } else {
            // Reuse the existing GPU texture; update its pixels without reallocating it.
            GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bitmap)
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        bitmap.recycle()
    }

    private fun drawDigitalText() {
        if (digitalTextTextureId == 0) return
        val buffer = digitalTextBuffer ?: return
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, exportOffsetX, exportOffsetY, 0f)
        Matrix.scaleM(model, 0, exportScale, exportScale, exportScale)
        Matrix.rotateM(model, 0, -13f, 1f, 0f, 0f)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
        GLES20.glUseProgram(digitalTextProgram)
        GLES20.glUniformMatrix4fv(digitalTextMvpHandle, 1, false, mvp, 0)
        val pos = GLES20.glGetAttribLocation(digitalTextProgram, "aPosition")
        val uv = GLES20.glGetAttribLocation(digitalTextProgram, "aTexCoord")
        val sampler = GLES20.glGetUniformLocation(digitalTextProgram, "uTexture")
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, digitalTextTextureId)
        GLES20.glUniform1i(sampler, 0)
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(pos)
        GLES20.glEnableVertexAttribArray(uv)
        GLES20.glVertexAttribPointer(pos, 3, GLES20.GL_FLOAT, false, 20, buffer)
        buffer.position(3)
        GLES20.glVertexAttribPointer(uv, 2, GLES20.GL_FLOAT, false, 20, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(pos)
        GLES20.glDisableVertexAttribArray(uv)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glUseProgram(program)
    }

    private fun digitalReadout(time: LocalDateTime): Mesh {
        val v = ArrayList<Float>()
        val lit = floatArrayOf(1f,.66f,.24f,1f)
        val dim = floatArrayOf(.16f,.105f,.045f,1f)
        val digits = "%02d%02d%02d".format(
            java.util.Locale.US, time.hour, time.minute, time.second
        )
        val patterns = intArrayOf(
            0b1111110, 0b0110000, 0b1101101, 0b1111001, 0b0110011,
            0b1011011, 0b1011111, 0b1110000, 0b1111111, 0b1111011
        )
        fun rect(cx: Float, cy: Float, w: Float, h: Float, z: Float, color: FloatArray) {
            val l = cx - w / 2f; val r = cx + w / 2f
            val b = cy - h / 2f; val t = cy + h / 2f
            vertex(v,l,b,z,color); vertex(v,r,b,z,color); vertex(v,r,t,z,color)
            vertex(v,l,b,z,color); vertex(v,r,t,z,color); vertex(v,l,t,z,color)
        }
        val startX = -.1575f
        val pitch = .045f
        val digitW = .032f
        val digitH = .070f
        val thick = .0052f
        val horizontalW = .024f
        val verticalH = .024f
        for (slot in 0 until 8) {
            val cx = startX + slot * pitch
            if (slot == 2 || slot == 5) {
                rect(cx, -.381f, .006f, .006f, .211f, lit)
                rect(cx, -.403f, .006f, .006f, .211f, lit)
                continue
            }
            val digitIndex = when {
                slot < 2 -> slot
                slot < 5 -> slot - 1
                else -> slot - 2
            }
            val value = digits[digitIndex].digitToInt()
            val mask = patterns[value]
            val topY = -.362f
            val midY = -.392f
            val bottomY = -.422f
            val leftX = cx - digitW / 2f + thick / 2f
            val rightX = cx + digitW / 2f - thick / 2f
            val segments = arrayOf(
                floatArrayOf(cx, topY, horizontalW, thick),             // A
                floatArrayOf(rightX, -.377f, thick, verticalH),         // B
                floatArrayOf(rightX, -.407f, thick, verticalH),         // C
                floatArrayOf(cx, bottomY, horizontalW, thick),          // D
                floatArrayOf(leftX, -.407f, thick, verticalH),          // E
                floatArrayOf(leftX, -.377f, thick, verticalH),          // F
                floatArrayOf(cx, midY, horizontalW, thick)              // G
            )
            for (segment in 0 until 7) {
                val on = (mask and (1 shl (6 - segment))) != 0
                val s = segments[segment]
                rect(s[0], s[1], s[2], s[3], .211f, if (on) lit else dim)
            }
        }
        return mesh(v)
    }

    /**
     * Procedurally builds a genuinely model-specific raised dial structure.
     * The five families use different geometric grammar; each of their 40
     * entries changes topology, spacing, phase, depth and proportions.
     */
    private fun modelSignature(spec: ClockModelSpec): Mesh {
        val vertices = ArrayList<Float>()
        val family = (spec.layoutCode / 40).coerceIn(0, 4)
        val variant = spec.layoutCode % 40
        val count = when (family) {
            0 -> 8 + variant % 9       // mythic scale / flame crests
            1 -> 6 + variant % 11      // lotus and sacred petals
            2 -> 10 + variant % 13     // predator claws and fangs
            3 -> 8 + variant % 8       // mechanical bridges
            else -> 5 + variant % 12   // cosmic star points
        }
        val phase = variant * 0.137 + family * 0.291
        val innerRadius = .365f + (variant % 5) * .009f
        val outerRadius = .485f + (variant % 7) * .012f
        val halfWidth = .012f + (variant % 6) * .0022f
        val z = .151f + (variant % 4) * .0025f
        val primary = accent.copyOf()
        val secondary = when (family) {
            0 -> floatArrayOf(.92f, .48f, .20f, 1f)
            1 -> floatArrayOf(.94f, .78f, .48f, 1f)
            2 -> floatArrayOf(.78f, .20f, .18f, 1f)
            3 -> floatArrayOf(.72f, .57f, .36f, 1f)
            else -> floatArrayOf(.42f, .66f, .96f, 1f)
        }

        fun point(radius: Float, angle: Double): Pair<Float, Float> =
            cos(angle).toFloat() * radius to sin(angle).toFloat() * radius

        fun tri(a: Pair<Float, Float>, b: Pair<Float, Float>, c: Pair<Float, Float>, depth: Float, color: FloatArray) {
            vertex(vertices, a.first, a.second, depth, color)
            vertex(vertices, b.first, b.second, depth, color)
            vertex(vertices, c.first, c.second, depth, color)
        }

        for (i in 0 until count) {
            val angle = phase + i * Math.PI * 2.0 / count
            val next = angle + Math.PI * 2.0 / count
            val center = point(innerRadius, angle)
            val tip = point(outerRadius, angle + (variant % 3 - 1) * 0.035)
            val left = point((innerRadius + outerRadius) * .5f, angle - halfWidth)
            val right = point((innerRadius + outerRadius) * .5f, angle + halfWidth)
            val baseLeft = point(innerRadius, angle - halfWidth * 1.7)
            val baseRight = point(innerRadius, angle + halfWidth * 1.7)
            val color = if ((i + variant) % 3 == 0) secondary else primary
            when (family) {
                0 -> { // layered flame / scale crest
                    tri(center, left, tip, z, color)
                    tri(center, tip, right, z + .004f, secondary)
                    tri(baseLeft, center, baseRight, z - .002f, primary)
                }
                1 -> { // pointed lotus petals with a raised central ridge
                    val petalTip = point(outerRadius, angle)
                    val shoulderL = point(innerRadius + (outerRadius-innerRadius)*.58f, angle - halfWidth*2.2)
                    val shoulderR = point(innerRadius + (outerRadius-innerRadius)*.58f, angle + halfWidth*2.2)
                    tri(center, shoulderL, petalTip, z, color)
                    tri(center, petalTip, shoulderR, z + .006f, secondary)
                }
                2 -> { // asymmetric fang / claw blades
                    val barb = point(innerRadius + (outerRadius-innerRadius)*.42f, angle + halfWidth*2.8)
                    tri(center, left, tip, z, color)
                    tri(center, tip, barb, z + .005f, secondary)
                    tri(center, barb, right, z, primary)
                }
                3 -> { // independent radial bridge struts and cross braces
                    val outerL = point(outerRadius, angle - halfWidth)
                    val outerR = point(outerRadius, angle + halfWidth)
                    tri(baseLeft, outerL, outerR, z, color)
                    tri(baseLeft, outerR, baseRight, z + .006f, secondary)
                    val cross = point((innerRadius + outerRadius) * .56f, next)
                    tri(center, right, cross, z + .003f, primary)
                }
                else -> { // multi-point star / constellation facets
                    val midRadius = if (i % 2 == 0) outerRadius else innerRadius + .025f
                    val starPoint = point(midRadius, angle)
                    val starLeft = point(innerRadius, angle - halfWidth*2.4)
                    val starRight = point(innerRadius, angle + halfWidth*2.4)
                    tri(starLeft, starPoint, starRight, z, color)
                    tri(center, starLeft, starRight, z + .004f, secondary)
                }
            }
        }
        return mesh(vertices)
    }

    /** Small recessed fasteners around the bezel, with contrasting cross-cut slots. */
    private fun bezelScrews(layoutCode: Int): Pair<Mesh, Mesh> {
        val heads = ArrayList<Float>()
        val slots = ArrayList<Float>()
        val count = 8 + (layoutCode % 5)
        val radius = .943f
        val headColor = floatArrayOf(.82f,.70f,.49f,1f)
        val darkSlot = floatArrayOf(.12f,.10f,.08f,1f)
        for (i in 0 until count) {
            val a = i * Math.PI * 2.0 / count - Math.PI / 2.0
            val cx = cos(a).toFloat() * radius
            val cy = sin(a).toFloat() * radius
            val r = .014f
            for (j in 0 until 16) {
                val a0 = j * Math.PI * 2.0 / 16.0
                val a1 = (j + 1) * Math.PI * 2.0 / 16.0
                vertex(heads, cx, cy, .035f, headColor)
                vertex(heads, cx + cos(a0).toFloat() * r, cy + sin(a0).toFloat() * r, .035f, headColor)
                vertex(heads, cx + cos(a1).toFloat() * r, cy + sin(a1).toFloat() * r, .035f, headColor)
            }
            val slotHalf = .008f
            val slotWidth = .0022f
            fun quad(angle: Double) {
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()
                val px = -dy * slotWidth
                val py = dx * slotWidth
                val x1 = cx - dx * slotHalf
                val y1 = cy - dy * slotHalf
                val x2 = cx + dx * slotHalf
                val y2 = cy + dy * slotHalf
                vertex(slots, x1 - px, y1 - py, .041f, darkSlot)
                vertex(slots, x1 + px, y1 + py, .041f, darkSlot)
                vertex(slots, x2 + px, y2 + py, .041f, darkSlot)
                vertex(slots, x1 - px, y1 - py, .041f, darkSlot)
                vertex(slots, x2 + px, y2 + py, .041f, darkSlot)
                vertex(slots, x2 - px, y2 - py, .041f, darkSlot)
            }
            quad(a + Math.PI / 4.0)
            quad(a + Math.PI / 4.0 + Math.PI / 2.0)
        }
        return mesh(heads) to mesh(slots)
    }

    /** Crown position and orientation differ by watch family. */
    private fun crownPosition(spec: ClockModelSpec): Pair<Float, Float> {
        val variant = spec.layoutCode % 40
        val inset = (variant % 4) * .012f
        return when ((spec.layoutCode / 40).coerceIn(0, 4)) {
            0 -> (.81f - inset) to .22f
            1 -> 0f to (.82f - inset)
            2 -> (.83f - inset) to 0f
            3 -> (.81f - inset) to -.18f
            else -> (-.82f + inset) to .10f
        }
    }

    /** Model-specific gear train positions: five distinct mechanical grammars. */
    private fun gearTrainPositions(spec: ClockModelSpec): List<Pair<Float, Float>> {
        val family = (spec.layoutCode / 40).coerceIn(0, 4)
        val variant = spec.layoutCode % 40
        val count = 3 + variant % 3
        val phase = variant * .11
        // Adjacent gear centers are approximately one gear diameter apart.
        val orbitRadius = .078f / sin(Math.PI / count).toFloat()
        return when (family) {
            0 -> List(count) { i ->
                val a = phase + i * Math.PI * 2.0 / count
                (orbitRadius * cos(a).toFloat()) to (orbitRadius * sin(a).toFloat())
            }
            1 -> List(count) { i ->
                // Royal designs use a symmetric zig-zag bridge train, not a circular orbit.
                val x = (i - (count - 1) / 2f) * .148f
                val y = if (i % 2 == 0) -.025f else .025f
                x to y
            }
            2 -> List(count) { i ->
                // A diagonal predator-style train, spaced to keep neighboring gears meshed.
                val offset = i - (count - 1) / 2f
                val x = offset * .16f
                val y = offset * .05f
                x to y
            }
            3 -> List(count) { i ->
                val x = (i - (count - 1) / 2f) * .16f
                0f to x
            }
            else -> List(count) { i ->
                val a = phase + i * Math.PI * 2.0 / count
                (orbitRadius * cos(a).toFloat()) to (orbitRadius * sin(a).toFloat())
            }
        }
    }

    /** Tooth counts vary per gear; adjacent angular speeds use the proper ratio. */
    private fun gearTrainTeeth(spec: ClockModelSpec, gearIndex: Int): Int {
        val family = (spec.layoutCode / 40).coerceIn(0, 4)
        val seed = spec.layoutCode * 7 + gearIndex * 11 + family * 13
        return when (family) {
            0 -> 10 + seed % 9
            1 -> 12 + seed % 7
            2 -> 9 + seed % 10
            3 -> 14 + seed % 11
            else -> 11 + seed % 12
        }
    }

    /** Family-specific radial profile used by the outer case, side wall and bezel. */
    private fun caseProfile(spec: ClockModelSpec, angle: Double): Float {
        val family = (spec.layoutCode / 40).coerceIn(0, 4)
        val variant = spec.layoutCode % 40
        val phase = variant * .021
        val wave = when (family) {
            0 -> { // mythic: overlapping scale / flame crest
                val p = 10 + variant % 7
                sin(angle * p + phase).toFloat() * .022f + cos(angle * (p * 2) - phase).toFloat() * .009f
            }
            1 -> { // sacred: rounded lotus petals
                val p = 8 + (variant % 3) * 2
                (cos(angle * p + phase).toFloat().coerceAtLeast(-.2f)) * .027f
            }
            2 -> { // predator: clipped shield / claw shoulders
                val p = 8 + variant % 5
                val wave = cos(angle * p + phase).toFloat()
                (if (wave > .35f) wave else wave * .42f) * .032f
            }
            3 -> { // mechanical: unmistakable gear teeth
                val p = 24 + variant % 9
                val wave = cos(angle * p + phase).toFloat()
                (if (wave > .30f) .032f else -.008f) + wave * .004f
            }
            else -> { // cosmic: alternating long and short star rays
                val p = 8 + variant % 7
                cos(angle * p + phase).toFloat() * .030f +
                    sin(angle * (p / 2.0) + phase * 1.7).toFloat() * .008f
            }
        }
        return wave
    }

    private fun modelCaseDisc(spec: ClockModelSpec, radius: Float, z: Float, rgba: FloatArray): Mesh {
        val v = ArrayList<Float>()
        val segments = 240
        val variantScale = 1f + (spec.layoutCode % 6) * .0015f
        for (i in 0 until segments) {
            val a = i * Math.PI * 2.0 / segments
            val b = (i + 1) * Math.PI * 2.0 / segments
            val ra = radius * variantScale * (1f + caseProfile(spec, a))
            val rb = radius * variantScale * (1f + caseProfile(spec, b))
            vertex(v, 0f, 0f, z, rgba)
            vertex(v, cos(a).toFloat() * ra, sin(a).toFloat() * ra, z, rgba)
            vertex(v, cos(b).toFloat() * rb, sin(b).toFloat() * rb, z, rgba)
        }
        return mesh(v)
    }

    private fun modelCaseRing(
        spec: ClockModelSpec,
        outer: Float,
        inner: Float,
        z: Float,
        rgba: FloatArray,
    ): Mesh {
        val v = ArrayList<Float>()
        val segments = 240
        val variantScale = 1f + (spec.layoutCode % 6) * .0015f
        for (i in 0 until segments) {
            val a = i * Math.PI * 2.0 / segments
            val b = (i + 1) * Math.PI * 2.0 / segments
            val profileA = caseProfile(spec, a)
            val profileB = caseProfile(spec, b)
            val ax = cos(a).toFloat(); val ay = sin(a).toFloat()
            val bx = cos(b).toFloat(); val by = sin(b).toFloat()
            val outerA = outer * variantScale * (1f + profileA)
            val outerB = outer * variantScale * (1f + profileB)
            val innerA = inner * variantScale * (1f + profileA * .34f)
            val innerB = inner * variantScale * (1f + profileB * .34f)
            vertex(v, ax*outerA, ay*outerA, z, rgba)
            vertex(v, ax*innerA, ay*innerA, z, rgba)
            vertex(v, bx*outerB, by*outerB, z, rgba)
            vertex(v, bx*outerB, by*outerB, z, rgba)
            vertex(v, ax*innerA, ay*innerA, z, rgba)
            vertex(v, bx*innerB, by*innerB, z, rgba)
        }
        return mesh(v)
    }

    private fun disc(radius: Float, z: Float, rgba: FloatArray): Mesh {
        val v = ArrayList<Float>()
        for (i in 0 until 96) {
            val a = i * Math.PI * 2 / 96
            val b = (i + 1) * Math.PI * 2 / 96
            vertex(v, 0f,0f,z,rgba); vertex(v, cos(a).toFloat()*radius,sin(a).toFloat()*radius,z,rgba)
            vertex(v, cos(b).toFloat()*radius,sin(b).toFloat()*radius,z,rgba)
        }
        return mesh(v)
    }

    private fun ring(outer: Float, inner: Float, z: Float, rgba: FloatArray): Mesh {
        val v = ArrayList<Float>()
        for (i in 0 until 128) {
            val a = i * Math.PI * 2 / 128; val b = (i+1) * Math.PI * 2 / 128
            val ax=cos(a).toFloat(); val ay=sin(a).toFloat(); val bx=cos(b).toFloat(); val by=sin(b).toFloat()
            vertex(v,ax*outer,ay*outer,z,rgba); vertex(v,ax*inner,ay*inner,z,rgba); vertex(v,bx*outer,by*outer,z,rgba)
            vertex(v,bx*outer,by*outer,z,rgba); vertex(v,ax*inner,ay*inner,z,rgba); vertex(v,bx*inner,by*inner,z,rgba)
        }
        return mesh(v)
    }

    private fun gearRing(outer: Float, inner: Float, z: Float, teeth: Int): Mesh {
        val v = ArrayList<Float>()
        val gold=floatArrayOf(.78f,.52f,.22f,1f)
        val toothCount = teeth.coerceIn(6, 24) * 2
        for(i in 0 until toothCount) {
            val a=i*Math.PI*2/toothCount; val b=(i+1)*Math.PI*2/toothCount
            val r=if(i%2==0) outer else outer*.965f
            val ax=cos(a).toFloat(); val ay=sin(a).toFloat(); val bx=cos(b).toFloat(); val by=sin(b).toFloat()
            vertex(v,ax*r,ay*r,z,gold); vertex(v,ax*inner,ay*inner,z,gold); vertex(v,bx*r,by*r,z,gold)
            vertex(v,bx*r,by*r,z,gold); vertex(v,ax*inner,ay*inner,z,gold); vertex(v,bx*inner,by*inner,z,gold)
        }
        return mesh(v)
    }

    /** Fine minute graduations engraved into the recessed central dial. */
    private fun dialEngraving(layoutCode: Int): Mesh {
        val v = ArrayList<Float>()
        val bright = floatArrayOf(.68f,.57f,.39f,1f)
        val muted = floatArrayOf(.28f,.30f,.32f,1f)
        val divisions = 120
        for (i in 0 until divisions) {
            val a = i * Math.PI * 2.0 / divisions - Math.PI / 2.0
            val major = i % 10 == 0
            val medium = i % 5 == 0
            val outer = .585f
            val inner = when {
                major -> .535f
                medium -> .552f
                else -> .568f
            }
            val width = if (major) .0022f else .00115f
            val x1 = cos(a).toFloat() * inner
            val y1 = sin(a).toFloat() * inner
            val x2 = cos(a).toFloat() * outer
            val y2 = sin(a).toFloat() * outer
            val px = -sin(a).toFloat() * width
            val py = cos(a).toFloat() * width
            val tint = if (major || (medium && layoutCode % 2 == 0)) bright else muted
            vertex(v, x1-px,y1-py,.145f,tint)
            vertex(v, x1+px,y1+py,.145f,tint)
            vertex(v, x2+px,y2+py,.145f,tint)
            vertex(v, x1-px,y1-py,.145f,tint)
            vertex(v, x2+px,y2+py,.145f,tint)
            vertex(v, x2-px,y2-py,.145f,tint)
        }
        return mesh(v)
    }

    /**
     * Raised 3D labyrinth made from broken concentric walls and radial passages.
     * Every one of the 200 catalogue entries has a unique deterministic topology.
     */
    private fun mazeLabyrinth(spec: ClockModelSpec): Mesh {
        val vertices = ArrayList<Float>()
        val tracks = 4 + (spec.layoutCode % 3)
        val segments = 180
        val outerBase = .505f
        val trackGap = .047f
        val wallWidth = .008f
        val z = .139f
        val wallColor = floatArrayOf(.66f, .48f, .27f, 1f)
        val gateColor = floatArrayOf(.96f, .78f, .46f, 1f)

        fun addQuad(
            x0: Float, y0: Float, x1: Float, y1: Float,
            x2: Float, y2: Float, x3: Float, y3: Float,
            color: FloatArray
        ) {
            vertex(vertices, x0, y0, z, color)
            vertex(vertices, x1, y1, z, color)
            vertex(vertices, x2, y2, z, color)
            vertex(vertices, x0, y0, z, color)
            vertex(vertices, x2, y2, z, color)
            vertex(vertices, x3, y3, z, color)
        }

        // Build maze walls as short raised arc segments, leaving model-specific gates.
        for (track in 0 until tracks) {
            val outer = outerBase - track * trackGap
            val inner = outer - wallWidth
            val seed = (spec.mazeTopology * 37 + track * 61 + spec.layoutCode * 13) % 360
            val gateCount = 1 + ((spec.mazeTopology + track * 3) % 4)
            val gateCenters = (0 until gateCount).map { gate ->
                (seed + gate * (360 / gateCount) + (spec.layoutCode % 17)) % 360
            }
            for (segment in 0 until segments) {
                val angleDegrees = segment * 360f / segments
                val blocked = gateCenters.any { center ->
                    val delta = kotlin.math.abs(((angleDegrees - center + 540f) % 360f) - 180f)
                    delta < (5f + (spec.layoutCode % 5))
                }
                if (blocked) continue
                val a0 = Math.toRadians(angleDegrees.toDouble())
                val a1 = Math.toRadians((angleDegrees + 360f / segments).toDouble())
                val ox0 = cos(a0).toFloat() * outer
                val oy0 = sin(a0).toFloat() * outer
                val ix0 = cos(a0).toFloat() * inner
                val iy0 = sin(a0).toFloat() * inner
                val ox1 = cos(a1).toFloat() * outer
                val oy1 = sin(a1).toFloat() * outer
                val ix1 = cos(a1).toFloat() * inner
                val iy1 = sin(a1).toFloat() * inner
                addQuad(ox0, oy0, ix0, iy0, ix1, iy1, ox1, oy1,
                    if ((segment + track + spec.layoutCode) % 9 == 0) gateColor else wallColor)
            }
        }

        // Radial bridges connect selected rings and create a navigable-looking puzzle.
        for (track in 0 until tracks - 1) {
            val angle = Math.toRadians(((spec.mazeTopology * 29 + track * 83 + spec.layoutCode * 7) % 360).toDouble())
            val outer = outerBase - track * trackGap - wallWidth * .5f
            val inner = outerBase - (track + 1) * trackGap + wallWidth * .5f
            val halfWidth = .0045f + (spec.layoutCode % 4) * .0008f
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            val px = -dy * halfWidth
            val py = dx * halfWidth
            addQuad(dx * outer - px, dy * outer - py,
                dx * outer + px, dy * outer + py,
                dx * inner + px, dy * inner + py,
                dx * inner - px, dy * inner - py, gateColor)
        }
        return mesh(vertices)
    }

    /** Fine radial guilloche engraving inspired by traditional luxury watch dials. */
    private fun guillocheEngraving(topology: Int, layoutCode: Int): Mesh {
        val v = ArrayList<Float>()
        val bronze = floatArrayOf(.58f, .39f, .19f, 1f)
        val highlight = floatArrayOf(.96f, .75f, .42f, 1f)
        val tracks = 5 + (topology % 3)
        val segments = 360
        val petalCount = 7 + (layoutCode % 6)
        for (track in 0 until tracks) {
            val baseRadius = .505f - track * .026f
            val amplitude = .006f + (track % 3) * .0015f
            for (i in 0 until segments) {
                val a0 = i * Math.PI * 2.0 / segments
                val a1 = (i + 1) * Math.PI * 2.0 / segments
                val wave0 = sin(a0 * petalCount + topology * .17) .toFloat()
                val wave1 = sin(a1 * petalCount + topology * .17) .toFloat()
                val r0 = baseRadius + wave0 * amplitude
                val r1 = baseRadius + wave1 * amplitude
                val x0 = cos(a0).toFloat() * r0
                val y0 = sin(a0).toFloat() * r0
                val x1 = cos(a1).toFloat() * r1
                val y1 = sin(a1).toFloat() * r1
                val mid = (a0 + a1) * .5
                val half = if (track == 0) .0022f else .00135f
                val px = -sin(mid).toFloat() * half
                val py = cos(mid).toFloat() * half
                val tint = if ((i + track * 13 + topology) % 37 < 2) highlight else bronze
                val z = .112f + track * .001f
                vertex(v, x0 - px, y0 - py, z, tint)
                vertex(v, x0 + px, y0 + py, z, tint)
                vertex(v, x1 + px, y1 + py, z, tint)
                vertex(v, x0 - px, y0 - py, z, tint)
                vertex(v, x1 + px, y1 + py, z, tint)
                vertex(v, x1 - px, y1 - py, z, tint)
            }
        }
        return mesh(v)
    }

    private fun markers(layoutCode: Int, mazeTopology: Int): Mesh {
        val v=ArrayList<Float>()
        val white=floatArrayOf(.94f,.83f,.62f,1f)
        val divisions = 48 + (layoutCode % 5) * 12
        val majorEvery = 4 + (mazeTopology % 3)
        for(i in 0 until divisions) {
            val a=i*Math.PI*2/divisions-Math.PI/2
            val major = i % majorEvery == 0
            val r1=if(major).70f else .735f; val r2=.77f
            val w=if(major).012f else .004f
            val x1=cos(a).toFloat()*r1; val y1=sin(a).toFloat()*r1
            val x2=cos(a).toFloat()*r2; val y2=sin(a).toFloat()*r2
            val px=-sin(a).toFloat()*w; val py=cos(a).toFloat()*w
            vertex(v,x1-px,y1-py,.13f,white); vertex(v,x1+px,y1+py,.13f,white); vertex(v,x2+px,y2+py,.13f,white)
            vertex(v,x1-px,y1-py,.13f,white); vertex(v,x2+px,y2+py,.13f,white); vertex(v,x2-px,y2-py,.13f,white)
        }
        return mesh(v)
    }

    private fun gemMarkers(layoutCode: Int, mazeTopology: Int): Mesh {
        val v = ArrayList<Float>()
        val radius = .855f
        val count = 12 + (layoutCode % 3) * 4
        val size = .012f + (mazeTopology % 4) * .0015f
        val topColor = floatArrayOf(.35f,.82f,.76f,1f)
        val sideColor = floatArrayOf(.10f,.42f,.43f,1f)
        for (i in 0 until count) {
            val a = i * Math.PI * 2 / count - Math.PI / 2
            val cx = cos(a).toFloat() * radius
            val cy = sin(a).toFloat() * radius
            val rx = cos(a).toFloat()
            val ry = sin(a).toFloat()
            val tx = -ry
            val ty = rx
            val topX = cx + rx * size * .25f
            val topY = cy + ry * size * .25f
            val p1x = cx + rx * size; val p1y = cy + ry * size
            val p2x = cx + tx * size; val p2y = cy + ty * size
            val p3x = cx - rx * size; val p3y = cy - ry * size
            val p4x = cx - tx * size; val p4y = cy - ty * size
            vertex(v, topX, topY, .17f, topColor)
            vertex(v, p1x, p1y, .115f, sideColor)
            vertex(v, p2x, p2y, .115f, topColor)
            vertex(v, topX, topY, .17f, topColor)
            vertex(v, p2x, p2y, .115f, topColor)
            vertex(v, p3x, p3y, .115f, sideColor)
            vertex(v, topX, topY, .17f, topColor)
            vertex(v, p3x, p3y, .115f, sideColor)
            vertex(v, p4x, p4y, .115f, topColor)
            vertex(v, topX, topY, .17f, topColor)
            vertex(v, p4x, p4y, .115f, topColor)
            vertex(v, p1x, p1y, .115f, sideColor)
        }
        return mesh(v)
    }

    private fun hand(length: Float, width: Float, tail: Float, z: Float, rgba: FloatArray): Mesh {
        val v=ArrayList<Float>()
        vertex(v,-width,-tail,z,rgba); vertex(v,width,-tail,z,rgba); vertex(v,width*.38f,length,z,rgba)
        vertex(v,-width,-tail,z,rgba); vertex(v,width*.38f,length,z,rgba); vertex(v,-width*.38f,length,z,rgba)
        return mesh(v)
    }

    private fun vertex(out: MutableList<Float>, x: Float,y: Float,z: Float,c: FloatArray) {
        out.add(x);out.add(y);out.add(z);out.add(c[0]);out.add(c[1]);out.add(c[2]);out.add(c[3])
    }

    private fun mesh(values: List<Float>): Mesh {
        val buffer=ByteBuffer.allocateDirect(values.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        values.forEach { buffer.put(it) }; buffer.position(0)
        return Mesh(buffer, values.size/7)
    }

    private fun shader(type: Int, source: String): Int {
        val id=GLES20.glCreateShader(type)
        GLES20.glShaderSource(id,source); GLES20.glCompileShader(id)
        val status=IntArray(1); GLES20.glGetShaderiv(id,GLES20.GL_COMPILE_STATUS,status,0)
        check(status[0]==GLES20.GL_TRUE) { GLES20.glGetShaderInfoLog(id) }
        return id
    }
}
