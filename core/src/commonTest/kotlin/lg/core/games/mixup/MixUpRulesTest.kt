package lg.core.games.mixup

import lg.core.util.Rng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

public class MixUpRulesTest {
    private val cols = MixUpBoard.COLS

    private fun at(col: Int, row: Int) = row * MixUpBoard.COLS + col

    /** A board with nothing aligned and no move: shapes 0..3 in a pattern that never repeats within two cells. */
    private fun plain(): MixUpBoard {
        val b = MixUpBoard()
        for (i in 0 until MixUpBoard.CELLS) b.shape[i] = (i % cols + 2 * (i / cols)) % 4
        return b
    }

    private fun marked(b: MixUpBoard) = (0 until MixUpBoard.CELLS).filter { b.marked[it] }.toSet()

    @Test
    public fun theTestPatternHasNothingToClear() {
        assertFalse(plain().computeClear())
    }

    @Test
    public fun generatedBoardsStartQuietAndPlayable() {
        for (seed in 1L..200L) {
            val b = MixUpBoard()
            b.colors = if (seed % 2 == 0L) 5 else 6
            b.generate(Rng(seed))
            assertTrue((0 until MixUpBoard.CELLS).all { b.shape[it] in 0 until b.colors })
            assertFalse(b.computeClear(), "seed $seed starts with a line")
            assertTrue(b.hasMove(), "seed $seed has no move")
        }
    }

    @Test
    public fun aLineOfThreeClearsAndShapesFall() {
        val b = plain()
        for (c in 0..2) b.shape[at(c, 8)] = 5
        val above = b.shape[at(1, 7)]
        assertTrue(b.computeClear())
        assertEquals(setOf(at(0, 8), at(1, 8), at(2, 8)), marked(b))
        assertEquals(3, b.applyClear())
        assertEquals(3, b.cleared[5])
        assertEquals(1, b.fall(Rng(1)))
        assertEquals(above, b.shape[at(1, 8)])
        assertTrue(b.shape.none { it == MixUpBoard.EMPTY })
    }

    @Test
    public fun aSwapMustLineSomethingUp() {
        val b = plain()
        b.shape[at(0, 8)] = 5
        b.shape[at(1, 8)] = 5
        b.shape[at(2, 7)] = 5
        assertTrue(b.isLegalSwap(at(2, 7), at(2, 8)))
        assertFalse(b.isLegalSwap(at(4, 0), at(5, 0)))
        assertFalse(b.isLegalSwap(at(0, 0), at(2, 0)), "not neighbours")
        assertEquals(5, b.shape[at(2, 7)], "testing a swap leaves the board as it was")
    }

    @Test
    public fun fourInARowMakesARowClearerThatEmptiesItsRow() {
        val b = plain()
        for (c in 0..3) b.shape[at(c, 8)] = 5
        b.computeClear(preferA = at(2, 8))
        assertEquals(4, b.applyClear())
        assertEquals(MixUpBoard.ROW_CLEARER, b.special[at(2, 8)])
        assertEquals(5, b.shape[at(2, 8)], "the bonus keeps its shape")
        b.fall(Rng(1))

        val c = plain()
        for (x in 0..2) c.shape[at(x, 5)] = 5
        c.special[at(1, 5)] = MixUpBoard.ROW_CLEARER
        c.computeClear()
        assertEquals((0 until cols).map { at(it, 5) }.toSet(), marked(c))
    }

    @Test
    public fun fourInAColumnMakesAColumnClearer() {
        val b = plain()
        for (y in 5..8) b.shape[at(3, y)] = 5
        b.computeClear()
        b.applyClear()
        assertEquals(1, (5..8).count { b.special[at(3, it)] == MixUpBoard.COLUMN_CLEARER })
    }

