package com.swordfish.touchinput.radial.layouts

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.common.compose.textUnit
import com.swordfish.touchinput.controller.R
import com.swordfish.touchinput.radial.controls.LemuroidControlCross
import com.swordfish.touchinput.radial.controls.LemuroidControlFaceButtons
import com.swordfish.touchinput.radial.layouts.shared.ComposeTouchLayouts
import com.swordfish.touchinput.radial.settings.TouchControllerSettingsManager
import com.swordfish.touchinput.radial.ui.ConsoleSkin
import com.swordfish.touchinput.radial.ui.LemuroidButtonForeground
import com.swordfish.touchinput.radial.ui.LocalConsoleSkin
import com.swordfish.touchinput.radial.ui.LocalPadLandscape
import com.swordfish.touchinput.radial.ui.LocalPadOverGame
import gg.padkit.PadKitScope
import gg.padkit.controls.ControlButton
import gg.padkit.ids.Id
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

/**
 * DS controls laid out like the melonDS app, with every button at a fixed spot instead of
 * PadKit's circular arrangement.
 *
 * Portrait: L and R as tabs in the top corners with mic / close lid / menu between them, a big
 * D-pad bottom left, A/B/X/Y bottom right, small round SELECT and START at the bottom center.
 *
 * Landscape: the game is the big-top-screen layout (touch screen top right). D-pad bottom left
 * over the big screen, A/B/X/Y in the empty space under the touch screen, SELECT and START at the
 * bottom center, L and R level with each other just under the touch screen's top edge row.
 */

/** Height of the portrait control area relative to its width. Keeps the game the same size. */
const val MELONDS_PORTRAIT_ASPECT = 100f / 64f

@Composable
fun PadKitScope.MelonDSFreeLayout(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    val landscape = LocalPadLandscape.current
    // The size slider in "Touch controls" still works: default scale gives the designed sizes.
    val scale = 1f + (settings.scale - TouchControllerSettingsManager.DEFAULT_SCALE) * 0.6f

    if (landscape) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            MelonDSLandscape(maxWidth, maxHeight, scale)
        }
    } else {
        BoxWithConstraints(modifier = modifier.fillMaxWidth().aspectRatio(MELONDS_PORTRAIT_ASPECT)) {
            MelonDSPortrait(maxWidth, maxHeight, scale)
        }
    }
}

context(PadKitScope, BoxScope)
@Composable
private fun MelonDSPortrait(
    w: Dp,
    h: Dp,
    scale: Float,
) {
    val u = w / 100
    val big = dpMin(u * 37 * scale, h * 0.62f)
    val bottomGap = u * 2.5f

    // L and R tabs in the corners.
    CornerTab(Modifier.align(Alignment.TopStart).size(u * 15, u * 10), "L", left = true, KeyEvent.KEYCODE_BUTTON_L1)
    CornerTab(Modifier.align(Alignment.TopEnd).size(u * 15, u * 10), "R", left = false, KeyEvent.KEYCODE_BUTTON_R1)

    // Utility row between them.
    val sq = u * 10
    val gap = u * 1.5f
    UtilitySquare(Modifier.align(Alignment.TopCenter).offset(x = -(sq + gap)).size(sq), R.drawable.button_mic, KeyEvent.KEYCODE_BUTTON_L2)
    UtilitySquare(Modifier.align(Alignment.TopCenter).size(sq), R.drawable.button_close_screen, KeyEvent.KEYCODE_BUTTON_THUMBL)
    UtilitySquare(Modifier.align(Alignment.TopCenter).offset(x = sq + gap).size(sq), R.drawable.button_menu, KeyEvent.KEYCODE_BUTTON_MODE)

    // D-pad and face buttons.
    Box(Modifier.align(Alignment.BottomStart).offset(x = u * 1.5f, y = -bottomGap).size(big)) {
        LemuroidControlCross(id = Id.DiscreteDirection(ComposeTouchLayouts.MOTION_SOURCE_DPAD))
    }
    Box(Modifier.align(Alignment.BottomEnd).offset(x = -u * 1.5f, y = -bottomGap).size(big)) {
        DsFaceButtons()
    }

    // SELECT and START, small and round, bottom center.
    val small = u * 10.5f
    RoundLabelButton(Modifier.align(Alignment.BottomCenter).offset(x = -(small / 2 + u * 0.8f), y = -u * 1.5f).size(small), "SELECT", KeyEvent.KEYCODE_BUTTON_SELECT)
    RoundLabelButton(Modifier.align(Alignment.BottomCenter).offset(x = small / 2 + u * 0.8f, y = -u * 1.5f).size(small), "START", KeyEvent.KEYCODE_BUTTON_START)
}

