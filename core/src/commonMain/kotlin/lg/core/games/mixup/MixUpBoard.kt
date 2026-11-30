package lg.core.games.mixup

import lg.core.util.Rng

/**
 * The rules of the match-three board, without any notion of time or drawing: [COLS] x [ROWS] cells, each with a shape
 * ([shape]), possibly a bonus ([special]) and layers of ice ([ice]) that belong to the cell and stay when the shape
 * moves. A cascade step is [computeClear] (or [computeSwap] when bonuses are swapped) then [applyClear] then [fall];
 * between the two first calls [marked] tells which cells are about to disappear. Everything is preallocated.
 *
 * A match is a line of three or more, or a 2 x 2 square. Bonuses, by priority: five in a line make a [BOMB], an L or a
 * T of two lines of three an [EXPLOSIVE], four in a line a line clearer, a square a [FISH]. A fish flies to something
 * the level still wants (see [wantedShapes] and [wantsIce]).
 */
internal class MixUpBoard {
    val shape = IntArray(CELLS)
    val special = IntArray(CELLS)
    val ice = IntArray(CELLS)

    /** Cells about to be cleared by the current step. */
    val marked = BooleanArray(CELLS)

    /** How many rows each cell's shape has just fallen (for the animation). */
    val fallRows = IntArray(CELLS)

    /** Bonus to create at a cell when the current step is applied, or [NONE]. */
    private val spawn = IntArray(CELLS)
    private val queue = IntArray(CELLS)
    private var queued = 0

    /** Length of the horizontal and vertical line of three or more through each cell, or 0. */
    private val across = IntArray(CELLS)
    private val down = IntArray(CELLS)

    /** Cells already used to make a bonus in the current step. */
    private val claimed = BooleanArray(CELLS)
    private val group = IntArray(COLS + ROWS)
    private val candidates = IntArray(CELLS)

    /** What a fish looks for: shapes still wanted (one bit per shape) and whether ice must be broken. */
    var wantedShapes: Int = 0
    var wantsIce: Boolean = false

    /** Flights of the fish of the current step, for the animation: from `flightFrom[k]` to `flightTo[k]`. */
    val flightFrom = IntArray(CELLS)
    val flightTo = IntArray(CELLS)
    var flights: Int = 0
        private set

    private var random = Rng(0L)

    /** Shapes cleared per kind by the last [applyClear]. */
    val cleared = IntArray(SHAPES)

    /** Number of colors in play (shapes `0 until colors`). */
    var colors: Int = SHAPES

    val iceLeft: Int
        get() {
            var n = 0
            for (i in 0 until CELLS) n += ice[i]
            return n
        }

    fun copyFrom(other: MixUpBoard) {
        other.shape.copyInto(shape)
        other.special.copyInto(special)
        other.ice.copyInto(ice)
        other.marked.copyInto(marked)
        other.spawn.copyInto(spawn)
        other.fallRows.copyInto(fallRows)
        other.flightFrom.copyInto(flightFrom)
        other.flightTo.copyInto(flightTo)
        flights = other.flights
        colors = other.colors
        wantedShapes = other.wantedShapes
        wantsIce = other.wantsIce
    }

    /** Fills the board with random shapes: nothing already aligned, and at least one move possible. Ice is kept. */
    fun generate(rng: Rng) {
        do {
            for (i in 0 until CELLS) {
                special[i] = NONE
                var s: Int
                do {
                    s = rng.nextInt(colors)
                    shape[i] = s
                } while (completesMatch(i))
            }
        } while (!hasMove())
        marked.fill(false)
        spawn.fill(NONE)
        fallRows.fill(0)
        flights = 0
    }

    /** During [generate]: whether cell [i] closes a line of three or a square with the cells left of it and above. */
    private fun completesMatch(i: Int): Boolean {
        val x = i % COLS
        val y = i / COLS
        val s = shape[i]
        if (x >= 2 && shape[i - 1] == s && shape[i - 2] == s) return true
        if (x >= 1 && y >= 1 && shape[i - 1] == s && shape[i - COLS] == s && shape[i - COLS - 1] == s) return true
        return y >= 2 && shape[i - COLS] == s && shape[i - 2 * COLS] == s
    }

