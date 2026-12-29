package cn.edufy.daily

import java.net.URL
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

data class VerseReceipt(
    val poem: Poem, val source: String, val code: Int, val time: String
)

// 每次点击都重新发起 HTTPS 请求，不从离线唐诗集里随机取句。
internal object OnlineVerse {
    private val sites = listOf(
        "https://v1.jinrishici.com/all.json",
        "https://v1.hitokoto.cn/?c=i&encode=json"
    )

    fun fetch(previous: String?): VerseReceipt? {
        var duplicate: VerseReceipt? = null
        for (base in sites) {
            val separator = if ('?' in base) "&" else "?"
            val url = URL(base + separator + "t=" + System.currentTimeMillis())
            val request = url.openConnection() as HttpsURLConnection
            try {
                request.connectTimeout = 4300
                request.readTimeout = 5000
                request.useCaches = false
                request.setRequestProperty("Cache-Control", "no-cache")
                request.setRequestProperty("Accept", "application/json")
                val status = request.responseCode
                if (status != 200) continue
                val data = request.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(data)
                val first = url.host == "v1.jinrishici.com"
                if (!first && json.optString("type") != "i") continue
                val line = json.getString(if (first) "content" else "hitokoto").trim()
                val title = json.getString(if (first) "origin" else "from").trim()
                val author = json.optString(if (first) "author" else "from_who").trim()
                    .takeUnless { it.isEmpty() || it == "null" } ?: "佚名"
                if (!ReadingRules.validLine(line, title)) continue
                val poem = Poem("line:$author:$title:$line", title, author, listOf(line))
                val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                val receipt = VerseReceipt(poem, url.host, status, time)
                if (line != previous) return receipt
                duplicate = receipt
            } catch (_: Exception) {
                // 主线路不可用或响应不符合约定时，改试另一家诗词接口。
            } finally {
                request.disconnect()
            }
        }
        return duplicate
    }
}
