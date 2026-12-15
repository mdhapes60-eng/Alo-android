package com.alo.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.sin

/**
 * Lightweight animated 2.5D-style companion avatar.
 * This is a native vector prototype, not a rigged photorealistic 3D model.
 */
class AloAvatarView(context: Context, private val gender: String = "female") : View(context) {
    private val density = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var talking = false
    private var phase = 0f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1800L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        minimumHeight = (220 * density).toInt()
    }

    fun setTalking(value: Boolean) {
        talking = value
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animator.isStarted) animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = resolveSize((220 * density).toInt(), widthMeasureSpec)
        val h = resolveSize((260 * density).toInt(), heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    private fun fill(c: Canvas, color: Int, x1: Float, y1: Float, x2: Float, y2: Float, bottom: Int = color) {
        p.shader = LinearGradient(x1, y1, x2, y2, color, bottom, Shader.TileMode.CLAMP)
        p.style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sx = width / 220f
        val sy = height / 260f
        canvas.save()
        canvas.scale(sx, sy)

        val bob = sin(phase * Math.PI * 2).toFloat() * 2.2f
        val blinkPhase = (SystemClock.uptimeMillis() % 3600L)
        val blink = blinkPhase in 0L..130L
        val isFemale = gender != "male"

        // Soft holographic stage and ambient glow.
        p.shader = RadialGradient(110f, 126f, 112f, intArrayOf(0x665B35B8, 0x332C1C55, 0x00120C1F), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(110f, 126f, 112f, p)
        p.shader = null
        p.color = 0x553D2A66
        canvas.drawOval(RectF(48f, 239f, 172f, 254f), p)
        p.color = 0x558B5CF6
        canvas.drawOval(RectF(65f, 242f, 155f, 249f), p)

        canvas.save()
        canvas.translate(0f, bob)
        // Legs and shoes.
        fill(canvas, 0xFF28304F.toInt(), 86f, 190f, 132f, 244f, 0xFF151B32.toInt())
        canvas.drawRoundRect(RectF(87f, 190f, 105f, 239f), 9f, 9f, p)
        canvas.drawRoundRect(RectF(115f, 190f, 133f, 239f), 9f, 9f, p)
        p.shader = null
        p.color = 0xFF17172B.toInt()
        canvas.drawRoundRect(RectF(78f, 235f, 108f, 247f), 7f, 7f, p)
        canvas.drawRoundRect(RectF(111f, 235f, 141f, 247f), 7f, 7f, p)

        // Arms, with a small idle wave.
        val armWave = if (talking) sin(phase * Math.PI * 2).toFloat() * 7f else sin(phase * Math.PI * 2).toFloat() * 2f
        p.color = 0xFFE7B99F.toInt()
        canvas.save()
        canvas.rotate(-7f + armWave, 78f, 151f)
        canvas.drawRoundRect(RectF(61f, 126f, 79f, 190f), 9f, 9f, p)
        canvas.drawCircle(70f, 190f, 8f, p)
        canvas.restore()
        canvas.save()
        canvas.rotate(7f - armWave, 142f, 151f)
        canvas.drawRoundRect(RectF(141f, 126f, 159f, 190f), 9f, 9f, p)
        canvas.drawCircle(150f, 190f, 8f, p)
        canvas.restore()

        // Torso with a glossy shaded surface.
        fill(canvas, if (isFemale) 0xFF9A65E8.toInt() else 0xFF4E8FEA.toInt(), 80f, 128f, 140f, 205f,
            if (isFemale) 0xFF45246F.toInt() else 0xFF203D75.toInt())
        canvas.drawRoundRect(RectF(78f, 119f, 142f, 202f), 22f, 22f, p)
        p.shader = null
        p.color = 0x66FFFFFF
        canvas.drawRoundRect(RectF(88f, 127f, 96f, 184f), 4f, 4f, p)
        p.color = 0xFFE7B99F.toInt()
        canvas.drawRoundRect(RectF(100f, 101f, 120f, 132f), 8f, 8f, p)

        // Head and ears.
        p.shader = LinearGradient(70f, 48f, 148f, 120f, 0xFFFFDCC5.toInt(), 0xFFD99F87.toInt(), Shader.TileMode.CLAMP)
        canvas.drawOval(RectF(68f, 35f, 152f, 128f), p)
        p.shader = null
        p.color = 0xFFE7B99F.toInt()
        canvas.drawOval(RectF(63f, 76f, 76f, 96f), p)
        canvas.drawOval(RectF(144f, 76f, 157f, 96f), p)

        // Hair silhouette and fringe.
        p.color = if (isFemale) 0xFF24172E.toInt() else 0xFF171923.toInt()
        val hair = Path().apply {
            moveTo(68f, 84f); cubicTo(61f, 42f, 79f, 20f, 111f, 22f)
            cubicTo(148f, 20f, 161f, 49f, 151f, 88f)
            cubicTo(143f, 66f, 136f, 57f, 122f, 53f)
            cubicTo(108f, 67f, 89f, 66f, 68f, 84f); close()
        }
        canvas.drawPath(hair, p)
        if (isFemale) {
            canvas.drawRoundRect(RectF(139f, 76f, 151f, 160f), 7f, 7f, p)
            canvas.drawRoundRect(RectF(69f, 77f, 81f, 151f), 7f, 7f, p)
        } else {
            p.color = 0xFF34273B.toInt()
            canvas.drawOval(RectF(77f, 19f, 143f, 48f), p)
        }

        // Face: blink, brows, eyes, nose and expressive mouth.
        p.color = 0xFF593B38.toInt()
        canvas.drawRoundRect(RectF(83f, 68f, 99f, 71f), 2f, 2f, p)
        canvas.drawRoundRect(RectF(121f, 68f, 137f, 71f), 2f, 2f, p)
        p.color = 0xFF241D2C.toInt()
        if (blink) {
            p.strokeWidth = 2.4f
            p.style = Paint.Style.STROKE
            canvas.drawLine(84f, 81f, 99f, 81f, p)
            canvas.drawLine(121f, 81f, 136f, 81f, p)
            p.style = Paint.Style.FILL
        } else {
            canvas.drawOval(RectF(85f, 76f, 98f, 88f), p)
            canvas.drawOval(RectF(122f, 76f, 135f, 88f), p)
            p.color = 0xFFFFFFFF.toInt()
            canvas.drawCircle(91f, 79f, 2.3f, p)
            canvas.drawCircle(128f, 79f, 2.3f, p)
        }
        p.color = 0xFFB97870.toInt()
        canvas.drawOval(RectF(106f, 88f, 114f, 99f), p)
        p.color = 0xFF9C4F69.toInt()
        if (talking) {
            val open = 5f + (sin(phase * Math.PI * 8).toFloat() + 1f) * 3f
            canvas.drawOval(RectF(101f, 105f, 119f, 105f + open), p)
            p.color = 0xFFFFD9E3.toInt()
            canvas.drawRoundRect(RectF(104f, 106f, 116f, 109f), 2f, 2f, p)
        } else {
            p.strokeWidth = 2.2f
            p.style = Paint.Style.STROKE
            val smile = Path().apply { moveTo(101f, 108f); quadTo(110f, 116f, 119f, 108f) }
            canvas.drawPath(smile, p)
            p.style = Paint.Style.FILL
        }
        canvas.restore()
        canvas.restore()
    }
}
