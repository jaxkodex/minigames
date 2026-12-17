package pe.net.libre.minigames.sinkingmine.logic

import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * The daily shaft: one seed per local calendar day. The clock never gets read in here. Callers pass
 * the date or the time in, so tests can pin it and a run that crosses midnight keeps its own day.
 */
object Daily {
    private const val YEAR_SCALE = 10_000
    private const val MONTH_SCALE = 100
    private const val SECONDS_PER_HOUR = 3600L

    /** yyyyMMdd as a number, for the seed and as the storage key. */
    fun dateKey(date: LocalDate): Int = date.year * YEAR_SCALE + date.monthValue * MONTH_SCALE + date.dayOfMonth

    /** The seed of the day's shaft: the date as yyyyMMdd. */
    fun seed(date: LocalDate): Long = dateKey(date).toLong()

    /** The date part the card shows, MMDD. */
    fun seedLabel(date: LocalDate): String =
        date.monthValue.toString().padStart(2, '0') + date.dayOfMonth.toString().padStart(2, '0')

    /** Whole hours until local midnight, rounded up, so it reads 24 just after midnight and 1 in the last hour. */
    fun hoursLeft(now: ZonedDateTime): Int {
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        val seconds = Duration.between(now, midnight).seconds
        return ((seconds + SECONDS_PER_HOUR - 1) / SECONDS_PER_HOUR).toInt().coerceAtLeast(1)
    }

    /** What the menu card shows. [lastDoneKey] is the date key of the last finished daily run, 0 for none. */
    fun status(now: ZonedDateTime, lastDoneKey: Int): DailyStatus {
        val date = now.toLocalDate()
        val key = dateKey(date)
        return DailyStatus(key, seed(date), seedLabel(date), hoursLeft(now), done = lastDoneKey == key)
    }
}

/** The daily shaft's state on one day. */
data class DailyStatus(
    val dateKey: Int,
    val seed: Long,
    /** MMDD. */
    val seedLabel: String,
    val hoursLeft: Int,
    /** A daily run has finished today. */
    val done: Boolean,
) {
    /** Left side of the menu card, after the diamond. */
    val title: String get() = if (done) "Daily shaft done" else "Daily shaft"

    /** Right side of the menu card. */
    val detail: String get() = if (done) "next in ${hoursLeft}h" else "seed $seedLabel \u00B7 ${hoursLeft}h left"
}
