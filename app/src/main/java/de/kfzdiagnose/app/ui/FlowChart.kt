package de.kfzdiagnose.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kfzdiagnose.app.FlowVisit
import de.kfzdiagnose.core.procedure.QuestionNode
import de.kfzdiagnose.core.procedure.ResultNode
import de.kfzdiagnose.core.procedure.StepNode
import de.kfzdiagnose.core.procedure.TestFlow
import de.kfzdiagnose.core.procedure.TestStep

private const val START_H = 44
private const val BOX_H = 58
private const val DIAMOND_H = 64
private const val RESULT_H = 54
private const val GAP = 14

private fun rowHeight(n: Any): Int = when (n) {
    is StepNode -> BOX_H + GAP + if (n.targets.isEmpty()) 0 else maxOf(DIAMOND_H, n.targets.size * (RESULT_H + 6)) + GAP
    is QuestionNode -> BOX_H + GAP + DIAMOND_H + GAP
    else -> 0
}

/**
 * Prüfablaufplan als Grafik: Start, Prüfschritte, Entscheidungen "i. O.?" mit Abzweigen zur
 * Diagnose rechts, Ende. Der bereits gegangene Weg und der aktuelle Schritt sind hervorgehoben.
 */
@Composable
fun FlowChart(
    flow: TestFlow,
    steps: Map<String, TestStep>,
    visits: List<FlowVisit>,
    currentId: String,
    modifier: Modifier = Modifier,
) {
    val tm = rememberTextMeasurer()
    val dc = LocalDrawColors.current
    val primary = MaterialTheme.colorScheme.primary
    val totalDp = START_H + GAP + flow.main.sumOf { rowHeight(it) } + START_H + 8
    Canvas(modifier.fillMaxWidth().height(totalDp.dp)) {
        val colX = size.width * 0.30f
        val boxW = size.width * 0.40f
        val resX = size.width * 0.62f
        val resW = size.width * 0.36f
        val visited = visits.associateBy { it.nodeId }
        val taken = visits.map { it.nodeId to it.outcome }.toSet()
        var y = 0f
        fun dpx(v: Int) = v.dp.toPx()

        fun nodeColor(id: String): Color = visited[id]?.rating?.let { AppColors.of(it) }
            ?: if (visited.containsKey(id)) AppColors.Ok else dc.boxStroke

        // Start
        drawTerminal(tm, "Start", Offset(colX, y + dpx(START_H) / 2), dc, if (visits.isNotEmpty() || currentId == flow.first.id) primary else dc.boxStroke)
        y += dpx(START_H)
        flow.main.forEach { node ->
            arrow(Offset(colX, y), Offset(colX, y + dpx(GAP)), if (visited.containsKey(node.id) || node.id == currentId) primary else dc.boxStroke)
            y += dpx(GAP)
            val title = when (node) {
                is StepNode -> steps[node.stepId]?.title ?: node.stepId
                is QuestionNode -> node.question
                else -> ""
            }
            val current = node.id == currentId
            val boxTl = Offset(colX - boxW / 2, y)
            val boxSize = Size(boxW, dpx(BOX_H))
            drawRoundRect(dc.boxFill, boxTl, boxSize, CornerRadius(dpx(6)))
            drawRoundRect(if (current) primary else nodeColor(node.id), boxTl, boxSize, CornerRadius(dpx(6)),
                style = Stroke(if (current) dpx(3) else dpx(1) * 1.5f))
            drawWrapped(tm, title, Offset(colX, y + dpx(BOX_H) / 2), boxW - dpx(12), dc.boxText, 12, bold = current)
            y += dpx(BOX_H)

            val branches: List<Pair<String, String>> = when (node) {
                is StepNode -> node.targets
                is QuestionNode -> listOf("nein" to node.onNo)
                else -> emptyList()
            }
            if (branches.isNotEmpty()) {
                arrow(Offset(colX, y), Offset(colX, y + dpx(GAP)), dc.boxStroke)
                y += dpx(GAP)
                val rowH = maxOf(dpx(DIAMOND_H), branches.size * dpx(RESULT_H + 6))
                val dCenter = Offset(colX, y + dpx(DIAMOND_H) / 2)
                drawDiamond(tm, if (node is QuestionNode) "?" else "i. O.?", dCenter, dpx(DIAMOND_H) * 0.85f, dpx(DIAMOND_H), dc)
                branches.forEachIndexed { i, (label, targetId) ->
                    val result = flow.node(targetId) as? ResultNode ?: return@forEachIndexed
                    val ry = y + i * dpx(RESULT_H + 6)
                    val rc = Offset(resX + resW / 2, ry + dpx(RESULT_H) / 2)
                    val went = (node.id to label) in taken || currentId == targetId && visited[node.id]?.outcome == label
                    val col = if (went) AppColors.Fail else dc.boxStroke
                    val startPt = Offset(colX + dpx(DIAMOND_H) * 0.425f, dCenter.y)
                    val path = listOf(startPt, Offset(resX - dpx(16), startPt.y), Offset(resX - dpx(16), rc.y), Offset(resX, rc.y))
                    for (k in 0 until path.size - 1) {
                        if (k == path.size - 2) arrow(path[k], path[k + 1], col)
                        else drawLine(col, path[k], path[k + 1], if (went) dpx(3) else dpx(2))
                    }
                    drawSmall(tm, label, Offset(colX + dpx(DIAMOND_H) * 0.42f + dpx(18), dCenter.y - dpx(10) + i * 0f), col)
                    val rtl = Offset(resX, ry)
                    drawRoundRect(dc.boxFill, rtl, Size(resW, dpx(RESULT_H)), CornerRadius(dpx(14)))
                    drawRoundRect(if (currentId == targetId) AppColors.Fail else dc.boxStroke, rtl, Size(resW, dpx(RESULT_H)),
                        CornerRadius(dpx(14)), style = Stroke(if (currentId == targetId) dpx(3) else dpx(1)))
                    drawWrapped(tm, result.title, rc, resW - dpx(14), dc.boxText, 11, bold = currentId == targetId)
                }
                drawSmall(tm, "ja", Offset(colX + dpx(10), y + rowH + dpx(2)), dc.boxSubText)
                arrow(Offset(colX, dCenter.y + dpx(DIAMOND_H) / 2), Offset(colX, y + rowH + dpx(GAP)), dc.boxStroke)
                y += rowH + dpx(GAP)
            }
        }
        arrow(Offset(colX, y), Offset(colX, y + dpx(GAP)), dc.boxStroke)
        y += dpx(GAP)
        val okCurrent = currentId == flow.okResult.id
        drawTerminal(tm, flow.okResult.title, Offset(colX, y + dpx(START_H) / 2), dc, if (okCurrent) AppColors.Ok else dc.boxStroke, wide = true)
    }
}

