package com.lamario.t9fold.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.unit.dp
import com.lamario.t9fold.LauncherState
import com.lamario.t9fold.PhoneKey
import com.lamario.t9fold.search.T9
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---- Centro: the Treo nav bar ------------------------------------------------------------------

/**
 * The Treo's silver bar under the screen: a tall green call key and red end key at the ends,
 * soft keys (•••) over home (all apps) and back, and the oval 5-way in the middle.
 */
@Composable
internal fun TreoNav(state: LauncherState, mirrored: Boolean, modifier: Modifier) {
    val skin = Retro
    val band = RoundedCornerShape(14.dp)
    val glyph = skin.BodyDark
    Row(
        modifier
            .clip(band)
            .background(Brush.verticalGradient(listOf(skin.NavLight, skin.NavDark)))
            .border(1.dp, Color.Black.copy(alpha = 0.25f), band)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val endKey = @Composable { key: PhoneKey, stripe: Color ->
            RetroKey(state, key, skin.NavLight, skin.NavDark, RoundedCornerShape(10.dp), Modifier.weight(0.65f).fillMaxHeight()) {
                Box(Modifier.width(5.dp).fillMaxHeight(0.45f).clip(RoundedCornerShape(3.dp)).background(stripe))
            }
        }
        val column = @Composable { soft: PhoneKey, lower: PhoneKey, lowerGlyph: @Composable () -> Unit ->
            Column(Modifier.weight(1f).fillMaxHeight()) {
                KeyArea(state, soft, Modifier.fillMaxWidth().weight(1f), onLongClick = backLongClick(state, soft)) {
                    Box(Modifier.align(Alignment.Center)) { DotsRow(glyph) }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(glyph.copy(alpha = 0.35f)))
                KeyArea(state, lower, Modifier.fillMaxWidth().weight(1f), onLongClick = backLongClick(state, lower)) {
                    Box(Modifier.align(Alignment.Center)) { lowerGlyph() }
                }
            }
        }
        val left = @Composable { column(PhoneKey.SOFT_LEFT, PhoneKey.APPS) { HouseGlyph(glyph) } }
        val right = @Composable { column(PhoneKey.SOFT_RIGHT, PhoneKey.SOFT_RIGHT) { BackArrowGlyph(glyph) } }
        if (mirrored) endKey(PhoneKey.END, skin.EndGlyph) else endKey(PhoneKey.CALL, skin.CallGlyph)
        if (mirrored) right() else left()
        FiveWay(state, Modifier.weight(1.5f).fillMaxHeight(0.86f))
        if (mirrored) left() else right()
        if (mirrored) endKey(PhoneKey.CALL, skin.CallGlyph) else endKey(PhoneKey.END, skin.EndGlyph)
    }
}

private fun backLongClick(state: LauncherState, key: PhoneKey): (() -> Unit)? =
    if (key == PhoneKey.SOFT_RIGHT) ({ state.onLongKey(key) }) else null

/** The oval 5-way: press the top or bottom of the ring to scroll, the centre to select. */
@Composable
private fun FiveWay(state: LauncherState, modifier: Modifier) {
    val skin = Retro
    val oval = RoundedCornerShape(50)
    Box(
        modifier
            .shadow(3.dp, oval)
            .clip(oval)
            .background(Brush.verticalGradient(listOf(skin.NavLight, skin.NavDark)))
            .border(2.5.dp, skin.BodyDark.copy(alpha = 0.75f), oval),
    ) {
        Column(Modifier.fillMaxSize()) {
            KeyArea(state, PhoneKey.UP, Modifier.fillMaxWidth().weight(1f)) {}
            KeyArea(state, PhoneKey.DOWN, Modifier.fillMaxWidth().weight(1f)) {}
        }
        RetroKey(
            state, PhoneKey.NAVI, skin.NavLight, skin.NavDark, oval,
            Modifier.align(Alignment.Center).fillMaxWidth(0.64f).fillMaxHeight(0.6f),
            onLongClick = { state.onLongKey(PhoneKey.NAVI) },
        ) {}
    }
}

// ---- Pre: gesture strip and dock --------------------------------------------------------------

