package com.swordfish.touchinput

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.swordfish.touchinput.radial.LemuroidPadTheme
import com.swordfish.touchinput.radial.LocalLemuroidPadTheme
import com.swordfish.touchinput.radial.settings.TouchControllerID
import com.swordfish.touchinput.radial.settings.TouchControllerSettingsManager
import com.swordfish.touchinput.radial.ui.ConsoleSkin
import com.swordfish.touchinput.radial.ui.LocalConsoleSkin
import gg.padkit.PadKit
import org.junit.Rule
import org.junit.Test

class ControlsScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6_PRO, theme = "android:Theme.Material.NoActionBar")

    private fun snap(id: TouchControllerID) {
        val config = TouchControllerID.getConfig(id)
        val settings = TouchControllerSettingsManager.Settings()
        paparazzi.snapshot(name = id.name) {
            Column(
                modifier = Modifier.fillMaxSize().background(Color(0xFF2A3A2A)),
                verticalArrangement = Arrangement.Bottom,
            ) {
                Box(Modifier.fillMaxWidth().height(80.dp).background(Color(0xFF557755)))
                CompositionLocalProvider(
                    LocalLemuroidPadTheme provides LemuroidPadTheme(),
                    LocalConsoleSkin provides ConsoleSkin.forController(id),
                ) {
                    PadKit(modifier = Modifier.fillMaxWidth().wrapContentHeight(), onInputEvents = {}) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            config.leftComposable(this@PadKit, Modifier.weight(1f), settings)
                            config.rightComposable(this@PadKit, Modifier.weight(1f), settings)
                        }
                    }
                }
            }
        }
    }

    @Test fun ds() = snap(TouchControllerID.MELONDS)

    @Test fun snes() = snap(TouchControllerID.SNES)

    @Test fun nes() = snap(TouchControllerID.NES)

    @Test fun gba() = snap(TouchControllerID.GBA)

    @Test fun psx() = snap(TouchControllerID.PSX_DUALSHOCK)

    @Test fun n64() = snap(TouchControllerID.N64)

    @Test fun atari() = snap(TouchControllerID.ATARI2600)

    @Test fun genesis() = snap(TouchControllerID.GENESIS_3)
}
