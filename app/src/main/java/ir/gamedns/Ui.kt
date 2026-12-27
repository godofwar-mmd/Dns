package ir.gamedns

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View

val CYAN = Color.rgb(34, 225, 245)
val VIOLET = Color.rgb(139, 70, 245)

class Chart(c: Context, private val values: List<Long>) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 6f }
    override fun onDraw(cv: Canvas) {
        if (values.size < 2) return
        val top = maxOf(values.maxOf { it }, 1L).toFloat()
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = 8f + i * (width - 16f) / (values.size - 1)
            val y = height - 8f - v / top * (height - 16f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        p.shader = LinearGradient(0f, 0f, width.toFloat(), 0f, CYAN, VIOLET, Shader.TileMode.CLAMP)
        cv.drawPath(path, p)
    }
}

/** Power button with breathing neon rings. */
class Ring(c: Context) : View(c) {
    var title = ""
    var on = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(cv: Canvas) {
        val x = width / 2f; val y = height / 2f; val r = minOf(x, y)
        val beat = (Math.sin(android.os.SystemClock.uptimeMillis() / 500.0).toFloat() + 1) / 2
        p.shader = null; p.style = Paint.Style.FILL
        for (i in 3 downTo 1) {
            p.color = Color.argb(if (on) (14 + beat * 14).toInt() else 10, 80, 160, 255)
            cv.drawCircle(x, y, r * (0.62f + i * 0.1f + if (on) beat * 0.04f else 0f), p)
        }
        p.color = Color.rgb(20, 24, 46); cv.drawCircle(x, y, r * 0.62f, p)
        p.shader = LinearGradient(x - r, y - r, x + r, y + r, CYAN, VIOLET, Shader.TileMode.CLAMP)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.045f
        cv.drawCircle(x, y, r * 0.62f, p)
        val s = r * 0.17f; val top = y - r * 0.17f
        cv.drawArc(x - s, top - s, x + s, top + s, -55f, 290f, false, p)
        cv.drawLine(x, top - s * 1.25f, x, top - s * 0.15f, p)
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.textSize = r * 0.14f; p.isFakeBoldText = true
        cv.drawText(title, x, y + r * 0.31f, p)
        postInvalidateDelayed(33)
    }
}

/** Floating iOS-style tab bar; tab 0 is on the right. */
class NavBar(c: Context, private val pick: (Int) -> Unit) : View(c) {
    private val labels = listOf("خانه", "سرورها", "آمار")
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var pos = 0f
    var current = 0
        set(v) {
            if (field == v) return
            field = v
            android.animation.ValueAnimator.ofFloat(pos, v.toFloat()).apply {
                duration = 320; interpolator = android.view.animation.OvershootInterpolator(1.2f)
                addUpdateListener { pos = it.animatedValue as Float; invalidate() }
            }.start()
        }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val cell = w / 3
        p.color = Color.argb(45, 255, 255, 255); cv.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, p)
        val left = w - (pos + 1) * cell
        p.color = Color.argb(55, 255, 255, 255)
        cv.drawRoundRect(left + 8, 8f, left + cell - 8, h - 8, h / 2, h / 2, p)
        p.textAlign = Paint.Align.CENTER
        for (i in 0..2) {
            val x = w - (i + 0.5f) * cell; val y = h * 0.36f; val s = h * 0.13f
            p.color = if (i == current) CYAN else Color.rgb(170, 175, 200)
            when (i) {
                0 -> {
                    val roof = Path().apply { moveTo(x - s * 1.3f, y); lineTo(x, y - s * 1.2f); lineTo(x + s * 1.3f, y); close() }
                    cv.drawPath(roof, p); cv.drawRect(x - s * .8f, y - 1, x + s * .8f, y + s, p)
                }
                1 -> for (k in 0..1) cv.drawRoundRect(x - s * 1.2f, y - s + k * s * 1.2f, x + s * 1.2f, y - s + k * s * 1.2f + s * .8f, 6f, 6f, p)
                else -> for (k in 0..2) cv.drawRoundRect(x - s * 1.2f + k * s * .95f, y + s - s * (k + 1) * .7f, x - s * .65f + k * s * .95f, y + s, 4f, 4f, p)
            }
            p.textSize = h * 0.18f; cv.drawText(labels[i], x, h * 0.82f, p)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) pick((((width - e.x) / (width / 3f)).toInt()).coerceIn(0, 2))
        return true
    }
}

/** iOS-style switch (display only; the whole row is clickable). */
class Toggle(c: Context, private val on: Boolean) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.color = if (on) Color.rgb(52, 199, 89) else Color.rgb(75, 78, 100)
        cv.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, p)
        p.color = Color.WHITE
        cv.drawCircle(if (on) w - h / 2 else h / 2, h / 2, h / 2 - 4, p)
    }
}
