package com.example.android_proj.paint

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/* Іконки інтерфейсу: малюються лініями в сітці 24 × 24, як у tldraw (тонкий контур, круглі кінці). */

enum class Ic { MENU, UNDO, REDO, TRASH, DUPLICATE, DOTS, PLUS, MINUS, CHEVRON_UP, CHECK }

private const val W = 1.7f

@Composable
fun Ico(kind: Ic, tint: Color, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) { grid { drawIc(kind, tint) } }
}

@Composable
fun ToolIcon(item: ToolItem, tint: Color, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) { grid { drawTool(item, tint) } }
}

@Composable
fun FillIcon(fill: Fill, tint: Color, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        grid {
            val c = Offset(12f, 12f)
            when (fill) {
                Fill.NONE -> Unit
                Fill.SEMI -> drawCircle(tint.copy(alpha = 0.18f), 7.5f, c)
                Fill.SOLID -> drawCircle(tint.copy(alpha = 0.55f), 7.5f, c)
                Fill.PATTERN -> clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, 7.5f)) }) {
                    var k = 0f
                    while (k < 30f) { drawLine(tint, Offset(k - 8f, 22f), Offset(k + 4f, 2f), 1.2f); k += 4f }
                }
            }
            drawCircle(tint, 7.5f, c, style = Stroke(W))
        }
    }
}

@Composable
fun DashIcon(dash: Dash, tint: Color, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        grid {
            when (dash) {
                Dash.DRAW -> drawPath(
                    Path().apply { moveTo(3.5f, 13.5f); cubicTo(7f, 8f, 9.5f, 16.5f, 12.5f, 12f); cubicTo(15f, 8.5f, 17.5f, 13f, 20.5f, 10.5f) },
                    tint, style = Stroke(2.2f, cap = StrokeCap.Round),
                )
                Dash.DASHED -> drawLine(tint, Offset(3.5f, 12f), Offset(20.5f, 12f), 2f, StrokeCap.Round,
                    PathEffect.dashPathEffect(floatArrayOf(3f, 3.5f)))
                Dash.DOTTED -> for (i in 0..4) drawCircle(tint, 1.2f, Offset(4f + i * 4f, 12f))
                Dash.SOLID -> drawLine(tint, Offset(3.5f, 12f), Offset(20.5f, 12f), 2f, StrokeCap.Round)
            }
        }
    }
}

private inline fun DrawScope.grid(crossinline block: DrawScope.() -> Unit) {
    val k = size.minDimension / 24f
    scale(k, Offset.Zero) { block() }
}