    fun swap(a: Int, b: Int) {
        val s = shape[a]
        shape[a] = shape[b]
        shape[b] = s
        val p = special[a]
        special[a] = special[b]
        special[b] = p
    }

    /** Whether swapping [a] and [b] is a matter of bonuses ([computeSwap]) rather than of matching. */
    fun isSpecialSwap(a: Int, b: Int): Boolean =
        special[a] == BOMB || special[b] == BOMB || (special[a] != NONE && special[b] != NONE)

    /** Whether swapping the neighbours [a] and [b] does something: bonuses meet, or a match appears. */
    fun isLegalSwap(a: Int, b: Int): Boolean {
        if (!adjacent(a, b)) return false
        if (isSpecialSwap(a, b)) return true
        if (shape[a] == shape[b]) return false
        swap(a, b)
        val result = inMatch(a) || inMatch(b)
        swap(a, b)
        return result
    }

    fun hasMove(): Boolean {
        for (i in 0 until CELLS) {
            if (i % COLS < COLS - 1 && isLegalSwap(i, i + 1)) return true
            if (i / COLS < ROWS - 1 && isLegalSwap(i, i + COLS)) return true
        }
        return false
    }

    private fun inMatch(i: Int): Boolean {
        if (inRun(i)) return true
        val x = i % COLS
        val y = i / COLS
        // The four squares that hold the cell, named by their top-left corner.
        for (dy in -1..0) {
            for (dx in -1..0) {
                if (isSquare(x + dx, y + dy)) return true
            }
        }
        return false
    }

    /** Whether the 2 x 2 square whose top-left cell is ([x], [y]) holds a single shape. */
    private fun isSquare(x: Int, y: Int): Boolean {
        if (x < 0 || y < 0 || x >= COLS - 1 || y >= ROWS - 1) return false
        val i = y * COLS + x
        val s = shape[i]
        return s in 0 until SHAPES && shape[i + 1] == s && shape[i + COLS] == s && shape[i + COLS + 1] == s
    }

    private fun inRun(i: Int): Boolean {
        val s = shape[i]
        if (s !in 0 until SHAPES) return false
        val x = i % COLS
        val y = i / COLS
        var n = 1
        var k = x - 1
        while (k >= 0 && shape[y * COLS + k] == s) { n++; k-- }
        k = x + 1
        while (k < COLS && shape[y * COLS + k] == s) { n++; k++ }
        if (n >= 3) return true
        n = 1
        k = y - 1
        while (k >= 0 && shape[k * COLS + x] == s) { n++; k-- }
        k = y + 1
        while (k < ROWS && shape[k * COLS + x] == s) { n++; k++ }
        return n >= 3
    }

    private fun begin(rng: Rng) {
        marked.fill(false)
        spawn.fill(NONE)
        queued = 0
        flights = 0
        random = rng
    }

