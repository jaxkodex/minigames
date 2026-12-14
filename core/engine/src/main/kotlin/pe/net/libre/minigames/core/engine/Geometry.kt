package pe.net.libre.minigames.core.engine

/** Wraps [value] into `0 until size`, so something leaving one edge enters the opposite one. */
fun wrap(value: Float, size: Float): Float {
    val r = value % size
    return if (r < 0f) r + size else r
}

/** True if two circles overlap. Touching does not count. */
fun circlesOverlap(ax: Float, ay: Float, ar: Float, bx: Float, by: Float, br: Float): Boolean {
    val dx = ax - bx
    val dy = ay - by
    val r = ar + br
    return dx * dx + dy * dy < r * r
}

/**
 * Shortest signed distance from [a] to [b] on a wrapping axis of length [size].
 * Use it so collisions work across the seam.
 */
fun wrappedDelta(a: Float, b: Float, size: Float): Float {
    var d = (b - a) % size
    if (d > size / 2) d -= size
    if (d < -size / 2) d += size
    return d
}
