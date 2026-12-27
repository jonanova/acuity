package com.upmixtrainer.desktop

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import com.upmixtrainer.desktop.ui.DesktopTrainerModel
import com.upmixtrainer.desktop.ui.DesktopUiState
import com.upmixtrainer.desktop.ui.Destination
import com.upmixtrainer.language.tr
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * The keys of a session, for whatever nothing on the screen has used itself.
 *
 * Switching A/B is done dozens of times per question, so it needs a key as well
 * as a button; reaching for the mouse each time breaks concentration on what is
 * being listened for.
 */
internal fun handleShortcut(event: KeyEvent, model: DesktopTrainerModel): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    if (event.key == Key.P) {
        model.togglePause()
        return true
    }
    // The other keys belong to the question, so they need one to be seen.
    if (!model.state.value.showsQuestion) return false
    when (event.key) {
        Key.Spacebar -> model.toggleComparison()
        Key.Enter, Key.NumPadEnter -> model.confirmOrContinue()
        else -> {
            val digit = DIGIT_KEYS.indexOf(event.key)
            if (digit < 0) return false
            model.select(digit)
        }
    }
    return true
}

/** What the keys above do at this moment, for the line under the question. */
internal val DesktopUiState.keyHints: String
    get() = listOfNotNull(
        tr("Space: switch", "Leertaste: umschalten").takeIf { comparisonAvailable || isDiscrimination },
        tr("P: play or pause", "P: Pause oder weiter"),
        "1-${minOf(optionLabels.size, DIGIT_KEYS.size)}: ${tr("answer", "Antwort")}".takeIf { !isMatch && !revealAnswer && optionLabels.isNotEmpty() },
        if (canContinue) tr("Enter: next question", "Enter: nächste Frage") else tr("Enter: confirm", "Enter: bestätigen"),
    ).joinToString("  -  ")

/** Whether the session is in front, not another page, Preferences or the calibration. */
private val DesktopUiState.showsQuestion: Boolean
    get() = inSession && destination == Destination.TRAIN && !showPreferences && calibration == null

/** 1 to 9 select the first nine answers. */
private val DIGIT_KEYS = listOf(
    Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
    Key.Six, Key.Seven, Key.Eight, Key.Nine,
)

/**
 * Leaves Enter to [handleShortcut] after a mouse click.
 *
 * A clicked control takes the focus, and a focused one takes Enter as another
 * click on itself: the answer was chosen again instead of confirmed. Only the
 * mouse gives the focus back. A control reached with Tab keeps it, and Enter
 * presses that control.
 *
 * Nothing below this may need the focus after a click: a text field would lose
 * it at once. That the focus is given back after it was taken, not before, rests
 * on internals of Compose 1.6.11, so `SessionScreenTest` has to pass on any other
 * version.
 */
@Composable
internal fun Modifier.clicksLeaveNoFocus(): Modifier {
    val focusManager = LocalFocusManager.current
    return pointerInput(focusManager) {
        coroutineScope {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    // The control asks for the focus in a coroutine started by this
                    // same press, which can run as late as after the release. This
                    // one queues up behind it; clearing at once would be too early.
                    if (event.type == PointerEventType.Press) launch { focusManager.clearFocus() }
                }
            }
        }
    }
}