    /**
     * Marks every match, plans the bonuses of the larger ones and sets off the bonuses caught in them. [preferA] and
     * [preferB] are the cells just swapped (or -1): a new bonus appears there if they belong to its match.
     * @return true if anything is marked.
     */
    fun computeClear(preferA: Int = -1, preferB: Int = -1, rng: Rng = Rng(0L)): Boolean {
        begin(rng)
        across.fill(0)
        down.fill(0)
        claimed.fill(false)
        for (y in 0 until ROWS) scanLine(y * COLS, 1, COLS, across)
        for (x in 0 until COLS) scanLine(x, COLS, ROWS, down)

        // Five or more in a line.
        for (i in 0 until CELLS) {
            if (across[i] >= 5 && startsRun(i, 1)) plan(BOMB, collect(i, 1, 0), preferA, preferB, group[2])
            if (down[i] >= 5 && startsRun(i, COLS)) plan(BOMB, collect(i, COLS, 0), preferA, preferB, group[2])
        }
        // An L or a T: a cell on both a horizontal and a vertical line.
        for (i in 0 until CELLS) {
            if (across[i] == 0 || down[i] == 0) continue
            var n = collect(runStart(i, 1), 1, 0)
            n = collect(runStart(i, COLS), COLS, n)
            plan(EXPLOSIVE, n, preferA, preferB, i)
        }
        // Four in a line.
        for (i in 0 until CELLS) {
            if (across[i] == 4 && startsRun(i, 1)) plan(ROW_CLEARER, collect(i, 1, 0), preferA, preferB, i + 1)
            if (down[i] == 4 && startsRun(i, COLS)) plan(COLUMN_CLEARER, collect(i, COLS, 0), preferA, preferB, i + COLS)
        }
        // Squares.
        for (y in 0 until ROWS - 1) {
            for (x in 0 until COLS - 1) {
                if (!isSquare(x, y)) continue
                val i = y * COLS + x
                group[0] = i
                group[1] = i + 1
                group[2] = i + COLS
                group[3] = i + COLS + 1
                plan(FISH, 4, preferA, preferB, i)
                for (k in SQUARE_CELLS) mark(i + k)
            }
        }
        for (i in 0 until CELLS) if (across[i] > 0 || down[i] > 0) mark(i)
        return setOff()
    }

    private fun scanLine(start: Int, step: Int, length: Int, lengths: IntArray) {
        var from = 0
        while (from < length) {
            val s = shape[start + from * step]
            var to = from + 1
            while (to < length && shape[start + to * step] == s) to++
            if (to - from >= 3 && s in 0 until SHAPES) {
                for (k in from until to) lengths[start + k * step] = to - from
            }
            from = to
        }
    }

    private fun lengthsFor(step: Int): IntArray = if (step == 1) across else down

    private fun runStart(i: Int, step: Int): Int {
        val lengths = lengthsFor(step)
        var k = i
        while (true) {
            val previous = k - step
            if (previous < 0 || (step == 1 && k % COLS == 0)) return k
            if (lengths[previous] == 0 || shape[previous] != shape[i]) return k
            k = previous
        }
    }

    private fun startsRun(i: Int, step: Int): Boolean = runStart(i, step) == i

    /** Adds the cells of the line starting at [start] to [group] from index [at]. @return the new size. */
    private fun collect(start: Int, step: Int, at: Int): Int {
        var n = at
        val length = lengthsFor(step)[start]
        for (k in 0 until length) group[n++] = start + k * step
        return n
    }

    /** Plans a bonus for the first [size] cells of [group], unless one of them already served for another. */
    private fun plan(bonus: Int, size: Int, preferA: Int, preferB: Int, otherwise: Int) {
        var at = otherwise
        for (k in 0 until size) if (claimed[group[k]]) return
        for (k in 0 until size) {
            val c = group[k]
            claimed[c] = true
            if (c == preferA || c == preferB) at = c
        }
        spawn[at] = bonus
    }

    /**
     * The step of a swap involving bonuses, made after [swap]; [b] is the cell the player's piece went to. A bomb takes
     * every shape like the plain one it meets; meeting a bonus, it sets it off with [BOMB_COPIES] more of its shape
     * turned into the same bonus; two bombs take the board. Two other bonuses combine.
     */
    fun computeSwap(a: Int, b: Int, rng: Rng = Rng(0L)) {
        begin(rng)
        if (special[a] == BOMB || special[b] == BOMB) {
            val bomb = if (special[a] == BOMB) a else b
            val other = if (bomb == a) b else a
            val kind = special[other]
            if (kind == BOMB) {
                for (i in 0 until CELLS) mark(i)
            } else {
                // This bomb is spent on the chosen shape: it must not also pick one of its own.
                marked[bomb] = true
                val target = shape[other]
                if (kind == NONE) {
                    for (i in 0 until CELLS) if (shape[i] == target) mark(i)
                } else {
                    copyBonus(other, kind, target)
                }
            }
        } else {
            combine(a, b)
        }
        setOff()
    }

