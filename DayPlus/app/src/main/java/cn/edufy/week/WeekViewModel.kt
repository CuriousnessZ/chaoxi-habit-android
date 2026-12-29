package cn.edufy.week

import android.app.Application
import cn.edufy.daily.DailyDatabase
import androidx.room.withTransaction
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class WeekScreen {
    object Loading : WeekScreen()
    data class Error(val title: String, val message: String) : WeekScreen()
    data class Ready(val report: WeekReport, val hasHabits: Boolean) : WeekScreen()
}

class WeekViewModel(app: Application) : AndroidViewModel(app) {
    private val resolver = app.contentResolver
    private val mutableScreen = MutableLiveData<WeekScreen>(WeekScreen.Loading)
    val screen: LiveData<WeekScreen> = mutableScreen
    private var selected: LocalDate? = null  // null 表示跟随本周，跨周返回也能自动更新。
    private var reading: Job? = null

    fun showWeek(date: LocalDate? = null) {
        selected = date?.monday()?.takeIf { it < LocalDate.now().monday() }
        refresh()
    }

    fun refresh() {
        reading?.cancel()
        // 由系统文件选择器返回时保留原图表位置，避免短暂出现空白页。
        if (screen.value !is WeekScreen.Ready) mutableScreen.value = WeekScreen.Loading
        val today = LocalDate.now()
        val date = selected ?: today
        reading = viewModelScope.launch {
            mutableScreen.value = try {
                withContext(Dispatchers.IO) {
                    val log = readDailyLog()
                    WeekScreen.Ready(log.reportFor(date, today), log.habits.isNotEmpty())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                WeekScreen.Error("暂时读不到打卡记录", "请检查手机存储空间，然后重新读取。")
            }
        }
    }

    // 习惯和打卡记录来自本应用的同一次读取事务，避免两次查询之间发生变动。
    private suspend fun readDailyLog(): HabitLog {
        val db = DailyDatabase.get(getApplication())
        return db.withTransaction {
            val dao = db.dao()
            HabitLog(
                dao.habits().map { Habit(it.id, it.name, it.color, LocalDate.ofEpochDay(it.createdDay)) },
                dao.records().map { CheckIn(it.habitId, LocalDate.ofEpochDay(it.day)) }.toSet()
            )
        }
    }

    // 周报只能补上今天的待办，不能通过连续点击撤销已保存的记录。
    fun completeToday(id: Long, shownDate: LocalDate) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val db = DailyDatabase.get(getApplication())
                    db.withTransaction {
                        val day = LocalDate.now().toEpochDay()
                        require(shownDate.toEpochDay() == day)
                        val dao = db.dao()
                        val item = requireNotNull(dao.find(id))
                        require(item.createdDay <= day)
                        if (!dao.isDone(id, day)) dao.check(cn.edufy.daily.CheckIn(id, day))
                    }
                }
                notice.value = "今日打卡已保存"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notice.value = "记录已变化，请刷新后重试"
            }
            refresh()
        }
    }

    // 导出选择器可能跨过午夜，保存点击导出时的周报快照。
    private var pending: WeekReport? = null
    val saving = MutableLiveData(false)
    val notice = MutableLiveData<String?>()

    fun beginExport(): String? {
        val report = (screen.value as? WeekScreen.Ready)?.report ?: return null
        if (report.rows.isEmpty() || saving.value == true) return null
        pending = report
        return "朝夕打卡周报_" + report.start + ".csv"
    }

    fun save(uri: Uri?) {
        val report = pending
        pending = null
        if (uri == null) return
        if (report == null) {
            notice.value = "导出中断，请重新选择周报导出"
            return
        }
        saving.value = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val bytes = report.toCsv().toByteArray(Charsets.UTF_8)
                    val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException()
                    stream.use { it.write(bytes) }
                }
                notice.value = "周报已保存为 CSV 文件"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notice.value = "保存失败，请检查可用空间或换一个保存位置"
            } finally {
                saving.value = false
            }
        }
    }
}
