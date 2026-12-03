package lg.core.scene

import kotlin.math.abs
import kotlin.math.sin

/**
 * The celebration of a win, shared by the games with their own end screen: a rainbow rising from the bottom of an
 * area, sparkles, and two unicorns hopping in from both sides. It runs for [PARTY_MS] and then holds still. The game
 * draws its own title and button.
 */
internal object Celebration {
    /** How long the celebration lasts, in milliseconds. */
    const val PARTY_MS: Int = 8000

    private const val RAINBOW_RISE_MS: Int = 900
    private const val UNICORN_ARRIVE_MS: Int = 1200
    private const val BAND_SHARE: Float = 0.09f
    private const val SPARKLES: Int = 18

    private val RAINBOW = intArrayOf(
        Palette.NEON_RED, Palette.NEON_ORANGE, Palette.NEON_YELLOW,
        Palette.NEON_GREEN, Palette.NEON_CYAN, Palette.NEON_PURPLE,
    )

    /** A unicorn looking right: golden horn, pink mane and tail. */
    private val UNICORN_RIGHT: Array<String> = arrayOf(
        "..............y.",
        ".............y..",
        "............y...",
        "..........pww...",
        ".........ppwwww.",
        "........ppwwdww.",
        ".......ppwwwwwww",
        "......ppwww.wwww",
        "..wwwwpwwww.....",
        "pwwwwwwwwww.....",
        "ppwwwwwwwww.....",
        "pp.wwwwwwww.....",
        "p..ww....ww.....",
        "p..w.w...w.w....",
        "...w..w..w..w...",
        "...uu.uu.uu.uu..",
    )

    private val UNICORN_LEFT: Array<String> = Array(UNICORN_RIGHT.size) { UNICORN_RIGHT[it].reversed() }

    /**
     * Draws the celebration over the area ([x], [y], [w], [h]) of a view [viewWidth] wide, with unicorns of [unicornPt]
     * points. The rainbow rises from 68 % of the area's height.
     */
    fun draw(scene: Scene, x: Float, y: Float, w: Float, h: Float, viewWidth: Float, partyMs: Int, unicornPt: Float) {
        val rise = (partyMs / RAINBOW_RISE_MS.toFloat()).coerceIn(0f, 1f)
        val cx = viewWidth / 2f
        val baseY = y + h * 0.68f
        // Concentric half discs, the last one in the background color, leave six bands.
        val outer = w * 0.48f * rise
        if (outer > 1f) {
            for (k in RAINBOW.indices) scene.arc(cx, baseY, outer * (1f - k * BAND_SHARE), 180f, 180f, RAINBOW[k])
            scene.arc(cx, baseY, outer * (1f - RAINBOW.size * BAND_SHARE), 180f, 180f, Palette.BG)
        }
        val t = partyMs / 1000f
        for (k in 0 until SPARKLES) {
            // Fixed places, each twinkling at its own moment.
            val sx = x + w * ((k * 0.618f + 0.07f) % 1f)
            val sy = y + h * ((k * 0.381f + 0.03f) % 1f)
            val glow = 0.5f + 0.5f * sin(t * 5f + k * 1.7f)
            val color = RAINBOW[k % RAINBOW.size]
            val r = 2f + 6f * glow
            scene.line(sx - r, sy, sx + r, sy, color, width = 2f, alpha = glow)
            scene.line(sx, sy - r, sx, sy + r, color, width = 2f, alpha = glow)
        }
        val arrive = (partyMs / UNICORN_ARRIVE_MS.toFloat()).coerceIn(0f, 1f)
        val settle = 1f - (partyMs / PARTY_MS.toFloat()).coerceIn(0f, 1f)
        val hop = abs(sin(t * 4f)) * 18f * settle
        unicorn(scene, -unicornPt + arrive * (unicornPt + 14f), baseY - unicornPt * 0.3f - hop, UNICORN_RIGHT, unicornPt)
        val other = abs(sin(t * 4f + 1.6f)) * 18f * settle
        unicorn(scene, viewWidth - arrive * (unicornPt + 14f), baseY - unicornPt * 0.3f - other, UNICORN_LEFT, unicornPt)
    }

    private fun unicorn(scene: Scene, x: Float, y: Float, sprite: Array<String>, pt: Float) {
        val mark = scene.count
        PixelArt.draw(scene, pt, sprite)
        scene.transformFrom(mark, 1f, x, y)
    }
}
