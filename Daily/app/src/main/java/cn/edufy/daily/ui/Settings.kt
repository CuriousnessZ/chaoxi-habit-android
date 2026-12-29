package cn.edufy.daily.ui

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import cn.edufy.daily.DailyViewModel
import cn.edufy.daily.Habit
import cn.edufy.daily.Reminder

internal data class Draft(var name: String = "", var color: Int = Colors.green)

internal fun LinearLayout.editor(
    habit: Habit?, draft: Draft, back: () -> Unit, save: () -> Unit, delete: () -> Unit
) {
    header(if (habit == null) "新建习惯" else "编辑习惯", back)
    group(top = 24) {
        surface(Colors.white)
        inset(18)
        label("习惯名称", 17, bold = true)
        val field = place(EditText(context), top = 12).apply {
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_DONE
            hint = "例如，每晚阅读 20 分钟"
            filters = arrayOf(InputFilter.LengthFilter(20))
            setTextColor(Colors.ink)
            setHintTextColor(Colors.muted)
            textSize = 16f
            setText(draft.name)
            setSelection(text.length)
            inset(14)
            minHeight = dp(52)
            surface(Colors.paper, 14, Colors.line)
        }
        val counter = caption("最多 20 个字符 · 已输入 ${draft.name.length}", 6)
        field.doAfterTextChanged {
            draft.name = it.toString()
            counter.text = "最多 20 个字符 · 已输入 ${draft.name.length}"
        }
        field.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) {
                save()
                true
            } else false
        }
        label("标记颜色", 17, bold = true, top = 24)
        caption("用于习惯列表和打卡热力图", 5)
        val choices = mutableListOf<TextView>()
        fun updateColors() {
            choices.forEachIndexed { index, choice ->
                val color = Colors.palette[index]
                val selected = draft.color == color
                choice.text = (if (selected) "✓ " else "") + Colors.colorNames[index]
                choice.isSelected = selected
                choice.setTextColor(if (selected) Colors.white else Colors.ink)
                choice.surface(if (selected) color else Colors.tint(color), 14) {
                    draft.color = color
                    updateColors()
                }
            }
        }
        Colors.palette.indices.chunked(3).forEach { indices ->
            group(row = true, top = 10) {
                indices.forEachIndexed { position, _ ->
                    val choice = label("", 14, bold = true, weight = 1f, start = if (position == 0) 0 else 6)
                    choice.gravity = Gravity.CENTER
                    choice.minHeight = dp(48)
                    choices += choice
                }
            }
        }
        updateColors()
    }
    action(if (habit == null) "创建习惯" else "保存修改", 18, click = save)
    if (habit != null) {
        action("删除习惯", 10, Colors.paper, Colors.danger) {
            AlertDialog.Builder(context)
                .setTitle("删除“${habit.name}”？")
                .setMessage("这个习惯和所有打卡记录都会被删除，周报也会随之更新。此操作无法撤销。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除") { _, _ -> delete() }
                .show()
        }
    }
}

internal fun LinearLayout.reminderSettings(
    rule: Reminder, vm: DailyViewModel, allowed: Boolean, back: () -> Unit,
    requestPermission: () -> Unit, openSettings: () -> Unit
) {
    header("每日提醒", back)
    group(top = 22) {
        surface(Colors.white)
        inset(18)
        group(row = true) {
            label("提醒我打卡", 17, bold = true, weight = 1f)
            val toggle = place(Switch(context), 64, 48).apply {
                isChecked = rule.enabled
                contentDescription = "提醒我打卡"
                setOnCheckedChangeListener { _, checked ->
                    vm.setReminder(checked, rule.hour, rule.minute)
                    if (checked && !allowed) requestPermission()
                }
            }
            setOnClickListener { toggle.toggle() }
        }
        place(View(context), h = 1, top = 8).setBackgroundColor(Colors.line)
        group(row = true, top = 10) {
            surface(Colors.white, 12) {
                TimePickerDialog(context, { _, hour, minute ->
                    vm.setReminder(rule.enabled, hour, minute)
                }, rule.hour, rule.minute, true).show()
            }
            minimumHeight = dp(56)
            place(Glyph(context, Symbol.CLOCK), 22, 22)
            label("提醒时间", 15, weight = 1f, start = 8)
            label(timeText(rule.hour, rule.minute), 20, Colors.green, true)
            place(Glyph(context, Symbol.NEXT, Colors.muted), 18, 18, start = 4)
        }
    }
    caption("还有未打卡的习惯时才会通知。手机的省电设置可能让通知稍晚送达。", 14)
    group(top = 20) {
        surface(if (allowed) Colors.mint else 0xFFFFEDD6.toInt())
        inset(18)
        label(when {
            !allowed -> "系统通知未开启"
            rule.enabled -> "每日提醒已开启"
            else -> "系统允许发送通知"
        }, 17, bold = true)
        caption(when {
            !allowed -> "仍可在首页查看待打卡数量。需要手机通知时，请在系统设置中允许朝夕打卡发送通知。"
            rule.enabled -> "每天 ${timeText(rule.hour, rule.minute)} 检查一次当天进度。"
            else -> "打开上方开关后，会按你设置的时间提醒。"
        })
        action("系统通知设置", 16, Colors.white, Colors.green, openSettings)
    }
}
