package com.example.moveandtrack.ui.views

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import java.text.SimpleDateFormat
import java.util.*

data class ExerciseSetPoint(val dateMs: Long, val setNumber: Int, val value: Double)

enum class ExerciseChartMode { STRENGTH_WEIGHT, STRENGTH_REPS, CARDIO_TIME, CARDIO_DISTANCE }

data class ExerciseProgressData(
    val exerciseName: String,
    val mode: ExerciseChartMode,
    val points: List<ExerciseSetPoint>
)

class ExerciseProgressChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        val SET_COLORS = listOf(
            Color.parseColor("#4A90E2"),
            Color.parseColor("#45ba4b"),
            Color.parseColor("#E2844A"),
            Color.parseColor("#9B59B6"),
            Color.parseColor("#E91E63")
        )
    }

    private var data: ExerciseProgressData? = null
    private var seriesBySet: Map<Int, List<ExerciseSetPoint>> = emptyMap()
    private var allDates: List<Long> = emptyList()

    private val dp by lazy { resources.displayMetrics.density }

    private val emptyTextPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#666666")
            textSize = 13f * dp
            textAlign = Paint.Align.CENTER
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

    private val legendTextPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#AAAAAA")
            textSize = 11f * dp
        }
    }

    fun setData(d: ExerciseProgressData) {
        data = d
        seriesBySet = d.points.groupBy { it.setNumber }
            .mapValues { (_, pts) -> pts.sortedBy { it.dateMs } }
        allDates = d.points.map { it.dateMs }.distinct().sorted()
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val dp = resources.displayMetrics.density
        val setCount = seriesBySet.size.coerceAtLeast(1)
        val total = (220f * dp + (setCount * 20 + 44) * dp).toInt()
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), resolveSize(total, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val dp = dp
        val d = data

        if (d == null || d.points.isEmpty()) {
            canvas.drawText("No history data yet", width / 2f, height / 2f, emptyTextPaint)
            return
        }

        val chartL = 52f * dp
        val chartR = width - 14f * dp
        val chartT = 14f * dp
        val setCount = seriesBySet.size
        val legendH = (setCount * 20 + 44) * dp
        val chartB = height - legendH
        val chartW = chartR - chartL
        val chartH = chartB - chartT

        // Y range
        val allValues = d.points.map { it.value }
        val rawMin = allValues.minOrNull() ?: 0.0
        val rawMax = allValues.maxOrNull() ?: 1.0
        val range = (rawMax - rawMin).coerceAtLeast(1.0)
        val pad = range * 0.20
        val yMin = rawMin - pad
        val yMax = rawMax + pad
        fun toY(v: Double) = (chartB - ((v - yMin) / (yMax - yMin) * chartH)).toFloat()

        // X positions — use discrete positions for unique workout dates
        val xPositions: Map<Long, Float> = when {
            allDates.isEmpty() -> emptyMap()
            allDates.size == 1 -> mapOf(allDates[0] to chartL + chartW / 2f)
            else -> {
                val tFirst = allDates.first().toDouble()
                val tSpan = (allDates.last().toDouble() - tFirst).coerceAtLeast(1.0)
                allDates.associateWith { t -> (chartL + ((t - tFirst) / tSpan * chartW)).toFloat() }
            }
        }

        // Grid + Y labels
        val gridSteps = listOf(yMin, yMin + range / 3, yMin + 2 * range / 3, yMax)
        gridSteps.forEach { v ->
            val y = toY(v)
            canvas.drawLine(chartL, y, chartR, y, gridPaint)
            val label = when (d.mode) {
                ExerciseChartMode.STRENGTH_WEIGHT -> "%.1f".format(v)
                ExerciseChartMode.STRENGTH_REPS   -> "%.0f".format(v)
                ExerciseChartMode.CARDIO_TIME     -> "%.1f".format(v)
                ExerciseChartMode.CARDIO_DISTANCE -> "%.2f".format(v)
            }
            canvas.drawText(label, chartL - 5f * dp, y + 4f * dp, yLabelPaint)
        }

        // Series
        val sortedSets = seriesBySet.keys.sorted()
        sortedSets.forEachIndexed { colorIdx, setNum ->
            val pts = seriesBySet[setNum] ?: return@forEachIndexed
            val color = SET_COLORS[colorIdx % SET_COLORS.size]

            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.STROKE
                strokeWidth = 2.5f * dp
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.FILL
            }
            val dotOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = Color.parseColor("#222222")
                style = Paint.Style.FILL
            }

            if (pts.size >= 2) {
                val path = Path()
                pts.forEachIndexed { i, p ->
                    val x = xPositions[p.dateMs] ?: return@forEachIndexed
                    val y = toY(p.value)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                canvas.drawPath(path, linePaint)
            }

            pts.forEach { p ->
                val x = xPositions[p.dateMs] ?: return@forEach
                val y = toY(p.value)
                canvas.drawCircle(x, y, 6f * dp, dotOutline)
                canvas.drawCircle(x, y, 4f * dp, dotFill)
            }
        }

        // X-axis date labels
        val dateFmt = SimpleDateFormat("MMM d", Locale.getDefault())
        val minGap = 56f * dp
        var lastLabelX = Float.MIN_VALUE
        allDates.forEach { t ->
            val x = xPositions[t] ?: return@forEach
            if (x - lastLabelX >= minGap) {
                canvas.drawText(dateFmt.format(Date(t)), x, chartB + 22f * dp, axisLabelPaint)
                lastLabelX = x
            }
        }

        // Legend
        var legendY = chartB + 44f * dp
        sortedSets.forEachIndexed { colorIdx, setNum ->
            val color = SET_COLORS[colorIdx % SET_COLORS.size]
            val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
            canvas.drawCircle(chartL + 5f * dp, legendY - 4f * dp, 5f * dp, dotP)
            canvas.drawText("Set $setNum", chartL + 16f * dp, legendY, legendTextPaint)
            legendY += 20f * dp
        }
    }
}