    @Test
    public fun fiveMakesABombThatTakesAKind() {
        val b = plain()
        for (c in 0..4) b.shape[at(c, 8)] = 5
        b.computeClear()
        b.applyClear()
        val bomb = (0..4).map { at(it, 8) }.single { b.special[it] == MixUpBoard.BOMB }
        assertEquals(MixUpBoard.BOMB_SHAPE, b.shape[bomb])

        val c = plain()
        val at = at(3, 4)
        c.shape[at] = MixUpBoard.BOMB_SHAPE
        c.special[at] = MixUpBoard.BOMB
        val other = at + 1
        val kind = c.shape[other]
        val ofThatKind = (0 until MixUpBoard.CELLS).count { c.shape[it] == kind }
        assertTrue(c.isLegalSwap(at, other))
        c.swap(at, other)
        c.computeSwap(at, other)
        assertEquals(ofThatKind + 1, marked(c).size)
        assertTrue(marked(c).all { it == other || c.shape[it] == kind })
    }

    @Test
    public fun twoBombsClearEverythingAndBonusesFireOnce() {
        val b = plain()
        for (i in listOf(at(2, 2), at(3, 2))) {
            b.shape[i] = MixUpBoard.BOMB_SHAPE
            b.special[i] = MixUpBoard.BOMB
        }
        b.special[at(0, 0)] = MixUpBoard.ROW_CLEARER
        b.special[at(5, 0)] = MixUpBoard.COLUMN_CLEARER
        b.computeSwap(at(2, 2), at(3, 2))
        assertEquals(MixUpBoard.CELLS, marked(b).size)
        assertEquals(MixUpBoard.CELLS, b.applyClear())
    }

    @Test
    public fun iceBreaksOneLayerPerClearAndStaysInItsCell() {
        val b = plain()
        for (c in 0..2) b.shape[at(c, 8)] = 5
        b.ice[at(0, 8)] = 2
        b.ice[at(1, 8)] = 1
        b.ice[at(6, 8)] = 1
        b.computeClear()
        b.applyClear()
        assertEquals(1, b.ice[at(0, 8)])
        assertEquals(0, b.ice[at(1, 8)])
        assertEquals(2, b.iceLeft)
    }

    @Test
    public fun shuffleGivesAPlayableQuietBoardAndKeepsTheIce() {
        val b = plain()
        b.colors = 4
        b.ice[at(2, 2)] = 2
        assertFalse(b.hasMove(), "the pattern is stuck")
        b.shuffle(Rng(3))
        assertTrue(b.hasMove())
        assertFalse(b.computeClear())
        assertEquals(2, b.ice[at(2, 2)])
    }

    private fun MixUpBoard.line(vararg cells: Int) = cells.forEach { shape[it] = 5 }

    private fun MixUpBoard.bonus(i: Int, kind: Int) {
        special[i] = kind
        if (kind == MixUpBoard.BOMB) shape[i] = MixUpBoard.BOMB_SHAPE
    }

    private fun square(cx: Int, cy: Int, reach: Int) = buildSet {
        for (y in cy - reach..cy + reach) for (x in cx - reach..cx + reach) {
            if (x in 0 until cols && y in 0 until MixUpBoard.ROWS) add(at(x, y))
        }
    }

    private fun row(y: Int) = (0 until cols).map { at(it, y) }.toSet()
    private fun column(x: Int) = (0 until MixUpBoard.ROWS).map { at(x, it) }.toSet()

    @Test
    public fun everyLOrTOfTwoThreesMakesOneExplosiveAtItsCorner() {
        // Each shape is a corner (or stem) cell plus the two arms.
        val corner = at(3, 4)
        val shapes = listOf(
            listOf(at(4, 4), at(5, 4), at(3, 5), at(3, 6)), // L down-right
            listOf(at(2, 4), at(1, 4), at(3, 3), at(3, 2)), // L up-left
            listOf(at(4, 4), at(5, 4), at(3, 3), at(3, 2)), // L up-right
            listOf(at(2, 4), at(1, 4), at(3, 5), at(3, 6)), // L down-left
            listOf(at(2, 4), at(4, 4), at(3, 5), at(3, 6)), // T
            listOf(at(2, 4), at(4, 4), at(3, 3), at(3, 2)), // T upside down
            listOf(at(3, 3), at(3, 5), at(4, 4), at(5, 4)), // T pointing right
            listOf(at(3, 3), at(3, 5), at(2, 4), at(1, 4)), // T pointing left
        )
        for ((n, arms) in shapes.withIndex()) {
            val b = plain()
            b.line(corner, *arms.toIntArray())
            assertTrue(b.computeClear(), "shape $n")
            assertEquals(5, b.applyClear(), "shape $n")
            assertEquals(MixUpBoard.EXPLOSIVE, b.special[corner], "shape $n")
            assertEquals(5, b.shape[corner], "the bonus keeps its shape")
            assertEquals(1, b.special.count { it != MixUpBoard.NONE }, "shape $n")
        }
    }

