package cn.edufy.week

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.View

internal val ink = 0xFF202747.toInt()
internal val indigo = 0xFF4353AB.toInt()
internal val softInk = 0xFF636B83.toInt()
internal val amber = 0xFFC35417.toInt()
internal val paper = 0xFFF7F7F3.toInt()
internal val pale = 0xFFE2E6F5.toInt()
internal val white = 0xFFFFFFFF.toInt()
internal val weekdays = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

internal class WeekChart(context: Context, private val report: WeekReport) : View(context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val density = resources.displayMetrics.density
    private val textPx = 12f * resources.displayMetrics.scaledDensity

    init {
        contentDescription = report.days.mapIndexed { index, day ->
            weekdays[index] + if (day.planned > 0) " 打卡 " + day.done + " 次，应打卡 " + day.planned + " 次"
            else " 无计划"
        }.joinToString("，")
    }

    override fun onDraw(canvas: Canvas) {
        val cell = width / 7f
        val radius = minOf(10f * density, cell * .29f)
        val baseline = height - textPx * 2.2f
        val unit = (baseline - textPx * 1.7f).coerceAtLeast(0f) /
            report.days.maxOf { it.planned }.coerceAtLeast(1)

        // 浅色柱表示当天的全部计划，实色柱覆盖已完成部分，两者使用同一刻度。
        report.days.forEachIndexed { index, day ->
            val x = cell * (index + .5f)
            val today = day.date == report.today
            val top = baseline - day.planned * unit
            brush.color = pale
            if (day.planned == 0) {
                canvas.drawCircle(x, baseline - 2f * density, 2f * density, brush)
            } else {
                canvas.drawRoundRect(x - radius, top, x + radius, baseline, radius, radius, brush)
                brush.color = indigo
                if (day.done > 0) canvas.drawRoundRect(
                    x - radius, baseline - day.done * unit, x + radius, baseline, radius, radius, brush
                )
            }

            brush.color = if (day.planned > 0) ink else softInk
            val value = if (day.planned == 0) "—" else day.done.toString()
            brush.textSize = textPx
            if (brush.measureText(value) > cell * .9f) brush.textSize *= cell * .9f / brush.measureText(value)
            canvas.drawText(value, x, top - .55f * textPx, brush)
            brush.textSize = minOf(textPx, cell * .42f)
            brush.color = if (today) amber else softInk
            canvas.drawText(if (today) "今天" else weekdays[index], x, height - .4f * textPx, brush)
        }
    }
}

// 周报插画采用相对坐标绘制，太阳与山形随卡片可用空间缩放。
internal class Sunrise(context: Context) : View(context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val back = Path().apply {
        moveTo(0f, 71f)
        cubicTo(38f, 38f, 58f, 86f, 120f, 38f)
        lineTo(120f, 84f)
        lineTo(0f, 84f)
        close()
    }
    private val front = Path().apply {
        moveTo(0f, 75f)
        cubicTo(51f, 92f, 72f, 29f, 120f, 63f)
        lineTo(120f, 84f)
        lineTo(0f, 84f)
        close()
    }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(canvas: Canvas) {
        val ratio = minOf(width / 120f, height / 84f)
        canvas.scale(ratio, ratio, width.toFloat(), height.toFloat())
        canvas.translate(width - 120f, height - 84f)
        brush.color = 0x1AFFFFFF
        canvas.drawCircle(66f, 47f, 43f, brush)
        canvas.drawCircle(66f, 47f, 34f, brush)
        brush.color = 0xFFFFBE74.toInt()
        canvas.drawCircle(66f, 47f, 25f, brush)
        brush.color = 0xFF7B87D4.toInt()
        canvas.drawPath(back, brush)
        brush.color = 0xFF525FB1.toInt()
        canvas.drawPath(front, brush)
        brush.color = 0xFFFFE1AC.toInt()
        brush.strokeWidth = 1.6f
        brush.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(13f, 32f, 23f, 32f, brush)
        canvas.drawLine(18f, 27f, 18f, 37f, brush)
        canvas.drawCircle(34f, 12f, 1.5f, brush)
        canvas.drawCircle(105f, 32f, 1.6f, brush)
    }
}
