package pe.net.libre.minigames.sinkingmine.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.net.libre.minigames.sinkingmine.logic.SinkingMineWorld.Companion.DT

/** Flip charges, the dash, tide surges, the hazard gauge and GRIP walls. */
class RulesTest {
    private val idle = MineInput()
    private val flipPress = MineInput().apply { flip = true }

    /** A world with only the floor and one wide slab to hang from, so a flip has somewhere to land. */
    private fun ceilinged(): SinkingMineWorld = SinkingMineWorld(1L).also { w ->
        w.platforms.retainAll { it.y == 0f }
        val width = SinkingMineWorld.WIDTH - 2 * SinkingMineWorld.WALL
        w.platforms += Platform(SinkingMineWorld.WALL, 400f, width, PlatformKind.STONE)
    }

    private fun SinkingMineWorld.run(steps: Int, input: MineInput = idle) = repeat(steps) { step(input) }

    private fun SinkingMineWorld.setBestFeet(feet: Float) {
        SinkingMineWorld::class.java.getDeclaredField("bestFeet").apply { isAccessible = true }.setFloat(this, feet)
    }

    // Flip charges

    @Test
    fun startsWithThreeChargesAndSpendsOnePerFlipIntoGravity() {
        val w = ceilinged()
        w.run(3)
        assertEquals(3, w.flipCharges)
        assertTrue(w.canFlip)
        w.step(flipPress)
        assertEquals(-1, w.gravity)
        assertEquals(2, w.flipCharges)
        assertEquals(1, w.flips)
    }

    @Test
    fun flippingBackIsFree() {
        val w = ceilinged()
        w.run(3)
        w.step(flipPress)
        w.run(SinkingMineWorld.FLIP_COOLDOWN + 1)
        assertTrue(w.canFlip)
        w.step(flipPress)
        assertEquals(1, w.gravity)
        assertEquals(2, w.flipCharges)
        assertEquals(1, w.flips)
    }

    @Test
    fun withNoChargesLeftTheFlipDoesNothingButBackStaysFree() {
        val w = ceilinged()
        w.run(3)
        repeat(3) {
            w.step(flipPress)
            w.run(SinkingMineWorld.FLIP_COOLDOWN + 1)
            w.step(flipPress)
            w.run(SinkingMineWorld.FLIP_COOLDOWN + 1)
        }
        assertEquals(0, w.flipCharges)
        assertEquals(1, w.gravity)
        assertFalse(w.canFlip)
        w.step(flipPress)
        assertEquals(1, w.gravity)
        assertEquals(3, w.flips)
    }

    @Test
    fun flippedWithNoChargesLeftMothCanStillComeBack() {
        val w = ceilinged()
        w.run(3)
        w.step(flipPress)
        w.run(SinkingMineWorld.FLIP_COOLDOWN + 1)
        SinkingMineWorld::class.java.getDeclaredField("flipCharges").apply { isAccessible = true }.setInt(w, 0)
        assertTrue(w.canFlip)
        w.step(flipPress)
        assertEquals(1, w.gravity)
        assertEquals(0, w.flipCharges)
    }

    @Test
    fun lockoutRunsFromOneToZeroOverAboutTwoThirdsOfASecond() {
        val w = ceilinged()
        w.run(3)
        assertEquals(0f, w.flipLockout, 0f)
        w.step(flipPress)
        assertEquals(1f, w.flipLockout, 0.03f)
        assertFalse(w.canFlip)
        w.step(flipPress)
        assertEquals("a second press inside the lockout is ignored", -1, w.gravity)
        // The flip step and the ignored press both count toward the lockout.
        var steps = 2
        while (!w.canFlip) {
            w.step(idle)
            steps++
        }
        assertEquals(40, steps)
        assertEquals(0.67f, steps * DT, 0.01f)
        assertEquals(0f, w.flipLockout, 0f)
    }

    @Test
    fun aChargeComesBackAt100MetresWithAnEvent() {
        val w = ceilinged()
        w.run(3)
        w.step(flipPress)
        assertEquals(2, w.flipCharges)
        w.setBestFeet(100f * SinkingMineWorld.UNITS_PER_METER)
        w.step(idle)
        assertEquals(3, w.flipCharges)
        assertTrue(w.events.any { it.kind == EventKind.FLIP_REGAINED })
    }

