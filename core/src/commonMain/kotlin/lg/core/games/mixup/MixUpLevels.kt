package lg.core.games.mixup

/** What a level asks for before its moves run out. */
internal enum class Goal { SCORE, COLLECT, ICE }

/**
 * One level: [moves] swaps, [colors] kinds of shapes, and a single goal. [collect] lists pairs (shape, how many);
 * [ice] is the starting ice, one string of 7 characters per row ('.', '1' or '2' layers).
 */
internal class Level(
    val moves: Int,
    val colors: Int,
    val goal: Goal,
    val scoreTarget: Int = 0,
    val collect: IntArray = IntArray(0),
    private val ice: Array<String> = emptyArray(),
) {
    fun iceAt(cell: Int): Int {
        if (ice.isEmpty()) return 0
        val c = ice[cell / MixUpBoard.COLS][cell % MixUpBoard.COLS]
        return if (c == '.') 0 else c - '0'
    }
}

private fun score(moves: Int, colors: Int, target: Int) = Level(moves, colors, Goal.SCORE, scoreTarget = target)

private fun collect(moves: Int, colors: Int, vararg pairs: Int) = Level(moves, colors, Goal.COLLECT, collect = pairs)

private fun ice(moves: Int, colors: Int, vararg rows: String) =
    Level(moves, colors, Goal.ICE, ice = arrayOf(*rows))

/** The thirty levels: score (1-8), collect (9-16), ice (17-24), then harder mixes (25-30). */
internal object MixUpLevels {
    val all: List<Level> = listOf(
        score(10, 5, 600), // 1
        score(11, 5, 900),
        score(12, 5, 1200),
        score(12, 5, 1300),
        score(17, 5, 1800), // 5
        score(16, 5, 1900),
        score(19, 5, 2600),
        score(22, 5, 2500),
        collect(20, 6, 0, 18), // 9
        collect(23, 6, 1, 22),
        collect(20, 6, 2, 16, 3, 16),
        collect(22, 6, 4, 18, 5, 18),
        collect(25, 6, 0, 24, 1, 24),
        collect(23, 6, 3, 28),
        collect(26, 6, 2, 28, 5, 28),
        collect(24, 6, 4, 30, 0, 30), // 16
        ice(13, 6, ".......", ".......", ".......", "..111..", "..111..", "..111..", ".......", ".......", "......."), // 17
        ice(17, 6, ".......", ".......", ".......", ".......", ".......", ".......", "1111111", "1111111", "......."),
        ice(20, 6, ".......", ".......", "1.....1", "1.....1", "1.....1", "1.....1", "1.....1", "1111111", "......."),
        ice(14, 6, ".......", ".......", "...1...", "..111..", ".11111.", "..111..", "...1...", ".......", "......."),
        ice(13, 6, ".......", ".......", ".......", "..222..", "..222..", ".......", ".......", ".......", "......."),
        ice(20, 6, ".......", ".......", ".......", ".......", ".......", "1111111", "2222222", ".......", "......."),
        ice(20, 6, ".......", "1.1.1.1", ".1.1.1.", "1.1.1.1", ".1.1.1.", "1.1.1.1", ".1.1.1.", ".......", "......."),
        ice(21, 6, ".......", ".......", "..111..", ".12221.", ".12221.", ".12221.", "..111..", ".......", "......."), // 24
        score(24, 6, 2200), // 25
        collect(24, 6, 0, 24, 2, 24, 4, 24),
        ice(17, 6, ".......", ".......", ".......", ".......", ".......", ".......", "1111111", "2222222", "1111111"),
        collect(24, 6, 1, 30, 3, 30, 5, 30),
        score(26, 6, 3000),
        ice(22, 6, ".......", ".......", "2.....2", "11...11", "1111111", "11...11", "2.....2", ".......", "......."), // 30
    )
}
