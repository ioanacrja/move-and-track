package com.example.moveandtrack.ui.views

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import java.text.SimpleDateFormat
import java.util.*

class SupplementCalendarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    data class CalendarData(
        val allDays: List<String>,                       // "yyyy-MM-dd", oldest → newest
        val supplementNames: List<String>,               // most-used first
        val supplementsByDay: Map<String, Set<String>>   // dateKey → set of supplement names
    )

    private var data: CalendarData? = null
    private val dp by lazy { resources.displayMetrics.density }

    private val dotPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9B59B6")
            style = Paint.Style.FILL
        }
    }

    private val emptyDotPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#333333")
            style = Paint.Style.FILL
        }
    }

    private val labelPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCCCCC")
            textSize = 10f * dp
            textAlign = Paint.Align.RIGHT
        }
    }

    private val weekLabelPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#666666")
            textSize = 9f * dp
            textAlign = Paint.Align.LEFT
        }
    }

    private val gridPaint by lazy {
        Paint().apply {
            color = Color.parseColor("#2E2E2E")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
    }

    fun setData(calendarData: CalendarData) {
        data = calendarData
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val dp = resources.displayMetrics.density
        val numRows = data?.supplementNames?.size ?: 0
        val h = (8f * dp + numRows * 22f * dp + 28f * dp)
            .toInt()
            .coerceAtLeast((60f * dp).toInt())
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), resolveSize(h, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val dp = dp
        val d = data

        if (d == null || d.supplementNames.isEmpty()) {
            weekLabelPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("No supplements logged in the past 8 weeks", width / 2f, height / 2f, weekLabelPaint)
            return
        }

        val labelWidth = 90f * dp
        val rightPad = 4f * dp
        val topPad = 8f * dp
        val rowHeight = 22f * dp
        val chartLeft = labelWidth
        val chartRight = width - rightPad
        val chartWidth = chartRight - chartLeft
        val numDays = d.allDays.size.coerceAtLeast(1)
        val cellSize = chartWidth / numDays
        val dotRadius = (cellSize / 2f - dp * 0.5f).coerceIn(2f * dp, 6f * dp)

        // Week separator lines
        val gridBottom = topPad + d.supplementNames.size * rowHeight
        for (weekIdx in 0..numDays / 7) {
            val x = chartLeft + weekIdx * 7 * cellSize
            canvas.drawLine(x, topPad, x, gridBottom, gridPaint)
        }

        // Rows: one per supplement
        d.supplementNames.forEachIndexed { rowIdx, name ->
            val cy = topPad + rowIdx * rowHeight + rowHeight / 2f

            // Label
            canvas.drawText(name, labelWidth - 6f * dp, cy + labelPaint.textSize * 0.35f, labelPaint)

            // Day dots
            d.allDays.forEachIndexed { dayIdx, dateKey ->
                val cx = chartLeft + dayIdx * cellSize + cellSize / 2f
                val used = d.supplementsByDay[dateKey]?.contains(name) == true
                canvas.drawCircle(cx, cy, dotRadius, if (used) dotPaint else emptyDotPaint)
            }
        }

        // Week labels along the bottom
        val labelY = gridBottom + 18f * dp
        val dateFmt = SimpleDateFormat("MMM d", Locale.getDefault())
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        for (weekIdx in 0 until numDays / 7) {
            val dayIdx = weekIdx * 7
            val cx = chartLeft + dayIdx * cellSize
            val date = try { keyFmt.parse(d.allDays[dayIdx]) } catch (e: Exception) { null }
            if (date != null) canvas.drawText(dateFmt.format(date), cx + 2f * dp, labelY, weekLabelPaint)
        }
    }
}
