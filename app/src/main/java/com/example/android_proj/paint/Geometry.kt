package com.example.android_proj.paint

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/* Геометрія: контури фігур, повороти, пошук фігури під пальцем, стрілки з прив'язкою. */

fun Offset.rotate(angle: Float): Offset {
    if (angle == 0f) return this
    val c = cos(angle); val s = sin(angle)
    return Offset(x * c - y * s, x * s + y * c)
}

fun Offset.len() = hypot(x, y)
fun Offset.norm(): Offset { val l = len(); return if (l < 1e-6f) Offset.Zero else this / l }
fun Offset.perp() = Offset(-y, x)
fun dot(a: Offset, b: Offset) = a.x * b.x + a.y * b.y
fun angleOf(v: Offset) = atan2(v.y, v.x)

fun Shape.center() = Offset(x + w / 2f, y + h / 2f)

/** Точка в координатах коробки фігури (0..w, 0..h) → координати сторінки. */
fun Shape.toPage(p: Offset): Offset = center() + (p - Offset(w / 2f, h / 2f)).rotate(rotation)

/** Точка сторінки → координати коробки фігури. */
fun Shape.toLocal(p: Offset): Offset = (p - center()).rotate(-rotation) + Offset(w / 2f, h / 2f)

fun boxPolygon(w: Float, h: Float) = listOf(Offset(0f, 0f), Offset(w, 0f), Offset(w, h), Offset(0f, h))

/** Контур геометричної фігури у координатах її коробки. */
fun geoPolygon(geo: Geo, w: Float, h: Float): List<Offset> = when (geo) {
    Geo.RECTANGLE, Geo.X_BOX, Geo.CHECK_BOX -> boxPolygon(w, h)
    Geo.ELLIPSE -> List(72) { i ->
        val t = i / 72f * 2f * PI.toFloat()
        Offset(w / 2f + w / 2f * cos(t), h / 2f + h / 2f * sin(t))
    }
    Geo.TRIANGLE -> listOf(Offset(w / 2f, 0f), Offset(w, h), Offset(0f, h))
    Geo.DIAMOND -> listOf(Offset(w / 2f, 0f), Offset(w, h / 2f), Offset(w / 2f, h), Offset(0f, h / 2f))
    Geo.HEXAGON -> listOf(
        Offset(w * 0.25f, 0f), Offset(w * 0.75f, 0f), Offset(w, h / 2f),
        Offset(w * 0.75f, h), Offset(w * 0.25f, h), Offset(0f, h / 2f),
    )
    Geo.STAR -> {
        val raw = List(10) { i ->
            val a = -PI.toFloat() / 2f + i * PI.toFloat() / 5f
            val r = if (i % 2 == 0) 1f else 0.42f
            Offset(r * cos(a), r * sin(a))
        }
        fitTo(raw, w, h)
    }
    Geo.CLOUD -> {
        // «хвиляста» еліпса: |sin(4θ)| дає 8 горбиків, що сходяться в точки, як у хмарки
        List(144) { i ->
            val t = i / 144f * 2f * PI.toFloat()
            val r = 0.8f + 0.2f * abs(sin(4f * t)).pow(0.6f)
            Offset(w / 2f + w / 2f * r * cos(t), h / 2f + h / 2f * r * sin(t))
        }.let { fitTo(it, w, h) }
    }
    Geo.HEART -> {
        val raw = List(96) { i ->
            val t = i / 96f * 2f * PI.toFloat()
            Offset(16f * sin(t).pow(3), -(13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t)))
        }
        fitTo(raw, w, h)
    }
    Geo.ARROW_RIGHT -> listOf(
        Offset(0f, h * 0.28f), Offset(w * 0.58f, h * 0.28f), Offset(w * 0.58f, 0f), Offset(w, h / 2f),
        Offset(w * 0.58f, h), Offset(w * 0.58f, h * 0.72f), Offset(0f, h * 0.72f),
    )
}

/** Розтягує набір точок так, щоб він точно заповнив коробку w × h. */
private fun fitTo(pts: List<Offset>, w: Float, h: Float): List<Offset> {
    val minX = pts.minOf { it.x }; val maxX = pts.maxOf { it.x }
    val minY = pts.minOf { it.y }; val maxY = pts.maxOf { it.y }
    val sx = w / max(maxX - minX, 1e-6f); val sy = h / max(maxY - minY, 1e-6f)
    return pts.map { Offset((it.x - minX) * sx, (it.y - minY) * sy) }
}

