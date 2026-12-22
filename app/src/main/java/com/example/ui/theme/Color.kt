package com.example.ui.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.R

/**
 * Glazed brick. The palette comes from the Ishtar Gate: lapis glaze, turquoise, ochre and bare clay.
 *
 * Ochre is always the action. Turquoise is always money in. Clay is always over the limit.
 * Those three never change with the glaze, so their meaning does not either.
 */
@Immutable
data class VaultColors(
    val isDark: Boolean,
    val ground: Color,
    val surface: Color,
    val raised: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    /** The large coloured area behind the one number that matters. */
    val field: Color,
    val onField: Color,
    val onFieldMuted: Color,
    val brickInside: Color,
    val brickOver: Color,
    val brickToday: Color,
    val brickAhead: Color,
    /** Links, selection and chart lines on [ground]. */
    val accent: Color,
    val action: Color,
    val onAction: Color,
    val moneyIn: Color,
    val over: Color
)

enum class Glaze(
    @StringRes val label: Int,
    val field: Color,
    private val inside: Color,
    private val darkGround: Color,
    private val darkField: Color,
    private val darkAccent: Color
) {
    LAPIS(R.string.glaze_lapis, Color(0xFF1F4390), Color(0xFF6CC7C1), Color(0xFF0D1B3A), Color(0xFF25499E), Color(0xFFA9C2F5)),
    TURQUOISE(R.string.glaze_turquoise, Color(0xFF0F6361), Color(0xFF9ADFD7), Color(0xFF07232A), Color(0xFF14706D), Color(0xFF8FD8D0)),
    POMEGRANATE(R.string.glaze_pomegranate, Color(0xFF7C1F3B), Color(0xFFF0B6C1), Color(0xFF260C18), Color(0xFF8C2745), Color(0xFFF2AEBD)),
    PALM(R.string.glaze_palm, Color(0xFF205A40), Color(0xFFA3D6B1), Color(0xFF0B2219), Color(0xFF28694C), Color(0xFF9AD3AC)),
    BITUMEN(R.string.glaze_bitumen, Color(0xFF26282D), Color(0xFF6CC7C1), Color(0xFF000000), Color(0xFF212328), Color(0xFFD3D8E2));

    fun colors(dark: Boolean): VaultColors {
        val fieldColor = if (dark) darkField else field
        val ahead = blend(fieldColor, Color.White, 0.17f)
        return if (dark) VaultColors(
            isDark = true,
            ground = darkGround,
            surface = blend(darkGround, Color.White, 0.06f),
            raised = blend(darkGround, Color.White, 0.12f),
            line = blend(darkGround, Color.White, 0.20f),
            ink = Color(0xFFF1F4FA),
            muted = blend(darkGround, Color(0xFFE6ECF8), 0.72f),
            field = fieldColor, onField = Color.White, onFieldMuted = blend(fieldColor, Color.White, 0.80f),
            brickInside = inside, brickOver = OVER_ON_FIELD, brickToday = OCHRE, brickAhead = ahead,
            accent = darkAccent, action = OCHRE, onAction = INK,
            moneyIn = Color(0xFF6CC7C1), over = Color(0xFFF2976F)
        ) else VaultColors(
            isDark = false,
            ground = Color(0xFFECEFF4), surface = Color(0xFFFFFFFF), raised = Color(0xFFDDE3EC), line = Color(0xFFC6CFDC),
            ink = INK, muted = Color(0xFF515D74),
            field = fieldColor, onField = Color.White, onFieldMuted = blend(fieldColor, Color.White, 0.80f),
            brickInside = inside, brickOver = OVER_ON_FIELD, brickToday = OCHRE, brickAhead = ahead,
            accent = field, action = OCHRE, onAction = INK,
            moneyIn = Color(0xFF14706D), over = Color(0xFFA9431F)
        )
    }

    companion object {
        /** Also understands the accent names saved by version 1. */
        fun of(name: String): Glaze = when (name.uppercase()) {
            "EMERALD", "TEAL" -> PALM
            "INDIGO", "BLUE" -> LAPIS
            "VIOLET", "ROSE" -> POMEGRANATE
            else -> entries.firstOrNull { it.name == name.uppercase() } ?: LAPIS
        }
    }
}

private val INK = Color(0xFF101B33)
private val OCHRE = Color(0xFFEFAE3A)
private val OVER_ON_FIELD = Color(0xFFE88A5F)

private fun blend(base: Color, over: Color, amount: Float) = Color(
    red = base.red + (over.red - base.red) * amount,
    green = base.green + (over.green - base.green) * amount,
    blue = base.blue + (over.blue - base.blue) * amount
)
