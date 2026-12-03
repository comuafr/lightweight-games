package lg.core.games.nonogram

import lg.core.GameStatus
import lg.core.games.nonogram.NonogramGame.Companion.STATE_BLANK
import lg.core.games.nonogram.NonogramGame.Companion.STATE_CROSSED
import lg.core.games.nonogram.NonogramGame.Companion.STATE_FILLED
import lg.core.util.Rng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

public class NonogramRulesTest {
    private fun newGame(seed: Long = 1L): NonogramGame {
        val game = NonogramGame()
        game.resize(360f, 640f)
        game.reset(seed)
        return game
    }

    @Test
    public fun cluesAreComputedCorrectlyFromAPicture(): Unit {
        // 5x5 picture, row 0 = "1 1 0 1 1" -> clues [1,1]; row 2 = "0 0 0 0 0" -> no clues.
        val size = 5
        val picture = BooleanArray(size * size)
        picture[0] = true
        picture[1] = true
        picture[3] = true
        picture[4] = true
        val rowClueCount = IntArray(size)
        val rowClues = IntArray(size * NonogramGenerator.MAX_CLUES)
        val colClueCount = IntArray(size)
        val colClues = IntArray(size * NonogramGenerator.MAX_CLUES)
        NonogramGenerator.computeClues(size, picture, rowClueCount, rowClues, colClueCount, colClues)

        assertEquals(2, rowClueCount[0])
        assertEquals(2, rowClues[0 * NonogramGenerator.MAX_CLUES + 0])
        assertEquals(2, rowClues[0 * NonogramGenerator.MAX_CLUES + 1])
        assertEquals(0, rowClueCount[2])
        assertEquals(1, colClueCount[0]) // column 0 has only row 0 filled
        assertEquals(1, colClues[0 * NonogramGenerator.MAX_CLUES + 0])
    }

    @Test
    public fun lineSolverDeducesAFullyConstrainedLine(): Unit {
        // A line of length 5 with a single clue [5] must be fully filled.
        val state = IntArray(5) { LineSolver.UNKNOWN }
        val budget = LineSolver.Budget(10_000)
        val scratch = LineSolver.Scratch(5)
        val changed = LineSolver.deduceLine(5, intArrayOf(5), 1, state, budget, scratch)
        assertTrue(changed)
        for (v in state) assertEquals(LineSolver.FILLED, v)
    }

    @Test
    public fun lineSolverDeducesTheOverlapOfATightClue(): Unit {
        // Length 5, clue [4]: placements are positions 0..3 or 1..4, so cells 1,2,3 are forced filled.
        val state = IntArray(5) { LineSolver.UNKNOWN }
        val budget = LineSolver.Budget(10_000)
        val scratch = LineSolver.Scratch(5)
        LineSolver.deduceLine(5, intArrayOf(4), 1, state, budget, scratch)
        assertEquals(LineSolver.FILLED, state[1])
        assertEquals(LineSolver.FILLED, state[2])
        assertEquals(LineSolver.FILLED, state[3])
        assertEquals(LineSolver.UNKNOWN, state[0])
        assertEquals(LineSolver.UNKNOWN, state[4])
    }

    @Test
    public fun lineSolverMarksAnEmptyLineWhenThereAreNoClues(): Unit {
        val state = IntArray(4) { LineSolver.UNKNOWN }
        val budget = LineSolver.Budget(10_000)
        val scratch = LineSolver.Scratch(4)
        val changed = LineSolver.deduceLine(4, IntArray(0), 0, state, budget, scratch)
        assertTrue(changed)
        for (v in state) assertEquals(LineSolver.EMPTY, v)
    }

    @Test
    public fun generatedEasyPuzzlesAreUsuallySolvableByPureLogic(): Unit {
        // Not a hard guarantee (bounded attempts), but density/size for EASY
        // should make this true for the vast majority of seeds.
        var solvableCount = 0
        val trials = 10
        for (seed in 0 until trials) {
            val puzzle = NonogramGenerator.generate(Rng(seed.toLong()), NonogramGenerator.Difficulty.EASY)
            if (puzzle.solvableByLogic) solvableCount++
        }
        assertTrue(solvableCount >= trials - 2, "expected most EASY puzzles to be logic-solvable, got $solvableCount/$trials")
    }

    @Test
    public fun generationStaysWellUnderTheGenerousTestBound(): Unit {
        val elapsed = kotlin.time.measureTime {
            for (seed in 0 until 5) {
                NonogramGenerator.generate(Rng(seed.toLong()), NonogramGenerator.Difficulty.HARD)
            }
        }
        assertTrue(elapsed.inWholeMilliseconds < 7500, "5 HARD (12x12) generations took ${elapsed.inWholeMilliseconds}ms")
    }