fun pointInPolygon(p: Offset, poly: List<Offset>): Boolean {
    var inside = false
    var j = poly.size - 1
    for (i in poly.indices) {
        val a = poly[i]; val b = poly[j]
        if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) inside = !inside
        j = i
    }
    return inside
}

fun distToSegment(p: Offset, a: Offset, b: Offset): Float {
    val ab = b - a
    val l2 = dot(ab, ab)
    if (l2 < 1e-9f) return (p - a).len()
    val t = (dot(p - a, ab) / l2).coerceIn(0f, 1f)
    return (p - (a + ab * t)).len()
}

fun distToPolyline(p: Offset, pts: List<Offset>, closed: Boolean): Float {
    if (pts.isEmpty()) return Float.MAX_VALUE
    if (pts.size == 1) return (p - pts[0]).len()
    var d = Float.MAX_VALUE
    for (i in 1 until pts.size) d = min(d, distToSegment(p, pts[i - 1], pts[i]))
    if (closed) d = min(d, distToSegment(p, pts.last(), pts.first()))
    return d
}

fun boundsOf(pts: List<Offset>): Rect {
    if (pts.isEmpty()) return Rect.Zero
    var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
    for (p in pts) { l = min(l, p.x); t = min(t, p.y); r = max(r, p.x); b = max(b, p.y) }
    return Rect(l, t, r, b)
}

fun Rect.union(o: Rect) = Rect(min(left, o.left), min(top, o.top), max(right, o.right), max(bottom, o.bottom))

fun rectOf(a: Offset, b: Offset) = Rect(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))

// ---------------------------------------------------------------- стрілки

/** Готова до малювання стрілка: ламана кривої, кінці, середина (ручка вигину) і місце для підпису. */
class ArrowGeom(val pts: List<Offset>, val start: Offset, val end: Offset, val mid: Offset, val label: Offset)

private fun quad(a: Offset, c: Offset, b: Offset, t: Float): Offset {
    val u = 1 - t
    return a * (u * u) + c * (2 * u * t) + b * (t * t)
}

/** Крива стрілки: квадратична Безьє через обидва кінці і точку «вигину» посередині. */
fun arrowGeom(s: Shape, find: (String) -> Shape?): ArrowGeom {
    val startTarget = s.startBinding?.let(find)
    val endTarget = s.endBinding?.let(find)
    val a = startTarget?.center() ?: s.points.getOrElse(0) { Offset.Zero }
    val b = endTarget?.center() ?: s.points.getOrElse(1) { a }
    val chord = b - a
    val mid = (a + b) / 2f + chord.norm().perp() * s.bend
    val ctrl = mid * 2f - (a + b) / 2f

    // обрізаємо криву на межі фігури, до якої прив'язана стрілка (+ невеликий відступ)
    val gap = 6f + s.style.size.stroke
    var t0 = 0f
    var t1 = 1f
    if (startTarget != null) t0 = exitParam(a, ctrl, b, startTarget, fromStart = true, find)
    if (endTarget != null) t1 = exitParam(a, ctrl, b, endTarget, fromStart = false, find)
    val total = max(chord.len(), 1f)
    if (startTarget != null) t0 = min(t0 + gap / total, 0.49f)
    if (endTarget != null) t1 = max(t1 - gap / total, 0.51f)
    if (t1 <= t0) { t0 = 0f; t1 = 1f }

    val n = if (abs(s.bend) < 0.5f) 2 else 32
    val pts = List(n + 1) { i -> quad(a, ctrl, b, t0 + (t1 - t0) * i / n) }
    return ArrowGeom(pts, pts.first(), pts.last(), quad(a, ctrl, b, 0.5f), quad(a, ctrl, b, 0.5f))
}

/** Параметр t, де крива виходить за межі фігури (бінарний пошук). */
private fun exitParam(a: Offset, c: Offset, b: Offset, target: Shape, fromStart: Boolean, find: (String) -> Shape?): Float {
    val poly = pageOutline(target, find)
    val inside = { t: Float -> pointInPolygon(quad(a, c, b, t), poly) }
    if (fromStart) {
        if (!inside(0f)) return 0f
        var lo = 0f; var hi = 1f
        repeat(24) { val m = (lo + hi) / 2; if (inside(m)) lo = m else hi = m }
        return hi
    } else {
        if (!inside(1f)) return 1f
        var lo = 0f; var hi = 1f
        repeat(24) { val m = (lo + hi) / 2; if (inside(m)) hi = m else lo = m }
        return lo
    }
}

// ---------------------------------------------------------------- контури, межі, влучання

