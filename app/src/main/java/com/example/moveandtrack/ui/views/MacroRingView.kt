package com.example.moveandtrack.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

class MacroRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val backgroundPaint = Paint().apply {
        color = 0xFF555555.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 20f
        isAntiAlias = true
    }

    private val proteinPaint = Paint().apply {
        color = 0xFF4FC3F7.toInt() // blue
        style = Paint.Style.STROKE
        strokeWidth = 20f
        isAntiAlias = true
    }

    private val carbsPaint = Paint().apply {
        color = 0xFFFFB74D.toInt() // orange
        style = Paint.Style.STROKE
        strokeWidth = 20f
        isAntiAlias = true
    }

    private val fatsPaint = Paint().apply {
        color = 0xFFBA68C8.toInt() // purple
        style = Paint.Style.STROKE
        strokeWidth = 20f
        isAntiAlias = true
    }

    private var protein = 0f
    private var carbs = 0f
    private var fats = 0f

    fun setMacros(p: Double, c: Double, f: Double) {
        protein = p.toFloat()
        carbs = c.toFloat()
        fats = f.toFloat()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val size = min(width, height).toFloat()
        val radius = size / 2 - 20
        val left = width / 2 - radius
        val top = height / 2 - radius
        val right = width / 2 + radius
        val bottom = height / 2 + radius

        // Draw empty background ring
        canvas.drawArc(left, top, right, bottom, 0f, 360f, false, backgroundPaint)

        val total = protein + carbs + fats
        if (total == 0f) return

        var startAngle = -90f

        val proteinAngle = 360f * (protein / total)
        canvas.drawArc(left, top, right, bottom, startAngle, proteinAngle, false, proteinPaint)
        startAngle += proteinAngle

        val carbsAngle = 360f * (carbs / total)
        canvas.drawArc(left, top, right, bottom, startAngle, carbsAngle, false, carbsPaint)
        startAngle += carbsAngle

        val fatsAngle = 360f * (fats / total)
        canvas.drawArc(left, top, right, bottom, startAngle, fatsAngle, false, fatsPaint)
    }
}