    @Test
    public fun aSquareIsAMatchThatMakesAFish() {
        val b = plain()
        b.line(at(2, 4), at(3, 4), at(2, 5), at(3, 5))
        b.shape[at(3, 5)] = 0
        b.shape[at(3, 6)] = 5
        assertTrue(b.isLegalSwap(at(3, 5), at(3, 6)), "completing a square is a move")
        b.swap(at(3, 5), at(3, 6))
        assertTrue(b.computeClear(preferA = at(3, 6), preferB = at(3, 5)))
        assertEquals(4, b.applyClear())
        assertEquals(MixUpBoard.FISH, b.special[at(3, 5)])
    }

    @Test
    public fun prioritiesFiveThenLThenFourThenSquare() {
        val five = plain()
        five.line(at(0, 4), at(1, 4), at(2, 4), at(3, 4), at(4, 4), at(2, 5), at(2, 6))
        five.computeClear()
        five.applyClear()
        assertEquals(listOf(MixUpBoard.BOMB), five.special.filter { it != MixUpBoard.NONE })

        val l = plain()
        l.line(at(0, 4), at(1, 4), at(2, 4), at(3, 4), at(0, 5), at(0, 6))
        l.computeClear()
        l.applyClear()
        assertEquals(listOf(MixUpBoard.EXPLOSIVE), l.special.filter { it != MixUpBoard.NONE })

        val four = plain()
        four.line(at(0, 4), at(1, 4), at(2, 4), at(3, 4), at(0, 5), at(1, 5))
        four.computeClear()
        assertEquals(6, marked(four).size)
        four.applyClear()
        assertEquals(listOf(MixUpBoard.ROW_CLEARER), four.special.filter { it != MixUpBoard.NONE })

        val block = plain()
        block.line(at(0, 4), at(1, 4), at(2, 4), at(0, 5), at(1, 5), at(2, 5))
        block.computeClear()
        block.applyClear()
        assertEquals(listOf(MixUpBoard.FISH), block.special.filter { it != MixUpBoard.NONE }, "one fish for a 3 x 2 block")
    }

    @Test
    public fun anExplosiveTakesTheNineCellsAroundIt() {
        val b = plain()
        b.line(at(2, 4), at(3, 4), at(4, 4))
        b.bonus(at(3, 4), MixUpBoard.EXPLOSIVE)
        b.computeClear()
        assertEquals(square(3, 4, 1), marked(b))
    }

    @Test
    public fun aFishGoesAfterWhatTheLevelWants() {
        fun target(prepare: MixUpBoard.() -> Unit): Pair<MixUpBoard, Int> {
            val b = plain()
            b.line(at(0, 8), at(1, 8), at(2, 8))
            b.bonus(at(1, 8), MixUpBoard.FISH)
            b.prepare()
            b.computeClear(rng = Rng(7))
            assertEquals(1, b.flights)
            assertEquals(at(1, 8), b.flightFrom[0])
            return b to b.flightTo[0]
        }
        val (_, iced) = target { wantsIce = true; ice[at(5, 1)] = 1 }
        assertEquals(at(5, 1), iced)
        val (collect, wanted) = target { wantedShapes = 1 shl 2 }
        assertEquals(2, collect.shape[wanted])
        val (any, other) = target { }
        assertTrue(other !in listOf(at(0, 8), at(1, 8), at(2, 8)) && other in marked(any))
        assertEquals(4, marked(any).size)
    }

