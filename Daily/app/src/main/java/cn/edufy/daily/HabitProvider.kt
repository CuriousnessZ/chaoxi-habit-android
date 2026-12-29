package cn.edufy.daily

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri

// Manifest 中的 signature 权限限制调用者；外部只能查两种固定的只读视图。
class HabitProvider : ContentProvider() {
    override fun onCreate() = true

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?
    ): Cursor {
        val dao = DailyDatabase.get(requireNotNull(context)).dao()
        return when (uri.path) {
            "/habits" -> dao.habitCursor()
            "/checkins" -> dao.checkCursor()
            else -> throw IllegalArgumentException("未知数据地址")
        }
    }

    override fun getType(uri: Uri): String? = when (uri.path) {
        "/habits" -> "vnd.android.cursor.dir/vnd.cn.edufy.daily.habit"
        "/checkins" -> "vnd.android.cursor.dir/vnd.cn.edufy.daily.checkin"
        else -> null
    }

    private fun readOnly(): Nothing = throw UnsupportedOperationException("只允许读取")
    override fun insert(uri: Uri, values: ContentValues?): Uri? = readOnly()
    override fun update(uri: Uri, values: ContentValues?, selection: String?,
                        selectionArgs: Array<out String>?): Int = readOnly()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = readOnly()
}
