package cn.edufy.daily

object Streaks {
    // 今天还未结束，没打卡时从昨天倒推。每个自然日用一个 epochDay 表示。
    fun current(days: Set<Long>, today: Long): Int {
        var day = if (today in days) today else today - 1
        var count = 0
        while (day in days) {
            count++
            day--
        }
        return count
    }

    // 只从连续区间的首日向后数一次，避免重复扫描同一段记录。
    fun longest(days: Set<Long>): Int {
        var best = 0
        for (day in days) {
            if (day - 1 in days) continue
            var end = day
            while (end in days) end++
            best = maxOf(best, (end - day).toInt())
        }
        return best
    }
}
