package com.lamario.t9fold.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lamario.t9fold.LauncherState
import com.lamario.t9fold.PhoneKey
import com.lamario.t9fold.search.T9
import kotlinx.coroutines.delay

/*
 * The Sidekick style. Closed (cover screen): the screen between the d-pad grip and the trackball
 * grip, d-pad on top in portrait and on the left in landscape. Open (inner screen, landscape):
 * the screen above, and the keyboard deck below with the same two grips at its ends.
 */

/** The d-pad grip is exactly as wide as the d-pad, so the gaps either side of the screen match. */
private val DPAD_SIZE = 84.dp
private val GRIP_WIDTH = 96.dp
private val GRIP_GAP = 14.dp

private val SidekickBlue = Color(0xFF3E64CF)
private val SidekickBlueDark = Color(0xFF1B3486)
private val KeypadRed = Color(0xFFE5402F)

// ---- Closed ------------------------------------------------------------------------------------

@Composable
internal fun SidekickClosed(state: LauncherState, landscape: Boolean, modifier: Modifier = Modifier, topInset: Dp = 0.dp) {
    val skin = Retro
    val keypad = state.keypadShown
    if (landscape) {
        Row(
            modifier
                .fillMaxSize()
                .background(skin.Body)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DpadGrip(state, vertical = true, Modifier.width(DPAD_SIZE).fillMaxHeight())
            Spacer(Modifier.width(GRIP_GAP))
            ScreenPanel(state, Modifier.weight(1f).fillMaxHeight(), keypad = keypad, keypadBeside = true)
            Spacer(Modifier.width(GRIP_GAP))
            ButtonGrip(state, vertical = true, Modifier.width(GRIP_WIDTH).fillMaxHeight())
        }
    } else {
        // Portrait is the closed phone turned clockwise: its left end (d-pad) on top, its right end
        // (trackball) at the bottom.
        Column(
            modifier
                .fillMaxSize()
                .background(skin.Body)
                .padding(start = 10.dp, end = 10.dp, top = 6.dp + topInset, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DpadGrip(state, vertical = false, Modifier.fillMaxWidth().height(DPAD_SIZE))
            Spacer(Modifier.height(GRIP_GAP))
            ScreenPanel(state, Modifier.fillMaxWidth().weight(1f), keypad = keypad, keypadBeside = false)
            Spacer(Modifier.height(GRIP_GAP))
            ButtonGrip(state, vertical = false, Modifier.fillMaxWidth().height(GRIP_WIDTH))
        }
    }
}

// ---- Open --------------------------------------------------------------------------------------

/** Open, on the inner screen in landscape: screen above, keyboard deck below. */
@Composable
internal fun SidekickOpen(state: LauncherState, modifier: Modifier = Modifier) {
    val skin = Retro
    Column(modifier.fillMaxSize().background(skin.Body)) {
        ScreenPanel(state, Modifier.fillMaxWidth().weight(1f).padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .swipeDownToExpand(state::expandNotifications)
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DpadGrip(state, vertical = true, Modifier.width(DPAD_SIZE).fillMaxHeight())
            Spacer(Modifier.width(GRIP_GAP))
            SidekickKeyboard(state, Modifier.weight(1f).fillMaxHeight())
            Spacer(Modifier.width(GRIP_GAP))
            ButtonGrip(state, vertical = true, Modifier.width(GRIP_WIDTH).fillMaxHeight())
        }
    }
}

/**
 * Opening on unfold: the screen starts closed over the keyboard and swivels 180° up into place,
 * as the real one flips. Waits briefly for the switch to landscape before playing.
 */
@Composable
internal fun BoxScope.SidekickOpening(isMain: Boolean, landscape: Boolean, state: LauncherState) {
    val play = remember(isMain) {
        isMain && FoldMemory.lastWasMain == false && state.prefs.unfoldAnimation
    }
    val progress = remember(isMain) { Animatable(if (play) 0f else 1f) }
    SideEffect { FoldMemory.lastWasMain = isMain }
    LaunchedEffect(progress, landscape) {
        if (play && progress.value < 1f) {
            // Give the screen a moment to turn to landscape; open anyway if it doesn't.
            delay(if (landscape) 150 else 1200)
            progress.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        }
    }

    val p = progress.value
    if (p >= 1f) return
    val skin = Retro
    // The upper half stays bare body until the screen lands there.
    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(0.5f).background(skin.Body))
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(0.5f)
            .padding(horizontal = 28.dp, vertical = 8.dp)
            .graphicsLayer {
                // Pivot on the middle of the display, so half a turn carries it from bottom to top.
                transformOrigin = TransformOrigin(0.5f, 0f)
                rotationZ = 180f * p
            },
    ) {
        ScreenPanel(state, Modifier.fillMaxSize())
    }
    // Swallow touches until it's open.
    Box(
        Modifier.matchParentSize().pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(pass = PointerEventPass.Initial).consume()
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        },
    )
}

