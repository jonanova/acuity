package com.upmixtrainer.desktop

import androidx.compose.ui.unit.max
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentEnforcement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.desktop.ui.ComparisonControl
import com.upmixtrainer.desktop.ui.CalibrationStage
import com.upmixtrainer.desktop.ui.CountdownBar
import com.upmixtrainer.desktop.ui.DiscriminationControl
import com.upmixtrainer.desktop.ui.FaderBank
import com.upmixtrainer.desktop.ui.AcuityTopBar
import com.upmixtrainer.desktop.ui.Destination
import com.upmixtrainer.desktop.ui.HelpScreen
import com.upmixtrainer.desktop.ui.NavRail
import com.upmixtrainer.desktop.ui.PreferencesDialog
import com.upmixtrainer.desktop.ui.ShellColours
import com.upmixtrainer.desktop.ui.ShellMetrics
import androidx.compose.ui.text.style.TextOverflow
import com.upmixtrainer.desktop.ui.StartScreen
import com.upmixtrainer.desktop.ui.NotchSweep
import com.upmixtrainer.desktop.ui.TrialHistory
import com.upmixtrainer.desktop.ui.DesktopTrainerModel
import com.upmixtrainer.desktop.ui.DesktopUiState
import com.upmixtrainer.desktop.ui.LadderProgress
import com.upmixtrainer.desktop.ui.TransportButton
import com.upmixtrainer.desktop.ui.ResponsePlot
import com.upmixtrainer.desktop.ui.StatisticsScreen
import com.upmixtrainer.desktop.ui.TrainerColours
import com.upmixtrainer.desktop.ui.Verdict
import com.upmixtrainer.desktop.ui.VerdictBanner
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.Words
import com.upmixtrainer.language.tr
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.CategoryStatus
import com.upmixtrainer.training.RotationMode
import com.upmixtrainer.training.TrainingMode
import kotlin.math.ceil

/**
 * What the screen is drawn in.
 *
 * Nobody reads it. A new value makes Compose draw everything below it again,
 * even the parts it would skip because nothing they were given has changed.
 */
private val LocalLanguage = staticCompositionLocalOf { Language.ENGLISH }

@Composable
fun TrainerApp(model: DesktopTrainerModel, onPickFolder: () -> Unit, onPickFiles: () -> Unit) {
    val state by model.state.collectAsState()
    CompositionLocalProvider(LocalLanguage provides state.language) {
        TrainerWindow(state, model, onPickFolder, onPickFiles)
    }
}

@Composable
private fun TrainerWindow(
    state: DesktopUiState,
    model: DesktopTrainerModel,
    onPickFolder: () -> Unit,
    onPickFiles: () -> Unit,
) {

    // A Surface rather than a background modifier: Surface is what sets
    // LocalContentColor, so text that does not state a colour inherits
    // onBackground instead of defaulting to black on this dark theme.
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        // Title bar and rail included: the way back from the manual is a click as well.
        Column(Modifier.fillMaxSize().clicksLeaveNoFocus()) {
            AcuityTopBar(
                mode = state.sessionMode,
                onModeChange = model::setSessionMode,
                // Changing what counts halfway through a run would make the
                // result meaningless, so the switch locks during a session.
                modeChangeEnabled = !state.inSession,
                onOpenPreferences = model::openPreferences,
                onOpenManual = { model.openHelp() },
                onGoHome = { model.navigateTo(Destination.TRAIN) },
            )
            Row(Modifier.fillMaxSize()) {
                NavRail(
                    current = state.destination,
                    onSelect = model::navigateTo,
                )
                Box(Modifier.fillMaxSize()) {
                    when (state.destination) {
                        Destination.PROGRESS -> StatisticsScreen(
                            statistics = state.statistics,
                            lastSession = state.lastSession,
                            mixCheckScores = state.mixCheckScores,
                            storeLocation = state.storeLocation,
                            onClearAll = model::clearStatistics,
                            onClearCategory = model::clearCategoryStatistics,
                        )

                        Destination.MANUAL -> HelpScreen(initialSectionId = state.helpSectionId)

                        // Train is the start screen until a session exists,
                        // so there is one place that means "the work".
                        Destination.TRAIN ->
                            if (state.inSession) TrainingScreen(state, model)
                            else StartScreen(state, model)
                    }
                }
            }
        }

        if (state.showPreferences) {
            PreferencesDialog(
                state = state,
                model = model,
                onPickFolder = onPickFolder,
                onPickFiles = onPickFiles,
                onDismiss = model::closePreferences,
            )
        }

        // Last, so it is above everything. Calibration is usually started from
        // Preferences, and drawing it earlier put it behind the modal that
        // opened it: the window was there but invisible until the Preferences
        // scrim happened to be clicked away.
        state.calibration?.let { calibration ->
            CalibrationDialog(
                state = calibration,
                outputTrimDb = state.outputTrimDb,
                onTrimChange = model::setOutputTrimDb,
                onConfirmLevel = model::confirmCalibrationLevel,
                onHeard = { model.answerCalibration(true) },
                onNotHeard = { model.answerCalibration(false) },
                onCancel = model::cancelCalibration,
            )
        }
    }
}

