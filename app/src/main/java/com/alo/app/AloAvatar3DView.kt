package com.alo.app

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural low-poly 3D companion prototype with separate head, face, hair,
 * torso, arms, hands and legs. It is a real GLES scene, not a 2D Canvas drawing.
 */
class AloAvatar3DView(context: Context, gender: String = "female") : GLSurfaceView(context) {
    private val avatarRenderer = Renderer(gender)
    init {
        setEGLContextClientVersion(2)
        setRenderer(avatarRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        setZOrderOnTop(false)
    }
    fun setTalking(value: Boolean) { avatarRenderer.talking = value; if (value) avatarRenderer.listening = false }
    fun setListening(value: Boolean) { avatarRenderer.listening = value }
    fun setMood(value: String) { avatarRenderer.mood = value }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        onResume()
    }
    override fun onDetachedFromWindow() {
        onPause()
        super.onDetachedFromWindow()
    }

    private class Renderer(private val gender: String) : GLSurfaceView.Renderer {
        @Volatile var talking = false
        @Volatile var listening = false
        @Volatile var mood = "বন্ধুত্ব"
        private var program = 0
        private var position = 0
        private var mvpHandle = 0
        private var colorHandle = 0
        private var lightHandle = 0
        private val projection = FloatArray(16)
        private val view = FloatArray(16)
        private val model = FloatArray(16)
        private val mvp = FloatArray(16)
        private val stack = FloatArray(16)
        private lateinit var vertices: FloatBuffer
        private var vertexCount = 0
        private val female = gender != "male"

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glClearColor(0.055f, 0.035f, 0.105f, 1f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            val vertexShader = """
                attribute vec3 aPosition;
                uniform mat4 uMvp;
                varying vec3 vNormal;
                void main() {
                    vNormal = normalize(aPosition);
                    gl_Position = uMvp * vec4(aPosition, 1.0);
                }
            """.trimIndent()
            val fragmentShader = """
                precision mediump float;
                uniform vec4 uColor;
                uniform vec3 uLight;
                varying vec3 vNormal;
                void main() {
                    float diffuse = max(dot(normalize(vNormal), normalize(uLight)), 0.0);
                    float rim = pow(1.0 - abs(vNormal.z), 2.0) * 0.16;
                    float shade = 0.48 + diffuse * 0.52 + rim;
                    gl_FragColor = vec4(uColor.rgb * shade, uColor.a);
                }
            """.trimIndent()
            program = link(compile(GLES20.GL_VERTEX_SHADER, vertexShader), compile(GLES20.GL_FRAGMENT_SHADER, fragmentShader))
            position = GLES20.glGetAttribLocation(program, "aPosition")
            mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
            colorHandle = GLES20.glGetUniformLocation(program, "uColor")
            lightHandle = GLES20.glGetUniformLocation(program, "uLight")
            buildSphere()
            Matrix.setLookAtM(view, 0, 0f, 0.35f, 5.7f, 0f, 0.45f, 0f, 0f, 1f, 0f)
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height)
            val aspect = width.toFloat() / height.coerceAtLeast(1)
            Matrix.perspectiveM(projection, 0, 38f, aspect, 0.1f, 30f)
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            GLES20.glUseProgram(program)
            GLES20.glUniform3f(lightHandle, -0.35f, 0.7f, 1f)
            val time = SystemClock.uptimeMillis()
            val phase = time / 1000f
            val bob = sin(phase * 1.7f) * 0.025f
            val moodGesture = when (mood) {
                "হাসিখুশি", "উৎসাহী", "গেমার" -> sin(phase * 3.2f) * 5f
                "অভিমানী", "মন খারাপ" -> sin(phase * 1.8f) * 1.5f
                "রাগী" -> sin(phase * 7f) * 2.2f
                "ডেভেলপার", "পেশাদার", "শিক্ষক" -> sin(phase * 1.1f) * 1.2f
                else -> sin(phase * 1.4f) * 2.5f
            }
            val listeningPulse = if (listening) sin(phase * 3.8f) * 4.5f else 0f
            val gesture = if (talking) sin(phase * 6.5f) * 9f + moodGesture else moodGesture + listeningPulse
            val blink = time % 4100L < 145L
            val mouthOpen = if (talking) 0.035f + (sin(phase * 17f) + 1f) * 0.045f else if (mood == "হাসিখুশি") 0.025f else 0.012f
            drawGround()
            drawSphere(0f, 0.52f + bob, 0f, 0.38f, 0.55f, 0.22f, if (female) rgba(0.48f,0.22f,0.78f) else rgba(0.15f,0.38f,0.78f))
            drawSphere(0f, 0.02f + bob, 0f, 0.29f, 0.25f, 0.19f, if (female) rgba(0.36f,0.17f,0.62f) else rgba(0.12f,0.27f,0.58f))
            drawSphere(0f, 1.08f + bob, 0f, 0.13f, 0.18f, 0.13f, skin())
            // Legs and shoes.
            limb(-0.16f, -0.42f + bob, 0f, 0f, 0.14f, 0.48f, 0.14f, rgba(0.12f,0.14f,0.24f))
            limb(0.16f, -0.42f + bob, 0f, 0f, 0.14f, 0.48f, 0.14f, rgba(0.12f,0.14f,0.24f))
            drawSphere(-0.17f, -0.91f + bob, 0.10f, 0.19f, 0.09f, 0.27f, rgba(0.055f,0.06f,0.10f))
            drawSphere(0.17f, -0.91f + bob, 0.10f, 0.19f, 0.09f, 0.27f, rgba(0.055f,0.06f,0.10f))
            // Arms: shoulders, upper arms, forearms and visible hands.
            drawArm(-1f, gesture, bob)
            drawArm(1f, -gesture, bob)
            // Head and ears.
            drawSphere(0f, 1.57f + bob, 0f, 0.36f, 0.46f, 0.32f, skin())
            drawSphere(-0.365f, 1.54f + bob, 0f, 0.075f, 0.12f, 0.09f, skin())
            drawSphere(0.365f, 1.54f + bob, 0f, 0.075f, 0.12f, 0.09f, skin())
            // Hair cap and fringe. Long side locks distinguish the female style.
            drawSphere(0f, 1.91f + bob, -0.01f, 0.37f, 0.23f, 0.34f, hair())
            drawSphere(-0.29f, 1.66f + bob, -0.01f, 0.09f, if (female) 0.48f else 0.25f, 0.13f, hair())
            drawSphere(0.29f, 1.66f + bob, -0.01f, 0.09f, if (female) 0.48f else 0.25f, 0.13f, hair())
            drawSphere(0f, 1.80f + bob, 0.25f, 0.30f, 0.12f, 0.13f, hair())
            // Brows, eyes, pupils, nose and mouth on the front-facing plane.
            val eyeHeight = if (blink) 0.012f else when (mood) {
                "রাগী" -> 0.052f
                "অভিমানী", "মন খারাপ" -> 0.062f
                "হাসিখুশি", "উৎসাহী" -> 0.088f
                else -> if (listening) 0.092f else 0.075f
            }
            for (side in listOf(-1f, 1f)) {
                drawSphere(side * 0.145f, 1.63f + bob, 0.292f, 0.085f, 0.018f, 0.025f, rgba(0.22f,0.12f,0.12f))
                drawSphere(side * 0.145f, 1.55f + bob, 0.292f, 0.055f, eyeHeight, 0.035f, rgba(0.98f,0.96f,0.91f))
                if (!blink) drawSphere(side * 0.145f, 1.55f + bob, 0.326f, 0.026f, 0.044f, 0.018f, rgba(0.10f,0.07f,0.08f))
                drawSphere(side * 0.145f, 1.55f + bob, 0.342f, 0.009f, 0.014f, 0.008f, rgba(1f,1f,1f))
            }
            drawSphere(0f, 1.43f + bob, 0.335f, 0.045f, 0.075f, 0.055f, rgba(0.78f,0.43f,0.37f))
            drawSphere(0f, 1.32f + bob, 0.321f, 0.085f, mouthOpen, 0.025f, rgba(0.39f,0.08f,0.16f))
            if (talking) drawSphere(0f, 1.32f + bob, 0.344f, 0.047f, 0.012f, 0.008f, rgba(0.98f,0.72f,0.78f))
        }