// ---- Screen ------------------------------------------------------------------------------------

/**
 * The screen in its glossy black swivel frame, with the angled trim lines. With [keypad], the
 * screen also shows a T9 dial pad, below the contents or, when [keypadBeside], to their right.
 */
@Composable
private fun ScreenPanel(state: LauncherState, modifier: Modifier, keypad: Boolean = false, keypadBeside: Boolean = false) {
    val skin = Retro
    val frame = RoundedCornerShape(24.dp)
    val trim = skin.ChromeDark
    Box(
        modifier
            .shadow(6.dp, frame)
            .clip(frame)
            .background(Brush.verticalGradient(listOf(Color(0xFF26282D), skin.Bezel)))
            .border(2.dp, skin.Chrome.copy(alpha = 0.7f), frame)
            .padding(14.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = 1.5.dp.toPx()
            drawLine(trim, Offset(size.width * 0.12f, w), Offset(size.width * 0.88f, w), w, cap = StrokeCap.Round)
            drawLine(trim, Offset(size.width * 0.12f, size.height - w), Offset(size.width * 0.88f, size.height - w), w, cap = StrokeCap.Round)
        }
        LcdPanel(Modifier.fillMaxSize().padding(vertical = 4.dp)) {
            when {
                !keypad -> LcdContent(state, mirrored = false)
                keypadBeside -> Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(0.58f).fillMaxHeight()) { LcdContent(state, mirrored = false) }
                    Spacer(Modifier.width(8.dp))
                    ScreenKeypad(state, Modifier.weight(0.42f).fillMaxHeight())
                }
                else -> Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().weight(0.55f)) { LcdContent(state, mirrored = false) }
                    Spacer(Modifier.height(6.dp))
                    ScreenKeypad(state, Modifier.fillMaxWidth().weight(0.45f))
                }
            }
        }
    }
}

private val SCREEN_KEY_ROWS = listOf("123", "456", "789", "*0#")

/** A T9 dial pad drawn on the screen, in the screen's own colours. */
@Composable
private fun ScreenKeypad(state: LauncherState, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (row in SCREEN_KEY_ROWS) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in row) ScreenKey(state, c, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun ScreenKey(state: LauncherState, c: Char, modifier: Modifier) {
    val skin = Retro
    val key = PhoneKey.of(c)
    var pressed by remember { mutableStateOf(false) }
    val holds = c == '1' || c == '*' || c == '#'
    val sub = when {
        c in T9.KEY_LETTERS -> T9.KEY_LETTERS.getValue(c).uppercase()
        c == '0' -> "APPS"
        else -> state.favoriteLabel(c)?.take(5)?.uppercase() ?: "FAV"
    }
    val ink = if (pressed) skin.HighlightInk else skin.Ink
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) skin.Highlight else skin.Ink.copy(alpha = 0.07f))
            .border(1.dp, skin.Ink.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
            .phoneKeyInput(state, key, if (holds) ({ state.onLongKey(key) }) else null) { pressed = it },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PixelText(c.toString(), size = 22.dp, color = ink)
            PixelText(sub, size = 12.dp, color = ink)
        }
    }
}

// ---- Grips -------------------------------------------------------------------------------------

/** The left end: the chrome-ringed d-pad, with the jump button (all apps) beside it. */
@Composable
private fun DpadGrip(state: LauncherState, vertical: Boolean, modifier: Modifier) {
    if (vertical) {
        Column(
            modifier.swipeDownToExpand(state::expandNotifications),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SidekickDpad(state, Modifier.size(DPAD_SIZE))
            JumpButton(state, Modifier.size(40.dp))
        }
    } else {
        // Turned clockwise, the jump button (below the d-pad) ends up on its left.
        Row(
            modifier.swipeDownToExpand(state::expandNotifications),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JumpButton(state, Modifier.size(40.dp))
            SidekickDpad(state, Modifier.size(DPAD_SIZE))
        }
    }
}