@Composable
private fun TrainingScreen(state: DesktopUiState, model: DesktopTrainerModel) {
    // Same shape as the start screen: the work fills the window and an action
    // bar sits on the bottom edge. End session lands where Start session was,
    // which is where the hand already is.
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(20.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                state.categoryTitle.isEmpty() -> FirstQuestionPending(state, model)

                // Nothing to draw, so no half of the window is kept for it.
                state.curves.isEmpty() -> Compact {
                    QuestionColumn(state, model, Modifier.widthIn(max = 760.dp))
                }

                else -> Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    // Left: the plot, which is where the answer is chosen.
                    Column(
                        Modifier.weight(1.1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatusHeader(state)
                        ResponsePlot(
                            curves = state.curves,
                            selectedIndex = state.selectedIndex,
                            correctIndex = state.correctIndex,
                            revealAnswer = state.revealAnswer,
                            onSelect = model::select,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    QuestionColumn(state, model, Modifier.weight(1f))
                }
            }
        }
        TrainingActionBar(state, model)
    }
}

/** Stands in for the question until there is a first one: it is loading, or it could not be loaded. */
@Composable
private fun FirstQuestionPending(state: DesktopUiState, model: DesktopTrainerModel) {
    Column(
        Modifier.widthIn(max = 760.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.busy) {
            Text(
                tr("Loading the first question\u2026", "Die erste Frage wird geladen\u2026"),
                color = TrainerColours.Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            ProblemMessage(state)
            CommitButton(state, model)
        }
    }
}

/**
 * Takes out height that only looks like space.
 *
 * Material gives every control room for a finger. With everything in one column
 * that pushed the status out of the window as soon as a verdict arrived.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Compact(content: @Composable () -> Unit) = CompositionLocalProvider(
    LocalMinimumInteractiveComponentEnforcement provides false,
    content = content,
)

/** Instruction, answers, comparison and commit. Without a plot beside it, the status comes first. */
@Composable
private fun QuestionColumn(
    state: DesktopUiState,
    model: DesktopTrainerModel,
    modifier: Modifier = Modifier,
) {
    val alone = state.curves.isEmpty()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The upper part scrolls, the controls below it do not. A verdict
        // banner carrying a long hint can easily be taller than the space
        // left for it, and an unscrolled column has nowhere to put the
        // overflow: the commit button ended up drawn on top of the output
        // slider. Letting the explanation scroll keeps the controls where
        // the hand expects them however much text arrives.
        //
        // With the status on top a low window cannot show all of it, and then
        // it is the end that has to be seen: the answers, later the verdict.
        // Whoever has scrolled up is taken back there when one of them arrives.
        val scroll = rememberScrollState()
        LaunchedEffect(state.trial, state.revealAnswer) {
            if (alone) scroll.scrollTo(0)
        }
        Column(
            Modifier.weight(1f).verticalScroll(scroll, reverseScrolling = alone),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (alone) StatusHeader(state)

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(14.dp)) {
                    // Side by side: a line of its own for the link is height
                    // that the faders and the verdict need.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            state.categoryTitle.text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = model::openHelpForCurrentCategory,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                            modifier = Modifier.height(24.dp),
                        ) {
                            Text(tr("What should I listen for?", "Worauf soll ich achten?"), fontSize = 11.sp)
                        }
                    }
                    Text(
                        state.instruction.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = TrainerColours.Muted,
                    )
                }
            }

            ProblemMessage(state)

            if (state.timeLimitSeconds != null && !state.revealAnswer) {
                CountdownBar(
                    secondsRemaining = state.secondsRemaining,
                    limitSeconds = state.timeLimitSeconds,
                )
                Text(
                    tr(
                        "The clock starts when you first listen to \"${state.processedLabel.en}\".",
                        "Die Zeit läuft, sobald du zum ersten Mal „${state.processedLabel.de}“ hörst.",
                    ),
                    fontSize = 10.sp,
                    color = TrainerColours.Muted,
                )
            }

            if (state.faderNames.isNotEmpty()) {
                FaderBank(
                    names = state.faderNames,
                    positions = state.faderPositions,
                    enabled = !state.revealAnswer && !state.busy,
                    deviationsDb = state.faderDeviationsDb,
                    referencePositions = state.faderReferencePositions,
                    anchorChannel = state.anchorChannel,
                    anchorName = state.anchorName,
                    toleranceDb = state.matchTolerance,
                    extraSpacing = faderSpacing(
                        with(LocalDensity.current) { scroll.viewportSize.toDp() },
                        state.faderNames.size,
                    ),
                    onFaderChange = model::setFader,
                )
            } else if (state.isMatch) {
                NotchSweep(
                    valueHz = state.matchValueHz,
                    range = state.matchRange,
                    enabled = !state.revealAnswer && !state.busy,
                    targetHz = state.matchTargetHz,
                    correct = (state.verdict == Verdict.CORRECT).takeIf { state.revealAnswer },
                    onValueChange = model::setMatchValue,
                )
            } else {
                // Beside a plot: what the instruction and a long verdict leave.
                val room = with(LocalDensity.current) { scroll.viewportSize.toDp() } - 285.dp
                AnswerGrid(state, model, room)
            }

            if (state.timedOut) {
                Text(
                    tr(
                        "Time is up. On stage this has to be quick, so your notch counts where it was.",
                        "Die Zeit ist um. Auf der Bühne muss das schnell gehen, darum zählt deine Kerbe dort, wo sie war.",
                    ),
                    fontSize = 11.sp,
                    color = TrainerColours.Wrong,
                )
            }

            VerdictBanner(
                verdict = state.verdict,
                feedback = state.feedback,
                hint = state.hint,
                levelChangeMessage = state.levelChangeMessage,
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            TransportButton(
                isPaused = state.isPaused,
                enabled = state.inSession && !state.busy,
                onToggle = model::togglePause,
            )
            if (state.isDiscrimination) {
                DiscriminationControl(
                    modifier = Modifier.weight(1f),
                    activeSlot = model.activeSlot(),
                    isPaused = state.isPaused,
                    enabled = !state.busy,
                    onSelectSlot = model::selectPresentation,
                )
            } else {
                ComparisonControl(
                    modifier = Modifier.weight(1f),
                    referenceLabel = state.referenceLabel,
                    processedLabel = state.processedLabel,
                    activePath = state.activePath,
                    isPaused = state.isPaused,
                    enabled = !state.busy && state.comparisonAvailable,
                    canSwitch = state.comparisonAvailable,
                    onSelect = model::switchTo,
                    revealAnswer = state.revealAnswer,
                    correctAnswerLabel = state.correctAnswerLabel,
                    chosenAnswerLabel = state.chosenAnswerLabel,
                    audition = state.audition,
                    onAuditionCorrect = model::auditionCorrect,
                    onAuditionChosen = model::auditionChosen,
                )
            }
        }

        CommitButton(state, model)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(tr("Volume ${state.outputTrimDb.toInt()} dB", "Lautstärke ${state.outputTrimDb.toInt()} dB"), fontSize = 11.sp, color = TrainerColours.Muted)
            Slider(
                value = state.outputTrimDb.toFloat(),
                onValueChange = { model.setOutputTrimDb(it.toDouble()) },
                valueRange = -40f..6f,
                modifier = Modifier.width(200.dp),
            )
        }
    }
}

