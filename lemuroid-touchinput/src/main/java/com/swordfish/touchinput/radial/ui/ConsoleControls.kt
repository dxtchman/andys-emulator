package com.swordfish.touchinput.radial.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.swordfish.touchinput.controller.R
import com.swordfish.lemuroid.common.compose.textUnit
import kotlin.math.abs
import kotlin.math.min

private const val OVER_GAME_ALPHA = 0.75f
private const val FLAT_OVER_GAME_ALPHA = 0.62f

// A light rim so dark buttons stay visible over dark game scenes.
private val OVER_GAME_RIM = Color.White.copy(alpha = 0.55f)

private val SHOULDER_LABELS = setOf("L", "R", "L1", "R1", "L2", "R2")
private val PILL_LABELS = setOf("START", "SELECT", "RESET", "DIFF.A", "DIFF.B", "OPTION 1", "OPTION 2")

private fun Color.darker(amount: Float) = lerp(this, Color.Black, amount)

private fun Color.lighter(amount: Float) = lerp(this, Color.White, amount)

private enum class Role { FACE, SHOULDER, PILL, PS_SYMBOL, UTILITY }

private fun roleFor(
    label: String?,
    icon: Int?,
): Role =
    when {
        icon == R.drawable.button_start || icon == R.drawable.button_select -> Role.PILL
        icon == R.drawable.psx_triangle || icon == R.drawable.psx_circle ||
            icon == R.drawable.psx_cross || icon == R.drawable.psx_square -> Role.PS_SYMBOL
        icon != null -> Role.UTILITY
        label in SHOULDER_LABELS -> Role.SHOULDER
        label in PILL_LABELS -> Role.PILL
        else -> Role.FACE
    }

