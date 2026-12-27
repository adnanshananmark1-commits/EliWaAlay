package com.eliwaalay.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/**
 * Lightweight flat-2D donut chart showing spending breakdown per category.
 * Zero external dependencies; crisp on high-DPI screens and respects Light/Dark themes.
 */
class SpendingChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class Slice(val label: String, val value: Float, val color: Int)

    private var slices: List<Slice> = emptyList()
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x22888888
    }
    private val rect = RectF()

    fun setData(data: List<Slice>) {
        slices = data.filter { it.value > 0f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = minOf(width, height).toFloat()
        val stroke = (size * 0.19f).coerceAtLeast(14f)
        val pad = stroke / 2f + 4f
        rect.set(
            (width - size) / 2f + pad,
            (height - size) / 2f + pad,
            (width + size) / 2f - pad,
            (height + size) / 2f - pad
        )
        arcPaint.strokeWidth = stroke
        trackPaint.strokeWidth = stroke

        val total = slices.sumOf { it.value.toDouble() }.toFloat()
        if (total <= 0f) {
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)
            return
        }

        var startAngle = -90f
        slices.forEach { s ->
            val sweep = (s.value / total) * 360f
            arcPaint.color = s.color
            canvas.drawArc(rect, startAngle, sweep, false, arcPaint)
            startAngle += sweep
        }
    }
}
