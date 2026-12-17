package pe.net.libre.minigames.pipes.data

import pe.net.libre.minigames.core.data.GameStorage

/** Best star count per numbered level, and the daily challenge result. */
class Store(private val storage: GameStorage) {

    fun stars(level: Int): Int = storage.getInt("stars_$level", 0)

    /** Keeps the better result. */
    fun recordStars(level: Int, stars: Int) {
        if (stars > this.stars(level)) storage.putInt("stars_$level", stars)
    }

    /** The first level that has no stars yet. */
    fun nextOpen(): Int {
        var n = 1
        while (stars(n) > 0) n++
        return n
    }

    fun dailyStars(epochDay: Long): Int = storage.getInt("daily_$epochDay", 0)

    fun recordDaily(epochDay: Long, stars: Int) {
        if (stars > dailyStars(epochDay)) storage.putInt("daily_$epochDay", stars)
    }

    /** Consecutive days up to and including [epochDay] that were completed. */
    fun streak(epochDay: Long): Int {
        var day = if (dailyStars(epochDay) > 0) epochDay else epochDay - 1
        var n = 0
        while (dailyStars(day) > 0) { n++; day-- }
        return n
    }
}