    /** Turns up to [BOMB_COPIES] plain pieces of shape [target] into [kind] and sets them off with the one at [from]. */
    private fun copyBonus(from: Int, kind: Int, target: Int) {
        var n = 0
        for (i in 0 until CELLS) if (i != from && shape[i] == target && special[i] == NONE) candidates[n++] = i
        // The picks are made before anything is marked: a fish uses the same scratch array to choose its target.
        var picked = 0
        while (picked < BOMB_COPIES && picked < n) {
            val k = picked + random.nextInt(n - picked)
            val cell = candidates[k]
            candidates[k] = candidates[picked]
            candidates[picked] = cell
            group[picked] = cell
            picked++
        }
        for (k in 0 until picked) {
            val cell = group[k]
            special[cell] = if (kind == ROW_CLEARER || kind == COLUMN_CLEARER) {
                if (random.nextBoolean()) ROW_CLEARER else COLUMN_CLEARER
            } else {
                kind
            }
        }
        mark(from)
        for (k in 0 until picked) mark(group[k])
    }

    /** Two bonuses that are not bombs: they are spent together on one larger effect. */
    private fun combine(a: Int, b: Int) {
        val first = special[a]
        val second = special[b]
        marked[a] = true
        marked[b] = true
        if (first == FISH || second == FISH) {
            val carried = if (first == FISH) second else first
            if (carried == FISH) {
                repeat(3) { fly(b) }
            } else {
                val target = fly(b)
                if (target >= 0) act(carried, target)
            }
            return
        }
        val striped1 = first == ROW_CLEARER || first == COLUMN_CLEARER
        val striped2 = second == ROW_CLEARER || second == COLUMN_CLEARER
        when {
            striped1 && striped2 -> lines(b, 0)
            striped1 || striped2 -> lines(b, 1)
            else -> blast(b, 2)
        }
    }

    /** The rows and columns within [reach] of cell [i]. */
    private fun lines(i: Int, reach: Int) {
        for (d in -reach..reach) {
            val y = i / COLS + d
            val x = i % COLS + d
            if (y in 0 until ROWS) for (k in 0 until COLS) mark(y * COLS + k)
            if (x in 0 until COLS) for (k in 0 until ROWS) mark(k * COLS + x)
        }
    }

    /** The square of side `2 * reach + 1` around cell [i]. */
    private fun blast(i: Int, reach: Int) {
        for (y in i / COLS - reach..i / COLS + reach) {
            for (x in i % COLS - reach..i % COLS + reach) {
                if (x in 0 until COLS && y in 0 until ROWS) mark(y * COLS + x)
            }
        }
    }

    /** The effect of bonus [kind] (not a bomb) as if it stood on cell [i]. */
    private fun act(kind: Int, i: Int) {
        when (kind) {
            ROW_CLEARER -> for (x in 0 until COLS) mark(i / COLS * COLS + x)
            COLUMN_CLEARER -> for (y in 0 until ROWS) mark(y * COLS + i % COLS)
            EXPLOSIVE -> blast(i, 1)
        }
    }

    /** Sends a fish from [from] to a cell worth clearing, and marks it. @return that cell, or -1. */
    private fun fly(from: Int): Int {
        var n = 0
        if (wantsIce) for (i in 0 until CELLS) if (!marked[i] && ice[i] > 0) candidates[n++] = i
        if (n == 0 && wantedShapes != 0) {
            for (i in 0 until CELLS) {
                if (!marked[i] && shape[i] in 0 until SHAPES && wantedShapes and (1 shl shape[i]) != 0) candidates[n++] = i
            }
        }
        if (n == 0) for (i in 0 until CELLS) if (!marked[i] && shape[i] != EMPTY) candidates[n++] = i
        if (n == 0) return -1
        val target = candidates[random.nextInt(n)]
        if (flights < CELLS) {
            flightFrom[flights] = from
            flightTo[flights] = target
            flights++
        }
        mark(target)
        return target
    }

    private fun mark(i: Int) {
        if (marked[i]) return
        marked[i] = true
        if (special[i] != NONE) queue[queued++] = i
    }

