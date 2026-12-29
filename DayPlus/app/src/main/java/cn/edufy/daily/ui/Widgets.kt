package cn.edufy.daily.ui

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import kotlin.math.roundToInt

internal object Colors {
    val paper = 0xFFF6F6F0.toInt()
    val white = 0xFFFFFFFF.toInt()
    val ink = 0xFF173B34.toInt()
    val muted = 0xFF61756E.toInt()
    val line = 0xFFE2E8DF.toInt()
    val green = 0xFF14634E.toInt()
    val mint = 0xFFE0F1E5.toInt()
    val orange = 0xFFFFB66A.toInt()
    val danger = 0xFFAD453A.toInt()
    val palette = listOf(green, 0xFFC16628.toInt(), 0xFF376AA0.toInt(),
        0xFF9161A2.toInt(), 0xFFC64C65.toInt(), 0xFF728331.toInt())
    val colorNames = listOf("松绿", "柑橘", "海蓝", "丁香", "蔷薇", "抹茶")
    fun tint(color: Int) = ColorUtils.blendARGB(white, color, .12f)
}

internal fun View.dp(value: Int) = (resources.displayMetrics.density * value).roundToInt()
internal fun View.inset(x: Int, y: Int = x) = setPadding(dp(x), dp(y), dp(x), dp(y))

internal fun View.surface(
    fill: Int, radius: Int = 20, stroke: Int = 0, click: (() -> Unit)? = null
) {
    val shape = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
        if (stroke != 0) setStroke(dp(1), stroke)
    }
    background = if (click == null) shape else {
        isFocusable = true
        setOnClickListener { click() }
        RippleDrawable(ColorStateList.valueOf(0x231A422E), shape, null)
    }
}

// All positive sizes and margins in this file are in dp.
internal fun <T : View> LinearLayout.place(
    child: T, w: Int = MATCH_PARENT, h: Int = WRAP_CONTENT, weight: Float = 0f,
    top: Int = 0, start: Int = 0, end: Int = 0
): T {
    val params = LinearLayout.LayoutParams(if (w > 0) dp(w) else w, if (h > 0) dp(h) else h, weight)
    params.topMargin = dp(top)
    params.marginStart = dp(start)
    params.marginEnd = dp(end)
    addView(child, params)
    return child
}

internal fun LinearLayout.group(
    row: Boolean = false, top: Int = 0, weight: Float = 0f, start: Int = 0,
    build: LinearLayout.() -> Unit
): LinearLayout {
    val box = LinearLayout(context).apply {
        orientation = if (row) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        gravity = if (row) Gravity.CENTER_VERTICAL else Gravity.START
    }
    place(box, if (weight == 0f) MATCH_PARENT else 0, weight = weight, top = top, start = start)
    box.build()
    return box
}

internal fun LinearLayout.label(
    value: String, size: Int = 14, color: Int = Colors.ink, bold: Boolean = false,
    top: Int = 0, weight: Float = 0f, start: Int = 0, single: Boolean = false
): TextView {
    val text = TextView(context).apply {
        this.text = value
        textSize = size.toFloat()
        setTextColor(color)
        setLineSpacing(0f, 1.09f)
        if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        if (single) {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
    }
    return place(text, if (weight == 0f) WRAP_CONTENT else 0, weight = weight, top = top, start = start)
}

internal fun LinearLayout.action(
    value: String, top: Int = 14, fill: Int = Colors.green, foreground: Int = Colors.white,
    click: () -> Unit
): TextView {
    val button = TextView(context).apply {
        text = value
        textSize = 16f
        setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        setTextColor(foreground)
        gravity = Gravity.CENTER
        minHeight = dp(52)
        inset(10, 12)
        surface(fill, 17, click = click)
    }
    return place(button, top = top)
}

internal fun LinearLayout.iconButton(symbol: Symbol, hint: String, onPress: () -> Unit) {
    place(Glyph(context, symbol), 48, 48).apply {
        contentDescription = hint
        inset(12)
        surface(Colors.white, 24, Colors.line, onPress)
    }
}

internal fun LinearLayout.header(
    title: String, back: () -> Unit, end: (LinearLayout.() -> Unit)? = null
) {
    group(row = true) {
        iconButton(Symbol.BACK, "返回", back)
        label(title, 22, bold = true, weight = 1f, start = 12)
        end?.invoke(this)
    }
}

internal fun LinearLayout.caption(text: String, top: Int = 10) =
    label(text, 13, Colors.muted, top = top).apply { setLineSpacing(dp(3).toFloat(), 1f) }
