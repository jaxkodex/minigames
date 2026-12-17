package pe.net.libre.minigames.sinkingmine.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.sinkingmine.Hud
import pe.net.libre.minigames.sinkingmine.logic.HazardState

class MineUiLogicTest {
    private fun hud(
        flipped: Boolean = false,
        charges: Int = 3,
        lockout: Float = 0f,
    ) = Hud(
        meters = 0, ghostsLeft = 14, flipCharges = charges, flipped = flipped,
        canFlip = lockout == 0f && (flipped || charges > 0), flipLockout = lockout,
        dashReady = true, dashCooldown = 0f,
    )

    @Test
    fun ghostsNearMothDropToTwelvePercent() {
        assertEquals(0.12f, ghostAlpha(0f), 1e-6f)
        assertEquals(0.12f, ghostAlpha(48f), 1e-6f)
        assertEquals(0.2f, ghostAlpha(72f), 1e-6f)
        assertEquals(0.2f, ghostAlpha(500f), 1e-6f)
        assertTrue(ghostAlpha(60f) in 0.12f..0.2f)
    }

    @Test
    fun gaugeMarkerRunsFromTheTopToTheBottomOfTheRail() {
        assertEquals(0f, gaugePosition(0f), 1e-6f)
        assertEquals(1f, gaugePosition(5f), 1e-6f)
        assertTrue(gaugePosition(0.12f) < gaugePosition(0.25f))
        // A fresh run, about 0.28 screens clear, starts near the bottom.
        assertTrue(gaugePosition(0.28f) > 0.75f)
    }

    @Test
    fun secondsLabelRoundsUpToTenths() {
        assertEquals("0.8s", secondsLabel(0.8f))
        assertEquals("0.7s", secondsLabel(0.61f))
        assertEquals("1.2s", secondsLabel(1.2f))
        assertEquals("0.0s", secondsLabel(0f))
    }

    @Test
    fun rippleGrowsWithTheHoldAndStopsAtTheFullJump() {
        assertEquals(12f, rippleRadiusDp(0), 1e-6f)
        assertTrue(rippleRadiusDp(100) > rippleRadiusDp(50))
        assertEquals(40f, rippleRadiusDp(200), 1e-6f)
        assertEquals(40f, rippleRadiusDp(900), 1e-6f)
    }

    @Test
    fun flipButtonStates() {
        assertEquals(FlipLook.IDLE, flipLook(hud(), pressed = false))
        assertEquals(FlipLook.PRESSED, flipLook(hud(), pressed = true))
        assertEquals(FlipLook.COOLDOWN, flipLook(hud(lockout = 0.5f), pressed = false))
        assertEquals(FlipLook.DISABLED, flipLook(hud(charges = 0), pressed = false))
        // Upside down with no charges, the way back is free, so the button works.
        assertEquals(FlipLook.IDLE, flipLook(hud(flipped = true, charges = 0), pressed = false))
        assertEquals(FlipLook.COOLDOWN, flipLook(hud(flipped = true, charges = 0, lockout = 0.3f), pressed = false))
    }

    @Test
    fun colorblindPaletteSwapsOnlyTheDesignedColors() {
        val d = MinePalette.Default
        val c = MinePalette.Colorblind
        assertEquals(d.world, c.world)
        assertEquals(d.cyan, c.cyan)
        assertTrue(d.grip != c.grip && d.surge != c.surge && d.flip != c.flip && d.hazard != c.hazard)
    }

    @Test
    fun stickHasADeadZoneAndFollowsTheThumbPastItsRadius() {
        assertEquals(0, stickDirection(24f, dead = 24f))
        assertEquals(1, stickDirection(25f, dead = 24f))
        assertEquals(-1, stickDirection(-30f, dead = 24f))
        // Inside the radius the anchor stays; past it the anchor trails the thumb at exactly the radius.
        assertEquals(100f, followAnchor(100f, 150f, radius = 56f), 1e-4f)
        assertEquals(144f, followAnchor(100f, 200f, radius = 56f), 1e-4f)
        assertEquals(56f, followAnchor(100f, 0f, radius = 56f), 1e-4f)
    }

    @Test
    fun hazardMarkerGrowsWithDangerAndBeforeASurge() {
        val safe = markerSize(HazardState.SAFE, warning = false, steps = 0)
        val near = markerSize(HazardState.NEAR, warning = false, steps = 0)
        val danger = markerSize(HazardState.DANGER, warning = false, steps = 0)
        assertTrue(safe < near && near < danger)
        assertEquals(near * 1.3f, markerSize(HazardState.NEAR, warning = true, steps = 0), 1e-4f)
        // In danger it pulses: the size changes across a quarter second.
        assertTrue(markerSize(HazardState.DANGER, warning = false, steps = 8) != danger)
    }
}
