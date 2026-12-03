package lg.android.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import lg.core.scene.Palette as CorePalette

/**
 * Maps [CorePalette] indices to ARGB colors for light and dark themes. A
 * pleasant, high-contrast, kid-friendly palette (PLAN.md §1 target
 * audience). [colorsFor] returns one of the two preallocated tables (never
 * allocates), so it is safe to call from [CanvasRenderer]'s draw loop.
 */
internal object Palette {
    // Index == lg.core.scene.Palette constant; size == CorePalette.COUNT.
    private val LIGHT: IntArray = intArrayOf(
        0xFFF6F1E7.toInt(), // BG
        0xFFFFFFFF.toInt(), // SURFACE
        0xFF20202C.toInt(), // FG
        0xFF6E6E80.toInt(), // FG_DIM
        0xFFFF7A45.toInt(), // ACCENT
        0xFF2EC4B6.toInt(), // P1
        0xFF6A4C93.toInt(), // P2
        0xFFDAD6C8.toInt(), // GRID
        0xFF2FB380.toInt(), // OK
        0xFFE6483C.toInt(), // DANGER
        0xFFFFE8CC.toInt(), // TILE_0
        0xFFFFD8A8.toInt(), // TILE_1
        0xFFFFC078.toInt(), // TILE_2
        0xFFFFA94D.toInt(), // TILE_3
        0xFFFF922B.toInt(), // TILE_4
        0xFFF76707.toInt(), // TILE_5
        0xFFE8590C.toInt(), // TILE_6
        0xFFD9480F.toInt(), // TILE_7
        0xFFA61E4D.toInt(), // TILE_8
        0xFF862E9C.toInt(), // TILE_9
        0xFF5F3DC4.toInt(), // TILE_10
        0xFF364FC7.toInt(), // TILE_11
        0xFF0B0B1E.toInt(), // BEZEL
        0xFF241447.toInt(), // BEZEL_EDGE
        0xFFFF2E97.toInt(), // NEON_PINK
        0xFF16E0FF.toInt(), // NEON_CYAN
        0xFFFFE600.toInt(), // NEON_YELLOW
        0xFF39FF14.toInt(), // NEON_GREEN
        0xFFFF8A1F.toInt(), // NEON_ORANGE
        0xFFFF3B3B.toInt(), // NEON_RED
        0xFFF4F4FF.toInt(), // NEON_WHITE
        0xFF9B5CFF.toInt(), // NEON_PURPLE
        0xFF1A4FCF.toInt(), // NUMBER_1
        0xFF136A2C.toInt(), // NUMBER_2
        0xFFAD1B1B.toInt(), // NUMBER_3
        0xFF6A2FA0.toInt(), // NUMBER_4
        0xFF8C3A12.toInt(), // NUMBER_5
        0xFF06626C.toInt(), // NUMBER_6
        0xFF20202C.toInt(), // NUMBER_7
        0xFF5A5A6A.toInt(), // NUMBER_8
        0xFF3FA9C9.toInt(), // MIX_1
        0xFF55AE66.toInt(), // MIX_2
        0xFFE3B32E.toInt(), // MIX_3
        0xFFDE5F88.toInt(), // MIX_4
        0xFFEC8440.toInt(), // MIX_5
        0xFF8A6BD0.toInt(), // MIX_6
        0xFFFFF1DC.toInt(), // MIX_PANEL
        0xFFFFFCF5.toInt(), // MIX_CELL_A
        0xFFF9E9D2.toInt(), // MIX_CELL_B
        0xFF3A3357.toInt(), // MIX_INK
        0xFF7A7296.toInt(), // MIX_INK_DIM
        0xFF5FB4F0.toInt(), // MIX_ICE
    )