/** A physical-looking button: solid, lit from the top left, pushed in when pressed. */
@Composable
private fun SolidButton(
    modifier: Modifier,
    shape: Shape,
    color: Color,
    pressed: Boolean,
    opacity: Float,
    elevation: Dp = 3.dp,
    content: @Composable () -> Unit,
) {
    val overGame = LocalPadOverGame.current
    if (LocalConsoleSkin.current?.flat == true) {
        // melonDS look: one flat color, a bit lighter while held.
        val fill = if (pressed) color.lighter(0.25f) else color
        val flatAlpha = if (overGame) opacity * FLAT_OVER_GAME_ALPHA else opacity
        Box(
            modifier =
                modifier
                    .graphicsLayer { this.alpha = flatAlpha }
                    .background(fill, shape),
            contentAlignment = Alignment.Center,
        ) { content() }
        return
    }
    val base = if (pressed) color.darker(0.25f) else color
    val alpha = if (overGame) opacity * OVER_GAME_ALPHA else opacity
    Box(
        modifier =
            modifier
                .scale(if (pressed) 0.94f else 1f)
                .graphicsLayer { this.alpha = alpha }
                .shadow(if (pressed) 0.dp else elevation, shape, clip = false)
                .background(
                    Brush.linearGradient(
                        listOf(base.lighter(if (pressed) 0.05f else 0.18f), base, base.darker(0.18f)),
                        start = Offset(0f, 0f),
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                    ),
                    shape,
                )
                .border(
                    if (overGame) 1.5.dp else 1.dp,
                    if (overGame) OVER_GAME_RIM else base.darker(0.35f).copy(alpha = 0.6f),
                    shape,
                ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
fun ConsoleButtonForeground(
    skin: ConsoleSkin,
    pressed: State<Boolean>,
    label: String?,
    icon: Int?,
) {
    val isPressed = pressed.value
    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(4.dp), contentAlignment = Alignment.Center) {
        val w = maxWidth
        val h = maxHeight
        val side = if (w < h) w else h

        when (roleFor(label, icon)) {
            Role.SHOULDER -> {
                SolidButton(
                    modifier = Modifier.size(w, h * 0.62f),
                    shape = RoundedCornerShape(percent = 50),
                    color = skin.shoulderColor,
                    pressed = isPressed,
                    opacity = skin.opacity,
                ) {
                    ButtonText(label ?: "", skin.labelColor, h * 0.30f, w)
                }
            }

            Role.PILL -> {
                val text =
                    when (icon) {
                        R.drawable.button_start -> "START"
                        R.drawable.button_select -> "SELECT"
                        else -> label ?: ""
                    }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    SolidButton(
                        modifier = Modifier.size(w * 0.92f, h * 0.44f),
                        shape = RoundedCornerShape(percent = 50),
                        color = skin.pillColor,
                        pressed = isPressed,
                        opacity = skin.opacity,
                        elevation = 2.dp,
                    ) {
                        ButtonText(text, skin.pillLabelColor, h * 0.2f, w * 0.8f)
                    }
                }
            }

            Role.PS_SYMBOL -> {
                SolidButton(
                    modifier = Modifier.size(side),
                    shape = CircleShape,
                    color = skin.buttonColor,
                    pressed = isPressed,
                    opacity = skin.opacity,
                ) {
                    val tint =
                        when (icon) {
                            R.drawable.psx_triangle -> Color(0xFF3DDC97)
                            R.drawable.psx_circle -> Color(0xFFFF5A6A)
                            R.drawable.psx_cross -> Color(0xFF86A8FF)
                            else -> Color(0xFFF59AD8)
                        }
                    Icon(
                        modifier = Modifier.size(side * 0.5f),
                        painter = painterResource(icon!!),
                        contentDescription = "",
                        tint = tint,
                    )
                }
            }

            Role.UTILITY -> {
                SolidButton(
                    modifier = Modifier.size(side * 0.78f),
                    shape = CircleShape,
                    color = skin.pillColor,
                    pressed = isPressed,
                    opacity = skin.opacity * 0.9f,
                    elevation = 2.dp,
                ) {
                    Icon(
                        modifier = Modifier.size(side * 0.4f),
                        painter = painterResource(icon!!),
                        contentDescription = "",
                        tint = skin.pillLabelColor,
                    )
                }
            }

            Role.FACE -> {
                SolidButton(
                    modifier = Modifier.size(side),
                    shape = CircleShape,
                    color = skin.faceFill(label),
                    pressed = isPressed,
                    opacity = skin.opacity,
                ) {
                    if (!label.isNullOrEmpty()) ButtonText(label, skin.faceLabel(label), side * 0.42f, side)
                }
            }
        }
    }
}

@Composable
private fun ButtonText(
    text: String,
    color: Color,
    height: Dp,
    width: Dp,
) {
    if (text.isEmpty()) return
    val size = min(height.value, width.value * 0.9f / (text.length * 0.66f)).dp
    Text(
        text = text,
        color = color,
        fontWeight = FontWeight.Black,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        // Without this, Android adds font padding that pushes short labels below a small pill.
        style =
            TextStyle(
                fontSize = size.textUnit(),
                lineHeight = size.textUnit(),
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
            ),
    )
}

/** A single cross-shaped D-pad like on Nintendo consoles. The pressed arm sinks. */
@Composable
fun ConsoleDpadForeground(
    skin: ConsoleSkin,
    directionState: State<Offset>,
) {
    if (skin.flat) {
        FlatDpadForeground(skin, directionState)
        return
    }
    val direction = directionState.value
    val overGame = LocalPadOverGame.current
    val alpha = if (overGame) skin.opacity * OVER_GAME_ALPHA else skin.opacity
    Canvas(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(6.dp)
                .graphicsLayer { this.alpha = alpha },
    ) {
        // Leave room for the drop shadow so the bottom arm is never cut off.
        val s = size.minDimension * 0.92f
        val left = (size.width - s) / 2f
        val top = (size.height - s) / 2f
        val arm = s / 3f
        val radius = arm * 0.18f
        val base = skin.dpadColor

        val cross = crossPath(left, top, s, arm, radius)

        // Drop shadow, then the body.
        translateBy(0f, s * 0.025f) { drawPath(cross, Color.Black.copy(alpha = 0.35f)) }
        drawPath(
            cross,
            Brush.linearGradient(
                listOf(base.lighter(0.16f), base, base.darker(0.2f)),
                start = Offset(left, top),
                end = Offset(left + s, top + s),
            ),
        )

        if (overGame) drawPath(cross, OVER_GAME_RIM, style = Stroke(width = 1.5.dp.toPx()))

        // Darken whichever arms are held.
        val shade = Color.Black.copy(alpha = 0.32f)
        if (direction.x < -0.3f) drawRect(shade, Offset(left, top + arm), Size(arm, arm))
        if (direction.x > 0.3f) drawRect(shade, Offset(left + 2 * arm, top + arm), Size(arm, arm))
        if (direction.y < -0.3f) drawRect(shade, Offset(left + arm, top), Size(arm, arm))
        if (direction.y > 0.3f) drawRect(shade, Offset(left + arm, top + 2 * arm), Size(arm, arm))

        // Arrow nubs and the center dimple.
        val nub = base.lighter(0.35f).copy(alpha = 0.55f)
        arrow(left + arm * 1.5f, top + arm * 0.45f, arm * 0.22f, 0, nub)
        arrow(left + arm * 1.5f, top + arm * 2.55f, arm * 0.22f, 2, nub)
        arrow(left + arm * 0.45f, top + arm * 1.5f, arm * 0.22f, 3, nub)
        arrow(left + arm * 2.55f, top + arm * 1.5f, arm * 0.22f, 1, nub)
        drawCircle(base.darker(0.25f), radius = arm * 0.28f, center = Offset(left + s / 2f, top + s / 2f))
        if (abs(direction.x) < 0.3f && abs(direction.y) < 0.3f) {
            drawCircle(base.lighter(0.08f), radius = arm * 0.2f, center = Offset(left + s / 2f, top + s / 2f))
        }
    }
}

private inline fun DrawScope.translateBy(
    x: Float,
    y: Float,
    block: DrawScope.() -> Unit,
) {
    drawContext.transform.translate(x, y)
    block()
    drawContext.transform.translate(-x, -y)
}

private fun crossPath(
    left: Float,
    top: Float,
    s: Float,
    arm: Float,
    r: Float,
): Path =
    Path().apply {
        val a = arm
        moveTo(left + a + r, top)
        lineTo(left + 2 * a - r, top)
        quadraticBezierTo(left + 2 * a, top, left + 2 * a, top + r)
        lineTo(left + 2 * a, top + a)
        lineTo(left + s - r, top + a)
        quadraticBezierTo(left + s, top + a, left + s, top + a + r)
        lineTo(left + s, top + 2 * a - r)
        quadraticBezierTo(left + s, top + 2 * a, left + s - r, top + 2 * a)
        lineTo(left + 2 * a, top + 2 * a)
        lineTo(left + 2 * a, top + s - r)
        quadraticBezierTo(left + 2 * a, top + s, left + 2 * a - r, top + s)
        lineTo(left + a + r, top + s)
        quadraticBezierTo(left + a, top + s, left + a, top + s - r)
        lineTo(left + a, top + 2 * a)
        lineTo(left + r, top + 2 * a)
        quadraticBezierTo(left, top + 2 * a, left, top + 2 * a - r)
        lineTo(left, top + a + r)
        quadraticBezierTo(left, top + a, left + r, top + a)
        lineTo(left + a, top + a)
        lineTo(left + a, top + r)
        quadraticBezierTo(left + a, top, left + a + r, top)
        close()
    }

/** Small triangle pointing up (0), right (1), down (2) or left (3). */
private fun DrawScope.arrow(
    cx: Float,
    cy: Float,
    r: Float,
    dir: Int,
    color: Color,
) {
    val p = Path()
    when (dir) {
        0 -> { p.moveTo(cx, cy - r); p.lineTo(cx + r, cy + r * 0.6f); p.lineTo(cx - r, cy + r * 0.6f) }
        1 -> { p.moveTo(cx + r, cy); p.lineTo(cx - r * 0.6f, cy + r); p.lineTo(cx - r * 0.6f, cy - r) }
        2 -> { p.moveTo(cx, cy + r); p.lineTo(cx - r, cy - r * 0.6f); p.lineTo(cx + r, cy - r * 0.6f) }
        else -> { p.moveTo(cx - r, cy); p.lineTo(cx + r * 0.6f, cy - r); p.lineTo(cx + r * 0.6f, cy + r) }
    }
    p.close()
    drawPath(p, color)
}

/** melonDS-style D-pad: a flat cross with a short line on each arm. */
@Composable
private fun FlatDpadForeground(
    skin: ConsoleSkin,
    directionState: State<Offset>,
) {
    val direction = directionState.value
    val alpha = if (LocalPadOverGame.current) skin.opacity * FLAT_OVER_GAME_ALPHA else skin.opacity
    Canvas(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(4.dp)
                .graphicsLayer { this.alpha = alpha },
    ) {
        val s = size.minDimension
        val left = (size.width - s) / 2f
        val top = (size.height - s) / 2f
        val arm = s / 3f
        val cross = crossPath(left, top, s, arm, arm * 0.1f)
        drawPath(cross, skin.dpadColor)

        val held = skin.dpadColor.lighter(0.25f)
        if (direction.x < -0.3f) drawRect(held, Offset(left, top + arm), Size(arm, arm))
        if (direction.x > 0.3f) drawRect(held, Offset(left + 2 * arm, top + arm), Size(arm, arm))
        if (direction.y < -0.3f) drawRect(held, Offset(left + arm, top), Size(arm, arm))
        if (direction.y > 0.3f) drawRect(held, Offset(left + arm, top + 2 * arm), Size(arm, arm))

        // Short rounded marks: vertical on up/down, horizontal on left/right.
        val mark = skin.labelColor
        val long = arm * 0.42f
        val thick = arm * 0.16f
        val r = CornerRadius(thick / 2, thick / 2)
        val c = left + s / 2f
        val m = top + s / 2f
        drawRoundRect(mark, Offset(c - thick / 2, top + arm * 0.22f), Size(thick, long), r)
        drawRoundRect(mark, Offset(c - thick / 2, top + s - arm * 0.22f - long), Size(thick, long), r)
        drawRoundRect(mark, Offset(left + arm * 0.22f, m - thick / 2), Size(long, thick), r)
        drawRoundRect(mark, Offset(left + s - arm * 0.22f - long, m - thick / 2), Size(long, thick), r)
    }
}

/** Base under an analog stick when the console skin is on. */
@Composable
fun ConsoleAnalogBase(skin: ConsoleSkin) {
    Box(
        modifier =
            Modifier
                .fillMaxSize(0.8f)
                .graphicsLayer { alpha = skin.opacity * 0.6f }
                .background(skin.dpadColor.darker(0.2f), CircleShape)
                .border(2.dp, skin.dpadColor.lighter(0.15f), CircleShape),
    )
}
