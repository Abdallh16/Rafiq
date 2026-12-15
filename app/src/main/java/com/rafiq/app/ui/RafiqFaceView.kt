package com.rafiq.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.RadialGradient
import android.graphics.Color
import android.util.AttributeSet
import android.view.View
import com.google.android.material.color.MaterialColors

/**
 * Rafiq. Drawn in code: a soft, calm face with a warm ring, brows and a small smile.
 * No image assets, so it stays crisp at any size and costs nothing in the APK.
 */
class RafiqFaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    /** 0 calm, 1 happy, 2 proud. The face reacts to what the student actually did. */
    var mood: Int = 0
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val primaryContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryContainer, Color.LTGRAY)
    private val onPrimaryContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimaryContainer, Color.BLACK)
    private val primary = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary, Color.DKGRAY)

    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = primary
        alpha = 60
    }
    private val head = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryContainer }
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = onPrimaryContainer }
    private val cheek = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary; alpha = 70 }
    private val smile = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = onPrimaryContainer
    }
    private val arc = RectF()

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val r = minOf(w, h) / 2f
        shade.shader = RadialGradient(
            w * 0.35f, h * 0.3f, r * 1.1f,
            intArrayOf(withAlpha(Color.WHITE, 70), withAlpha(Color.WHITE, 0)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = minOf(w, h) / 2f
        val cx = w / 2f
        val cy = h / 2f

        ring.strokeWidth = r * 0.06f
        canvas.drawCircle(cx, cy, r * 0.96f, ring)

        canvas.drawCircle(cx, cy, r * 0.82f, head)
        canvas.drawCircle(cx, cy, r * 0.82f, shade)

        val eyeR = r * 0.10f
        val eyeY = cy - r * 0.14f
        val eyeDx = r * 0.28f
        if (mood == 2) {
            val lid = Paint(ink).apply {
                style = Paint.Style.STROKE
                strokeWidth = r * 0.06f
                strokeCap = Paint.Cap.ROUND
            }
            arc.set(cx - eyeDx - r * 0.12f, eyeY - r * 0.08f, cx - eyeDx + r * 0.12f, eyeY + r * 0.10f)
            canvas.drawArc(arc, 200f, 140f, false, lid)
            arc.set(cx + eyeDx - r * 0.12f, eyeY - r * 0.08f, cx + eyeDx + r * 0.12f, eyeY + r * 0.10f)
            canvas.drawArc(arc, 200f, 140f, false, lid)
        } else {
            canvas.drawCircle(cx - eyeDx, eyeY, eyeR, ink)
            canvas.drawCircle(cx + eyeDx, eyeY, eyeR, ink)
        }

        val brow = Paint(ink).apply {
            style = Paint.Style.STROKE
            strokeWidth = r * 0.055f
            strokeCap = Paint.Cap.ROUND
        }
        arc.set(cx - eyeDx - r * 0.16f, eyeY - r * 0.30f, cx - eyeDx + r * 0.16f, eyeY - r * 0.10f)
        canvas.drawArc(arc, 200f, 140f, false, brow)
        arc.set(cx + eyeDx - r * 0.16f, eyeY - r * 0.30f, cx + eyeDx + r * 0.16f, eyeY - r * 0.10f)
        canvas.drawArc(arc, 200f, 140f, false, brow)

        canvas.drawCircle(cx - r * 0.46f, cy + r * 0.12f, r * 0.11f, cheek)
        canvas.drawCircle(cx + r * 0.46f, cy + r * 0.12f, r * 0.11f, cheek)

        smile.strokeWidth = r * 0.075f
        when (mood) {
            2 -> {
                arc.set(cx - r * 0.34f, cy - r * 0.02f, cx + r * 0.34f, cy + r * 0.50f)
                canvas.drawArc(arc, 20f, 140f, false, smile)
            }
            1 -> {
                arc.set(cx - r * 0.30f, cy + r * 0.02f, cx + r * 0.30f, cy + r * 0.44f)
                canvas.drawArc(arc, 25f, 130f, false, smile)
            }
            else -> {
                arc.set(cx - r * 0.24f, cy + r * 0.10f, cx + r * 0.24f, cy + r * 0.34f)
                canvas.drawArc(arc, 30f, 120f, false, smile)
            }
        }
    }
}