    @Test
    fun chargesNeverPassThree() {
        val w = ceilinged()
        w.run(2)
        w.setBestFeet(100f * SinkingMineWorld.UNITS_PER_METER)
        w.step(idle)
        assertEquals(3, w.flipCharges)
        assertTrue(w.events.none { it.kind == EventKind.FLIP_REGAINED })
    }

    @Test
    fun oneChargePerHundredMetresAndNothingBetween() {
        val w = ceilinged()
        w.run(3)
        w.step(flipPress)
        assertEquals(2, w.flipCharges)
        w.setBestFeet(99f * SinkingMineWorld.UNITS_PER_METER)
        w.run(5)
        assertEquals(2, w.flipCharges)
        w.setBestFeet(100f * SinkingMineWorld.UNITS_PER_METER)
        w.run(5)
        assertEquals(3, w.flipCharges)
        w.setBestFeet(150f * SinkingMineWorld.UNITS_PER_METER)
        w.run(5)
        assertEquals(3, w.flipCharges)
    }

    // Dash

    @Test
    fun dashTakesSeventyTwoStepsToComeBackAndSaysSo() {
        val w = SinkingMineWorld(1L).also { it.platforms.retainAll { p -> p.y == 0f } }
        w.run(3)
        assertTrue(w.dashReady)
        assertEquals(0f, w.dashCooldownFraction, 0f)
        w.step(MineInput().apply { dash = true })
        assertFalse(w.dashReady)
        assertEquals(1f, w.dashCooldownFraction, 0.02f)
        var steps = 1
        var readyEvents = 0
        while (!w.dashReady) {
            w.step(idle)
            steps++
            readyEvents += w.events.count { it.kind == EventKind.DASH_READY }
        }
        assertEquals(72, steps)
        assertEquals(1.2f, steps * DT, 0.001f)
        assertEquals(1, readyEvents)
        assertEquals(0f, w.dashCooldownFraction, 0f)
    }

    @Test
    fun dashLastsTenStepsAndCoversAboutTheSameGround() {
        val w = SinkingMineWorld(1L).also { it.platforms.retainAll { p -> p.y == 0f } }
        w.run(3)
        val start = w.x
        w.step(MineInput().apply { dash = true; dashDir = 1 })
        var steps = 1
        while (w.dashLeft > 0) {
            w.step(idle)
            steps++
        }
        assertEquals(SinkingMineWorld.DASH_STEPS, steps)
        assertEquals(0.16f, steps * DT, 0.01f)
        // The old dash was 12 steps at 1150 units a second, about 230 units.
        assertEquals(230f, w.x - start, 25f)
    }

    // Surges

    private fun botWorld(seed: Long = 2L) = SinkingMineWorld(seed)

    /** Plays a bot until [seconds] and returns, for each event of [kind], the step it happened on. */
    private fun eventSteps(w: SinkingMineWorld, seconds: Int, vararg kinds: EventKind): Map<EventKind, List<Long>> {
        val seen = kinds.associateWith { ArrayList<Long>() }
        ClimbBot().play(w, seconds * 60) { world ->
            world.events.forEach { e -> seen[e.kind]?.add(world.steps) }
        }
        assertEquals("the bot died early", Phase.PLAYING, w.phase)
        return seen
    }

    @Test
    fun firstSurgeComesAtFifteenSecondsAfterATwoSecondWarning() {
        val seen = eventSteps(botWorld(), 20, EventKind.SURGE_WARNING, EventKind.SURGE)
        assertEquals(listOf(780L), seen.getValue(EventKind.SURGE_WARNING))
        assertEquals(listOf(900L), seen.getValue(EventKind.SURGE))
    }

    @Test
    fun surgesRepeatEveryTwelveToTwentySecondsEachAfterATwoSecondWarning() {
        for (seed in listOf(2L, 6L)) {
            val seen = eventSteps(botWorld(seed), 150, EventKind.SURGE_WARNING, EventKind.SURGE)
            val warnings = seen.getValue(EventKind.SURGE_WARNING)
            val surges = seen.getValue(EventKind.SURGE)
            assertTrue("seed $seed: $surges", surges.size >= 6)
            // The run can end between a warning and its surge.
            assertTrue(warnings.size - surges.size in 0..1)
            warnings.zip(surges).forEach { (warn, surge) -> assertEquals("seed $seed", 120L, surge - warn) }
            surges.zipWithNext { a, b -> assertTrue("seed $seed: gap ${b - a}", b - a in 720L..1200L) }
            assertTrue("surges all alike: $surges", surges.zipWithNext { a, b -> b - a }.toSet().size > 2)
        }
    }

