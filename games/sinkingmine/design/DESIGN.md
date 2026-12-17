# Sinking Mine design

The design lives on a doop.design canvas. The canvas link is kept out of this public repo, in
`design/LOCAL.md`, which git ignores. This file records what the design says, so the code can
be checked against it without opening the canvas.

Source: the doop canvas, checked live on 17 Dec 2026 (pages "Climber · screens" and "Climber ·
system & specs"; nothing there changed after the design session ended). `renders/` holds a PNG
of each key frame, so the design can be read offline. Where the canvas changes later, it wins.

## Files

- `source/moth_sprites/`: the seven Moth poses at full size, transparent background.
- `source/moth_crops/`: the front and side reference crops of Moth.
- `source/moth_env/`: platform, wall, hazard, shaft backgrounds, icons (white, 384 px), effects
  and the app icon and logo. `vfx/additive/` is light on black, drawn with additive blending.
  `vfx/alpha/` is the same art with a transparent background.
- `renders/component_sheet.png`: every component state, rendered from the canvas.
- `renders/moth_poses.png`: the seven poses side by side.
- `renders/01_*` to `11_*`: the screens (HUD, flip, ghosts, run summary, menu, settings).
- `renders/spec_*`: the flip, ghost, motion, gesture, game over, tokens and decisions specs.

The game ships downscaled copies in `src/main/res/drawable-nodpi/`. Regenerate those from
`source/`, never edit them by hand.

## Brief

Portrait endless climber, 360 x 800 dp base, dark world, sessions of 1 to 5 minutes. A tide
rises from below and ends the run on touch. Moves: run, jump, wall slide and wall jump, dash on
a cooldown, and gravity flip with limited charges. Gray translucent ghosts climb the same shaft
as atmosphere; they can't touch the player, and a counter shows how many are left as the tide
catches them. Must be readable at a glance: the next platform, the hazard and which abilities
are ready. Never rely on color alone.

Direction chosen: A, "Signal Grid". Cold dark world, everything standable is pale and lit on
its top edge, everything that kills is coral and striped. Dark only; the light menu was dropped.

## Tokens

| Token | Value | Use |
|---|---|---|
| world.deep | #0A0E1F | background, HUD chip base |
| surface.1 | #131A33 | cards, rows |
| wall.normal | #222C55 | plain walls, no grip |
| platform.fill | #DDE6FF | standable |
| accent.cyan | #7DF9FF | platform lip, Moth lamp, primary |
| grip.amber | #FFB547 | wall-jumpable walls, surge warning line |
| hazard.coral | #FF4D6D | hazard |
| flip.violet | #B58CFF | gravity flip |
| ghost.gray | #9AA3B8 | ghosts |
| text.primary | #F2F6FF | 15.9:1 on world.deep |
| text.secondary | #B9C4F0 | 9.7:1 |
| text.disabled | #8E9BCB | 5.6:1 |

Colorblind palette: grip #0072B2, hazard white with black 45-degree stripes, surge line #E69F00,
flip #CC79A7. Spacing 4, 8, 12, 16, 24, 32 dp, screen margin 24 dp. Type: JetBrains Mono for
numbers and in-game text, Nunito for menus. In code the play screen reads every color from `MinePalette` (`ui/MinePalette.kt`), a game-only
palette with the tokens above. `MinePalette.Colorblind` holds the replacements and is not wired to a setting yet.
Fonts are in `ui/MineType.kt`: JetBrains Mono for numbers and in-game text, Nunito (variable font) for labels.

## Controls

One scheme, gestures only. The button layouts on the canvas's parked page are out of scope.

- Left half: floating stick, horizontal only. 24 dp dead zone, 56 dp radius, the anchor follows
  the thumb.
- Right half: tap to jump, hold for a higher jump (about 200 ms, to tune). A tap while sliding on
  a wall is the wall jump, with a 120 ms input buffer.
- Dash: a sideways flick on the right half, at least 600 dp/s, 1.2 s cooldown, about 160 ms long. Speed comes
  from the pointer's recent path (`FlickDetector`: any stretch of the last 100 ms that ends now, at least 24 ms
  long, 16 dp of travel, sideways speed 1.5x the vertical), so a finger that rests and then flicks still dashes.
