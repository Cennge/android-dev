package com.example.android_proj.paint

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.android_proj.R
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/* Малювання документа на Compose Canvas. Ті самі функції малюють і екран, і PNG для експорту. */

// ---------------------------------------------------------------- шрифти і текст

val CaveatFamily = FontFamily(Font(R.font.caveat))
val InterFamily = FontFamily(
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold),
    Font(R.font.inter_700, FontWeight.Bold),
)

fun fontFamily(f: FontKind) = when (f) {
    FontKind.DRAW -> CaveatFamily
    FontKind.SANS -> InterFamily
    FontKind.SERIF -> FontFamily.Serif
    FontKind.MONO -> FontFamily.Monospace
}

/** Рукописний шрифт візуально дрібніший, тому трохи збільшуємо його. */
fun fontSize(style: Style) = style.size.font * if (style.font == FontKind.DRAW) 1.25f else 1f

/** Відступ тексту всередині стікера і фігури. */
const val LABEL_PAD = 16f

private val UnitDensity = Density(1f)

fun textStyle(style: Style, align: TextAlign) = TextStyle(
    fontFamily = fontFamily(style.font),
    fontSize = fontSize(style).sp,
    lineHeight = 1.3.em,
    textAlign = align,
    fontWeight = if (style.font == FontKind.SANS) FontWeight.Medium else FontWeight.Normal,
)

/** Вимірює текст в одиницях полотна (щільність 1, тож 1 sp = 1 одиниця). */
fun measureText(m: TextMeasurer, text: String, style: Style, maxWidth: Float?, align: TextAlign): TextLayoutResult =
    m.measure(
        text = text.ifEmpty { " " },
        style = textStyle(style, align),
        constraints = if (maxWidth != null) Constraints(maxWidth = max(1, maxWidth.toInt())) else Constraints(),
        density = UnitDensity,
    )

// ---------------------------------------------------------------- фігури

class RenderCtx(
    val theme: Theme,
    val measurer: TextMeasurer,
    val images: Map<String, ImageBitmap>,
    val find: (String) -> Shape?,
    val editingId: String?,
    val erasing: Set<String>,
)

fun DrawScope.drawShape(s: Shape, ctx: RenderCtx) {
    val alpha = s.style.opacity * if (s.id in ctx.erasing) 0.25f else 1f
    val layerAlpha = if (s.type == ShapeType.HIGHLIGHT) alpha * (if (ctx.theme.dark) 0.45f else 0.55f) else alpha
    val layer = layerAlpha < 0.999f
    if (layer) {
        // напівпрозорість через шар: інакше місця, де відрізки лінії перекриваються, були б темнішими
        var b = pageBounds(s, ctx.find).inflate(12f)
        if (s.type == ShapeType.ARROW && s.text.isNotEmpty()) b = b.inflate(160f)
        drawContext.canvas.saveLayer(b, Paint().apply { this.alpha = layerAlpha })
    }
    when (s.type) {
        ShapeType.GEO -> drawGeo(s, ctx)
        ShapeType.NOTE -> drawNote(s, ctx)
        ShapeType.TEXT -> drawTextShape(s, ctx)
        ShapeType.DRAW -> drawFreehandShape(s, ctx)
        ShapeType.HIGHLIGHT -> drawHighlight(s, ctx)
        ShapeType.ARROW -> drawArrow(s, ctx)
        ShapeType.LINE -> drawStrokeStyled(s.points, false, s.style, ctx.theme.solid(s.style.color), s.id.hashCode())
        ShapeType.IMAGE -> drawImageShape(s, ctx)
    }
    if (layer) drawContext.canvas.restore()
}

/** Малює вміст у координатах коробки фігури з урахуванням повороту. */
private inline fun DrawScope.inBox(s: Shape, crossinline block: DrawScope.() -> Unit) {
    withTransform({
        translate(s.x, s.y)
        rotate(Math.toDegrees(s.rotation.toDouble()).toFloat(), Offset(s.w / 2f, s.h / 2f))
    }) { block() }
}

