package cn.edufy.daily

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class DailyState(
    val loading: Boolean = true,
    val error: String? = null,
    val habits: List<Habit> = emptyList(),
    val checks: Map<Long, Set<Long>> = emptyMap(),
    val reminder: Reminder = Reminder(),
    val today: Long = LocalDate.now().toEpochDay()
)

class DailyViewModel(private val app: Application) : AndroidViewModel(app) {
    private val db by lazy { DailyDatabase.get(app) }
    private val dao get() = db.dao()
    private val ui = MutableLiveData(DailyState())
    val state: LiveData<DailyState> = ui
    private val queue = Mutex()

    private fun today() = LocalDate.now().toEpochDay()
    private fun message(text: String) = Toast.makeText(app, text, Toast.LENGTH_SHORT).show()

    private suspend fun snapshot(): DailyState {
        val day = today()
        val reminder = Reminders.read(app)
        return db.withTransaction {
            val habits = dao.habits().filter { it.createdDay <= day }
            val checks = dao.records().filter { it.day <= day }
                .groupBy({ it.habitId }, { it.day }).mapValues { it.value.toSet() }
            DailyState(false, null, habits, checks, reminder, day)
        }
    }

    // 读写排队，保证快速操作或应用重新回到前台时，旧快照不会覆盖新结果。
    private fun runAction(
        reading: Boolean = false,
        onSuccess: () -> Unit = {},
        task: suspend () -> Unit
    ) {
        viewModelScope.launch {
            queue.withLock {
                try {
                    val newState = withContext(Dispatchers.IO) {
                        task()
                        snapshot()
                    }
                    if (newState != ui.value) ui.value = newState
                    onSuccess()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IllegalArgumentException) {
                    if (!reading) message(e.message ?: "请检查输入")
                    else ui.value = DailyState(false, "读取失败，请检查设备存储后重试。")
                } catch (_: Exception) {
                    if (reading) ui.value = DailyState(false, "请确认手机空间充足，再试一次。")
                    else message("操作未能完成，请刷新后重试")
                }
            }
        }
    }

    fun refresh() {
        if (ui.value?.error != null) ui.value = DailyState()
        runAction(reading = true) { Reminders.ensureScheduled(app) }
    }

    fun saveHabit(id: Long?, name: String, color: Int, onSaved: (Long) -> Unit) {
        val clean = name.trim()
        var savedId = 0L
        runAction(onSuccess = { onSaved(savedId) }) {
            require(clean.length in 1..20) { "请输入 1 到 20 个字符的习惯名称" }
            require(clean.none { it.isISOControl() }) { "名称中不能包含换行或控制符" }
            savedId = db.withTransaction {
                require(dao.habits().none { it.id != id && it.name == clean }) { "已有同名习惯" }
                if (id == null) {
                    dao.add(Habit(name = clean, color = color, createdDay = today()))
                } else {
                    val old = requireNotNull(dao.find(id)) { "习惯已被删除" }
                    dao.update(old.copy(name = clean, color = color))
                    id
                }
            }
        }
    }

    fun addExamples() = runAction {
        db.withTransaction {
            if (dao.habits().isEmpty()) {
                val day = today()
                dao.add(Habit(0, "阅读 20 分钟", 0xFF14634E.toInt(), day))
                dao.add(Habit(0, "饭后散步", 0xFFC16628.toInt(), day))
                dao.add(Habit(0, "睡前写日记", 0xFF376AA0.toInt(), day))
            }
        }
    }

    fun deleteHabit(id: Long) = runAction { dao.remove(id) }

    fun toggle(habitId: Long, day: Long) = runAction {
        db.withTransaction {
            val habit = requireNotNull(dao.find(habitId)) { "习惯已被删除" }
            require(day in habit.createdDay..today()) { "只能记录创建日至今天的打卡" }
            if (dao.uncheck(habitId, day) == 0) dao.check(CheckIn(habitId, day))
        }
    }

    fun setReminder(enabled: Boolean, hour: Int, minute: Int) = runAction {
        Reminders.set(app, Reminder(enabled, hour, minute))
    }
}