- Flip: the only visible button, right edge, 520 dp from the top, 64 dp hit area.
- Touch priority: a touch that starts on Flip or Pause belongs to the button, with an 8 dp dead
  margin. A drag that ends over a button does nothing. Pause fires on release.
- Hints "MOVE" and "JUMP / DASH" show for the first three runs. The run count is `runs` in the game's storage,
  counted when a run starts.

## HUD

Kept in screen space; it never flips. Top 120 dp, center clear.

- Layout (frame 01): top row is height chip ("412 m", up arrow), ghosts chip ("14 left") and a
  round pause button. Second row is a dash pill (arrow, bar, "READY") and the flip pips.
- Counters: height (m), ghosts left, time.
- Flip charges: 3 pips, filled diamond when available, dashed outline when spent.
- Dash cooldown: the READY pill in the HUD; its bar refills during the cooldown.
- Hazard gauge on the left edge: safe, near, danger (the marker pulses and shows "!"). The marker
  shape changes, not only its color. The canvas thresholds (8 and 3 screens) can't happen: the tide
  catches up within about one screen of Moth. The code measures the gap from Moth's lowest point to
  the tide in screens (`hazardScreens`, gap divided by view height) and uses **safe at 0.25 screens or
  more, near from 0.12 to 0.25, danger under 0.12**. A run starts at about 0.28, so it opens in safe
  and the gauge only warns once the tide gains on Moth. The
  numbers are `HAZARD_NEAR_SCREENS` and `HAZARD_DANGER_SCREENS` in `SinkingMineWorld`, and a test plays
  a climbing bot to check that all three states occur.
- Gauge position (decided in code): the marker runs along the rail from the top (tide touching) to the
  bottom (a third of a screen or more away), so the three states sit at about 0.3 and 0.7 of the rail. The
  rail is at x 22 dp, 24 x 240 dp, 118 dp under the chips. The old red glow at the bottom edge and the heartbeat haptic are gone; the
  gauge carries that warning.
- Pause: 56 dp.

## World

- Platforms: pale slab with a bright cyan top lip. Nothing else is lit like that.
- Walls: plain walls, and wall-jumpable "GRIP" walls in amber with sawtooth notches, so they
  differ in shape even in grayscale.
- Hazard: striped leading band. States: rising; warning, an amber dashed line 14 dp above it,
  2 s before a surge; surge, it jumps up 10 dp in 180 ms with chevrons on the edge.
- Surge schedule (decided in code): the first surge comes at 15 s, then one every 12 to 20 s from the
  seeded run. The warning is 2.0 s, the last 0.5 s of it flagged. The jump is 20 world units (10 dp on
  the 360 dp design width, 720 units wide) over 180 ms. The rules move the tide in a straight line; the drawn edge
  follows ease-out-back (`SurgeMotion`), so for those 180 ms it runs ahead of the kill line by up to 6 dp and ends
  1 dp past it before it settles. After the jump the tide rises at double speed
  for 1 s. **The speed burst is a tuning addition, not in the canvas.**
- Walls (decided in code): each side is a column of spans, plain or grip. The first 1200 to 1400 units
  are grip on both sides. After that each block of 500 to 1400 units has grip on at least one side, so
  there is never a stretch with nothing to grab. Wall slide and wall jump work only beside a grip span.
  No route needs a wall: the path slabs are always reachable by jumping.
- Drawing: grip spans are the notched amber tile, plain spans the same tile in grayscale at 0.75 brightness, cut
  off at the wall's own edge so the notches that stick out are gone. A 2 dp amber line marks each end of a grip span.

## Gravity flip

