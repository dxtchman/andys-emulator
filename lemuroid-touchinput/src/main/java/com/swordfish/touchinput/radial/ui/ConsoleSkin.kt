package com.swordfish.touchinput.radial.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.swordfish.touchinput.radial.settings.TouchControllerID

/**
 * Makes the on-screen controls look like the real console's: solid buttons in the console's
 * colors, a cross-shaped D-pad, shoulder-shaped L/R and small START/SELECT pills, instead of
 * the generic translucent circles.
 */
data class ConsoleSkin(
    /** Face button fill, by the label printed on it. */
    val faceColors: Map<String, Color> = mapOf(),
    /** Letter color on face buttons, by label. Falls back to [labelColor]. */
    val faceLabelColors: Map<String, Color> = mapOf(),
    val buttonColor: Color = Color(0xFF3A3A3F),
    val labelColor: Color = Color(0xFFF2F2F2),
    val dpadColor: Color = Color(0xFF2B2B2F),
    val shoulderColor: Color = Color(0xFF5A5A60),
    val pillColor: Color = Color(0xFF4A4A50),
    val pillLabelColor: Color = Color(0xFFE6E6E6),
    /** PlayStation symbol colors (triangle, circle, cross, square). */
    val psSymbols: Boolean = false,
    val opacity: Float = 0.92f,
    /** Flat, single-color shapes like the melonDS app, instead of lit 3D buttons. */
    val flat: Boolean = false,
    /** Background behind the portrait controls; null keeps the default panel. */
    val panelColor: Color? = null,
) {
    fun faceFill(label: String?): Color = label?.let { faceColors[it] } ?: buttonColor

    fun faceLabel(label: String?): Color = label?.let { faceLabelColors[it] } ?: labelColor

    companion object {
        private val SNES_RED = Color(0xFFD7263D)
        private val SNES_YELLOW = Color(0xFFF2C12E)
        private val SNES_BLUE = Color(0xFF2F6FDB)
        private val SNES_GREEN = Color(0xFF2E9E5B)
        private val GB_MAGENTA = Color(0xFF8E1B4F)
        private val DARK = Color(0xFF242428)
        private val LIGHT_GRAY = Color(0xFFD9D9DE)

        private val NES =
            ConsoleSkin(
                faceColors = mapOf("A" to Color(0xFFC8102E), "B" to Color(0xFFC8102E)),
                buttonColor = DARK,
                dpadColor = Color(0xFF1C1C1E),
                pillColor = Color(0xFF2A2A2D),
                pillLabelColor = Color(0xFFC8102E),
            )

        private val SNES =
            ConsoleSkin(
                faceColors = mapOf("A" to SNES_RED, "B" to SNES_YELLOW, "X" to SNES_BLUE, "Y" to SNES_GREEN),
                faceLabelColors = mapOf("B" to Color(0xFF3A2E00)),
                dpadColor = Color(0xFF34343A),
                shoulderColor = Color(0xFF8D8C96),
                pillColor = Color(0xFF6C6B74),
            )

        private val GAME_BOY =
            ConsoleSkin(
                faceColors = mapOf("A" to GB_MAGENTA, "B" to GB_MAGENTA),
                dpadColor = Color(0xFF1E1E22),
                pillColor = Color(0xFF7F7D88),
            )

        private val GBA =
            ConsoleSkin(
                faceColors = mapOf("A" to Color(0xFF5B5F73), "B" to Color(0xFF5B5F73)),
                buttonColor = Color(0xFF5B5F73),
                dpadColor = Color(0xFF2F3140),
                shoulderColor = Color(0xFF6E7186),
                pillColor = Color(0xFF3B3E50),
            )

        // melonDS app style: flat dark gray shapes with light gray marks, on black.
        private val MELON_GRAY = Color(0xFF4A4A4A)
        private val MELON_MARK = Color(0xFFA8A8A8)
        private val DS =
            ConsoleSkin(
                buttonColor = MELON_GRAY,
                labelColor = MELON_MARK,
                dpadColor = MELON_GRAY,
                shoulderColor = MELON_GRAY,
                pillColor = MELON_GRAY,
                pillLabelColor = MELON_MARK,
                opacity = 0.95f,
                flat = true,
                panelColor = Color.Black,
            )

        // 3DS: dark buttons with colored letters.
        private val THREE_DS =
            ConsoleSkin(
                buttonColor = DARK,
                faceLabelColors = mapOf("A" to SNES_RED, "B" to SNES_YELLOW, "X" to SNES_BLUE, "Y" to SNES_GREEN),
                dpadColor = Color(0xFF1E1E22),
                shoulderColor = Color(0xFF3A3A40),
            )

        private val N64 =
            ConsoleSkin(
                faceColors = mapOf("A" to Color(0xFF2A55C9), "B" to Color(0xFF1F9A4B), "C" to Color(0xFFF2C12E), "Z" to Color(0xFF6A6A70)),
                faceLabelColors = mapOf("C" to Color(0xFF3A2E00)),
                dpadColor = Color(0xFF6A6A70),
                shoulderColor = Color(0xFF6A6A70),
                pillColor = Color(0xFFC8102E),
            )

        private val PLAYSTATION =
            ConsoleSkin(
                buttonColor = Color(0xFF2B2B30),
                dpadColor = Color(0xFF2B2B30),
                shoulderColor = Color(0xFF3B3B42),
                pillColor = Color(0xFF3B3B42),
                psSymbols = true,
            )

        private val SEGA =
            ConsoleSkin(
                buttonColor = Color(0xFF1C1C1E),
                dpadColor = Color(0xFF1C1C1E),
                pillColor = Color(0xFF1C1C1E),
            )

        private val SMS_GG =
            ConsoleSkin(
                faceColors = mapOf("1" to Color(0xFF1C1C1E), "2" to Color(0xFF1C1C1E)),
                buttonColor = Color(0xFF1C1C1E),
                dpadColor = Color(0xFF1C1C1E),
                pillColor = Color(0xFFC8102E),
            )

        private val ATARI =
            ConsoleSkin(
                faceColors = mapOf("" to Color(0xFFC8102E)),
                buttonColor = Color(0xFFC8102E),
                dpadColor = Color(0xFF151515),
                pillColor = Color(0xFF3B3125),
                pillLabelColor = Color(0xFFE8C88A),
            )

        private val ARCADE =
            ConsoleSkin(
                faceColors =
                    mapOf(
                        "A" to SNES_RED, "B" to SNES_BLUE, "C" to SNES_GREEN,
                        "X" to SNES_YELLOW, "Y" to Color(0xFFFFFFFF), "Z" to Color(0xFF8E44AD),
                    ),
                faceLabelColors = mapOf("X" to Color(0xFF3A2E00), "Y" to Color(0xFF2A2A2A)),
                dpadColor = Color(0xFF151515),
            )

        private val DEFAULT = ConsoleSkin()

        fun forController(id: TouchControllerID?): ConsoleSkin =
            when (id) {
                TouchControllerID.NES -> NES
                TouchControllerID.SNES -> SNES
                TouchControllerID.GB -> GAME_BOY
                TouchControllerID.GBA -> GBA
                TouchControllerID.DESMUME, TouchControllerID.MELONDS -> DS
                TouchControllerID.NINTENDO_3DS -> THREE_DS
                TouchControllerID.N64 -> N64
                TouchControllerID.PSX, TouchControllerID.PSX_DUALSHOCK, TouchControllerID.PSP -> PLAYSTATION
                TouchControllerID.GENESIS_3, TouchControllerID.GENESIS_6, TouchControllerID.PCE -> SEGA
                TouchControllerID.SMS, TouchControllerID.GG -> SMS_GG
                TouchControllerID.ATARI2600, TouchControllerID.ATARI7800, TouchControllerID.LYNX -> ATARI
                TouchControllerID.ARCADE_4, TouchControllerID.ARCADE_6 -> ARCADE
                else -> DEFAULT
            }
    }
}

/** Null keeps Lemuroid's original translucent look. */
val LocalConsoleSkin = compositionLocalOf<ConsoleSkin?> { null }

/** True when the controls sit on top of the game (landscape), so they're drawn see-through. */
val LocalPadOverGame = compositionLocalOf { false }

/** True in landscape, for layouts that place buttons differently per orientation. */
val LocalPadLandscape = compositionLocalOf { false }