    private fun swapped(first: Int, second: Int): Pair<MixUpBoard, Set<Int>> {
        val b = plain()
        b.bonus(at(2, 4), first)
        b.bonus(at(3, 4), second)
        assertTrue(b.isLegalSwap(at(2, 4), at(3, 4)), "two bonuses can always be swapped")
        b.swap(at(2, 4), at(3, 4))
        b.computeSwap(at(2, 4), at(3, 4), Rng(3))
        return b to marked(b)
    }

    @Test
    public fun twoStripedMakeACrossWhateverTheirDirections() {
        for (first in listOf(MixUpBoard.ROW_CLEARER, MixUpBoard.COLUMN_CLEARER)) {
            for (second in listOf(MixUpBoard.ROW_CLEARER, MixUpBoard.COLUMN_CLEARER)) {
                assertEquals(row(4) + column(3), swapped(first, second).second)
            }
        }
    }

    @Test
    public fun stripedAndExplosiveCombinations() {
        assertEquals(
            row(3) + row(4) + row(5) + column(2) + column(3) + column(4),
            swapped(MixUpBoard.ROW_CLEARER, MixUpBoard.EXPLOSIVE).second,
        )
        assertEquals(square(3, 4, 2) + at(2, 4), swapped(MixUpBoard.EXPLOSIVE, MixUpBoard.EXPLOSIVE).second)
    }

    @Test
    public fun aBombMeetingABonusMakesThreeMoreOfIt() {
        for (kind in listOf(MixUpBoard.ROW_CLEARER, MixUpBoard.EXPLOSIVE, MixUpBoard.FISH)) {
            for (seed in 1L..40L) {
                val b = plain()
                b.bonus(at(2, 4), MixUpBoard.BOMB)
                b.bonus(at(3, 4), kind)
                val color = b.shape[at(3, 4)]
                b.swap(at(2, 4), at(3, 4))
                // Once swapped, the bonus is at (2, 4) and the bomb took its place.
                b.computeSwap(at(2, 4), at(3, 4), Rng(seed))
                val turned = (0 until MixUpBoard.CELLS).filter { b.special[it] != MixUpBoard.NONE && it != at(3, 4) }
                assertEquals(4, turned.size, "kind $kind seed $seed: the bonus and three copies")
                assertTrue(turned.all { b.shape[it] == color && b.marked[it] }, "kind $kind seed $seed")
                val striped = setOf(MixUpBoard.ROW_CLEARER, MixUpBoard.COLUMN_CLEARER)
                assertTrue(turned.all { if (kind in striped) b.special[it] in striped else b.special[it] == kind })
                if (kind == MixUpBoard.FISH) assertEquals(4, b.flights)
            }
        }
    }

    @Test
    public fun fishCombinations() {
        val (three, marks) = swapped(MixUpBoard.FISH, MixUpBoard.FISH)
        assertEquals(3, three.flights)
        assertEquals(5, marks.size)

        val (carrier, struck) = swapped(MixUpBoard.FISH, MixUpBoard.EXPLOSIVE)
        assertEquals(1, carrier.flights)
        val target = carrier.flightTo[0]
        assertTrue(struck.containsAll(square(target % cols, target / cols, 1)))

        val (striped, line) = swapped(MixUpBoard.COLUMN_CLEARER, MixUpBoard.FISH)
        val to = striped.flightTo[0]
        assertTrue(line.containsAll(column(to % cols)))
    }

    @Test
    public fun aBonusAndAPlainShapeStillNeedAMatch() {
        val b = plain()
        b.bonus(at(2, 4), MixUpBoard.EXPLOSIVE)
        assertFalse(b.isSpecialSwap(at(2, 4), at(3, 4)))
        assertFalse(b.isLegalSwap(at(2, 4), at(3, 4)))
    }

    @Test
    public fun generatedBoardsHaveNoSquareEither() {
        for (seed in 1L..300L) {
            val b = MixUpBoard()
            b.colors = 5
            b.generate(Rng(seed))
            for (y in 0 until MixUpBoard.ROWS - 1) for (x in 0 until cols - 1) {
                val s = b.shape[at(x, y)]
                assertFalse(b.shape[at(x + 1, y)] == s && b.shape[at(x, y + 1)] == s && b.shape[at(x + 1, y + 1)] == s, "seed $seed")
            }
        }
    }
}