3 charges per run; one regenerates every 100 m of best height, up to 3 (decided). Going upside
down costs a charge, coming back to normal is free, and there is a 0.67 s lockout between flips.
Out of charges, the button shows a
slash and a dotted ring. The transition takes 260 ms: the button pulses 1.08x, Moth squashes
0.9 and mirrors (0 to 120 ms), a 14% violet tint fades in over the world only, 6 dp violet bars
slide in at the top and bottom edges, the camera offset eases from 30% to 70% of the screen
height (220 ms), and a 36 dp violet arrow pointing to the new "down" draws in (120 to 260 ms) and
fades after 1.2 s. Moth settles with a spring (cubic-bezier .3, 1.4, .5, 1).

**Camera offset not built.** The 30% to 70% ease was tried as a drawing-only shift of 15% of the view height.
The rules' camera only goes up and the tide, the fall-out line and `hazardScreens` all measure against it, so
the shift pushed the tide off the bottom of the screen in the one state where the player most needs it. A real
change belongs in `followCamera` in the rules (a lower anchor while flipped), where the kill line and the
gauge can follow. Left out until that is decided. While flipped,
platform undersides get a 4 px violet lip and the top lips dim. The world never rotates. Orientation cue: Moth's gem and eye stay on
the "up" side. The hazard gauge marker stays at the bottom.

## Ghosts

14 per run, atmosphere only (decided in code). They start staggered on the floor and hop up the path
slabs, resting a random time between hops, and they never touch Moth or each other. Each keeps a lead
over the tide (350 to 2100 units at the start) that shrinks to nothing at its own moment between 20 s and 250 s, so the tide catches
them one at a time: a few in the first minute, most by minute four. A ghost is caught when the tide
reaches its feet.

Spread (decided in code): with one lead range of 700 to 1500 units, three to twelve ghosts shared a slab for three
quarters of a run. Now a ghost looks at the next five path slabs and takes the first with room for another (at most 2
share a slab), jumps a slab or two higher when they are full, sometimes skips one anyway, and lands on the free spot
farthest from the ghosts already there. A ghost with the tide at its heels ignores the crowd. Over simulated runs a
third ghost shares a slab in about 4 to 17% of the steps (`GhostBunchingTest`). Extra slabs are not used: some crumble. Its death lasts 900 ms, then it is removed. The score is height only.

A faded echo of Moth, derived from the idle sprite, never a threat. Grayscale idle sprite at 20%,
12% within 24 dp of Moth, no outline, no collision, drawn behind Moth and platforms. At most 6 on
screen; past that the farthest fade out over 300 ms. Death in the tide: coral tint at 50%, sinks
12 dp and flattens to 70% (0 to 400 ms), dissolves to 8% with 5 drip lines (400 to 900 ms). The
HUD counter ticks down with a pulse and a soft "blip", no haptic.

In code (`GhostVisibility`, `RenderGhosts.kt`): a ghost being caught always takes one of the six slots, so its
death is seen; the rest are the nearest to the camera centre. Dying ghosts are drawn over the tide, or the slime
would hide the whole death. Moth, platforms and the tide still draw over living ghosts.

## Motion and feedback

Every effect has a reduced-motion version.

| Moment | Motion | Haptic | Sound | Reduced motion |
|---|---|---|---|---|
| Gravity flip | 260 ms, see above | double tick, 15 ms with a 40 ms gap | low sweep down, then up | no spin or camera ease; tint and bars switch at once |
| Surge warning | 2 s ahead: dashed line pulses 1 Hz, gauge marker grows 1.3x with "!". Last 0.5 s: line goes solid, pulse doubles | soft pulse every 500 ms, every 250 ms in the last 0.5 s | low rumble swell, 2 s | no pulse, line steady, "!" stays |
| Surge | +10 dp in 180 ms, ease-out-back, chevrons flash, 3 dp shake for 200 ms | strong thump, 40 ms | heavy slosh | no shake or jump, chevrons stay 400 ms |
| Dash trail | 3 copies at 0.5 / 0.3 / 0.15 opacity, 14 dp apart, fade 180 ms | short click, 20 ms | airy whoosh | single 2 px cyan streak |
| Wall-jump spark | 4 amber lines burst 10 dp in 140 ms, Moth squashes 0.9x for 60 ms | light tick, 10 ms | metal scrape, pop | static amber chevron, 100 ms |
| Retry | summary slides down 160 ms, Moth drops in over 240 ms, under 500 ms to control | single tick, 10 ms | rising two-note chime | 150 ms cross-fade |
| Ability ready | ring pulses once 1.1x for 200 ms, cooldown ring sweeps clockwise | tick, 8 ms | soft ping | ring fills, no pulse |
| Death and game over | 1.4 s: input locks, coral flash at 20% for 80 ms, the world freezes while the tide rises 40 dp and the camera zooms 1.05x (0 to 300 ms), Moth tips 70 degrees and sinks while the HUD fades (300 to 700 ms), overlay to 85% and the height counts up (700 to 1100), rows slide up staggered 60 ms and the new-best chip pops (1100 to 1400), Retry takes focus at 1400 ms. Taps before 700 ms are ignored | long buzz, 80 ms | glub, descending tone | no flash, zoom or count-up; 200 ms fade |