/** The right end: back (✕), end, the trackball, call, and menu (✓) on a black strip. */
@Composable
private fun ButtonGrip(state: LauncherState, vertical: Boolean, modifier: Modifier) {
    val skin = Retro
    val strip = RoundedCornerShape(18.dp)
    // Top to bottom when the phone is on its side; turned clockwise for portrait, so reversed.
    val buttons = listOf<@Composable (Modifier) -> Unit>(
        { m -> GripButton(state, PhoneKey.SOFT_RIGHT, m) { CrossGlyph(skin.Chrome) } },
        { m -> GripButton(state, PhoneKey.END, m) { Handset(hungUp = true, color = skin.EndGlyph, modifier = Modifier.size(20.dp)) } },
        { m -> Box(m, contentAlignment = Alignment.Center) { Trackball(state, Modifier.fillMaxSize(0.82f).aspectRatio(1f)) } },
        { m -> GripButton(state, PhoneKey.CALL, m) { Handset(hungUp = false, color = skin.CallGlyph, modifier = Modifier.size(20.dp)) } },
        { m -> GripButton(state, PhoneKey.SOFT_LEFT, m) { CheckGlyph(skin.Chrome) } },
    )
    val ordered = if (vertical) buttons else buttons.reversed()
    val panel = Modifier
        .clip(strip)
        .background(Brush.verticalGradient(listOf(Color(0xFF2A2C31), skin.Bezel)))
        .padding(5.dp)
    if (vertical) {
        Column(modifier.then(panel).swipeDownToExpand(state::expandNotifications), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ordered.forEachIndexed { i, b -> b(Modifier.fillMaxWidth().weight(if (i == 2) 1.5f else 1f)) }
        }
    } else {
        Row(modifier.then(panel).swipeDownToExpand(state::expandNotifications), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ordered.forEachIndexed { i, b -> b(Modifier.fillMaxHeight().weight(if (i == 2) 1.5f else 1f)) }
        }
    }
}

@Composable
private fun GripButton(state: LauncherState, key: PhoneKey, modifier: Modifier, glyph: @Composable () -> Unit) {
    val skin = Retro
    RetroKey(
        state, key, skin.NavLight, skin.NavDark, RoundedCornerShape(12.dp), modifier,
        onLongClick = if (key == PhoneKey.SOFT_RIGHT) ({ state.onLongKey(key) }) else null,
    ) { glyph() }
}

/** A chrome-ringed square d-pad: top and bottom scroll (hold to keep going), the centre selects. */
@Composable
private fun SidekickDpad(state: LauncherState, modifier: Modifier) {
    val skin = Retro
    val ring = RoundedCornerShape(30)
    Box(
        modifier
            .shadow(4.dp, ring)
            .clip(ring)
            .background(Brush.linearGradient(listOf(skin.Chrome, skin.ChromeDark, skin.Chrome)))
            .padding(5.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(26))
                .background(Brush.verticalGradient(listOf(Color(0xFF2C2E33), Color(0xFF0B0C0E)))),
        ) {
            Column(Modifier.fillMaxSize()) {
                KeyArea(state, PhoneKey.UP, Modifier.fillMaxWidth().weight(1f)) {
                    Box(Modifier.align(Alignment.TopCenter).padding(top = 6.dp)) { Arrow(up = true) }
                }
                KeyArea(state, PhoneKey.DOWN, Modifier.fillMaxWidth().weight(1f)) {
                    Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)) { Arrow(up = false) }
                }
            }
            RetroKey(
                state, PhoneKey.NAVI, Color(0xFF34373D), Color(0xFF111215), RoundedCornerShape(30),
                Modifier.align(Alignment.Center).fillMaxSize(0.42f),
                onLongClick = { state.onLongKey(PhoneKey.NAVI) },
            ) {}
        }
    }
}