private fun DrawScope.arrow(a: Offset, b: Offset, color: Color) {
    drawLine(color, a, b, 2.dp.toPx())
    val s = 6.dp.toPx()
    val dir = (b - a).let { val l = it.getDistance().coerceAtLeast(1f); Offset(it.x / l, it.y / l) }
    val n = Offset(-dir.y, dir.x)
    val p = Path().apply {
        moveTo(b.x, b.y)
        lineTo(b.x - dir.x * s + n.x * s / 2, b.y - dir.y * s + n.y * s / 2)
        lineTo(b.x - dir.x * s - n.x * s / 2, b.y - dir.y * s - n.y * s / 2)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.drawTerminal(tm: TextMeasurer, text: String, c: Offset, dc: DrawColors, stroke: Color, wide: Boolean = false) {
    val w = (if (wide) 220 else 110).dp.toPx(); val h = 34.dp.toPx()
    drawRoundRect(dc.boxFill, Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(h / 2))
    drawRoundRect(stroke, Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(h / 2), style = Stroke(2.dp.toPx()))
    drawWrapped(tm, text, c, w - 16.dp.toPx(), dc.boxText, 12, bold = true)
}

private fun DrawScope.drawDiamond(tm: TextMeasurer, text: String, c: Offset, w: Float, h: Float, dc: DrawColors) {
    val p = Path().apply {
        moveTo(c.x, c.y - h / 2); lineTo(c.x + w / 2, c.y); lineTo(c.x, c.y + h / 2); lineTo(c.x - w / 2, c.y); close()
    }
    drawPath(p, dc.boxFill)
    drawPath(p, dc.boxStroke, style = Stroke(1.5.dp.toPx()))
    drawWrapped(tm, text, c, w * 0.6f, dc.boxText, 11, bold = true)
}

private fun DrawScope.drawWrapped(tm: TextMeasurer, text: String, center: Offset, maxW: Float, color: Color, sizeSp: Int, bold: Boolean = false) {
    val l = tm.measure(
        text,
        TextStyle(color = color, fontSize = sizeSp.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center),
        constraints = Constraints(maxWidth = maxW.toInt().coerceAtLeast(1)),
    )
    drawText(l, topLeft = Offset(center.x - l.size.width / 2f, center.y - l.size.height / 2f))
}

private fun DrawScope.drawSmall(tm: TextMeasurer, text: String, at: Offset, color: Color) {
    val l = tm.measure(text, TextStyle(color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold))
    drawText(l, topLeft = at)
}