Global rules: no flash faster than 3 per second; screen shake always under 4 dp and removed by
reduced motion; haptics and sound have their own toggles and are never the only cue.

In code (`fx/Motion.kt`, `fx/HapticPatterns.kt`, `ui/Haptics.kt`): every timing above is a plain function of time and has a
JVM test. Where the code differs from the table:

- Death: Moth sinks 14 dp over 300 to 700 ms (the table says 6 dp), because the tide has already risen 40 dp in front of
  it. The dead Moth is drawn before the tide, so the tide covers the lower part. The result appears at 700 ms and the
  summary is drawn over the play screen, which keeps the frozen shaft and the dark overlay (700 to 1100 ms) under it.
  `SinkingMineViewModel.deathMillis` runs to 1400 ms (200 ms with reduced motion) for the summary's own timings.
- Reduced motion: the setting is the `reducedMotion` argument of `PlayScreen`. It turns off the shake, the death flash,
  zoom, tilt and sink, the flip spin and squash, the wall-jump squash and the 1.1x and 1.08x pulses; the dash trail
  becomes one 2 dp cyan streak (120 ms), the wall-jump spark a static amber chevron (100 ms), the ghost death a 200 ms
  fade, the death a 200 ms fade to the summary, the new run a 150 ms fade-in. The surge jump is the rules' own and stays,
  drawn in a straight line, and the chevrons stay at full strength for 400 ms.
- New run: Moth drops in from 64 dp above over 240 ms with the spring and lands with a small squash. The spawn swirl
  is gone. The first run uses the same drop.
- Haptics: dash 20 ms, wall jump 10 ms, flip 15 + 40 + 15 ms, surge warning 30 ms pulses (every 500 ms, every 250 ms in
  the last 500 ms), surge 40 ms, death 80 ms, retry 10 ms, dash or flip charge ready 8 ms. Jump, landing, ghost loss and
  the heartbeat have none. The `hapticsEnabled` argument of `PlayScreen` turns them all off.

## Screens

- Menu: logo, Play, Daily shaft (seed, time until reset), best height, Settings, How to play.
  States: first run (best shows `--`) and daily done ("next in 6h").
- Onboarding: 4 steps (move, jump, dash, flip), shown as gestures, not text. Skippable.
- Settings: Music and Effects sliders, Haptics, Colorblind mode, Reduced motion, Reset best
  height, Privacy and credits.