private fun DrawScope.line(c: Color, vararg xy: Float, closed: Boolean = false, width: Float = W) {
    val p = Path()
    p.moveTo(xy[0], xy[1])
    var i = 2
    while (i + 1 < xy.size) { p.lineTo(xy[i], xy[i + 1]); i += 2 }
    if (closed) p.close()
    drawPath(p, c, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawIc(kind: Ic, c: Color) {
    when (kind) {
        Ic.MENU -> { line(c, 4.5f, 7f, 19.5f, 7f); line(c, 4.5f, 12f, 19.5f, 12f); line(c, 4.5f, 17f, 19.5f, 17f) }
        Ic.UNDO -> undoArrow(c, mirror = false)
        Ic.REDO -> undoArrow(c, mirror = true)
        Ic.TRASH -> {
            line(c, 4.5f, 7f, 19.5f, 7f)
            line(c, 9.5f, 7f, 9.5f, 4.5f, 14.5f, 4.5f, 14.5f, 7f)
            line(c, 6.5f, 7f, 7.5f, 20f, 16.5f, 20f, 17.5f, 7f)
            line(c, 10.5f, 10.5f, 10.5f, 16.5f); line(c, 13.5f, 10.5f, 13.5f, 16.5f)
        }
        Ic.DUPLICATE -> {
            drawRoundRect(c, Offset(8.5f, 8.5f), Size(11.5f, 11.5f), CornerRadius(2f), style = Stroke(W))
            line(c, 15.5f, 8.5f, 15.5f, 4f, 4f, 4f, 4f, 15.5f, 8.5f, 15.5f)
        }
        Ic.DOTS -> for (x in listOf(6f, 12f, 18f)) drawCircle(c, 1.7f, Offset(x, 12f))
        Ic.PLUS -> { line(c, 12f, 5f, 12f, 19f); line(c, 5f, 12f, 19f, 12f) }
        Ic.MINUS -> line(c, 5f, 12f, 19f, 12f)
        Ic.CHEVRON_UP -> line(c, 7f, 14.5f, 12f, 9.5f, 17f, 14.5f)
        Ic.CHECK -> line(c, 5f, 12.5f, 10f, 17.5f, 19f, 7f)
    }
}

private fun DrawScope.undoArrow(c: Color, mirror: Boolean) {
    fun x(v: Float) = if (mirror) 24f - v else v
    line(c, x(8.5f), 13.5f, x(4f), 9f, x(8.5f), 4.5f)
    val p = Path().apply {
        moveTo(x(4f), 9f); lineTo(x(14.5f), 9f)
        cubicTo(x(17.8f), 9f, x(20f), 11.5f, x(20f), 14.5f)
        cubicTo(x(20f), 17.5f, x(17.8f), 20f, x(14.5f), 20f)
        lineTo(x(10.5f), 20f)
    }
    drawPath(p, c, style = Stroke(W, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawTool(item: ToolItem, c: Color) {
    item.geo?.let { geo ->
        val poly = geoPolygon(geo, 16f, if (geo == Geo.ARROW_RIGHT) 12f else 16f)
            .map { it + Offset(4f, if (geo == Geo.ARROW_RIGHT) 6f else 4f) }
        drawPath(pathOf(poly, true), c, style = Stroke(W, join = StrokeJoin.Round))
        when (geo) {
            Geo.X_BOX -> { line(c, 8f, 8f, 16f, 16f); line(c, 16f, 8f, 8f, 16f) }
            Geo.CHECK_BOX -> line(c, 8f, 12.3f, 10.8f, 15f, 16f, 9f)
            else -> Unit
        }
        return
    }
    when (item) {
        ToolItem.SELECT -> line(c, 6f, 3.5f, 6f, 19f, 10.2f, 15.2f, 13f, 21f, 15.6f, 19.8f, 12.9f, 14.1f, 18.5f, 14f, closed = true)
        ToolItem.HAND -> {
            line(c, 9f, 13f, 9f, 5.2f); line(c, 12f, 12f, 12f, 3.8f); line(c, 15f, 12.5f, 15f, 5f); line(c, 18f, 13f, 18f, 7.5f)
            val p = Path().apply {
                moveTo(9f, 15.5f); lineTo(6.6f, 12.9f)
                cubicTo(5.6f, 11.9f, 4.2f, 13.1f, 5f, 14.3f)
                lineTo(7.6f, 18.3f)
                cubicTo(8.8f, 20.1f, 10.4f, 21f, 12.6f, 21f)
                cubicTo(15.6f, 21f, 18f, 18.6f, 18f, 15.6f)
                lineTo(18f, 12.5f)
            }
            drawPath(p, c, style = Stroke(W, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        ToolItem.DRAW -> {
            line(c, 5f, 19.5f, 5.8f, 15.8f, 16f, 5.6f, 18.4f, 8f, 8.2f, 18.2f, closed = true)
            line(c, 14.2f, 7.4f, 16.6f, 9.8f)
        }
        ToolItem.ERASER -> {
            line(c, 9.5f, 20f, 4.6f, 15.1f, 13.8f, 5.9f, 19.6f, 11.7f, 11.3f, 20f, closed = true)
            line(c, 8.2f, 11.5f, 14f, 17.3f)
            line(c, 11.3f, 20f, 19.5f, 20f)
        }
        ToolItem.ARROW -> { line(c, 5.5f, 18.5f, 18.5f, 5.5f); line(c, 10.5f, 5.5f, 18.5f, 5.5f, 18.5f, 13.5f) }
        ToolItem.TEXT -> {
            line(c, 5.5f, 6.5f, 5.5f, 4.5f, 18.5f, 4.5f, 18.5f, 6.5f)
            line(c, 12f, 4.5f, 12f, 19.5f)
            line(c, 9.5f, 19.5f, 14.5f, 19.5f)
        }
        ToolItem.NOTE -> {
            line(c, 4.5f, 4.5f, 19.5f, 4.5f, 19.5f, 14f, 14f, 19.5f, 4.5f, 19.5f, closed = true)
            line(c, 14f, 19.5f, 14f, 14f, 19.5f, 14f)
        }
        ToolItem.LINE -> {
            line(c, 7.3f, 16.7f, 16.7f, 7.3f)
            drawCircle(c, 2f, Offset(6f, 18f), style = Stroke(W)); drawCircle(c, 2f, Offset(18f, 6f), style = Stroke(W))
        }
        ToolItem.HIGHLIGHT -> {
            line(c, 7f, 13.5f, 14.5f, 6f, 18f, 9.5f, 10.5f, 17f, closed = true)
            line(c, 7f, 13.5f, 5f, 19f, 10.5f, 17f)
            line(c, 13f, 20.5f, 20f, 20.5f)
        }
        ToolItem.LASER -> {
            line(c, 5f, 19f, 13f, 11f, width = 2.4f)
            val o = Offset(16.5f, 7.5f)
            for (i in 0 until 6) {
                val d = Offset(0f, -1f).rotate(i * 1.0472f)
                line(c, o.x + d.x * 2.2f, o.y + d.y * 2.2f, o.x + d.x * 4.2f, o.y + d.y * 4.2f)
            }
        }
        ToolItem.IMAGE -> {
            drawRoundRect(c, Offset(3.5f, 5f), Size(17f, 14f), CornerRadius(2f), style = Stroke(W))
            drawCircle(c, 1.6f, Offset(9f, 9.8f), style = Stroke(W))
            line(c, 3.8f, 17f, 9f, 12.5f, 13f, 16f, 15.5f, 13.8f, 20.2f, 17.5f)
        }
        else -> Unit
    }
}