        private fun drawArm(side: Float, gesture: Float, bob: Float) {
            val angle = (if (side < 0f) -8f else 8f) + gesture
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, side * 0.42f, 0.83f + bob, 0f)
            Matrix.rotateM(model, 0, angle, 0f, 0f, 1f)
            Matrix.translateM(model, 0, side * 0.11f, -0.20f, 0f)
            Matrix.scaleM(model, 0, 0.13f, 0.28f, 0.14f)
            drawCurrent(rgba(0.52f,0.26f,0.82f))
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, side * 0.56f, 0.35f + bob, 0.01f)
            Matrix.rotateM(model, 0, angle * 0.35f, 0f, 0f, 1f)
            Matrix.scaleM(model, 0, 0.11f, 0.25f, 0.12f)
            drawCurrent(skin())
            drawSphere(side * 0.60f, 0.08f + bob, 0.04f, 0.13f, 0.13f, 0.12f, skin())
            for (finger in -1..2) {
                drawSphere(side * (0.60f + finger * 0.035f), -0.02f + bob, 0.10f, 0.025f, 0.075f, 0.025f, skin())
            }
        }

        private fun limb(x: Float, y: Float, z: Float, rx: Float, sx: Float, sy: Float, sz: Float, color: FloatArray) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, y, z)
            Matrix.rotateM(model, 0, rx, 0f, 0f, 1f)
            Matrix.scaleM(model, 0, sx, sy, sz)
            drawCurrent(color)
        }

        private fun drawGround() {
            drawSphere(0f, -1.08f, -0.02f, 0.72f, 0.035f, 0.36f, rgba(0.19f,0.12f,0.34f))
        }

        private fun drawSphere(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, color: FloatArray) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, y, z)
            Matrix.scaleM(model, 0, sx, sy, sz)
            drawCurrent(color)
        }

        private fun drawCurrent(color: FloatArray) {
            Matrix.multiplyMM(stack, 0, view, 0, model, 0)
            Matrix.multiplyMM(mvp, 0, projection, 0, stack, 0)
            GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
            GLES20.glUniform4fv(colorHandle, 1, color, 0)
            vertices.position(0)
            GLES20.glEnableVertexAttribArray(position)
            GLES20.glVertexAttribPointer(position, 3, GLES20.GL_FLOAT, false, 12, vertices)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
            GLES20.glDisableVertexAttribArray(position)
        }

        private fun skin() = rgba(0.88f, 0.62f, 0.50f)
        private fun hair() = if (female) rgba(0.12f,0.07f,0.16f) else rgba(0.055f,0.06f,0.09f)
        private fun rgba(r: Float, g: Float, b: Float) = floatArrayOf(r, g, b, 1f)

        private fun buildSphere() {
            val data = ArrayList<Float>()
            val latitudes = 16
            val longitudes = 24
            for (lat in 0 until latitudes) {
                val a0 = Math.PI.toFloat() * (-0.5f + lat.toFloat() / latitudes)
                val a1 = Math.PI.toFloat() * (-0.5f + (lat + 1).toFloat() / latitudes)
                for (lon in 0 until longitudes) {
                    val b0 = 2f * Math.PI.toFloat() * lon / longitudes
                    val b1 = 2f * Math.PI.toFloat() * (lon + 1) / longitudes
                    val p0 = point(a0,b0); val p1 = point(a1,b0); val p2 = point(a1,b1); val p3 = point(a0,b1)
                    addTri(data,p0,p1,p2); addTri(data,p0,p2,p3)
                }
            }
            val array = data.toFloatArray()
            vertices = ByteBuffer.allocateDirect(array.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            vertices.put(array).position(0)
            vertexCount = array.size / 3
        }

        private fun point(lat: Float, lon: Float) = floatArrayOf(
            cos(lat) * cos(lon), sin(lat), cos(lat) * sin(lon)
        )
        private fun addTri(out: MutableList<Float>, a: FloatArray, b: FloatArray, c: FloatArray) {
            for (p in arrayOf(a,b,c)) { out.add(p[0]); out.add(p[1]); out.add(p[2]) }
        }

        private fun compile(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) throw IllegalStateException(GLES20.glGetShaderInfoLog(shader))
            return shader
        }
        private fun link(vertex: Int, fragment: Int): Int {
            val p = GLES20.glCreateProgram()
            GLES20.glAttachShader(p, vertex); GLES20.glAttachShader(p, fragment); GLES20.glLinkProgram(p)
            val status = IntArray(1)
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) throw IllegalStateException(GLES20.glGetProgramInfoLog(p))
            return p
        }
    }
}