/** Under the Pre's screen: ▲, the trackball-like centre button, and ▼, over a glowing light bar. */
@Composable
internal fun PreGestureArea(state: LauncherState, mirrored: Boolean, modifier: Modifier) {
    val skin = Retro
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val glow = Brush.horizontalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                startX = size.width * 0.15f,
                endX = size.width * 0.85f,
            )
            drawRect(glow, Offset(0f, size.height / 2 - 1.dp.toPx()), Size(size.width, 2.dp.toPx()))
        }
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val up = @Composable { ScrollButton(state, PhoneKey.UP) }
            val down = @Composable { ScrollButton(state, PhoneKey.DOWN) }
            if (mirrored) down() else up()
            Spacer(Modifier.width(22.dp))
            Trackball(state, Modifier.fillMaxHeight(0.66f).aspectRatio(1f))
            Spacer(Modifier.width(22.dp))
            if (mirrored) up() else down()
        }
    }
}

@Composable
private fun ScrollButton(state: LauncherState, key: PhoneKey) {
    val skin = Retro
    RetroKey(state, key, skin.KeyLight, skin.KeyDark, RoundedCornerShape(50), Modifier.width(52.dp).height(28.dp)) {
        Arrow(up = key == PhoneKey.UP)
    }
}

/**
 * The Pre's centre button, used like a trackball: tap to open or select, hold for options, and
 * slide up or down on it to move the highlight a row per step.
 */
@Composable
internal fun Trackball(state: LauncherState, modifier: Modifier) {
    val skin = Retro
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .shadow(if (pressed) 1.dp else 5.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(lerp(skin.Accent, Color.White, 0.25f), skin.AccentDark)))
            .border(1.dp, Color.Black.copy(alpha = 0.5f), CircleShape)
            .pointerInput(Unit) {
                val step = TRACKBALL_STEP.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // Keep page swipes and the notification pull-down from taking this touch.
                    GestureLock.held = true
                    pressed = true
                    state.feedback(PhoneKey.NAVI)
                    var total = Offset.Zero
                    var moved = false
                    var steps = 0
                    var longFired = false
                    val longTimeout = viewConfiguration.longPressTimeoutMillis
                    val longPress = scope.launch {
                        delay(longTimeout)
                        if (!moved) {
                            longFired = true
                            state.onLongKey(PhoneKey.NAVI)
                        }
                    }
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            total += change.positionChangeIgnoreConsumed()
                            if (!moved && total.getDistance() > viewConfiguration.touchSlop) {
                                moved = true
                                longPress.cancel()
                            }
                            if (moved) {
                                val target = (total.y / step).toInt()
                                while (steps < target) {
                                    state.scrollRepeat(1)
                                    steps++
                                }
                                while (steps > target) {
                                    state.scrollRepeat(-1)
                                    steps--
                                }
                            }
                            change.consume()
                        }
                    } finally {
                        longPress.cancel()
                        GestureLock.held = false
                        pressed = false
                    }
                    if (!moved && !longFired) state.onKey(PhoneKey.NAVI)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize(0.55f).border(1.5.dp, skin.Chrome.copy(alpha = 0.5f), CircleShape))
    }
}

private val TRACKBALL_STEP = 22.dp

/** Where the Pre's keyboard slides out from under the screen half. */
@Composable
internal fun SliderSeam() {
    val skin = Retro
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(8.dp)
            .background(Brush.verticalGradient(listOf(Color.Black, skin.Chrome.copy(alpha = 0.35f), Color.Black))),
    )
}

/**
 * The Pre's dock along the bottom of the screen: a green phone button, the three favourite keys
 * (1, *, #) as their app icons, and a red hang-up button. Hold a favourite to change it.
 */
