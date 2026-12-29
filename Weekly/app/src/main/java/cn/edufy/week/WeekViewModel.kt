package cn.edufy.week

import android.app.Application
import android.content.ContentResolver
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
            } catch (_: MissingDaily) {
                WeekScreen.Error("先安装朝夕打卡", "请在这台手机上安装配套的「朝夕打卡」，完成第一次打卡后回到这里。")
            } catch (_: SecurityException) {
                WeekScreen.Error("暂时没有读取权限", "请使用同一签名的两个配套安装包。已有数据时请勿直接卸载主应用。")
            } catch (_: Exception) {
                WeekScreen.Error("暂时读不到打卡记录", "请确认朝夕打卡可以正常打开，两个应用的版本匹配，再试一次。")
            }
        }
    }

    private class MissingDaily : Exception()

    // 主应用持有数据库。七日笺只读取两张表，不需要用户授予文件访问权限。
    private fun readDailyLog(): HabitLog {
        val base = "content://cn.edufy.daily.read/"
        val habits = mutableListOf<Habit>()
        val records = mutableSetOf<CheckIn>()
        val source = resolver.query(Uri.parse(base + "habits"), null, null, null, null)
        if (source == null) {
            if (getApplication<Application>().packageManager.getLaunchIntentForPackage("cn.edufy.daily") == null)
                throw MissingDaily()
            throw IOException()
        }
        source.use { cursor ->
            val id = cursor.getColumnIndexOrThrow("_id")
            val name = cursor.getColumnIndexOrThrow("name")
            val color = cursor.getColumnIndexOrThrow("color")
            val created = cursor.getColumnIndexOrThrow("createdDay")
            while (cursor.moveToNext()) {
                habits += Habit(cursor.getLong(id), cursor.getString(name), cursor.getInt(color),
                    LocalDate.ofEpochDay(cursor.getLong(created)))
            }
        }
        if (habits.isNotEmpty()) {
            val checkIns = resolver.query(Uri.parse(base + "checkins"), null, null, null, null)
                ?: throw IOException()
            checkIns.use { cursor ->
                val habit = cursor.getColumnIndexOrThrow("habitId")
                val day = cursor.getColumnIndexOrThrow("day")
                while (cursor.moveToNext()) {
                    records += CheckIn(cursor.getLong(habit), LocalDate.ofEpochDay(cursor.getLong(day)))
                }
            }
        }
        return HabitLog(habits, records)
    }

    // 导出选择器可能跨过午夜，保存点击导出时的周报快照。
    private var pending: WeekReport? = null
    val saving = MutableLiveData(false)
    val notice = MutableLiveData<String?>()

    fun beginExport(): String? {
        val report = (screen.value as? WeekScreen.Ready)?.report ?: return null
        if (report.rows.isEmpty() || saving.value == true) return null
        pending = report
        return "七日笺_" + report.start + ".csv"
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