/** Контур фігури в координатах сторінки (для меж, виділення рамкою і прив'язки стрілок). */
fun pageOutline(s: Shape, find: (String) -> Shape?): List<Offset> = when (s.type) {
    ShapeType.GEO -> geoPolygon(s.geo, s.w, s.h).map { s.toPage(it) }
    ShapeType.NOTE, ShapeType.TEXT, ShapeType.IMAGE -> boxPolygon(s.w, s.h).map { s.toPage(it) }
    ShapeType.DRAW, ShapeType.HIGHLIGHT -> s.points.map { s.toPage(it) }
    ShapeType.ARROW -> arrowGeom(s, find).pts
    ShapeType.LINE -> s.points
}

fun strokeHalf(s: Shape): Float = when (s.type) {
    ShapeType.HIGHLIGHT -> s.style.size.stroke * 3.2f
    ShapeType.TEXT, ShapeType.NOTE, ShapeType.IMAGE -> 0f
    else -> s.style.size.stroke
}

fun pageBounds(s: Shape, find: (String) -> Shape?): Rect {
    val r = boundsOf(pageOutline(s, find))
    return r.inflate(strokeHalf(s))
}

/** Чи влучає точка [p] (координати сторінки) у фігуру з допуском [tol]. */
fun hitTest(s: Shape, p: Offset, tol: Float, find: (String) -> Shape?): Boolean {
    return when (s.type) {
        ShapeType.GEO -> {
            val local = s.toLocal(p)
            val poly = geoPolygon(s.geo, s.w, s.h)
            pointInPolygon(local, poly) || distToPolyline(local, poly, true) < tol + s.style.size.stroke
        }
        ShapeType.NOTE, ShapeType.TEXT, ShapeType.IMAGE -> {
            val l = s.toLocal(p)
            l.x >= -tol && l.y >= -tol && l.x <= s.w + tol && l.y <= s.h + tol
        }
        ShapeType.DRAW, ShapeType.HIGHLIGHT -> {
            val l = s.toLocal(p)
            (s.closed && s.style.fill != Fill.NONE && pointInPolygon(l, s.points)) ||
                distToPolyline(l, s.points, false) < tol + strokeHalf(s)
        }
        ShapeType.ARROW -> {
            val g = arrowGeom(s, find)
            distToPolyline(p, g.pts, false) < tol + s.style.size.stroke ||
                (s.text.isNotEmpty() && (p - g.label).len() < 40f)
        }
        ShapeType.LINE -> distToPolyline(p, s.points, false) < tol + s.style.size.stroke
    }
}

/** Чи зачіпає рамка виділення фігуру (будь-яка точка контуру всередині або рамка всередині фігури). */
fun brushHits(s: Shape, r: Rect, find: (String) -> Shape?): Boolean {
    val outline = pageOutline(s, find)
    if (!boundsOf(outline).inflate(strokeHalf(s)).overlaps(r)) return false
    if (outline.any { r.contains(it) }) return true
    // рамка цілком усередині фігури або перетинає її ребра
    if (s.isBox && s.type != ShapeType.DRAW && s.type != ShapeType.HIGHLIGHT && pointInPolygon(r.center, outline)) return true
    val corners = listOf(r.topLeft, r.topRight, r.bottomRight, r.bottomLeft)
    for (i in 1 until outline.size) {
        for (k in 0 until 4) if (segmentsIntersect(outline[i - 1], outline[i], corners[k], corners[(k + 1) % 4])) return true
    }
    return false
}

private fun segmentsIntersect(p1: Offset, p2: Offset, p3: Offset, p4: Offset): Boolean {
    fun cross(o: Offset, a: Offset, b: Offset) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
    val d1 = cross(p3, p4, p1); val d2 = cross(p3, p4, p2)
    val d3 = cross(p1, p2, p3); val d4 = cross(p1, p2, p4)
    return ((d1 > 0) != (d2 > 0)) && ((d3 > 0) != (d4 > 0))
}

/** Нормалізує точки лінії: зсуває коробку так, щоб мінімальна точка була (0, 0). */
fun normalizeFreehand(s: Shape): Shape {
    if (s.points.isEmpty()) return s
    val page = s.points.map { Offset(it.x + s.x, it.y + s.y) }
    val b = boundsOf(page)
    return s.copy(
        x = b.left, y = b.top, w = max(b.width, 1f), h = max(b.height, 1f), rotation = 0f,
        points = page.map { it - b.topLeft },
    )
}

fun distance(a: Offset, b: Offset) = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y))
