package com.upmixtrainer.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.dsp.PlotGeometry
import com.upmixtrainer.dsp.ResponseCurve
import kotlin.math.abs

/**
 * The answer plot: candidate responses drawn on a log frequency axis, each
 * labelled with its badge.
 *
 * Picking an answer off the curve rather than out of a list is what makes this
 * kind of trainer work. The listener builds an association between a shape on
 * the screen and a change they can hear, which is the skill the exercise is
 * actually for.
 *
 * All geometry comes from [PlotGeometry] in the DSP module, shared with the
 * desktop harness, so the two front-ends cannot disagree about where a curve
 * sits or which one a tap landed on.
 */
@Composable
fun ResponsePlot(
    curves: List<ResponseCurve>,
    selectedIndex: Int?,
    correctIndex: Int?,
    revealAnswer: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 260.dp,
    geometry: PlotGeometry = PlotGeometry.DEFAULT,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val thinStroke = with(density) { 1.5.dp.toPx() }
    val thickStroke = with(density) { 3.dp.toPx() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(curves, revealAnswer) {
                detectTapGestures { tap ->
                    geometry.curveAt(
                        curves = curves,
                        x = tap.x,
                        y = tap.y,
                        width = size.width.toFloat(),
                        height = size.height.toFloat(),
                    )?.let(onSelect)
                }
            },
    ) {
        drawGrid(geometry, textMeasurer)

        curves.forEachIndexed { index, curve ->
            val colour = when {
                revealAnswer && index == correctIndex -> CorrectColour
                revealAnswer && index == selectedIndex -> WrongColour
                index == selectedIndex -> SelectedColour
                else -> CurveColour
            }
            val emphasised = index == selectedIndex || (revealAnswer && index == correctIndex)
            drawCurve(curve, colour, if (emphasised) thickStroke else thinStroke, geometry)
            drawBadge(curve, colour, textMeasurer, geometry)
        }
    }
}

private val CurveColour = Color(0xFFB0B8C4)
private val SelectedColour = Color(0xFF4FC3F7)
private val CorrectColour = Color(0xFF66BB6A)
private val WrongColour = Color(0xFFEF5350)
private val GridColour = Color(0xFF2E3742)
private val AxisColour = Color(0xFF5A6672)
private val LabelColour = Color(0xFF8A94A0)

private val labelStyle = TextStyle(color = LabelColour, fontSize = 9.sp)

private fun DrawScope.drawGrid(geometry: PlotGeometry, textMeasurer: TextMeasurer) {

    for (frequency in geometry.gridFrequencies) {
        val x = geometry.xFor(frequency, size.width)
        drawLine(GridColour, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        if (frequency in geometry.labelledFrequencies) {
            val measured = textMeasurer.measure(geometry.formatFrequencyLabel(frequency), labelStyle)
            drawText(
                measured,
                topLeft = Offset(
                    (x - measured.size.width / 2f).coerceIn(0f, size.width - measured.size.width),
                    size.height - measured.size.height,
                ),
            )
        }
    }

    for (db in geometry.gridDecibels()) {
        val y = geometry.yFor(db, size.height)
        val isZero = abs(db) < 1e-9
        drawLine(
            if (isZero) AxisColour else GridColour,
            Offset(0f, y),
            Offset(size.width, y),
            strokeWidth = if (isZero) 2f else 1f,
        )
        val measured = textMeasurer.measure(if (isZero) "0 dB" else "${db.toInt()}", labelStyle)
        // Below its line, not across it. The lowest line has the frequencies there.
        if (db > -geometry.rangeDb) drawText(measured, topLeft = Offset(2f, y + 1f))
    }
}

private fun DrawScope.drawCurve(
    curve: ResponseCurve,
    colour: Color,
    strokeWidth: Float,
    geometry: PlotGeometry,
) {
    val path = Path()
    for (i in curve.frequenciesHz.indices) {
        val x = geometry.xFor(curve.frequenciesHz[i], size.width)
        val y = geometry.yFor(curve.magnitudesDb[i], size.height)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, colour, style = Stroke(width = strokeWidth))
}

private fun DrawScope.drawBadge(
    curve: ResponseCurve,
    colour: Color,
    textMeasurer: TextMeasurer,
    geometry: PlotGeometry,
) {
    if (curve.badge.isEmpty()) return
    val x = geometry.xFor(curve.badgeFrequencyHz, size.width)
    val y = geometry.yFor(curve.badgeMagnitudeDb, size.height)
    val measured = textMeasurer.measure(curve.badge.text, TextStyle(color = colour, fontSize = 12.sp))
    val frequencies = textMeasurer.measure("20", labelStyle).size.height
    // No room beyond the tip of a curve that fills the height: beside it, then.
    val atTheEdge = abs(curve.badgeMagnitudeDb) >= geometry.rangeDb - 1
    // Outside the curve, so the badge never sits on the line it labels.
    val offsetY = if (curve.badgeMagnitudeDb >= 0) -measured.size.height - 4f else 4f
    drawText(
        measured,
        topLeft = Offset(
            (if (atTheEdge) x + 8f else x - measured.size.width / 2f).coerceIn(0f, size.width - measured.size.width),
            (y + offsetY).coerceIn(0f, size.height - measured.size.height - frequencies),
        ),
    )
}