/**
 * What to add between the faders in a scrolling part of this [height]: 40 dp
 * from one to the next, or less where the verdict would not fit below them.
 *
 * The verdict has its room from the start, or the faders would move under the
 * listener's eyes at the moment they show how far off they are.
 */
private fun faderSpacing(height: Dp, faders: Int): Dp {
    val besideFaders = 352.dp // Status, instruction and verdict, with a line for a new level.
    val spare = height - besideFaders - 22.dp * faders
    return (spare / (faders - 1)).coerceIn(0.dp, 18.dp)
}

/** Answers the question, goes to the next one, or tries again after [ProblemMessage]. */
@Composable
private fun CommitButton(state: DesktopUiState, model: DesktopTrainerModel) {
    Button(
        onClick = model::confirmOrContinue,
        enabled = state.canContinue || state.isMatch || state.selectedIndex != null,
        modifier = Modifier.fillMaxWidth().height(50.dp),
    ) {
        Text(
            when {
                state.loadFailed -> tr("Try again", "Noch einmal versuchen")
                state.revealAnswer -> tr("Next question", "Nächste Frage")
                state.faderNames.isNotEmpty() -> tr("My mix is ready", "Mein Mix ist fertig")
                state.isMatch -> tr("This is the frequency", "Das ist die Frequenz")
                else -> tr("Confirm answer", "Antwort bestätigen")
            },
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ProblemMessage(state: DesktopUiState) {
    state.message?.let {
        Text(it.text, color = TrainerColours.Wrong, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * The training action bar.
 *
 * Mirrors the start screen: keyboard hints and what is playing on the left,
 * and End session in the bottom-right corner where Start session was. Ending a
 * run keeps everything answered so far.
 */
@Composable
private fun TrainingActionBar(state: DesktopUiState, model: DesktopTrainerModel) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(ShellColours.Divider))
    Row(
        Modifier
            .fillMaxWidth()
            .height(ShellMetrics.ActionBarHeight)
            .background(ShellColours.Chrome)
            .padding(horizontal = 26.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // All that End session leaves.
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            // As wide as the text, but a long name must not push the buttons out. The
            // lines of 24 sp that Material sets would be too high for the bar.
            Column(Modifier.weight(1f, fill = false)) {
                Text(
                    state.keyHints,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = TrainerColours.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    tr("Now playing: ", "Es läuft: ") + state.nowPlaying.text + "   -   " + state.outputDescription.text,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    color = ShellColours.Dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(18.dp))

            // Swapping unsuitable material is a repair, not a shortcut: the
            // question and its answer are untouched, so this cannot be used to
            // hunt for an easier one.
            Row(
                Modifier
                    .height(ShellMetrics.ControlHeight)
                    .clip(RoundedCornerShape(7.dp))
                    .border(1.dp, ShellColours.Outline, RoundedCornerShape(7.dp))
                    .clickable(enabled = state.canChangeTake) {
                        model.useDifferentTake()
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    tr("Different track", "Anderes Lied") + if (state.takeChanges > 0) " (${state.takeChanges})" else "",
                    fontSize = 11.5.sp,
                    color = if (state.canChangeTake) ShellColours.Body else Color(0xFF4A535F),
                )
            }
        }
        Spacer(Modifier.width(18.dp))
        Row(
            Modifier
                .height(ShellMetrics.ControlHeight)
                .clip(RoundedCornerShape(8.dp))
                .background(ShellColours.Stop)
                .clickable(onClick = model::endSession)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // A square against the start button's triangle: the transport
            // convention, so the shape says stop before the word is read.
            Box(
                Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ShellColours.OnStop),
            )
            Text(
                tr("End session", "Training beenden"),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = ShellColours.OnStop,
            )
        }
    }
}

/** Level, trial, score and ladder progress, always visible. */
@Composable
private fun StatusHeader(state: DesktopUiState) {
    @Composable
    fun Figure(name: String, figure: String) = Column {
        Text(name, fontSize = 9.sp, color = TrainerColours.Muted)
        Text(figure, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }

    @Composable
    fun Count(text: String, colour: Color) = Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(colour))
        Text("  $text", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Figure(tr("LEVEL", "STUFE"), "${state.level}")
                    Figure(tr("QUESTION", "FRAGE"), "${state.trial} / ${state.totalTrials}")
                    Figure(tr("SCORE", "ERGEBNIS"), Words.percent(state.scorePercent / 100.0).text)
                    Column {
                        Text(tr("THIS SESSION", "DIESES TRAINING"), fontSize = 9.sp, color = TrainerColours.Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Count(tr("${state.correctCount} correct", "${state.correctCount} richtig"), TrainerColours.Correct)
                            Count(tr("${state.wrongCount} wrong", "${state.wrongCount} falsch"), TrainerColours.Wrong)
                        }
                    }
                }
                // The whole width, so that it stays on one line. An answer can change
                // the level, and a second line would move all that is below.
                Text(state.levelName.text, fontSize = 10.sp, color = TrainerColours.Muted)
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                LadderProgress(
                    correctStreak = state.correctStreak,
                    correctToAdvance = state.correctToAdvance,
                    atTopLevel = state.atTopLevel,
                )
                TrialHistory(state.trialOutcomes, Modifier.weight(1f))
            }
        }
    }
}

/**
 * The answer chips.
 *
 * After confirming, the correct chip is always marked green and, if the
 * listener was wrong, their chip is marked red. Both carry a word as well as a
 * colour so the outcome does not depend on colour vision.
 */
@Composable
private fun AnswerGrid(state: DesktopUiState, model: DesktopTrainerModel, room: Dp) {
    // Beside a plot there can be two dozen answers, which scroll in a fixed place.
    // Without one there are few: they share the whole width, three to a row at
    // most, and take the height they need.
    val alone = state.curves.isEmpty()
    val count = state.optionLabels.size
    val rows = ceil(count / 3f).toInt()
    val all = (rows * 60 - 8).dp
    val height = when {
        alone -> all
        // Two rows are enough to show the right answer. The explanation needs the rest.
        state.revealAnswer -> all.coerceIn(112.dp, max(112.dp, room - 70.dp))
        else -> room.coerceIn(160.dp, max(160.dp, all))
    }
    val grid = rememberLazyGridState()
    LaunchedEffect(state.trial, state.correctIndex) {
        grid.scrollToItem(state.correctIndex?.takeIf { state.revealAnswer } ?: 0)
    }
    LazyVerticalGrid(
        state = grid,
        columns = if (alone) {
            GridCells.Fixed(ceil(count / rows.toFloat()).toInt())
        } else {
            GridCells.Adaptive(minSize = 165.dp)
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().height(height),
    ) {
        items(count) { index ->
            val isCorrect = state.revealAnswer && index == state.correctIndex
            val isWrongChoice = state.revealAnswer &&
                index == state.selectedIndex &&
                index != state.correctIndex

            val accent = when {
                isCorrect -> TrainerColours.Correct
                isWrongChoice -> TrainerColours.Wrong
                index == state.selectedIndex -> TrainerColours.Accent
                else -> null
            }

            Button(
                onClick = { model.select(index) },
                enabled = !state.revealAnswer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(52.dp)
                    .then(
                        if (accent != null) {
                            Modifier.border(2.dp, accent, RoundedCornerShape(10.dp))
                        } else {
                            Modifier
                        }
                    ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent?.copy(alpha = 0.2f)
                        ?: MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = accent ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledContainerColor = accent?.copy(alpha = 0.2f)
                        ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    disabledContentColor = accent ?: TrainerColours.Muted,
                ),
            ) {
                state.optionBadges.getOrNull(index)?.takeIf { it.isNotEmpty() }?.let { badge ->
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) { Text(badge, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
                Column(Modifier.padding(start = 8.dp)) {
                    Text(state.optionLabels[index].text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    if (isCorrect) {
                        Text(tr("CORRECT ANSWER", "RICHTIGE ANTWORT"), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    } else if (isWrongChoice) {
                        Text(tr("YOUR ANSWER", "DEINE ANTWORT"), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Headphone calibration wizard.
 *
 * Modal because it takes over the audio path: leaving the rest of the app
 * usable while a test tone plays would only invite confusion about what is
 * being heard.
 */
@Composable
private fun CalibrationDialog(
    state: com.upmixtrainer.desktop.ui.CalibrationState,
    outputTrimDb: Double,
    onTrimChange: (Double) -> Unit,
    onConfirmLevel: () -> Unit,
    onHeard: () -> Unit,
    onNotHeard: () -> Unit,
    onCancel: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color(0xCC0B0E11)),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.width(470.dp),
        ) {
            Column(
                Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    tr("CALIBRATION", "KALIBRIERUNG"),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = TrainerColours.Accent,
                )
                Text(
                    state.prompt.text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )

                if (state.stage == CalibrationStage.SET_LEVEL) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(tr("Volume", "Lautstärke"), fontSize = 12.sp, modifier = Modifier.width(66.dp))
                        Slider(
                            value = outputTrimDb.toFloat(),
                            onValueChange = { onTrimChange(it.toDouble()) },
                            valueRange = -40f..6f,
                            modifier = Modifier.width(250.dp),
                        )
                        Text(
                            "${outputTrimDb.toInt()} dB",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TrainerColours.Accent,
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        EarIndicator(state.ear)
                        Text(
                            "${state.frequencyHz.toInt()} Hz",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = TrainerColours.Accent,
                        )
                    }
                }

                Text(state.explanation.text, fontSize = 11.sp, color = TrainerColours.Muted)

                if (state.stage == CalibrationStage.SET_LEVEL) {
                    Button(
                        onClick = onConfirmLevel,
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) { Text(tr("This is comfortable", "So ist es angenehm")) }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onHeard,
                            modifier = Modifier.weight(1f).height(44.dp),
                        ) { Text(tr("I can hear it", "Ich höre ihn")) }
                        OutlinedButton(
                            onClick = onNotHeard,
                            modifier = Modifier.weight(1f).height(44.dp),
                        ) { Text(tr("I hear nothing", "Ich höre nichts")) }
                    }
                }

                TextButton(onClick = onCancel) { Text(tr("Cancel", "Abbrechen"), fontSize = 11.sp) }
            }
        }
    }
}

/** Shows which ear is being driven, so a wrongly-worn headphone is obvious. */
@Composable
private fun EarIndicator(ear: com.upmixtrainer.training.Ear) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (side in listOf("L", "R")) {
            val active = when (ear) {
                com.upmixtrainer.training.Ear.LEFT -> side == "L"
                com.upmixtrainer.training.Ear.RIGHT -> side == "R"
                com.upmixtrainer.training.Ear.BOTH -> true
            }
            Box(
                Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (active) TrainerColours.Accent
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    side,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (active) Color(0xFF10151A) else TrainerColours.Muted,
                )
            }
        }
    }
}
















