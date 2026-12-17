package pe.net.libre.minigames.sinkingmine.logic

/** What the player is holding this step. Touch, keyboard and gamepad all write this. */
class MineInput {
    var left = false
    var right = false
    var jump = false
    var dash = false

    /** Direction of a dash flick, -1 or 1. 0 dashes the way the player faces. */
    var dashDir = 0
    var flip = false
}

enum class PlatformKind {
    /** Plain slab. */
    STONE,

    /** Slides sideways on a fixed path. */
    MOVING,

    /** Breaks a moment after the player lands on it. */
    CRUMBLE,
}

/**
 * A one-way slab. The player lands on it from above and passes through from below.
 * [y] is the walking surface and the slab hangs [THICKNESS] units under it.
 */
class Platform(
    var x: Float,
    var y: Float,
    val width: Float,
    val kind: PlatformKind,
    /** Centre of the slide for [PlatformKind.MOVING] slabs. */
    val anchorX: Float = x,
    val range: Float = 0f,
    val phase: Float = 0f,
    /** One of the slabs every run can climb, one per row. The others are optional. */
    val onPath: Boolean = false,
) {
    /** Steps until a crumbling slab breaks, or -1 while untouched. */
    var crumbleLeft = -1
    var broken = false
    var fallSpeed = 0f

    /** How far the slab moved sideways in the last step. A rider is carried by this. */
    var dx = 0f

    /** Position before the last step, so the renderer can blend between steps. */
    var prevX = x
    var prevY = y

    val solid: Boolean get() = !broken

    companion object {
        /** Matches the slab art drawn at this thickness, so the flipped moth's feet touch its underside. */
        const val THICKNESS = 24f
    }
}

enum class PickupKind { GEM, GHOST }

/** A gem (score) or a ghost (one free rescue from the slime). */
class Pickup(val x: Float, val y: Float, val kind: PickupKind) {
    var taken = false
}

enum class SparkKind { DUST, GEM, DASH, SPLASH, FLIP }

/** A cosmetic particle. The rules never read these. */
class Spark(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Int,
    val maxLife: Int,
    val kind: SparkKind,
)

enum class Phase { PLAYING, GAME_OVER }

enum class EventKind { JUMP, WALL_JUMP, LAND, DASH, FLIP, GEM, GHOST, RESCUE, DEATH }

/**
 * Something that happened during one step, for animation and sound. The rules never read these.
 * [power] is the impact speed for [EventKind.LAND] and 0 otherwise. [platform] is the slab landed on.
 */
class MineEvent(
    val kind: EventKind,
    val x: Float,
    val y: Float,
    val power: Float = 0f,
    val platform: Platform? = null,
)
