package com.smarttools.calendar

import android.content.Context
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
internal fun MechanicalClock3DPreview(spec: ClockModelSpec, modifier: Modifier = Modifier) {
    val lifecycleOwner = LocalLifecycleOwner.current
    AndroidView(
        modifier = modifier,
        factory = { context ->
            Clock3DGlSurface(context).apply {
                clockModel = spec
                bindLifecycle(lifecycleOwner)
            }
        },
        update = {
            it.clockModel = spec
            it.bindLifecycle(lifecycleOwner)
        }
    )
}

private class Clock3DGlSurface(context: Context) : GLSurfaceView(context) {
    @Volatile var clockModel: ClockModelSpec = ClockModelCatalog.models.first()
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
    /** Set by the offline MP4 exporter; null keeps the live preview on device time. */
    @Volatile var exportTime: LocalDateTime? = null
    @Volatile var preserveColorBuffer: Boolean = false
    @Volatile var exportScale: Float = 1f
    @Volatile var exportOffsetX: Float = 0f
    @Volatile var exportOffsetY: Float = 0f
    private data class Mesh(val buffer: FloatBuffer, val count: Int, val mode: Int = GLES20.GL_TRIANGLES)
    private val meshes = mutableMapOf<String, Mesh>()
    private var program = 0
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

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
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
            varying float vSheen;
            void main(){
                gl_Position=uMvp*vec4(aPosition,1.0);
                vColor=aColor;
                // Procedural directional shading adds depth without external textures.
                vec3 fauxNormal=normalize(vec3(aPosition.xy*0.42,0.90));
                vec3 keyLight=normalize(vec3(-0.45,0.62,0.85));
                vec3 sheenLight=normalize(vec3(-0.55,0.70,0.45));
                vLight=0.74+0.26*max(dot(fauxNormal,keyLight),0.0);
                vSheen=0.055*pow(max(dot(fauxNormal,sheenLight),0.0),5.0);
            }
        """.trimIndent()
        val fragment = """
            precision mediump float;
            varying vec4 vColor;
            varying float vLight;
            varying float vSheen;
            void main(){
                vec3 litColor=vColor.rgb*vLight+vec3(vSheen);
                gl_FragColor=vec4(min(litColor,vec3(1.0)),vColor.a);
            }
        """.trimIndent()
        val vs = shader(GLES20.GL_VERTEX_SHADER, vertex)
        val fs = shader(GLES20.GL_FRAGMENT_SHADER, fragment)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs); GLES20.glAttachShader(it, fs); GLES20.glLinkProgram(it)
        }
        position = GLES20.glGetAttribLocation(program, "aPosition")
        color = GLES20.glGetAttribLocation(program, "aColor")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        buildMeshes(modelProvider())
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projection, 0, 35f, aspect, 1f, 20f)
        Matrix.setLookAtM(view, 0, 0f, 0f, 7.2f, 0f, 0f, 0f, 0f, 1f, 0f)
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
        val now = frameTime?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: System.currentTimeMillis()
        val elapsed = now / 1000f
        val motion = spec.motionProfile.coerceIn(0, 22) + 1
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
        draw("dialEngraving", 0f, 0f, 0f, 0f, 1f)
        // Procedural on-device puzzle track; no network or backend data.
        draw("mazeTrack", elapsed * (if (spec.layoutCode % 2 == 0) 1.8f else -1.8f), 0f, 0f, 0f, 1f)
        draw("markers", 0f, 0f, 0f, 0f, 1f)
        draw("gemMarkers", 0f, 0f, 0f, 0f, 1f)
        val calendar = frameTime
        val sec = if (calendar != null) calendar.second + calendar.nano / 1_000_000_000f else {
            val current = java.util.Calendar.getInstance()
            current.get(java.util.Calendar.SECOND) + (now % 1000) / 1000f
        }
        val minuteBase = calendar?.minute ?: java.util.Calendar.getInstance().get(java.util.Calendar.MINUTE)
        val hourBase = calendar?.let { it.hour % 12 } ?: java.util.Calendar.getInstance().get(java.util.Calendar.HOUR)
        val minute = minuteBase + sec / 60f
        val hour = hourBase + minute / 60f
        draw("hourHand", -hour * 30f, 0f, 0f, 0f, 1f)
        draw("minuteHand", -minute * 6f, 0f, 0f, 0f, 1f)
        draw("secondHand", -sec * 6f, 0f, 0f, 0f, 1f)
        draw("hub", 0f, 0f, 0f, 0f, 1f)
    }

    private fun draw(name: String, rotation: Float, x: Float, y: Float, z: Float, scale: Float) {
        val mesh = meshes[name] ?: return
        Matrix.setIdentityM(model, 0)
        if (exportTime != null) {
            Matrix.translateM(model, 0, exportOffsetX, exportOffsetY, 0f)
            Matrix.scaleM(model, 0, exportScale, exportScale, exportScale)
        }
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
        meshes["shadow"] = disc(.99f, -.28f, floatArrayOf(.005f,.008f,.014f,1f))
        meshes["body"] = disc(.94f, -.16f, floatArrayOf(.12f,.14f,.18f,1f))
        meshes["caseSide"] = ring(.985f, .925f, -.075f, floatArrayOf(.20f,.22f,.27f,1f))
        meshes["bezelOuter"] = ring(.965f, .925f, -.005f, floatArrayOf(.48f,.34f,.19f,1f))
        meshes["bezelHighlight"] = ring(.957f, .941f, .012f, floatArrayOf(.98f,.78f,.43f,1f))
        val screwMeshes = bezelScrews(spec.layoutCode)
        meshes["caseScrews"] = screwMeshes.first
        meshes["caseScrewSlots"] = screwMeshes.second
        meshes["outer"] = ring(.91f, .82f, -.04f, accent)
        meshes["inner"] = ring(.78f, .73f, .015f, floatArrayOf(.58f,.39f,.17f,1f))
        meshes["innerBevel"] = ring(.738f, .718f, .052f, floatArrayOf(.91f,.75f,.48f,1f))
        meshes["gear"] = gearRing(.70f, .63f, .075f, spec.gearCount.coerceIn(6, 24))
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
        meshes["mazeTrack"] = puzzleMaze(spec.mazeTopology, spec.layoutCode)
        meshes["markers"] = markers(spec.layoutCode, spec.mazeTopology)
        meshes["gemMarkers"] = gemMarkers(spec.layoutCode, spec.mazeTopology)
        meshes["hourHand"] = hand(.48f, .052f, .12f, .14f, floatArrayOf(.98f,.84f,.58f,1f))
        meshes["minuteHand"] = hand(.66f, .027f, .10f, .18f, floatArrayOf(.93f,.91f,.82f,1f))
        meshes["secondHand"] = hand(.73f, .010f, .06f, .22f, floatArrayOf(1f,.25f,.20f,1f))
        meshes["hub"] = disc(.075f, .25f, accent)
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

    /** Build a topology-specific raised labyrinth locally on the device. */
    private fun puzzleMaze(topology: Int, layoutCode: Int): Mesh {
        val v = ArrayList<Float>()
        val outer = .505f
        val inner = .285f
        val lanes = 4 + (topology % 3)
        val segments = 144
        val bronze = floatArrayOf(.72f,.48f,.22f,1f)
        val gold = floatArrayOf(.98f,.78f,.43f,1f)
        for (lane in 0 until lanes) {
            val radius = outer - lane * ((outer-inner)/lanes)
            val phase = (topology*7 + lane*19 + layoutCode*3) % segments
            val gateEvery = 9 + ((topology + lane*5) % 13)
            for (i in 0 until segments) {
                if ((i+phase) % gateEvery < 2) continue
                val a0 = i*Math.PI*2.0/segments - Math.PI/2.0
                val a1 = (i+1)*Math.PI*2.0/segments - Math.PI/2.0
                val wobble0 = (((i+topology*11+lane*17)%7)-3)*.0018f
                val wobble1 = ((((i+1)+topology*11+lane*17)%7)-3)*.0018f
                val r0 = radius+wobble0
                val r1 = radius+wobble1
                val half = if (lane == 0) .0042f else .0028f
                val x0=cos(a0).toFloat()*r0; val y0=sin(a0).toFloat()*r0
                val x1=cos(a1).toFloat()*r1; val y1=sin(a1).toFloat()*r1
                val mid=(a0+a1)*.5
                val px=-sin(mid).toFloat()*half; val py=cos(mid).toFloat()*half
                val tint=if ((i+lane+topology)%11==0) gold else bronze
                vertex(v,x0-px,y0-py,.112f,tint); vertex(v,x0+px,y0+py,.112f,tint); vertex(v,x1+px,y1+py,.112f,tint)
                vertex(v,x0-px,y0-py,.112f,tint); vertex(v,x1+px,y1+py,.112f,tint); vertex(v,x1-px,y1-py,.112f,tint)
            }
        }
        val bridges=5+(topology%8)
        for (i in 0 until bridges) {
            val a=i*2.0*Math.PI/bridges+(topology%17)*.031
            val lane=i%lanes
            val r0=outer-lane*((outer-inner)/lanes)
            val r1=r0-((outer-inner)/lanes)*.72f
            val x0=cos(a).toFloat()*r0; val y0=sin(a).toFloat()*r0
            val x1=cos(a).toFloat()*r1; val y1=sin(a).toFloat()*r1
            val dx=x1-x0; val dy=y1-y0
            val length=kotlin.math.sqrt(dx*dx+dy*dy).coerceAtLeast(.0001f)
            val px=-dy/length*.0032f; val py=dx/length*.0032f
            vertex(v,x0-px,y0-py,.118f,gold); vertex(v,x0+px,y0+py,.118f,gold); vertex(v,x1+px,y1+py,.118f,gold)
            vertex(v,x0-px,y0-py,.118f,gold); vertex(v,x1+px,y1+py,.118f,gold); vertex(v,x1-px,y1-py,.118f,gold)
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