    @Test
    fun surgeSchedulesAreSeededAndDiffer() {
        val a = eventSteps(botWorld(2L), 100, EventKind.SURGE).getValue(EventKind.SURGE)
        val again = eventSteps(botWorld(2L), 100, EventKind.SURGE).getValue(EventKind.SURGE)
        val other = eventSteps(botWorld(6L), 100, EventKind.SURGE).getValue(EventKind.SURGE)
        assertEquals(a, again)
        assertTrue(a != other)
    }

    /** A world whose surge is due at [step], with Moth idle on the floor and the tide rising at its base speed. */
    private fun surgeAt(step: Long): SinkingMineWorld = bare().also {
        SinkingMineWorld::class.java.getDeclaredField("nextSurgeStep").apply { isAccessible = true }.setLong(it, step)
    }

    @Test
    fun warningProgressRunsFromZeroToOneWithAFlagForTheLastHalfSecond() {
        val w = surgeAt(300)
        var warningSteps = 0
        var finalSteps = 0
        var last = -1f
        repeat(299) {
            w.step(idle)
            if (w.surgeStage == SurgeStage.WARNING) {
                warningSteps++
                assertTrue(w.surgeWarningProgress >= last)
                last = w.surgeWarningProgress
                if (w.surgeWarningFinal) finalSteps++
            } else {
                assertEquals(0f, w.surgeWarningProgress, 0f)
            }
        }
        // Warning from step 180 to 299: 120 steps, the last 30 flagged.
        assertEquals(120, warningSteps)
        assertEquals(30, finalSteps)
        assertTrue(last > 0.98f)
        w.step(idle)
        assertEquals(SurgeStage.JUMP, w.surgeStage)
        assertEquals(0f, w.surgeWarningProgress, 0f)
    }

    @Test
    fun theSurgeJumpsTwentyUnitsOverElevenStepsThenRisesAtDoubleSpeedForASecond() {
        val w = surgeAt(130)
        val base = 75f * DT
        val deltas = ArrayList<Float>()
        val stages = ArrayList<SurgeStage>()
        var lava = w.lavaY
        repeat(210) {
            w.step(idle)
            deltas += w.lavaY - lava
            stages += w.surgeStage
            lava = w.lavaY
        }
        // Index i is step i + 1, so the surge hits at index 129.
        val hit = 129
        assertEquals(base, deltas[hit - 1], 0.001f)
        val jump = deltas.subList(hit, hit + SinkingMineWorld.SURGE_JUMP_STEPS)
        assertEquals(SinkingMineWorld.SURGE_JUMP, jump.sumOf { (it - base).toDouble() }.toFloat(), 0.01f)
        val burstStart = hit + SinkingMineWorld.SURGE_JUMP_STEPS
        val burstEnd = burstStart + SinkingMineWorld.SURGE_BURST_STEPS
        deltas.subList(burstStart, burstEnd).forEach { assertEquals(2 * base, it, 0.001f) }
        assertEquals(base, deltas[burstEnd], 0.001f)
        assertEquals(SurgeStage.WARNING, stages[hit - 1])
        assertEquals(SurgeStage.JUMP, stages[hit])
        assertEquals(SurgeStage.IDLE, stages[burstEnd])
        val events = ArrayList<EventKind>()
        val again = surgeAt(130)
        repeat(131) {
            again.step(idle)
            events += again.events.map { it.kind }.filter { it == EventKind.SURGE_WARNING || it == EventKind.SURGE }
        }
        assertEquals(listOf(EventKind.SURGE_WARNING, EventKind.SURGE), events)
    }

    @Test
    fun surgeWorldUnitsMatchTenDpOnA360DpDesign() {
        assertEquals(10f * SinkingMineWorld.WIDTH / 360f, SinkingMineWorld.SURGE_JUMP, 0f)
        assertEquals(0.18f, SinkingMineWorld.SURGE_JUMP_STEPS * DT, 0.01f)
        assertEquals(1f, SinkingMineWorld.SURGE_BURST_STEPS * DT, 0.01f)
    }

