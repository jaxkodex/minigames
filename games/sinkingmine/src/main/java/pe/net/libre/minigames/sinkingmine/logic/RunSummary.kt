package pe.net.libre.minigames.sinkingmine.logic

private const val HUNDRED = 100
private const val TEEN_FROM = 11
private const val TEEN_TO = 13
private const val TEN = 10
private const val SECONDS_PER_MINUTE = 60

/** 1st, 2nd, 3rd, 4th, 11th, 12th, 13th, 21st, 111th. */
fun ordinal(n: Int): String {
    val suffix = when {
        n % HUNDRED in TEEN_FROM..TEEN_TO -> "th"
        n % TEN == 1 -> "st"
        n % TEN == 2 -> "nd"
        n % TEN == 3 -> "rd"
        else -> "th"
    }
    return "$n$suffix"
}

/** The summary's cause line. [gripOrdinal] counts the notched wall from the bottom, 1 first, 0 when there was none. */
fun causeLine(meters: Int, besideGrip: Boolean, gripOrdinal: Int): String =
    if (besideGrip && gripOrdinal > 0) {
        "Caught by the tide at the ${ordinal(gripOrdinal)} notched wall."
    } else {
        "Caught by the tide at $meters m."
    }

/** Ghosts outlasted beyond the best run's count, or null when this run didn't beat it or there is no best run. */
fun ghostsDelta(outlasted: Int, bestRunGhosts: Int?): Int? =
    bestRunGhosts?.let { outlasted - it }?.takeIf { it > 0 }

/** m:ss. */
fun timeText(seconds: Int): String =
    "${seconds / SECONDS_PER_MINUTE}:${(seconds % SECONDS_PER_MINUTE).toString().padStart(2, '0')}"