context(PadKitScope, BoxScope)
@Composable
private fun MelonDSLandscape(
    w: Dp,
    h: Dp,
    scale: Float,
) {
    // Where the game frame (2:1, big top screen + touch screen top right) ends up on screen.
    val frameW: Dp
    val frameH: Dp
    if (w >= h * 2) {
        frameH = h
        frameW = h * 2
    } else {
        frameW = w
        frameH = w / 2
    }
    val frameX = (w - frameW) / 2
    val frameY = (h - frameH) / 2
    val thirdW = frameW / 3

    // The empty block under the touch screen: right third of the frame, bottom half.
    val blockX = frameX + thirdW * 2
    val blockY = frameY + frameH / 2
    val blockW = thirdW
    val blockH = frameH / 2

    val u = h / 100
    val big = dpMin(blockH * 0.86f, blockW * 0.62f) * scale
    val margin = u * 2.5f

    // A/B/X/Y centered in the empty block, nudged toward the right edge like melonDS.
    Box(
        Modifier
            .offset(x = blockX + blockW - big - margin * 1.5f, y = blockY + blockH - big - margin)
            .size(big),
    ) {
        DsFaceButtons()
    }

    // D-pad bottom left, same size and height as the face buttons.
    Box(Modifier.offset(x = frameX + margin * 1.5f, y = blockY + blockH - big - margin).size(big)) {
        LemuroidControlCross(id = Id.DiscreteDirection(ComposeTouchLayouts.MOTION_SOURCE_DPAD))
    }

    // L top left corner. R top right corner of the empty block (just under the touch screen),
    // so it never covers the touch screen.
    val tabW = u * 16
    val tabH = u * 11
    CornerTab(Modifier.offset(x = frameX, y = frameY).size(tabW, tabH), "L", left = true, KeyEvent.KEYCODE_BUTTON_L1)
    CornerTab(Modifier.offset(x = frameX + frameW - tabW, y = blockY).size(tabW, tabH), "R", left = false, KeyEvent.KEYCODE_BUTTON_R1)

    // Mic / close lid / menu along the top of the big screen, centered over it.
    val sq = u * 11
    val gap = u * 1.5f
    val rowX = frameX + thirdW - (sq * 3 + gap * 2) / 2
    UtilitySquare(Modifier.offset(x = rowX, y = frameY + margin).size(sq), R.drawable.button_mic, KeyEvent.KEYCODE_BUTTON_L2)
    UtilitySquare(Modifier.offset(x = rowX + sq + gap, y = frameY + margin).size(sq), R.drawable.button_close_screen, KeyEvent.KEYCODE_BUTTON_THUMBL)
    UtilitySquare(Modifier.offset(x = rowX + (sq + gap) * 2, y = frameY + margin).size(sq), R.drawable.button_menu, KeyEvent.KEYCODE_BUTTON_MODE)

    // SELECT and START at the bottom, centered on the screen (over the big screen's right part).
    val small = u * 11
    val pairX = frameX + thirdW * 2 - small * 2 - u * 4
    RoundLabelButton(Modifier.offset(x = pairX, y = frameY + frameH - small - margin).size(small), "SELECT", KeyEvent.KEYCODE_BUTTON_SELECT)
    RoundLabelButton(Modifier.offset(x = pairX + small + u * 1.5f, y = frameY + frameH - small - margin).size(small), "START", KeyEvent.KEYCODE_BUTTON_START)
}

