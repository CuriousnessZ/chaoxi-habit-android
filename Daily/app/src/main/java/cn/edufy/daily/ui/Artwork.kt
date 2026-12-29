package cn.edufy.daily.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import java.time.LocalDate
import kotlin.math.min

internal enum class Symbol { BACK, NEXT, BELL, ADD, TICK, BARS, CLOCK, LEAF }

// Each icon is drawn in a 24 × 24 coordinate system.
internal class Glyph(
    context: Context, private val symbol: Symbol, tint: Int = Colors.ink
) : View(context) {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tint
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = if (symbol == Symbol.TICK) 2.7f else 2f
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        val w = this@Glyph.width
        val h = this@Glyph.height
        val factor = min(w - paddingLeft - paddingRight, h - paddingTop - paddingBottom) / 24f
        save()
        translate(w / 2f - 12 * factor, h / 2f - 12 * factor)
        scale(factor, factor)
        val path = Path()
        when (symbol) {
            Symbol.BACK -> {
                path.moveTo(10f, 5f); path.lineTo(3f, 12f); path.lineTo(10f, 19f)
                path.moveTo(3f, 12f); path.lineTo(21f, 12f)
            }
            Symbol.NEXT -> {
                path.moveTo(9f, 6f); path.lineTo(15f, 12f); path.lineTo(9f, 18f)
            }
            Symbol.ADD -> {
                path.moveTo(4f, 12f); path.lineTo(20f, 12f)
                path.moveTo(12f, 4f); path.lineTo(12f, 20f)
            }
            Symbol.BELL -> {
                path.moveTo(5f, 11f)
                path.cubicTo(5f, 0f, 19f, 0f, 19f, 11f)
                path.quadTo(19f, 15f, 21f, 17f)
                path.lineTo(3f, 17f)
                path.quadTo(5f, 15f, 5f, 11f)
                path.moveTo(10f, 20f); path.quadTo(12f, 23f, 14f, 20f)
                path.moveTo(12f, 2f); path.lineTo(12f, 3f)
            }
            Symbol.TICK -> {
                path.moveTo(4f, 12f); path.lineTo(10f, 18f); path.lineTo(20f, 6f)
            }
            Symbol.BARS -> {
                for ((x, y) in listOf(5f to 15f, 12f to 5f, 19f to 10f)) {
                    path.moveTo(x, 20f); path.lineTo(x, y)
                }
            }
            Symbol.CLOCK -> {
                drawCircle(12f, 12f, 9f, pen)
                path.moveTo(12f, 7f); path.lineTo(12f, 12f); path.lineTo(16f, 14f)
            }
            Symbol.LEAF -> {
                path.moveTo(5f, 18f)
                path.quadTo(-1f, 6f, 21f, 3f)
                path.quadTo(22f, 24f, 5f, 18f)
                path.moveTo(3f, 21f); path.lineTo(15f, 10f)
            }
        }
        drawPath(path, pen)
        restore()
    }
}

// A small sunrise illustration shared by the dashboard and habit editor.
internal class Sunrise(context: Context) : View(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) = with(canvas) {
        val w = this@Sunrise.width
        val h = this@Sunrise.height
        val factor = min(w / 120f, h / 100f)
        save()
        translate((w - factor * 120) / 2, (h - factor * 100) / 2)
        scale(factor, factor)
        ink.color = 0x35FFE4A5
        drawCircle(69f, 45f, 36f, ink)
        ink.color = Colors.orange
        drawCircle(69f, 45f, 24f, ink)
        ink.color = 0xFF92C9A4.toInt()
        drawPath(Path().apply {
            moveTo(1f, 75f)
            quadTo(25f, 17f, 81f, 64f)
            lineTo(95f, 84f)
            quadTo(51f, 96f, 1f, 75f)
        }, ink)
        ink.color = 0xFF4A9D7E.toInt()
        drawPath(Path().apply {
            moveTo(28f, 84f)
            quadTo(109f, 16f, 119f, 72f)
            quadTo(94f, 100f, 28f, 84f)
        }, ink)
        ink.color = 0xFFFFE6BA.toInt()
        ink.style = Paint.Style.STROKE
        ink.strokeCap = Paint.Cap.ROUND
        ink.strokeWidth = 1.9f
        drawPath(Path().apply {
            moveTo(13f, 21f)
            quadTo(19f, 21f, 22f, 26f)
            quadTo(24f, 20f, 31f, 19f)
            moveTo(29f, 9f)
            quadTo(33f, 9f, 35f, 12f)
            quadTo(37f, 8f, 41f, 8f)
        }, ink)
        ink.style = Paint.Style.FILL
        restore()
    }
}

internal class HeatMap(
    context: Context, private val today: Long, private val created: Long,
    private val checked: Set<Long>, private val tint: Int
) : View(context) {
    private val weeks = 12
    private val start = today - (LocalDate.ofEpochDay(today).dayOfWeek.value - 1) - 7 * (weeks - 1)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labels = "一二三四五六日"
    private val unavailable = 0xFFF6F6F3.toInt()

    init {
        contentDescription = "近十二周打卡热力图，累计打卡 ${checked.count { it in start..today }} 天"
    }

    override fun onDraw(canvas: Canvas) {
        val left = dp(20).toFloat()
        val top = dp(22).toFloat()
        val stepX = (width - left) / weeks
        val stepY = (height - top) / 7
        val gap = dp(2).toFloat()
        ink.textSize = dp(11).toFloat()
        for (row in 0..6) {
            ink.color = Colors.muted
            canvas.drawText(labels[row].toString(), 0f, top + (row + .5f) * stepY + ink.textSize * .36f, ink)
        }
        // Grey slots are valid but unmarked. Future days and dates before creation stay pale.
        val cell = RectF()
        for (column in 0 until weeks) {
            val monday = start + 7L * column
            val x = left + column * stepX
            if (column % 4 == 0) {
                val date = LocalDate.ofEpochDay(monday)
                ink.color = Colors.muted
                canvas.drawText("${date.monthValue}/${date.dayOfMonth}", x, ink.textSize, ink)
            }
            for (row in 0..6) {
                val day = monday + row
                val y = top + row * stepY
                ink.color = when {
                    day !in created..today -> unavailable
                    day in checked -> tint
                    else -> Colors.line
                }
                cell.set(x + gap, y + gap, x + stepX - gap, y + stepY - gap)
                canvas.drawRoundRect(cell, 2 * gap, 2 * gap, ink)
            }
        }
    }
}