@Composable
internal fun PreDock(state: LauncherState) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockButton(state, PhoneKey.CALL, Color(0xFF4CC864)) {
            Handset(hungUp = false, color = Color.White, modifier = Modifier.size(20.dp))
        }
        for (c in listOf('1', '*', '#')) DockFavorite(state, c)
        DockButton(state, PhoneKey.END, Color(0xFFE8473C)) {
            Handset(hungUp = true, color = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun DockButton(state: LauncherState, key: PhoneKey, color: Color, content: @Composable BoxScope.() -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(lerp(color, Color.White, if (pressed) 0f else 0.3f), lerp(color, Color.Black, 0.35f))))
            .border(1.dp, Color.Black.copy(alpha = 0.4f), CircleShape)
            .phoneKeyInput(state, key, null) { pressed = it },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun DockFavorite(state: LauncherState, c: Char) {
    val key = PhoneKey.of(c)
    var pressed by remember { mutableStateOf(false) }
    val icon = state.favoriteIcon(c)
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (pressed) Color.White.copy(alpha = 0.2f) else Color.Transparent)
            .phoneKeyInput(state, key, { state.onLongKey(key) }) { pressed = it },
        contentAlignment = Alignment.Center,
    ) {
        when {
            icon != null -> Image(icon.full, contentDescription = null, modifier = Modifier.fillMaxSize())
            state.favoriteIsFolder(c) -> FolderIcon(Retro.Ink, Modifier.fillMaxSize(0.8f))
            else -> Box(
                Modifier.fillMaxSize(0.8f).border(1.5.dp, Retro.Ink.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { PixelText("+", size = 20.dp, color = Retro.Ink.copy(alpha = 0.5f)) }
        }
    }
}

// ---- Treo keyboard (both Palms) ---------------------------------------------------------------

private sealed interface QAction {
    data class Letter(val c: Char) : QAction
    data class Key(val key: PhoneKey) : QAction
    data class Symbol(val c: Char) : QAction
    data object Alt : QAction
    data object Shift : QAction
    data object Gap : QAction

    /** The blank key: switches the keyboard between QWERTY and T9. */
    data object ModeSwitch : QAction
}

private class QKey(val label: String, val action: QAction, val weight: Float = 1f)

private fun letterKeys(letters: String) = letters.map { QKey(it.uppercase(), QAction.Letter(it)) }

/**
 * The Treo layout. Letters search by the letters themselves; ⌫ clears or goes back (hold for the
 * idle screen); ↵ opens; 0 is all apps; and Alt then a letter types the number or symbol printed
 * on it (1-9 for T9; 1, * and # for favourites). The blank key switches to T9 mode, where the keys
 * with a printed number or symbol are the phone keypad and the other letters rest.
 */
private val TREO_ROWS = listOf(
    letterKeys("qwertyuiop"),
    letterKeys("asdfghjkl") + QKey("⌫", QAction.Key(PhoneKey.SOFT_RIGHT)),
    listOf(QKey("", QAction.ModeSwitch)) + letterKeys("zxcvbnm") +
        QKey(".", QAction.Symbol('.')) + QKey("↵", QAction.Key(PhoneKey.CALL)),
    listOf(
        QKey("", QAction.Gap, 1.25f),
        QKey("⇧", QAction.Shift, 1.5f),
        QKey("0", QAction.Key(PhoneKey.K0)),
        QKey("", QAction.Symbol(' '), 3.5f),
        QKey("Alt", QAction.Alt, 1.5f),
        QKey("", QAction.Gap, 1.25f),
    ),
)

/** The Treo's black keyboard well with its rounded bottom, holding squat, rounded keys. */
@Composable
internal fun TreoKeyboard(state: LauncherState, mirrored: Boolean, modifier: Modifier) {
    val skin = Retro
    val well = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 44.dp, bottomEnd = 44.dp)
    Column(
        modifier
            .clip(well)
            .background(Brush.verticalGradient(listOf(lerp(skin.BodyDark, Color.Black, 0.3f), Color.Black)))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(skin.keyGap),
    ) {
        for (row in TREO_ROWS) {
            Row(
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(skin.keyGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (k in if (mirrored) row.reversed() else row) {
                    // Slightly shorter than the row: squat keys, like the Treo's.
                    val keyModifier = Modifier.weight(k.weight).fillMaxHeight(0.84f)
                    if (k.action == QAction.Gap) Spacer(keyModifier) else TreoKey(state, k, keyModifier)
                }
            }
        }
    }
}

@Composable
private fun TreoKey(state: LauncherState, k: QKey, modifier: Modifier) {
    val skin = Retro
    val shape = RoundedCornerShape(percent = skin.keyCornerPercent)
    val action = k.action
    val printed = (action as? QAction.Letter)?.let { LauncherState.ALT_KEYS[it.c] }
    // Number keys (and 0, and the blank key) are the light ones on the Treo.
    val light = printed?.isDigit() == true || action == QAction.Key(PhoneKey.K0) || action == QAction.ModeSwitch
    val faceLight = if (light) skin.NumKeyLight else skin.KeyLight
    val faceDark = if (light) skin.NumKeyDark else skin.KeyDark
    val ink = if (light) skin.NumKeyText else skin.KeyText
    val t9 = state.prefs.palmT9

    // T9 mode: the keys with a printed number or symbol are the phone keypad.
    if (t9 && printed != null) {
        val key = PhoneKey.of(printed)
        RetroKey(
            state, key, faceLight, faceDark, shape, modifier,
            onLongClick = if (printed == '1' || printed == '*' || printed == '#') ({ state.onLongKey(key) }) else null,
        ) { KeypadLabel(state, printed, ink) }
        return
    }
    // The other letters (and Alt) rest in T9 mode.
    val resting = t9 && (action is QAction.Letter || action == QAction.Alt)

    when (action) {
        // Keys that do launcher things behave exactly like the phone keys they stand for.
        is QAction.Key -> RetroKey(
            state, action.key, faceLight, faceDark, shape, modifier,
            onLongClick = backLongClick(state, action.key),
        ) { TreoLabel(k.label, null, ink) }
        else -> {
            val pending = remember { PendingPress() }
            var pressed by remember { mutableStateOf(false) }
            val armed = action == QAction.Alt && state.altArmed
            PlasticFace(
                light = if (armed) skin.KeySubText else faceLight,
                dark = if (armed) lerp(skin.KeySubText, Color.Black, 0.4f) else faceDark,
                shape = shape,
                pressed = pressed,
                modifier = if (resting) modifier.alpha(0.35f) else modifier.keyInput(
                    onPress = {
                        state.feedback(PhoneKey.UP)
                        pending.snapshot = null
                        if (action is QAction.Letter && state.lettersTypeOnPress) {
                            // Type now; taken back if the touch turns into a swipe.
                            pending.snapshot = state.snapshot()
                            state.onLetter(action.c)
                        }
                    },
                    onClick = {
                        if (pending.snapshot == null) {
                            when (action) {
                                is QAction.Letter -> state.onLetter(action.c)
                                is QAction.Symbol -> state.onSymbol(action.c)
                                QAction.Alt -> state.toggleAlt()
                                QAction.ModeSwitch -> state.toggleKeyboardMode()
                                QAction.Shift, QAction.Gap, is QAction.Key -> Unit
                            }
                        }
                    },
                    onLongClick = null,
                    onCancel = { pending.snapshot?.let(state::restore) },
                ) { pressed = it },
            ) {
                // The blank key shows the mode it switches to.
                val label = if (action == QAction.ModeSwitch) (if (t9) "abc" else "T9") else k.label
                TreoLabel(label, printed, if (armed) Color.White else ink)
            }
        }
    }
}

/** The letter, with the alt number or symbol printed small in the top-left corner. */
@Composable
private fun BoxScope.TreoLabel(label: String, printed: Char?, ink: Color) {
    // Every letter sits in the centre, so the rows line up; the alt character goes in the corner.
    KeyText(
        label,
        size = if (label.length > 1) 11.dp else 15.dp,
        color = ink,
        modifier = Modifier.align(Alignment.Center),
        bold = true,
    )
    if (printed != null) {
        KeyText(
            printed.toString(),
            size = 9.dp,
            color = PrintedRed,
            modifier = Modifier.align(Alignment.TopStart).padding(top = 2.dp, start = 5.dp),
            bold = true,
        )
    }
}

/** A keypad key in T9 mode: the red number big, with its letters (or favourite) underneath. */
@Composable
private fun BoxScope.KeypadLabel(state: LauncherState, c: Char, ink: Color) {
    val sub = when (c) {
        in T9.KEY_LETTERS -> T9.KEY_LETTERS.getValue(c).uppercase()
        else -> state.favoriteLabel(c)?.take(5)?.uppercase() ?: "FAV"
    }
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        KeyText(c.toString(), size = 15.dp, color = PrintedRed)
        KeyText(sub, size = 7.dp, color = ink, bold = false)
    }
}

/** The alt numbers, * and # printed in the corner of their keys. */
private val PrintedRed = Color(0xFFE0332B)

// ---- Glyphs ------------------------------------------------------------------------------------

@Composable
private fun DotsRow(color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) { Box(Modifier.size(4.dp).clip(CircleShape).background(color)) }
    }
}

@Composable
private fun BackArrowGlyph(color: Color) {
    Canvas(Modifier.size(20.dp, 14.dp)) {
        val w = 2.dp.toPx()
        val y = size.height / 2
        drawLine(color, Offset(w, y), Offset(size.width - w, y), w, cap = StrokeCap.Round)
        drawLine(color, Offset(w, y), Offset(size.width * 0.4f, w), w, cap = StrokeCap.Round)
        drawLine(color, Offset(w, y), Offset(size.width * 0.4f, size.height - w), w, cap = StrokeCap.Round)
    }
}