private fun DrawScope.drawGeo(s: Shape, ctx: RenderCtx) = inBox(s) {
    val t = ctx.theme
    val color = t.solid(s.style.color)
    val poly = geoPolygon(s.geo, s.w, s.h)
    drawFill(pathOf(poly, true), s.style, t, s.w, s.h)
    drawStrokeStyled(poly, true, s.style, color, s.id.hashCode())
    val seed = s.id.hashCode() + 7
    when (s.geo) {
        Geo.X_BOX -> {
            val i = min(s.w, s.h) * 0.22f
            drawStrokeStyled(listOf(Offset(i, i), Offset(s.w - i, s.h - i)), false, s.style, color, seed)
            drawStrokeStyled(listOf(Offset(s.w - i, i), Offset(i, s.h - i)), false, s.style, color, seed + 1)
        }
        Geo.CHECK_BOX -> drawStrokeStyled(
            listOf(Offset(s.w * 0.24f, s.h * 0.52f), Offset(s.w * 0.43f, s.h * 0.72f), Offset(s.w * 0.77f, s.h * 0.3f)),
            false, s.style, color, seed,
        )
        else -> Unit
    }
    if (s.text.isNotEmpty() && ctx.editingId != s.id) drawLabel(s.text, s.style, ctx, Rect(0f, 0f, s.w, s.h), t.text)
}

private fun DrawScope.drawNote(s: Shape, ctx: RenderCtx) = inBox(s) {
    val t = ctx.theme
    // м'яка тінь стікера
    drawRect(Color.Black.copy(alpha = if (t.dark) 0.35f else 0.06f), Offset(0f, 6f), Size(s.w, s.h))
    drawRect(Color.Black.copy(alpha = if (t.dark) 0.3f else 0.08f), Offset(0f, 2f), Size(s.w, s.h))
    drawRect(t.note(s.style.color), Offset.Zero, Size(s.w, s.h))
    if (s.text.isNotEmpty() && ctx.editingId != s.id) {
        drawLabel(s.text, s.style, ctx, Rect(0f, 0f, s.w, s.h), t.noteText(s.style.color))
    }
}

private fun DrawScope.drawLabel(text: String, style: Style, ctx: RenderCtx, box: Rect, color: Color) {
    val layout = measureText(ctx.measurer, text, style, box.width - 2 * LABEL_PAD, TextAlign.Center)
    val tl = Offset(
        box.left + (box.width - layout.size.width) / 2f,
        box.top + (box.height - layout.size.height) / 2f,
    )
    drawText(layout, color, tl)
}

private fun DrawScope.drawTextShape(s: Shape, ctx: RenderCtx) {
    if (ctx.editingId == s.id) return
    inBox(s) {
        val layout = measureText(ctx.measurer, s.text, s.style, null, TextAlign.Start)
        withTransform({ scale(s.scale, s.scale, Offset.Zero) }) {
            drawText(layout, ctx.theme.solid(s.style.color), Offset.Zero)
        }
    }
}

private fun DrawScope.drawImageShape(s: Shape, ctx: RenderCtx) = inBox(s) {
    val img = s.image?.let { ctx.images[it] }
    if (img != null) {
        drawImage(img, dstSize = IntSize(max(1, s.w.roundToInt()), max(1, s.h.roundToInt())))
    } else {
        drawRect(ctx.theme.hover, Offset.Zero, Size(s.w, s.h))
    }
}

private fun DrawScope.drawFreehandShape(s: Shape, ctx: RenderCtx) = inBox(s) {
    val color = ctx.theme.solid(s.style.color)
    if (s.closed && s.style.fill != Fill.NONE) drawFill(pathOf(s.points, true), s.style, ctx.theme, s.w, s.h)
    if (s.style.dash == Dash.DRAW) {
        freehand(s.points, color, s.style.size.stroke, simulatePressure = true)
    } else {
        drawPath(smoothPath(s.points), color, style = strokeFor(s.style))
    }
}