    private val DARK: IntArray = intArrayOf(
        0xFF14141F.toInt(), // BG
        0xFF20202E.toInt(), // SURFACE
        0xFFF3F3FA.toInt(), // FG
        0xFF9A9AB0.toInt(), // FG_DIM
        0xFFFF8C5A.toInt(), // ACCENT
        0xFF4ECDC4.toInt(), // P1
        0xFF9D7FE0.toInt(), // P2
        0xFF32323F.toInt(), // GRID
        0xFF51CF66.toInt(), // OK
        0xFFFF6B6B.toInt(), // DANGER
        0xFF4A3B2A.toInt(), // TILE_0
        0xFF5C4426.toInt(), // TILE_1
        0xFF6E4E1F.toInt(), // TILE_2
        0xFF8A5518.toInt(), // TILE_3
        0xFFA65A12.toInt(), // TILE_4
        0xFFB85D0C.toInt(), // TILE_5
        0xFFC05B14.toInt(), // TILE_6
        0xFFB0491A.toInt(), // TILE_7
        0xFF8C2E4E.toInt(), // TILE_8
        0xFF6E3585.toInt(), // TILE_9
        0xFF4E3CA8.toInt(), // TILE_10
        0xFF3A4BB0.toInt(), // TILE_11
        0xFF0B0B1E.toInt(), // BEZEL
        0xFF241447.toInt(), // BEZEL_EDGE
        0xFFFF2E97.toInt(), // NEON_PINK
        0xFF16E0FF.toInt(), // NEON_CYAN
        0xFFFFE600.toInt(), // NEON_YELLOW
        0xFF39FF14.toInt(), // NEON_GREEN
        0xFFFF8A1F.toInt(), // NEON_ORANGE
        0xFFFF3B3B.toInt(), // NEON_RED
        0xFFF4F4FF.toInt(), // NEON_WHITE
        0xFF9B5CFF.toInt(), // NEON_PURPLE
        0xFF6EA8FF.toInt(), // NUMBER_1
        0xFF5BD27C.toInt(), // NUMBER_2
        0xFFFF7B72.toInt(), // NUMBER_3
        0xFFB79CFF.toInt(), // NUMBER_4
        0xFFE0A36B.toInt(), // NUMBER_5
        0xFF4FD6D0.toInt(), // NUMBER_6
        0xFFF3F3FA.toInt(), // NUMBER_7
        0xFFA8A8BA.toInt(), // NUMBER_8
        0xFF3FA9C9.toInt(), // MIX_1
        0xFF55AE66.toInt(), // MIX_2
        0xFFE3B32E.toInt(), // MIX_3
        0xFFDE5F88.toInt(), // MIX_4
        0xFFEC8440.toInt(), // MIX_5
        0xFF8A6BD0.toInt(), // MIX_6
        0xFFFFF1DC.toInt(), // MIX_PANEL
        0xFFFFFCF5.toInt(), // MIX_CELL_A
        0xFFF9E9D2.toInt(), // MIX_CELL_B
        0xFF3A3357.toInt(), // MIX_INK
        0xFF7A7296.toInt(), // MIX_INK_DIM
        0xFF5FB4F0.toInt(), // MIX_ICE
    )

    init {
        check(LIGHT.size == CorePalette.COUNT) { "LIGHT palette size mismatch" }
        check(DARK.size == CorePalette.COUNT) { "DARK palette size mismatch" }
    }

    /**
     * Gives a plain [Button] the look of the game's own buttons: the accent color, with the page's background color as
     * its text. Without it, the button takes the system's default colors, which can be white on a light page.
     */
    fun styleAsGameButton(button: Button) {
        val colors = colorsFor(button.context)
        val density = button.resources.displayMetrics.density
        button.background = GradientDrawable().apply {
            setColor(colors[CorePalette.ACCENT])
            cornerRadius = 12f * density
        }
        button.setTextColor(colors[CorePalette.BG])
        button.isAllCaps = false
    }

    /** Returns the color table matching the current light/dark configuration. Never allocates. */
    fun colorsFor(context: Context): IntArray {
        val night = context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        return if (night) DARK else LIGHT
    }
}
