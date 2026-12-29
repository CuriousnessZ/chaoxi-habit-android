package cn.edufy.daily

object ReadingRules {
    fun index(day: Long, offset: Int, size: Int): Int {
        if (size <= 0) return -1
        return Math.floorMod(day + offset, size.toLong()).toInt()
    }

    fun validLine(line: String, title: String): Boolean =
        line.isNotBlank() && title.isNotBlank() && line != "null" && title != "null" &&
            line.length <= 240 && title.length <= 120
}
