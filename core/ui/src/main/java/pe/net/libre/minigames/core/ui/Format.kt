package pe.net.libre.minigames.core.ui

/** m:ss, or h:mm:ss past an hour. */
fun formatTime(millis: Long): String {
    val total = millis / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatTimeOrDash(millis: Long?): String = millis?.let(::formatTime) ?: "—"