- Run summary: "RUN OVER", height, new-best chip, a cause line ("Caught by the tide at the 3rd
  notched wall"), then rows Best, Time, Ghosts outlasted ("9 / 14"), Flips used; Retry in one
  tap, and Menu. Moth lies half-submerged in the tide over the full shaft background.
- Picker card: shaft, a platform, Moth idle and the hazard strip.

## Where the code differs (as of 17 Dec 2026, updated after the play-screen pass)

Checked against the code in `games/sinkingmine`. Decide each one: change the code, or update
the design to match. "Done" rows were finished in the rules pass (piece A of five) or the play-screen
pass (piece B); work that still needs doing is named in the row.

| Design | Code | Kind |
|---|---|---|
| Ghosts are atmosphere runners with a "ghosts left" counter | Done: 14 AI climbers, grayscale idle (jump pose while hopping) at 20%, 12% near Moth, at most 6 drawn with 300 ms fades, coral sinking death with drips | done |
| Gems not in the design | Done: gems, gem score and the gem counter are gone | done |
| Flip: 3 charges, HUD pips | Done: 3 charges, +1 per 100 m, free return, 0.67 s lockout; three diamond pips in the HUD | done |
| Dash READY pill in the HUD, 1.2 s cooldown | Done: pill with icon, refilling bar and READY or seconds left | done |
| Hazard gauge on the left edge | Done: safe, near, danger markers that differ in size and shape, coral rail and "!" in danger. The bottom red glow is removed | done |
| Hazard warning and surge | Done: dashed amber line pulsing at 1 Hz (solid at 2 Hz in the last 0.5 s), solid top line, gauge marker 1.3x with "!", chevrons during the jump and 0.4 s after, the drawn edge on ease-out-back, a 3 dp shake for 200 ms | done |
| Plain walls and GRIP walls | Done: grip spans are the notched amber tile, plain spans grayscale at 0.75 without notches, amber lines at span ends | done |
| HUD counters: height, ghosts, time | Height and ghosts chips as in frame 01. The time chip from the component sheet is not in the HUD frame and is not drawn | done |
| Flip transition: violet tint, edge bars, arrow, camera shift, violet undersides | Tint, edge bars, arrow, violet undersides with dimmed top lips are done, on the 260 ms timing, with Moth squashing to 0.9 and mirroring in 120 ms on the spring curve. The camera shift was tried and left out (see Gravity flip) | partly missing |
| Motion haptics: dash click, wall-jump tick, death long buzz | Done: the lengths of the table (see Motion and feedback). Jump, landing and heartbeat haptics are removed | done |
| Dash trail: 3 copies | Done: 3 copies at 0.5, 0.3 and 0.15, 14 dp apart, fading over 180 ms | done |
| Screen shake under 4 dp | Done: only the surge shakes, 3 dp for 200 ms; landing, dash, flip and death no longer shake | done |
| Run summary cause line | The rules record whether Moth died beside a grip span and its number (`deathBesideGrip`, `deathGripOrdinal`). The text is still the generic line | rules done, text missing |
| Stick 24 dp dead zone, 56 dp radius | Done | done |
| Dash flick at least 600 dp/s | Done: speed from the pointer path, 16 dp minimum travel | done |
| Flip button 520 dp from the top | Done: 64 dp, centre at 65% of the screen height, 14 dp from the right edge, with buttons-win touch priority | done |
| Pause 56 dp | Done: 56 dp, fires on release inside its area, 8 dp dead margin | done |
| Flip haptic: double tick | Done: 15 ms, 40 ms gap, 15 ms | done |
| Fonts JetBrains Mono and Nunito | Done on the play screen. The menu, summary and pause screens still use the system fonts | partly missing |
| Violet #B58CFF, coral #FF4D6D | Done in `MinePalette`. The menu and summary screens still use their own literals | partly missing |
| Menu: Daily shaft, Settings, How to play | Play and Picker only | missing |
| Onboarding, 4 steps and hints | The "MOVE" and "JUMP / DASH" hints show for the first 3 runs. The 4-step onboarding is still missing | partly missing |
| Settings screen | None, so no way to turn off haptics | missing |
| Reduced motion and colorblind modes | The play screen takes `reducedMotion` and applies it to what piece C built (see Motion and feedback). No setting turns it on yet, and the colorblind palette is not wired | partly missing |
| Sound | None | missing |
| Game over: ghosts outlasted, taps ignored until Retry | The death sequence is rebuilt on the play screen (flash, freeze, tip and sink, HUD fade, hand-off at 700 ms, input locked, Retry ignored until the hand-off). The summary's count-up, row slide and best chip are still the old screen's | partly missing |
