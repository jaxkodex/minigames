package pe.net.libre.minigames.sinkingmine.fx

/**
 * The run summary's timings in ms from the moment it appears. With [reduced] motion the height does not count up,
 * the rows and the NEW BEST chip are there from the first frame, the whole screen fades in over 200 ms, and Retry
 * fades out over 150 ms instead of sliding down. Taps are accepted once the fade is done.
 */
class SummaryTimeline(val reduced: Boolean) {
    /** How long the scene (or, with reduced motion, the whole summary) takes to fade in. */
    val fadeInMs: Int get() = if (reduced) DeathTimeline.FADE_REDUCED_MS else OVERLAY_MS

    /** How long the height takes to count up to its final value. 0 means it shows at once. */
    val countMs: Int get() = if (reduced) 0 else COUNT_MS

    /** When the cause line, rows and buttons start to arrive. 0 means they are there with the screen. */
    val rowsFromMs: Int get() = if (reduced) 0 else ROWS_FROM_MS

    /** When the buttons start taking taps and Retry takes focus. */
    val readyMs: Int get() = if (reduced) DeathTimeline.FADE_REDUCED_MS else READY_MS

    /** How long the summary takes to leave on Retry: a slide down, or a cross-fade with reduced motion. */
    val leaveMs: Int get() = if (reduced) LEAVE_REDUCED_MS else LEAVE_MS

    companion object {
        const val OVERLAY_MS = 400
        const val COUNT_MS = 400
        const val ROWS_FROM_MS = 400
        const val READY_MS = 700
        const val LEAVE_MS = 160
        const val LEAVE_REDUCED_MS = 150
    }
}