    @Test
    public fun generatedPictureMatchesItsOwnClues(): Unit {
        val puzzle = NonogramGenerator.generate(Rng(2L), NonogramGenerator.Difficulty.MEDIUM)
        val rowClueCount = IntArray(puzzle.size)
        val rowClues = IntArray(puzzle.size * NonogramGenerator.MAX_CLUES)
        val colClueCount = IntArray(puzzle.size)
        val colClues = IntArray(puzzle.size * NonogramGenerator.MAX_CLUES)
        NonogramGenerator.computeClues(puzzle.size, puzzle.picture, rowClueCount, rowClues, colClueCount, colClues)
        assertEquals(puzzle.rowClueCount.toList(), rowClueCount.toList())
        assertEquals(puzzle.colClueCount.toList(), colClueCount.toList())
    }

    @Test
    public fun tappingPaintsACellFilled(): Unit {
        val game = newGame()
        game.debugStartWithDifficulty(NonogramGenerator.Difficulty.EASY)
        game.debugTap(0)
        assertEquals(NonogramGame.STATE_FILLED, game.debugCellState(0))
    }

    @Test
    public fun tappingAgainClearsTheCell(): Unit {
        val game = newGame()
        game.debugStartWithDifficulty(NonogramGenerator.Difficulty.EASY)
        game.debugTap(0)
        game.debugTap(0)
        assertEquals(NonogramGame.STATE_BLANK, game.debugCellState(0))
    }

    @Test
    public fun longPressTogglesACrossMark(): Unit {
        val game = newGame()
        game.debugStartWithDifficulty(NonogramGenerator.Difficulty.EASY)
        game.debugToggleCross(0)
        assertEquals(NonogramGame.STATE_CROSSED, game.debugCellState(0))
        game.debugToggleCross(0)
        assertEquals(NonogramGame.STATE_BLANK, game.debugCellState(0))
    }

    @Test
    public fun fillingExactlyThePictureWins(): Unit {
        val game = newGame()
        game.debugStartWithDifficulty(NonogramGenerator.Difficulty.EASY)
        val size = game.debugSize()
        for (i in 0 until size * size) {
            if (game.debugPicture(i)) {
                game.debugTap(i)
            }
        }
        assertTrue(game.status is GameStatus.Over)
        assertEquals(GameStatus.SOLO_WIN, (game.status as GameStatus.Over).winner)
    }

    @Test
    public fun crossesDoNotAffectWinDetection(): Unit {
        val game = newGame()
        game.debugStartWithDifficulty(NonogramGenerator.Difficulty.EASY)
        val size = game.debugSize()
        for (i in 0 until size * size) {
            if (game.debugPicture(i)) {
                game.debugTap(i)
            } else {
                game.debugToggleCross(i)
            }
        }
        assertTrue(game.status is GameStatus.Over)
    }

    @Test
    public fun snapshotRestoreRoundTripsInChoosingMode(): Unit {
        val game = newGame(seed = 9L)
        val data = game.snapshot()
        assertTrue(data != null)
        val restored = NonogramGame()
        restored.resize(360f, 640f)
        assertTrue(restored.restore(data))
        assertTrue(restored.debugChoosing())
    }

    @Test
    public fun snapshotRestoreRoundTripsMidGame(): Unit {
        val game = newGame(seed = 10L)
        game.debugStartWithDifficulty(NonogramGenerator.Difficulty.MEDIUM)
        game.debugTap(0)
        game.debugToggleCross(1)

        val data = game.snapshot()
        assertTrue(data != null)
        val restored = NonogramGame()
        restored.resize(360f, 640f)
        assertTrue(restored.restore(data))
        assertFalse(restored.debugChoosing())
        assertEquals(game.debugSize(), restored.debugSize())
        assertEquals(game.score, restored.score)
        val size = game.debugSize()
        for (i in 0 until size * size) {
            assertEquals(game.debugPicture(i), restored.debugPicture(i))
            assertEquals(game.debugCellState(i), restored.debugCellState(i))
        }
    }

    @Test
    public fun restoreRejectsCorruptData(): Unit {
        val game = newGame()
        assertFalse(game.restore("not a valid save"))
        assertFalse(game.restore(""))
    }

