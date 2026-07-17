package com.example.moveandtrack.ui.views

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import java.text.SimpleDateFormat
import java.util.*

data class WeightPoint(val date: Long, val weight: Double)

class WeightLineChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var points: List<WeightPoint> = emptyList()

    private val dp by lazy { resources.displayMetrics.density }

    private val linePaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4A90E2")
            style = Paint.Style.STROKE
            strokeWidth = 3f * dp
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }

    private val dotPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4A90E2")
            style = Paint.Style.FILL
        }
    }

    private val dotOutlinePaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A2A2A")
            style = Paint.Style.FILL
        }
    }

    private val fillPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(26, 0x4A, 0x90, 0xE2)  // ~10% alpha blue
            style = Paint.Style.FILL
        }
    }

    private val axisLabelPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#888888")
            textSize = 10f * dp
            textAlign = Paint.Align.CENTER
        }
    }

    private val yLabelPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#888888")
            textSize = 10f * dp
            textAlign = Paint.Align.RIGHT
        }
    }

    private val gridPaint by lazy {
        Paint().apply {
            color = Color.parseColor("#333333")
            style = Paint.Style.STROKE
            strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(8f, 8f), 0f)
        }
    }

    fun setData(points: List<WeightPoint>) {
        this.points = points.sortedBy { it.date }
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = (200 * resources.displayMetrics.density).toInt()
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), resolveSize(h, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val dp = dp

        if (points.isEmpty()) {
            axisLabelPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("No weight data recorded yet", width / 2f, height / 2f, axisLabelPaint)
            return
        }

        if (points.size == 1) {
            val cx = width / 2f
            val cy = height / 2f
            canvas.drawCircle(cx, cy, 8f * dp, dotOutlinePaint)
            canvas.drawCircle(cx, cy, 6f * dp, dotPaint)
            axisLabelPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("%.1f kg".format(points[0].weight), cx, cy - 14f * dp, axisLabelPaint)
            return
        }

        // Chart region
        val chartLeft   = 52f * dp
        val chartRight  = width - 12f * dp
        val chartTop    = 16f * dp
        val chartBottom = height - 36f * dp
        val chartWidth  = chartRight - chartLeft
        val chartHeight = chartBottom - chartTop

        // Y-axis scaling
        val minW = points.minOf { it.weight }
        val maxW = points.maxOf { it.weight }
        val range = (maxW - minW).coerceAtLeast(2.0)
        val pad = range * 0.20
        val yMin = minW - pad
        val yMax = maxW + pad
        fun toY(w: Double) = (chartBottom - ((w - yMin) / (yMax - yMin) * chartHeight)).toFloat()

        // X-axis scaling
        val tFirst = points.first().date.toDouble()
        val tSpan = (points.last().date.toDouble() - tFirst).coerceAtLeast(1.0)
        fun toX(t: Long) = (chartLeft + ((t - tFirst) / tSpan * chartWidth)).toFloat()

        // Grid lines and Y-axis labels
        val gridValues = listOf(yMin, yMin + range / 3, yMin + 2 * range / 3, yMax)
        gridValues.forEach { w ->
            val y = toY(w)
            canvas.drawLine(chartLeft, y, chartRight, y, gridPaint)
            canvas.drawText("%.1f".format(w), chartLeft - 4f * dp, y + 4f * dp, yLabelPaint)
        }

        // Fill area under the line
        val fillPath = Path().apply {
            moveTo(toX(points.first().date), toY(points.first().weight))
            for (i in 1 until points.size) {
                lineTo(toX(points[i].date), toY(points[i].weight))
            }
            lineTo(toX(points.last().date), chartBottom)
            lineTo(chartLeft, chartBottom)
            close()
        }
        canvas.drawPath(fillPath, fillPaint)

        // Line
        val linePath = Path().apply {
            moveTo(toX(points.first().date), toY(points.first().weight))
            for (i in 1 until points.size) {
                lineTo(toX(points[i].date), toY(points[i].weight))
            }
        }
        canvas.drawPath(linePath, linePaint)

        // Dot markers
        points.forEach { p ->
            val x = toX(p.date)
            val y = toY(p.weight)
            canvas.drawCircle(x, y, 6f * dp, dotOutlinePaint)
            canvas.drawCircle(x, y, 4f * dp, dotPaint)
        }

        // X-axis date labels (skip overlapping ones)
        val dateFormat = SimpleDateFormat("MMM d", Locale.getDefault())
        val minLabelGap = 60f * dp
        var lastLabelX = Float.MIN_VALUE
        points.forEach { p ->
            val x = toX(p.date)
            if (x - lastLabelX >= minLabelGap) {
                axisLabelPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(
                    dateFormat.format(Date(p.date)),
                    x,
                    chartBottom + 22f * dp,
                    axisLabelPaint
                )
                lastLabelX = x
            }
        }
    }
}