    // Hazard gauge

    @Test
    fun gaugeReadsAllThreeStatesInAClimbingRun() {
        for (height in listOf(1400f, 1600f, 1800f)) {
            for (seed in 3L..5L) {
                val w = SinkingMineWorld(seed)
                w.viewHeight = height
                val states = LinkedHashSet<HazardState>()
                ClimbBot().play(w, 120 * 60) { states += it.hazardState }
                assertEquals("the bot should be caught by the tide", Phase.GAME_OVER, w.phase)
                assertEquals("seed $seed view $height: $states", HazardState.entries.toSet(), states)
            }
        }
    }

    @Test
    fun gaugeStatesFollowTheDistanceInScreens() {
        val w = SinkingMineWorld(1L)
        w.viewHeight = 1600f
        // At the start the tide is 430 units under the feet, 0.27 screens: a run opens safe.
        assertEquals(430f / 1600f, w.hazardScreens, 0.001f)
        assertEquals(HazardState.SAFE, w.hazardState)
        var sawDanger = false
        while (w.phase == Phase.PLAYING) {
            w.step(idle)
            val s = w.hazardScreens
            val expected = when {
                s < SinkingMineWorld.HAZARD_DANGER_SCREENS -> HazardState.DANGER
                s < SinkingMineWorld.HAZARD_NEAR_SCREENS -> HazardState.NEAR
                else -> HazardState.SAFE
            }
            assertEquals(expected, w.hazardState)
            sawDanger = sawDanger || w.hazardState == HazardState.DANGER
        }
        assertTrue(sawDanger)
        assertTrue(w.hazardScreens >= 0f)
    }

    // GRIP walls

    private fun gripOnly(w: SinkingMineWorld, grip: Boolean) {
        for (spans in listOf(w.leftSpans, w.rightSpans)) {
            spans.clear()
            spans += WallSpan(-5000f, 5000f, grip, if (grip) 1 else 0)
        }
    }

    private fun bare(): SinkingMineWorld = SinkingMineWorld(1L).also { it.platforms.retainAll { p -> p.y == 0f } }

    @Test
    fun wallSlideAndWallJumpNeedAGripSpan() {
        fun against(w: SinkingMineWorld): Boolean {
            var slid = false
            repeat(50) {
                w.step(MineInput().apply { left = true; jump = true })
                slid = slid || w.wallSide == -1
            }
            return slid
        }

        val grip = bare().also { gripOnly(it, true) }
        assertTrue("a grip wall slides", against(grip))
        grip.step(MineInput().apply { left = true })
        assertEquals(-1, grip.wallSide)
        grip.step(MineInput().apply { left = true; jump = true })
        assertTrue("and kicks off", grip.vx > 0f && grip.vy > 0f)
        assertTrue(grip.events.any { it.kind == EventKind.WALL_JUMP })

        val plain = bare().also { gripOnly(it, false) }
        assertFalse("a plain wall does not slide", against(plain))
        plain.step(MineInput().apply { left = true })
        plain.step(MineInput().apply { left = true; jump = true })
        assertEquals(0, plain.wallSide)
        assertTrue("and does not kick", plain.vx <= 0f)
        assertTrue(plain.events.none { it.kind == EventKind.WALL_JUMP })
    }

    @Test
    fun aPlainWallDoesNotSlowTheFall() {
        fun fastestFall(grip: Boolean): Float {
            val w = bare().also { gripOnly(it, grip) }
            var fastest = 0f
            repeat(70) {
                w.step(MineInput().apply { left = true; jump = true })
                fastest = minOf(fastest, w.vy)
            }
            return fastest
        }
        assertTrue("grip slows to a slide", fastestFall(true) > -500f)
        assertTrue("plain wall falls freely", fastestFall(false) < -800f)
    }