    @Test
    public fun aClueIsBoldOnceTheRunOfItsNumberIsFilled(): Unit {
        val game = newGame()
        game.debugStartWithDifficulty(NonogramGenerator.Difficulty.entries.first())
        game.resize(360f, 640f)
        // Row 0: the clues are read from the game, and nothing is filled yet.
        val scene = lg.core.scene.Scene()
        game.render(scene)
        val clues = game.debugRowClueCount(0)
        for (k in 0 until clues) assertFalse(game.debugRowSatisfied(0, k))

        // Fill exactly the first clue's run, from the left edge of row 0.
        val first = game.debugRowClue(0, 0)
        for (c in 0 until first) game.debugSetState(c, STATE_FILLED)
        game.render(scene)
        assertTrue(game.debugRowSatisfied(0, 0), "a run of $first matches the clue $first")

        // A run that is too long matches nothing.
        game.debugSetState(first, STATE_FILLED)
        game.render(scene)
        assertFalse(game.debugRowSatisfied(0, 0), "a run of ${first + 1} does not match $first")
    }

    private fun tapAt(game: NonogramGame, idx: Int): lg.core.input.Gesture =
        lg.core.input.Gesture().also {
            it.kind = lg.core.input.GestureKind.TAP
            it.x = game.debugCellCenterX(idx)
            it.y = game.debugCellCenterY(idx)
        }

    @Test
    public fun aLongPressCrossesWithoutFillingFirst() {
        val game = newGame()
        game.debugStartWithDifficulty(NonogramGenerator.Difficulty.EASY)
        game.resize(360f, 640f)
        val blank = (0 until 25).first { game.debugCellState(it) == STATE_BLANK }
        val press = lg.core.input.Gesture().also {
            it.kind = lg.core.input.GestureKind.LONG_PRESS
            it.x = game.debugCellCenterX(blank)
            it.y = game.debugCellCenterY(blank)
        }
        game.onGesture(press)
        assertEquals(STATE_CROSSED, game.debugCellState(blank))
        // A tap on a crossed cell fills it.
        game.onGesture(tapAt(game, blank))
        assertEquals(STATE_FILLED, game.debugCellState(blank))
    }

    @Test
    public fun aDragPaintsNothingButATapFills(): Unit {
        val game = newGame()
        game.debugStartWithDifficulty(NonogramGenerator.Difficulty.EASY)
        game.resize(360f, 640f)
        // A tap on one cell fills it.
        val cells = (0 until 25).filter { game.debugCellState(it) == STATE_BLANK }
        val tapped = cells[0]
        val other = cells[1]
        game.onGesture(tapAt(game, tapped))
        assertEquals(STATE_FILLED, game.debugCellState(tapped))
        // Dragging from a blank cell over another blank one leaves it blank.
        game.onPointer(1, lg.core.input.PointerPhase.DOWN, game.debugCellCenterX(other), game.debugCellCenterY(other))
        game.onPointer(1, lg.core.input.PointerPhase.MOVE, game.debugCellCenterX(other) + 60f, game.debugCellCenterY(other))
        game.onPointer(1, lg.core.input.PointerPhase.UP, game.debugCellCenterX(other) + 60f, game.debugCellCenterY(other))
        val dragged = (0 until 25).filter { it != tapped && it != other }.map { game.debugCellState(it) }
        assertTrue(dragged.all { it == STATE_BLANK }, "a drag fills nothing")
        assertEquals(STATE_BLANK, game.debugCellState(other))
    }

    @Test
    public fun aWinIsCelebratedWithItsOwnEndScreenThenHoldsStill(): Unit {
        val game = newGame()
        game.debugStartWithDifficulty(NonogramGenerator.Difficulty.EASY)
        game.resize(360f, 640f)
        // Fill exactly the picture.
        for (i in 0 until 25) game.debugSetState(i, if (game.debugPicture(i)) STATE_FILLED else STATE_BLANK)
        game.debugTap(0)
        game.debugTap(0)
        // The win is reached by the last tap: the game owns its end screen and celebrates for a while.
        assertTrue(game.ownsEndScreen)
        assertEquals(lg.core.GameStatus.SOLO_WIN, (game.status as lg.core.GameStatus.Over).winner)
        assertTrue(game.wantsFrames)
        val scene = lg.core.scene.Scene()
        var sounds = 0
        var frames = 0
        while (game.wantsFrames) {
            assertTrue(game.update(50))
            scene.clear()
            game.render(scene)
            assertEquals(0, scene.dropped)
            if (scene.soundMask and lg.core.scene.SoundId.WIN.bit != 0) sounds++
            assertTrue(frames++ < 1000)
        }
        assertEquals(1, sounds, "the win sound plays once")
        assertFalse(game.update(50))
    }
}
