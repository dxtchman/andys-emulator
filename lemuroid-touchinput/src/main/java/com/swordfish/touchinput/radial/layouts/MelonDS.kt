package com.swordfish.touchinput.radial.layouts

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import com.swordfish.touchinput.controller.R
import com.swordfish.touchinput.radial.controls.LemuroidControlButton
import com.swordfish.touchinput.radial.controls.LemuroidControlCross
import com.swordfish.touchinput.radial.controls.LemuroidControlFaceButtons
import com.swordfish.touchinput.radial.layouts.shared.ComposeTouchLayouts
import com.swordfish.touchinput.radial.layouts.shared.SecondaryButtonL
import com.swordfish.touchinput.radial.layouts.shared.SecondaryButtonR
import com.swordfish.touchinput.radial.settings.TouchControllerSettingsManager
import com.swordfish.touchinput.radial.ui.LemuroidButtonForeground
import com.swordfish.touchinput.radial.ui.LocalPadLandscape
import gg.padkit.PadKitScope
import gg.padkit.ids.Id
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

// Laid out like a DS Lite: L and R on the shoulders, D-pad left, A/B/X/Y right, START and
// SELECT under the face buttons. In landscape the right side sits at the top of the screen
// (above the small touch screen), so its extra buttons go above and to the left instead.

@Composable
fun PadKitScope.MelonDSLeft(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    BaseLayoutLeft(
        settings = settings,
        modifier = modifier,
        primaryDial = { LemuroidControlCross(id = Id.DiscreteDirection(ComposeTouchLayouts.MOTION_SOURCE_DPAD)) },
        secondaryDials = {
            SecondaryButtonL()
            LemuroidControlButton(
                modifier = Modifier.radialPosition(-120f),
                id = Id.Key(KeyEvent.KEYCODE_BUTTON_L2),
                icon = R.drawable.button_mic,
            )
            LemuroidControlButton(
                modifier = Modifier.radialPosition(-60f),
                id = Id.Key(KeyEvent.KEYCODE_BUTTON_THUMBL),
                icon = R.drawable.button_close_screen,
            )
        },
    )
}

@Composable
fun PadKitScope.MelonDSRight(
    modifier: Modifier = Modifier,
    settings: TouchControllerSettingsManager.Settings,
) {
    val landscape = LocalPadLandscape.current
    BaseLayoutRight(
        settings = settings,
        modifier = modifier,
        // In landscape the buttons have to fit above the small touch screen.
        sizeFactor = if (landscape) 0.85f else 1f,
        primaryDial = {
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
        },
        secondaryDials = {
            SecondaryButtonR()
            // Portrait: SELECT and START side by side under the face buttons, menu to the right.
            // Landscape: nothing below (that's the touch screen); they go up and to the left.
            val startAngle = if (landscape) 110f else -75f
            val selectAngle = if (landscape) 150f else -105f
            val menuAngle = if (landscape) 190f else -30f
            LemuroidControlButton(
                modifier = Modifier.radialPosition(startAngle),
                id = Id.Key(KeyEvent.KEYCODE_BUTTON_START),
                icon = R.drawable.button_start,
            )
            LemuroidControlButton(
                modifier = Modifier.radialPosition(selectAngle),
                id = Id.Key(KeyEvent.KEYCODE_BUTTON_SELECT),
                icon = R.drawable.button_select,
            )
            LemuroidControlButton(
                modifier = Modifier.radialPosition(menuAngle),
                id = Id.Key(KeyEvent.KEYCODE_BUTTON_MODE),
                icon = R.drawable.button_menu,
            )
        },
    )
}