    @Test
    fun gripSpansCoverTheShaftWithAMix() {
        for (seed in 1L..200L) {
            val gen = LevelGenerator(seed)
            gen.fill(30_000f, ArrayList())
            for (spans in listOf(gen.leftSpans, gen.rightSpans)) {
                assertEquals(0f, spans.first().y0, 0f)
                assertTrue(spans.last().y1 >= 30_000f)
                spans.zipWithNext { a, b ->
                    assertEquals("seed $seed: gap between spans", a.y1, b.y0, 0f)
                    assertTrue("seed $seed: neighbours alike", a.grip != b.grip)
                }
                assertTrue("seed $seed: has plain spans", spans.any { !it.grip })
                assertTrue("seed $seed: has grip spans", spans.count { it.grip } >= 3)
                // Plain spans are one block, 500 to 1400 long. Grip spans may chain, so they can run longer.
                spans.filter { !it.grip }.forEach {
                    assertTrue("seed $seed: plain span ${it.y1 - it.y0}", it.y1 - it.y0 in 499f..1401f)
                }
                spans.filter { it.grip }.forEach { assertTrue(it.y1 - it.y0 >= 499f) }
                // Ordinals count grip spans from the bottom, 1 first, and plain spans carry 0.
                assertEquals((1..spans.count { it.grip }).toList(), spans.filter { it.grip }.map { it.ordinal })
                assertTrue(spans.filter { !it.grip }.all { it.ordinal == 0 })
            }
        }
    }

    @Test
    fun theFirstStretchIsGripOnBothSidesAndNeverBothPlainAfter() {
        for (seed in 1L..200L) {
            val gen = LevelGenerator(seed)
            gen.fill(30_000f, ArrayList())
            assertTrue("seed $seed: left", gen.leftSpans.first().grip && gen.leftSpans.first().y1 >= 1200f)
            assertTrue("seed $seed: right", gen.rightSpans.first().grip && gen.rightSpans.first().y1 >= 1200f)
            var y = 0f
            while (y < 30_000f) {
                val left = gen.leftSpans.first { it.contains(y) }
                val right = gen.rightSpans.first { it.contains(y) }
                assertTrue("seed $seed: nothing to grab at $y", left.grip || right.grip)
                y += 25f
            }
        }
    }

    @Test
    fun sameSeedGivesSameWalls() {
        fun spans(seed: Long) = LevelGenerator(seed).also { it.fill(10_000f, ArrayList()) }.let { g ->
            (g.leftSpans + g.rightSpans).map { Triple(it.y0, it.y1, it.grip) }
        }
        assertEquals(spans(5), spans(5))
        assertTrue(spans(5) != spans(6))
    }

    @Test
    fun deathBesideAGripSpanKnowsWhichOne() {
        val w = bare()
        val left = MineInput().apply { this.left = true }
        while (w.phase == Phase.PLAYING) w.step(left)
        assertTrue(w.deathBesideGrip)
        assertEquals(-1, w.deathGripSide)
        assertEquals(1, w.deathGripOrdinal)
        assertNotNull(w.deathGrip)
        assertEquals(w.leftSpans.first(), w.deathGrip)
    }

    @Test
    fun deathInTheMiddleOrBesidePlainWallHasNoGripSpan() {
        val middle = bare()
        while (middle.phase == Phase.PLAYING) middle.step(idle)
        assertFalse(middle.deathBesideGrip)
        assertEquals(0, middle.deathGripOrdinal)
        assertNull(middle.deathGrip)

        val plain = bare().also { gripOnly(it, false) }
        val left = MineInput().apply { this.left = true }
        while (plain.phase == Phase.PLAYING) plain.step(left)
        assertFalse(plain.deathBesideGrip)
        assertEquals(0, plain.deathGripOrdinal)
    }

    @Test
    fun laterGripSpansCountUpFromTheBottom() {
        val w = bare()
        gripOnly(w, false)
        w.leftSpans.clear()
        w.leftSpans += WallSpan(-1000f, 0f, true, 1)
        w.leftSpans += WallSpan(0f, 200f, false, 0)
        w.leftSpans += WallSpan(200f, 4000f, true, 2)
        // On the floor Moth's middle is at 35, in the plain span, so this death has no grip.
        val left = MineInput().apply { this.left = true }
        while (w.phase == Phase.PLAYING) w.step(left)
        assertFalse(w.deathBesideGrip)
        val up = bare()
        up.leftSpans.clear()
        up.leftSpans += WallSpan(-1000f, 4000f, true, 3)
        while (up.phase == Phase.PLAYING) up.step(left)
        assertEquals(3, up.deathGripOrdinal)
    }
}