@Composable
private fun PadKitScope.DsFaceButtons() {
    LemuroidControlFaceButtons(
        ids =
            persistentListOf(
                Id.Key(KeyEvent.KEYCODE_BUTTON_A),
                Id.Key(KeyEvent.KEYCODE_BUTTON_B),
                Id.Key(KeyEvent.KEYCODE_BUTTON_Y),
                Id.Key(KeyEvent.KEYCODE_BUTTON_X),
            ),
        idsForegrounds =
            persistentMapOf<Id.Key, @Composable (State<Boolean>) -> Unit>(
                Id.Key(KeyEvent.KEYCODE_BUTTON_A) to { LemuroidButtonForeground(pressed = it, label = "A") },
                Id.Key(KeyEvent.KEYCODE_BUTTON_B) to { LemuroidButtonForeground(pressed = it, label = "B") },
                Id.Key(KeyEvent.KEYCODE_BUTTON_Y) to { LemuroidButtonForeground(pressed = it, label = "Y") },
                Id.Key(KeyEvent.KEYCODE_BUTTON_X) to { LemuroidButtonForeground(pressed = it, label = "X") },
            ),
    )
}

// --- Flat melonDS-style pieces -------------------------------------------------------------

private val FALLBACK_SKIN = ConsoleSkin()

@Composable
private fun flatFill(pressed: Boolean): Color {
    val skin = LocalConsoleSkin.current ?: FALLBACK_SKIN
    return if (pressed) lerp(skin.buttonColor, Color.White, 0.25f) else skin.buttonColor
}

@Composable
private fun flatAlpha(): Float {
    val skin = LocalConsoleSkin.current ?: FALLBACK_SKIN
    return if (LocalPadOverGame.current) skin.opacity * 0.62f else skin.opacity
}

@Composable
private fun FlatShape(
    pressed: Boolean,
    shape: Shape,
    content: @Composable () -> Unit,
) {
    val alpha = flatAlpha()
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = alpha }
                .background(flatFill(pressed), shape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun PadKitScope.CornerTab(
    modifier: Modifier,
    label: String,
    left: Boolean,
    keyCode: Int,
) {
    val skin = LocalConsoleSkin.current ?: FALLBACK_SKIN
    ControlButton(
        modifier = modifier,
        id = Id.Key(keyCode),
        background = { },
        foreground = { pressed ->
            // Rounded on the inner corners only, like melonDS's shoulder tabs.
            val shape =
                if (left) {
                    RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 22.dp, bottomStart = 14.dp)
                } else {
                    RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomEnd = 14.dp, bottomStart = 22.dp)
                }
            FlatShape(pressed.value, shape) {
                FlatText(label, skin.labelColor, sizeFraction = 0.62f)
            }
        },
    )
}

@Composable
private fun PadKitScope.UtilitySquare(
    modifier: Modifier,
    icon: Int,
    keyCode: Int,
) {
    val skin = LocalConsoleSkin.current ?: FALLBACK_SKIN
    ControlButton(
        modifier = modifier,
        id = Id.Key(keyCode),
        background = { },
        foreground = { pressed ->
            FlatShape(pressed.value, RoundedCornerShape(18)) {
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        modifier = Modifier.size(maxWidth * 0.52f),
                        painter = painterResource(icon),
                        contentDescription = "",
                        tint = skin.labelColor,
                    )
                }
            }
        },
    )
}

@Composable
private fun PadKitScope.RoundLabelButton(
    modifier: Modifier,
    label: String,
    keyCode: Int,
) {
    val skin = LocalConsoleSkin.current ?: FALLBACK_SKIN
    ControlButton(
        modifier = modifier,
        id = Id.Key(keyCode),
        background = { },
        foreground = { pressed ->
            FlatShape(pressed.value, CircleShape) {
                FlatText(label, skin.labelColor, sizeFraction = 0.2f)
            }
        },
    )
}

@Composable
private fun FlatText(
    text: String,
    color: Color,
    sizeFraction: Float,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val byHeight = maxHeight * sizeFraction
        val byWidth = maxWidth * 0.8f / (text.length * 0.62f)
        val size = dpMin(byHeight, byWidth)
        Text(
            text = text,
            color = color,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            style =
                TextStyle(
                    fontSize = size.textUnit(),
                    lineHeight = size.textUnit(),
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                ),
        )
    }
}

private fun dpMin(a: Dp, b: Dp): Dp = if (a < b) a else b