    /** Lets every marked bonus act, once, including those it reaches in turn. */
    private fun setOff(): Boolean {
        var head = 0
        while (head < queued) {
            val i = queue[head++]
            when (val kind = special[i]) {
                BOMB -> {
                    val target = commonestShape()
                    if (target >= 0) for (k in 0 until CELLS) if (shape[k] == target) mark(k)
                }
                FISH -> fly(i)
                else -> act(kind, i)
            }
        }
        for (i in 0 until CELLS) if (marked[i]) return true
        return false
    }

    /** The shape with most cells not yet marked, or -1. */
    private fun commonestShape(): Int {
        var best = -1
        var bestCount = 0
        for (s in 0 until colors) {
            var n = 0
            for (i in 0 until CELLS) if (!marked[i] && shape[i] == s) n++
            if (n > bestCount) {
                bestCount = n
                best = s
            }
        }
        return best
    }

    /**
     * Removes the marked cells (one layer of ice each), creates the planned bonuses and counts what went into
     * [cleared]. @return the number of cells cleared.
     */
    fun applyClear(): Int {
        cleared.fill(0)
        var n = 0
        for (i in 0 until CELLS) {
            if (!marked[i]) continue
            n++
            if (shape[i] in 0 until SHAPES) cleared[shape[i]]++
            if (ice[i] > 0) ice[i]--
            when (spawn[i]) {
                NONE -> {
                    shape[i] = EMPTY
                    special[i] = NONE
                }
                BOMB -> {
                    shape[i] = BOMB_SHAPE
                    special[i] = BOMB
                }
                else -> special[i] = spawn[i]
            }
            marked[i] = false
            spawn[i] = NONE
        }
        return n
    }

    /** Lets the shapes fall into the holes and draws new ones from above. @return the longest fall, in rows. */
    fun fall(rng: Rng): Int {
        var longest = 0
        fallRows.fill(0)
        for (x in 0 until COLS) {
            var to = ROWS - 1
            for (y in ROWS - 1 downTo 0) {
                val from = y * COLS + x
                if (shape[from] == EMPTY) continue
                val dest = to * COLS + x
                if (dest != from) {
                    shape[dest] = shape[from]
                    special[dest] = special[from]
                    shape[from] = EMPTY
                    special[from] = NONE
                }
                fallRows[dest] = to - y
                if (to - y > longest) longest = to - y
                to--
            }
            val holes = to + 1
            for (y in 0 until holes) {
                val i = y * COLS + x
                shape[i] = rng.nextInt(colors)
                special[i] = NONE
                fallRows[i] = holes
                if (holes > longest) longest = holes
            }
        }
        return longest
    }

    /** Mixes the shapes (the ice stays) until nothing is aligned and a move exists; a new board as a last resort. */
    fun shuffle(rng: Rng) {
        repeat(SHUFFLE_TRIES) {
            for (i in CELLS - 1 downTo 1) swap(i, rng.nextInt(i + 1))
            var aligned = false
            for (i in 0 until CELLS) if (inMatch(i)) { aligned = true; break }
            if (!aligned && hasMove()) return
        }
        generate(rng)
    }

    companion object {
        const val COLS = 7
        const val ROWS = 9
        const val CELLS = COLS * ROWS
        const val SHAPES = 6

        const val EMPTY = -1
        /** [shape] of a bomb: it has no color and never lines up. */
        const val BOMB_SHAPE = SHAPES

        const val NONE = 0
        const val ROW_CLEARER = 1
        const val COLUMN_CLEARER = 2
        const val BOMB = 3
        const val EXPLOSIVE = 4
        const val FISH = 5

        private val SQUARE_CELLS = intArrayOf(0, 1, COLS, COLS + 1)

        private const val SHUFFLE_TRIES = 60
        /** Pieces a bomb turns into the bonus it is swapped with. */
        private const val BOMB_COPIES = 3

        fun adjacent(a: Int, b: Int): Boolean {
            if (a !in 0 until CELLS || b !in 0 until CELLS) return false
            val dx = a % COLS - b % COLS
            val dy = a / COLS - b / COLS
            return dx * dx + dy * dy == 1
        }
    }
}
