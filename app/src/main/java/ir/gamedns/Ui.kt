package ir.gamedns

import android.content.Context
import android.graphics.*
import android.view.View

val CYAN = Color.rgb(34, 225, 245)
val VIOLET = Color.rgb(139, 70, 245)

/** Concentric neon rings around the connect label. */
class Ring(c: Context) : View(c) {
    var title = ""
    var on = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(cv: Canvas) {
        val x = width / 2f; val y = height / 2f; val r = minOf(x, y)
        p.style = Paint.Style.STROKE; p.shader = null; p.strokeWidth = 3f
        for (i in 0..2) { p.color = Color.argb(if (on) 90 - i * 25 else 35, 90, 150, 250); cv.drawCircle(x, y, r * (0.74f + i * 0.11f), p) }
        p.shader = LinearGradient(x - r, y - r, x + r, y + r, CYAN, VIOLET, Shader.TileMode.CLAMP)
        p.strokeWidth = r * 0.05f; p.alpha = if (on) 255 else 120
        cv.drawCircle(x, y, r * 0.62f, p)
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.textSize = r * 0.17f
        cv.drawText(title, x, y + p.textSize / 3, p)
    }
}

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