/** The jump button: a dark button ringed with dots. Opens all apps. */
@Composable
private fun JumpButton(state: LauncherState, modifier: Modifier) {
    val skin = Retro
    RetroKey(state, PhoneKey.APPS, Color(0xFF34373D), Color(0xFF0E0F12), CircleShape, modifier) {
        Canvas(Modifier.fillMaxSize(0.7f)) {
            val r = size.minDimension / 2 * 0.78f
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                val dot = 1.6.dp.toPx() + (i % 3) * 0.5.dp.toPx()
                drawCircle(
                    skin.Chrome.copy(alpha = 0.7f),
                    dot,
                    Offset(center.x + r * kotlin.math.cos(a).toFloat(), center.y + r * kotlin.math.sin(a).toFloat()),
                )
            }
        }
    }
}

@Composable
private fun CrossGlyph(color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val w = 2.5.dp.toPx()
        val g = size.width * 0.18f
        // Four strokes pointing at the middle, as printed on the back key.
        drawLine(color, Offset(0f, 0f), Offset(size.width / 2 - g, size.height / 2 - g), w, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width, 0f), Offset(size.width / 2 + g, size.height / 2 - g), w, cap = StrokeCap.Round)
        drawLine(color, Offset(0f, size.height), Offset(size.width / 2 - g, size.height / 2 + g), w, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width, size.height), Offset(size.width / 2 + g, size.height / 2 + g), w, cap = StrokeCap.Round)
    }
}

@Composable
private fun CheckGlyph(color: Color) {
    Canvas(Modifier.size(20.dp, 14.dp)) {
        val w = 3.dp.toPx()
        drawLine(color, Offset(w, w), Offset(size.width / 2, size.height - w), w, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width / 2, size.height - w), Offset(size.width - w, w), w, cap = StrokeCap.Round)
    }
}

// ---- Keyboard ----------------------------------------------------------------------------------

private sealed interface SAction {
    data class Letter(val c: Char) : SAction
    data class Phone(val key: PhoneKey) : SAction
    data class Symbol(val c: Char) : SAction
    data object Rest : SAction

    /** The @ key: switches the keyboard between QWERTY and T9. */
    data object ModeSwitch : SAction
}

/** [red] is the keypad number printed on the blue keys; [sub] is small print under a label. */
private class SKey(
    val label: String,
    val action: SAction,
    val weight: Float = 1f,
    val blue: Boolean = false,
    val red: Char? = null,
    val sub: String? = null,
)

private fun letter(c: Char, red: Char? = null) = SKey(c.toString(), SAction.Letter(c), blue = red != null, red = red)

/**
 * The Sidekick 3 keyboard: a number row (the same as the T9 keys), letters that search by
 * themselves, DEL (clear/back, hold for idle), SYM (Menu/Options), enter (open), and the blue
 * keypad keys with red numbers; the bottom three blue keys are *, 0 and #.
 */
private val SIDEKICK_ROWS = listOf(
    "1234567890".map { SKey(it.toString(), SAction.Phone(PhoneKey.of(it))) },
    "qwert".map { letter(it) } + letter('y', '1') + letter('u', '2') + letter('i', '3') + "op".map { letter(it) },
    "asdfg".map { letter(it) } + letter('h', '4') + letter('j', '5') + letter('k', '6') + letter('l') +
        SKey("DEL", SAction.Phone(PhoneKey.SOFT_RIGHT), sub = "✕"),
    listOf(SKey("SYM", SAction.Phone(PhoneKey.SOFT_LEFT))) + "zxcvb".map { letter(it) } +
        letter('n', '7') + letter('m', '8') + SKey("?", SAction.Symbol('?'), blue = true, red = '9') +
        SKey("↵", SAction.Phone(PhoneKey.CALL), 1.6f),
    listOf(
        SKey("SHIFT", SAction.Rest, 1.1f),
        SKey("ALT", SAction.Rest, 1.1f),
        SKey("@", SAction.ModeSwitch),
        SKey("", SAction.Symbol(' '), 3.3f),
        SKey("*", SAction.Phone(PhoneKey.STAR), blue = true, sub = "."),
        SKey("0", SAction.Phone(PhoneKey.K0), blue = true, sub = "ALT"),
        SKey("#", SAction.Phone(PhoneKey.HASH), blue = true, sub = "SHIFT"),
    ),
)

@Composable
private fun SidekickKeyboard(state: LauncherState, modifier: Modifier) {
    val skin = Retro
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF26282C), Color(0xFF0C0D0F))))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(skin.keyGap * 0.6f),
    ) {
        for (row in SIDEKICK_ROWS) {
            Row(
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(skin.keyGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (k in row) SidekickKey(state, k, Modifier.weight(k.weight).fillMaxHeight(0.86f))
            }
        }
    }
}