private fun DrawScope.drawHighlight(s: Shape, ctx: RenderCtx) = inBox(s) {
    val color = ctx.theme.highlight(s.style.color)
    val width = s.style.size.stroke * 6.4f
    if (s.points.size < 2) {
        s.points.firstOrNull()?.let { drawCircle(color, width / 2f, it) }
    } else {
        drawPath(smoothPath(s.points), color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawArrow(s: Shape, ctx: RenderCtx) {
    val t = ctx.theme
    val color = t.solid(s.style.color)
    val g = arrowGeom(s, ctx.find)
    drawStrokeStyled(g.pts, false, s.style, color, s.id.hashCode())

    // наконечник: дві лінії під кутом до дотичної в кінці
    val n = g.pts.size
    val dir = (g.pts[n - 1] - g.pts[max(0, n - 2)]).norm()
    var length = 0f
    for (i in 1 until n) length += distance(g.pts[i - 1], g.pts[i])
    if (dir != Offset.Zero && length > 1f) {
        val head = min(length * 0.4f, 10f + s.style.size.stroke * 2.6f)
        val back = dir * -head
        val a = g.end + back.rotate(0.5f)
        val b = g.end + back.rotate(-0.5f)
        val headStyle = if (s.style.dash == Dash.DRAW) s.style else s.style.copy(dash = Dash.SOLID)
        drawStrokeStyled(listOf(a, g.end, b), false, headStyle, color, s.id.hashCode() + 3)
    }
    if (s.text.isNotEmpty() && ctx.editingId != s.id) {
        val layout = measureText(ctx.measurer, s.text, s.style, 240f, TextAlign.Center)
        val tl = g.label - Offset(layout.size.width / 2f, layout.size.height / 2f)
        drawRoundRect(
            t.canvas, tl - Offset(6f, 2f), Size(layout.size.width + 12f, layout.size.height + 4f),
            androidx.compose.ui.geometry.CornerRadius(8f),
        )
        drawText(layout, t.text, tl)
    }
}

// ---------------------------------------------------------------- заливка і обведення

private fun DrawScope.drawFill(path: Path, style: Style, t: Theme, w: Float, h: Float) {
    when (style.fill) {
        Fill.NONE -> Unit
        Fill.SEMI -> drawPath(path, t.semi(style.color))
        Fill.SOLID -> drawPath(path, t.pastel(style.color))
        Fill.PATTERN -> {
            drawPath(path, t.semi(style.color))
            clipPath(path) {
                val c = t.pattern(style.color)
                var k = -h
                while (k < w) {
                    drawLine(c, Offset(k, h), Offset(k + h, 0f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    k += 9f
                }
            }
        }
    }
}

private fun strokeFor(style: Style): Stroke {
    val sw = style.size.stroke
    val effect = when (style.dash) {
        Dash.DASHED -> PathEffect.dashPathEffect(floatArrayOf(sw * 2.2f, sw * 2.8f))
        Dash.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(0.01f, sw * 2.6f))
        else -> null
    }
    return Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect)
}

/** Обведення ламаної у вибраному стилі лінії. */
private fun DrawScope.drawStrokeStyled(pts: List<Offset>, closed: Boolean, style: Style, color: Color, seed: Int) {
    if (pts.isEmpty()) return
    if (style.dash == Dash.DRAW) sketch(pts, closed, color, style.size.stroke, seed)
    else drawPath(pathOf(pts, closed), color, style = strokeFor(style))
}

fun pathOf(pts: List<Offset>, closed: Boolean) = Path().apply {
    if (pts.isEmpty()) return@apply
    moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
    if (closed) close()
}

/** Плавна крива через точки (квадратичні сегменти між серединами відрізків). */
fun smoothPath(pts: List<Offset>) = Path().apply {
    if (pts.isEmpty()) return@apply
    moveTo(pts[0].x, pts[0].y)
    if (pts.size < 3) { pts.drop(1).forEach { lineTo(it.x, it.y) }; return@apply }
    for (i in 1 until pts.size - 1) {
        val m = (pts[i] + pts[i + 1]) / 2f
        quadraticTo(pts[i].x, pts[i].y, m.x, m.y)
    }
    lineTo(pts.last().x, pts.last().y)
}

/**
 * Стиль «від руки» для фігур: контур трохи «тремтить» (плавний шум зі стабільним seed фігури),
 * а замкнений контур заходить трохи далі за початок, як справжній росчерк.
 */
private fun DrawScope.sketch(input: List<Offset>, closed: Boolean, color: Color, sw: Float, seed: Int) {
    // замкнений контур починаємо з середини першої сторони, а не з гострого кута — тоді перехльост рівний
    val poly = if (closed && input.size in 3..12) {
        val mid = (input[0] + input[1]) / 2f
        listOf(mid) + input.drop(1) + input[0]
    } else input
    val rnd = Random(seed)
    val p1 = rnd.nextFloat() * 6.28f
    val p2 = rnd.nextFloat() * 6.28f
    val amp = 0.9f + sw * 0.3f

    val dense = ArrayList<Offset>()
    val n = poly.size
    val segs = if (closed) n else n - 1
    for (i in 0 until segs) {
        val a = poly[i]; val b = poly[(i + 1) % n]
        val steps = max(1, (distance(a, b) / 6f).toInt())
        for (k in 0 until steps) dense.add(a + (b - a) * (k.toFloat() / steps))
    }
    if (closed) {
        // перехльост: ще кілька точок після замикання
        var acc = 0f
        var i = 0
        dense.add(poly[0])
        while (i + 1 < dense.size && acc < 10f + sw * 2f) {
            acc += distance(dense[i], dense[i + 1]); dense.add(dense[i + 1]); i++
        }
    } else {
        dense.add(poly.last())
    }
    val wobbly = dense.mapIndexed { i, p -> p + Offset(sin(i * 0.17f + p1), cos(i * 0.13f + p2)) * amp }
    freehand(wobbly, color, sw, simulatePressure = false)
}

/**
 * Лінія «від руки» зі змінною товщиною (спрощена ідея perfect-freehand):
 * точки згладжуються, тиск імітується за швидкістю руху, кінці трохи звужуються.
 * Малюємо відрізками з круглими кінцями — так немає артефактів на різких поворотах.
 */
fun DrawScope.freehand(raw: List<Offset>, color: Color, sw: Float, simulatePressure: Boolean) {
    if (raw.isEmpty()) return
    val size = sw * 1.25f + 0.6f
    if (raw.size == 1 || (raw.size == 2 && distance(raw[0], raw[1]) < 0.5f)) {
        drawCircle(color, size * 0.6f, raw[0]); return
    }
    val pts = ArrayList<Offset>(raw.size + 1)
    var prev = raw[0]
    pts.add(prev)
    for (i in 1 until raw.size) { prev = prev + (raw[i] - prev) * 0.6f; pts.add(prev) }
    pts.add(raw.last())

    val n = pts.size
    val cum = FloatArray(n)
    for (i in 1 until n) cum[i] = cum[i - 1] + distance(pts[i - 1], pts[i])
    val total = cum[n - 1]
    val radii = FloatArray(n)
    var pressure = 0.5f
    for (i in 0 until n) {
        var r: Float
        if (simulatePressure) {
            if (i > 0) {
                val d = distance(pts[i], pts[i - 1])
                val sp = min(1f, d / size)
                val rp = min(1f, 1f - sp)
                pressure = min(1f, pressure + (rp - pressure) * (sp * 0.275f))
            }
            r = size * (0.33f + 0.34f * pressure)
            val taper = size * 3f
            val ts = min(1f, cum[i] / taper)
            val te = min(1f, (total - cum[i]) / taper)
            r *= 0.55f + 0.45f * min(ts, te)
        } else {
            r = size * 0.5f * (0.92f + 0.16f * sin(i * 0.31f))
        }
        radii[i] = r
    }
    for (i in 1 until n) {
        drawLine(color, pts[i - 1], pts[i], strokeWidth = radii[i - 1] + radii[i], cap = StrokeCap.Round)
    }
}

// ---------------------------------------------------------------- сітка, виділення, лазер

fun DrawScope.drawGrid(e: EditorState, t: Theme) {
    val z = e.zoom * e.density
    var step = 20f * z
    while (step < 16f) step *= 5f
    val ox = ((e.panX % step) + step) % step
    val oy = ((e.panY % step) + step) % step
    val pts = ArrayList<Offset>()
    var y = oy
    while (y < size.height) {
        var x = ox
        while (x < size.width) { pts.add(Offset(x, y)); x += step }
        y += step
    }
    drawPoints(pts, PointMode.Points, t.grid, strokeWidth = 2.2f * e.density, cap = StrokeCap.Round)
}

/** Рамка виділення, ручки, рамка вибору, підказка прив'язки стрілки і лазер (усе в координатах сторінки). */
fun DrawScope.drawOverlays(e: EditorState, t: Theme) {
    val k = 1f / e.zoom   // 1 dp екрана в одиницях полотна
    val blue = t.selected

    e.bindHint?.let { id ->
        e.shapeById(id)?.let { target ->
            drawPath(pathOf(pageOutline(target, e.find), true), blue, style = Stroke(2f * k))
        }
    }

    val sel = e.selectedShapes
    if (sel.size > 1) {
        for (s in sel) {
            val outline = if (s.isBox && s.type != ShapeType.DRAW && s.type != ShapeType.HIGHLIGHT)
                boxPolygon(s.w, s.h).map { s.toPage(it) } else pageOutline(s, e.find)
            drawPath(pathOf(outline, s.isBox && s.type != ShapeType.DRAW && s.type != ShapeType.HIGHLIGHT), blue,
                style = Stroke(1f * k))
        }
    }

    val showHandles = e.editingId == null && !e.translating && e.item.tool == Tool.SELECT
    val f = e.selectionFrame()
    if (f != null) {
        val corners = listOf(f.point(-1, -1), f.point(1, -1), f.point(1, 1), f.point(-1, 1))
        drawPath(pathOf(corners, true), blue, style = Stroke(1.5f * k))
        if (showHandles) {
            val rh = f.rotateHandle(e.zoom)
            drawLine(blue, f.point(0, -1), rh, strokeWidth = 1.2f * k)
            drawCircle(Color.White, 5.5f * k, rh)
            drawCircle(blue, 5.5f * k, rh, style = Stroke(1.5f * k))
            if (f.resizable) {
                for (h in Handle.entries) {
                    if (!f.showsHandle(h, e.zoom)) continue
                    val c = f.point(h.hx, h.hy)
                    val half = 4.5f * k
                    withTransform({ rotate(Math.toDegrees(f.rotation.toDouble()).toFloat(), c) }) {
                        drawRect(Color.White, c - Offset(half, half), Size(half * 2, half * 2))
                        drawRect(blue, c - Offset(half, half), Size(half * 2, half * 2), style = Stroke(1.5f * k))
                    }
                }
            }
        }
    }

    val single = sel.singleOrNull()
    if (single != null && !single.isBox && showHandles) {
        if (single.type == ShapeType.ARROW) {
            drawPath(pathOf(arrowGeom(single, e.find).pts, false), blue, style = Stroke(1f * k))
        }
        for ((i, p) in e.arrowHandles(single)) {
            val r = (if (i == 2) 4.5f else 6f) * k
            drawCircle(Color.White, r, p)
            drawCircle(blue, r, p, style = Stroke(1.5f * k))
        }
    }

    e.brush?.let { r ->
        drawRect(blue.copy(alpha = 0.08f), r.topLeft, r.size)
        drawRect(blue, r.topLeft, r.size, style = Stroke(1f * k))
    }

    if (e.laser.isNotEmpty()) {
        val now = e.laserNow
        for (i in 1 until e.laser.size) {
            val (a, ta) = e.laser[i - 1]
            val (b, _) = e.laser[i]
            val life = 1f - ((now - ta) / LASER_MS.toFloat()).coerceIn(0f, 1f)
            drawLine(t.laser.copy(alpha = 0.25f * life), a, b, strokeWidth = 10f * k * life + k, cap = StrokeCap.Round)
            drawLine(t.laser.copy(alpha = life), a, b, strokeWidth = 4f * k * life + k, cap = StrokeCap.Round)
        }
        e.laser.lastOrNull()?.let { drawCircle(t.laser, 4f * k, it.first) }
    }
}

// ---------------------------------------------------------------- експорт у PNG

/** Малює всі фігури в картинку (2× для чіткості), з полями 32 одиниці. */
fun renderPng(shapes: List<Shape>, find: (String) -> Shape?, theme: Theme, measurer: TextMeasurer, images: Map<String, ImageBitmap>): ImageBitmap? {
    if (shapes.isEmpty()) return null
    var b = shapes.map { pageBounds(it, find) }.reduce { a, r -> a.union(r) }
    val pad = 32f
    b = b.inflate(pad)
    val scale = min(2f, 4096f / max(b.width, b.height))
    val bmp = ImageBitmap(max(1, ceil(b.width * scale).toInt()), max(1, ceil(b.height * scale).toInt()))
    val ctx = RenderCtx(theme, measurer, images, find, null, emptySet())
    CanvasDrawScope().draw(UnitDensity, LayoutDirection.Ltr, Canvas(bmp), Size(bmp.width.toFloat(), bmp.height.toFloat())) {
        drawRect(theme.canvas)
        withTransform({
            scale(scale, scale, Offset.Zero)
            translate(-b.left, -b.top)
        }) { shapes.forEach { drawShape(it, ctx) } }
    }
    return bmp
}
