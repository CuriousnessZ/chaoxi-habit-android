package cn.edufy.daily

import android.app.Application
import android.content.Context
import android.util.AtomicFile
import androidx.lifecycle.*
import androidx.room.withTransaction
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.time.LocalDate

data class Poem(val id: String, val title: String, val author: String, val lines: List<String>)
data class ReadingState(
    val poem: Poem? = null,
    val saved: List<Poem> = emptyList(),
    val fetching: Boolean = false,
    val status: String = "正在读取今日唐诗…",
    val live: VerseReceipt? = null,
    val requesting: Boolean = false,
    val requestFailed: Boolean = false,
    val repeated: Boolean = false,
    val checked: Boolean = false
)

private fun decode(item: JSONObject): Poem {
    val verses = item.getJSONArray("paragraphs")
    val lines = (0 until verses.length()).map { verses.getString(it).trim() }.filter { it.isNotEmpty() }
    val title = item.getString("title").trim()
    val id = item.getString("id")
    require(lines.isNotEmpty() && title.isNotEmpty() && id.isNotEmpty())
    return Poem(id, title, item.getString("author"), lines)
}

// 两个 HTTPS 地址指向同一份公开诗集。请求中不包含习惯或打卡记录。
private class PoemStore(context: Context) {
    private val cache = AtomicFile(File(context.filesDir, "tang.json"))
    private val favorites = context.getSharedPreferences("reading_favorites", Context.MODE_PRIVATE)
    private val path = "%E5%85%A8%E5%94%90%E8%AF%97/%E5%94%90%E8%AF%97%E4%B8%89%E7%99%BE%E9%A6%96.json"
    private val sources = listOf(
        "https://cdn.jsdelivr.net/gh/chinese-poetry/chinese-poetry@master/$path",
        "https://raw.githubusercontent.com/chinese-poetry/chinese-poetry/master/$path"
    )

    private fun parse(bytes: ByteArray): List<Poem> {
        val items = JSONArray(bytes.toString(Charsets.UTF_8))
        val result = (0 until items.length()).mapNotNull { i ->
            runCatching { decode(items.getJSONObject(i)) }.getOrNull()
        }
        require(result.isNotEmpty())
        return result
    }

    fun local() = runCatching { parse(cache.readFully()) }.getOrDefault(emptyList())

    fun download(): List<Poem> {
        for (address in sources) {
            val http = URL(address).openConnection() as HttpsURLConnection
            try {
                http.connectTimeout = 5000
                http.readTimeout = 6500
                http.useCaches = false
                http.setRequestProperty("Accept", "application/json")
                require(http.responseCode == 200)
                val bytes = http.inputStream.use { it.readBytes() }
                val result = parse(bytes)
                val out = cache.startWrite()
                try {
                    out.write(bytes)
                    cache.finishWrite(out)
                } catch (e: Exception) {
                    cache.failWrite(out)
                    throw e
                }
                return result
            } catch (_: Exception) {
                // 若第一条线路不可达，再试备用地址。保留上次通过校验的缓存。
            } finally {
                http.disconnect()
            }
        }
        return emptyList()
    }

    fun saved() = favorites.all.values.mapNotNull { value ->
        runCatching { decode(JSONObject(value as String)) }.getOrNull()
    }.sortedBy { it.title }

    fun toggle(poem: Poem) {
        val change = favorites.edit()
        if (favorites.contains(poem.id)) change.remove(poem.id)
        else {
            val json = JSONObject().put("id", poem.id).put("title", poem.title)
                .put("author", poem.author).put("paragraphs", JSONArray(poem.lines))
            change.putString(poem.id, json.toString())
        }
        check(change.commit())
    }
}

class ReadingViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store by lazy { PoemStore(app) }
    private var books = emptyList<Poem>()
    private val current = MutableLiveData(ReadingState())
    val state: LiveData<ReadingState> = current
    val message = MutableLiveData<String?>()
    private var offset = 0
    private var day = LocalDate.now().toEpochDay()
    private fun update(f: (ReadingState) -> ReadingState) { current.value = f(current.value!!) }
    private fun selected() = books.getOrNull(ReadingRules.index(day, offset, books.size))

    init {
        refresh()
        requestLine()
    }

    fun requestLine() {
        if (current.value!!.requesting) return
        viewModelScope.launch {
            val previous = current.value!!.live?.poem?.lines?.firstOrNull()
            update { it.copy(requesting = true, requestFailed = false) }
            val result = withContext(Dispatchers.IO) { OnlineVerse.fetch(previous) }
            update { it.copy(requesting = false, requestFailed = result == null,
                repeated = result != null && result.poem.lines.first() == previous,
                live = result ?: it.live) }
        }
    }

    fun refresh() {
        if (current.value!!.fetching) return
        viewModelScope.launch {
            update { it.copy(fetching = true, status = "正在更新诗集…") }
            val (local, saved, done) = withContext(Dispatchers.IO) {
                val dao = DailyDatabase.get(app).dao()
                val h = dao.habits().firstOrNull { it.name == "每日阅读" }
                Triple(store.local(), store.saved(), h != null && dao.isDone(h.id, day))
            }
            if (books.isEmpty()) books = local
            update { it.copy(poem = selected(), saved = saved, checked = done,
                status = if (books.isEmpty()) "正在联网获取唐诗…" else "已读取本机诗集，正在更新…") }
            val online = withContext(Dispatchers.IO) { store.download() }
            if (online.isNotEmpty()) books = online
            val status = when {
                online.isNotEmpty() -> "在线更新成功 · 共 " + books.size + " 首"
                books.isNotEmpty() -> "更新失败，正在使用离线诗集"
                else -> "未能获取诗集，请检查网络后重试。已有收藏仍可阅读。"
            }
            update { it.copy(poem = selected(), status = status, fetching = false) }
        }
    }

    fun resume() {
        val now = LocalDate.now().toEpochDay()
        if (now != day) {
            day = now
            offset = 0
            update { it.copy(poem = selected(), checked = false) }
        }
    }

    fun next(reset: Boolean = false) {
        offset = if (reset) 0 else (offset + 1) % books.size.coerceAtLeast(1)
        update { it.copy(poem = selected()) }
    }

    fun favorite(poem: Poem) = viewModelScope.launch {
        try {
            val saved = withContext(Dispatchers.IO) { store.toggle(poem); store.saved() }
            update { it.copy(saved = saved) }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { message.value = "收藏没有保存，请检查本机存储空间" }
    }

    fun complete() = viewModelScope.launch {
        try {
            withContext(Dispatchers.IO) {
                val db = DailyDatabase.get(app)
                val day = LocalDate.now().toEpochDay()
                db.withTransaction {
                    val dao = db.dao()
                    val id = dao.habits().firstOrNull { it.name == "每日阅读" }?.id
                        ?: dao.add(Habit(name = "每日阅读", color = 0xFF4353AB.toInt(), createdDay = day))
                    if (!dao.isDone(id, day)) dao.check(CheckIn(id, day))
                }
            }
            update { it.copy(checked = true) }
            message.value = "已完成每日阅读，首页和周报已同步"
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { message.value = "打卡失败，请稍后重试" }
    }
}