@Composable
private fun SidekickKey(state: LauncherState, k: SKey, modifier: Modifier) {
    val skin = Retro
    val shape = RoundedCornerShape(percent = skin.keyCornerPercent)
    val light = if (k.blue) SidekickBlue else skin.KeyLight
    val dark = if (k.blue) SidekickBlueDark else skin.KeyDark
    val t9 = state.prefs.palmT9

    // T9 mode: the blue keys with red numbers are the phone keypad.
    if (t9 && k.red != null) {
        val key = PhoneKey.of(k.red)
        RetroKey(
            state, key, light, dark, shape, modifier,
            onLongClick = if (k.red == '1') ({ state.onLongKey(key) }) else null,
        ) { KeypadKeyLabel(state, k.red) }
        return
    }
    // The other letters rest in T9 mode.
    val resting = t9 && k.action is SAction.Letter

    when (val action = k.action) {
        is SAction.Phone -> {
            val holds = action.key in listOf(PhoneKey.SOFT_RIGHT, PhoneKey.K1, PhoneKey.STAR, PhoneKey.HASH)
            RetroKey(
                state, action.key, light, dark, shape, modifier,
                onLongClick = if (holds) ({ state.onLongKey(action.key) }) else null,
            ) { SidekickLabel(k, if (k.blue) KeypadRed else skin.KeyText) }
        }
        else -> {
            val pending = remember { PendingPress() }
            var pressed by remember { mutableStateOf(false) }
            PlasticFace(
                light = light,
                dark = dark,
                shape = shape,
                pressed = pressed,
                modifier = if (resting) modifier.alpha(0.35f) else modifier.keyInput(
                    onPress = {
                        state.feedback(PhoneKey.UP)
                        pending.snapshot = null
                        if (action is SAction.Letter && state.lettersTypeOnPress) {
                            // Type now; taken back if the touch turns into a swipe.
                            pending.snapshot = state.snapshot()
                            state.onLetter(action.c)
                        }
                    },
                    onClick = {
                        if (pending.snapshot == null) {
                            when (action) {
                                is SAction.Letter -> state.onLetter(action.c)
                                is SAction.Symbol -> state.onSymbol(action.c)
                                SAction.ModeSwitch -> state.toggleKeyboardMode()
                                SAction.Rest, is SAction.Phone -> Unit
                            }
                        }
                    },
                    onLongClick = null,
                    onCancel = { pending.snapshot?.let(state::restore) },
                ) { pressed = it },
            ) {
                if (action == SAction.ModeSwitch) {
                    // The @ key shows the mode it switches to.
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        KeyText("@", size = 13.dp, color = skin.KeyText)
                        KeyText(if (t9) "abc" else "T9", size = 7.dp, color = skin.KeyText, bold = false)
                    }
                } else {
                    SidekickLabel(k, skin.KeyText)
                }
            }
        }
    }
}

/** A blue keypad key in T9 mode: the red number big, with its letters (or favourite) underneath. */
@Composable
private fun BoxScope.KeypadKeyLabel(state: LauncherState, c: Char) {
    val sub = when (c) {
        in T9.KEY_LETTERS -> T9.KEY_LETTERS.getValue(c).uppercase()
        else -> state.favoriteLabel(c)?.take(5)?.uppercase() ?: "FAV"
    }
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        KeyText(c.toString(), size = 15.dp, color = KeypadRed)
        KeyText(sub, size = 7.dp, color = Color.White, bold = false)
    }
}

@Composable
private fun BoxScope.SidekickLabel(k: SKey, ink: Color) {
    val skin = Retro
    if (k.sub != null) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            KeyText(k.label, size = if (k.label.length > 1) 10.dp else 15.dp, color = ink)
            KeyText(k.sub, size = 7.dp, color = skin.KeyText, bold = false)
        }
    } else {
        KeyText(
            k.label,
            size = if (k.label.length > 1) 10.dp else 15.dp,
            color = if (k.blue && k.red != null) Color.White else ink,
            modifier = Modifier.align(Alignment.Center),
        )
    }
    if (k.red != null) {
        KeyText(
            k.red.toString(),
            size = 9.dp,
            color = KeypadRed,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 11.dp),
        )
    }
}
