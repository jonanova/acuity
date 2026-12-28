package com.upmixtrainer.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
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
    geometry: PlotGeometry = PlotGeometry.DEFAULT,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val thinStroke = with(density) { 1.5.dp.toPx() }
    val thickStroke = with(density) { 3.dp.toPx() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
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

        fun colourOf(index: Int) = when {
            revealAnswer && index == correctIndex -> CorrectColour
            revealAnswer && index == selectedIndex -> WrongColour
            index == selectedIndex -> SelectedColour
            else -> CurveColour
        }
        val (chosen, others) = curves.withIndex().partition { colourOf(it.index) != CurveColour }
        for ((index, curve) in others) drawCurve(curve, colourOf(index), thinStroke, geometry)
        for ((index, curve) in chosen) drawCurve(curve, colourOf(index), thickStroke, geometry)

        // Numbers that would run into one another are left out, but never one that matters.
        val badges = mutableListOf<Rect>()
        for ((index, curve) in chosen + others) {
            val badge = textMeasurer.measure(curve.badge.text, TextStyle(color = colourOf(index), fontSize = 12.sp))
            val place = badgePlace(curve, badge, textMeasurer.measure("20", labelStyle).size.height, geometry)
            if (colourOf(index) != CurveColour || badges.none(place::overlaps)) {
                drawText(badge, topLeft = place.topLeft)
                badges += place
            }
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
    // The frequencies stand along the lower edge.
    val floor = size.height - textMeasurer.measure("20", labelStyle).size.height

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
        // Below its line, not across it.
        if (y + 1f + measured.size.height <= floor) drawText(measured, topLeft = Offset(2f, y + 1f))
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

/** Where the number of a curve goes. */
private fun DrawScope.badgePlace(curve: ResponseCurve, badge: TextLayoutResult, frequencies: Int, geometry: PlotGeometry): Rect {
    val y = geometry.yFor(curve.badgeMagnitudeDb, size.height)
    // Outside the curve, so the badge never sits on the line it labels.
    val offsetY = if (curve.badgeMagnitudeDb >= 0) -badge.size.height - 4f else 4f
    return Rect(
        Offset(
            geometry.badgeLeft(curve, badge.size.width, size.width),
            (y + offsetY).coerceIn(0f, size.height - badge.size.height - frequencies),
        ),
        badge.size.toSize(),
    )
}
