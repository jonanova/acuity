package com.upmixtrainer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.Calibration
import com.upmixtrainer.training.CalibrationStage
import com.upmixtrainer.training.CalibrationState
import com.upmixtrainer.training.Ear

/**
 * The hearing calibration, one step at a time.
 *
 * It has the screen to itself, because it takes over the sound: anything else
 * that could be pressed meanwhile would only confuse what is being heard. The
 * buttons stay in view, what is above them scrolls.
 */
@Composable
fun CalibrationScreen(state: CalibrationState, model: TrainingViewModel) {
    BackHandler(onBack = model::cancelCalibration)

    val settingLevel = state.stage == CalibrationStage.SET_LEVEL
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                Calibration.HEADING.text.uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                color = AcuityColours.Accent,
            )
            Text(state.prompt.text, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
            if (settingLevel) {
                // The app for the computer has a slider here. A phone has these.
                Text(
                    tr("Use the volume buttons on the side of your phone.", "Nimm dafür die Lautstärketasten an der Seite deines Handys."),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    EarIndicator(state.ear)
                    Text(state.frequency.text, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = AcuityColours.Accent)
                }
            }
            Text(state.explanation.text, fontSize = 13.sp, lineHeight = 19.sp, color = AcuityColours.Muted)
        }

        if (settingLevel) {
            Button(onClick = model::confirmCalibrationLevel, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(Calibration.LEVEL_IS_SET.text, textAlign = TextAlign.Center)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val button = Modifier.weight(1f).heightIn(min = 56.dp)
                Button(onClick = { model.answerCalibration(true) }, modifier = button) { Text(Calibration.HEARD.text, textAlign = TextAlign.Center) }
                OutlinedButton(onClick = { model.answerCalibration(false) }, modifier = button) {
                    Text(Calibration.NOT_HEARD.text, textAlign = TextAlign.Center)
                }
            }
        }
        TextButton(onClick = model::cancelCalibration, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(Calibration.CANCEL.text, fontSize = 13.sp)
        }
    }
}

/** Shows which side plays, so headphones worn the wrong way round are noticed. */
@Composable
private fun EarIndicator(ear: Ear) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((side, plays) in listOf("L" to ear.left, "R" to ear.right)) {
            Box(
                Modifier
                    .sizeIn(minWidth = 36.dp, minHeight = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (plays) AcuityColours.Accent else AcuityColours.Sunken),
                contentAlignment = Alignment.Center,
            ) {
                Text(side, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (plays) AcuityColours.OnAccent else AcuityColours.Muted)
            }
        }
    }
}
