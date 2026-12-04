package com.example.android_proj.paint

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class Tool { SELECT, HAND, DRAW, HIGHLIGHT, ERASER, ARROW, LINE, TEXT, NOTE, GEO, LASER, IMAGE }

/** Кнопки панелі інструментів. Перші 7 видно завжди, решта — у меню «ще» (остання обрана займає 8-й слот). */
enum class ToolItem(val tool: Tool, val geo: Geo?, val title: String) {
    SELECT(Tool.SELECT, null, "Вибір"),
    HAND(Tool.HAND, null, "Рука"),
    DRAW(Tool.DRAW, null, "Олівець"),
    ERASER(Tool.ERASER, null, "Гумка"),
    ARROW(Tool.ARROW, null, "Стрілка"),
    TEXT(Tool.TEXT, null, "Текст"),
    NOTE(Tool.NOTE, null, "Стікер"),
    RECTANGLE(Tool.GEO, Geo.RECTANGLE, "Прямокутник"),
    ELLIPSE(Tool.GEO, Geo.ELLIPSE, "Еліпс"),
    TRIANGLE(Tool.GEO, Geo.TRIANGLE, "Трикутник"),
    DIAMOND(Tool.GEO, Geo.DIAMOND, "Ромб"),
    HEXAGON(Tool.GEO, Geo.HEXAGON, "Шестикутник"),
    STAR(Tool.GEO, Geo.STAR, "Зірка"),
    CLOUD(Tool.GEO, Geo.CLOUD, "Хмара"),
    HEART(Tool.GEO, Geo.HEART, "Серце"),
    ARROW_RIGHT(Tool.GEO, Geo.ARROW_RIGHT, "Стрілка-фігура"),
    X_BOX(Tool.GEO, Geo.X_BOX, "Хрестик"),
    CHECK_BOX(Tool.GEO, Geo.CHECK_BOX, "Галочка"),
    LINE(Tool.LINE, null, "Лінія"),
    HIGHLIGHT(Tool.HIGHLIGHT, null, "Маркер"),
    LASER(Tool.LASER, null, "Лазерна указка"),
    IMAGE(Tool.IMAGE, null, "Зображення");

    companion object {
        val main = listOf(SELECT, HAND, DRAW, ERASER, ARROW, TEXT, NOTE)
        val overflow = entries.drop(7)
    }
}

enum class Handle(val hx: Int, val hy: Int) { TL(-1, -1), T(0, -1), TR(1, -1), R(1, 0), BR(1, 1), B(0, 1), BL(-1, 1), L(-1, 0) }

const val LASER_MS = 700L

/** Рамка виділення: центр, розміри і поворот (для однієї фігури — її власна, для кількох — спільна). */
class Frame(val center: Offset, val w: Float, val h: Float, val rotation: Float, val cornersOnly: Boolean, val resizable: Boolean) {
    fun point(hx: Int, hy: Int) = center + Offset(hx * w / 2f, hy * h / 2f).rotate(rotation)
    fun rotateHandle(zoom: Float) = center + Offset(0f, -h / 2f - 26f / zoom).rotate(rotation)
    fun showsHandle(h: Handle, zoom: Float): Boolean {
        if (h.hx != 0 && h.hy != 0) return true
        if (cornersOnly) return false
        // на дрібних фігурах бічні ручки заважали б кутовим
        return if (h.hx == 0) w * zoom > 56f else this.h * zoom > 56f
    }
}

/**
 * Увесь стан редактора: документ, виділення, інструмент, камера, історія.
 * UI лише передає сюди дотики (вже в координатах сторінки) і малює те, що тут лежить.
 */
class EditorState {
    var shapes by mutableStateOf<List<Shape>>(emptyList()); private set
    var selected by mutableStateOf<Set<String>>(emptySet()); private set
    var item by mutableStateOf(ToolItem.SELECT); private set
    var slotItem by mutableStateOf(ToolItem.RECTANGLE); private set
    var style by mutableStateOf(Style()); private set

    // камера: екран(px) = сторінка × zoom × density + pan
    var panX by mutableFloatStateOf(0f); private set
    var panY by mutableFloatStateOf(0f); private set
    var zoom by mutableFloatStateOf(1f); private set
    var viewW by mutableFloatStateOf(0f); private set
    var viewH by mutableFloatStateOf(0f); private set
    var density = 1f

    var dark by mutableStateOf(false)
    var grid by mutableStateOf(false)

    var editingId by mutableStateOf<String?>(null); private set
    var editValue by mutableStateOf(TextFieldValue("")); private set
    var brush by mutableStateOf<Rect?>(null); private set
    var erasing by mutableStateOf<Set<String>>(emptySet()); private set
    var bindHint by mutableStateOf<String?>(null); private set
    var translating by mutableStateOf(false); private set
    val laser = mutableStateListOf<Pair<Offset, Long>>()
    var laserNow by mutableLongStateOf(0L); private set

    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set
    /** Лічильник змін документа — за ним працює автозбереження. */
    var version by mutableIntStateOf(0); private set
    var needsFit = false

    var measurer: TextMeasurer? = null

    private var index: Map<String, Shape> = emptyMap()
    val find: (String) -> Shape? = { index[it] }
    fun shapeById(id: String) = index[id]
    val selectedShapes: List<Shape> get() = shapes.filter { it.id in selected }

    private fun putShapes(list: List<Shape>) {
        shapes = list
        index = list.associateBy { it.id }
    }

    // ------------------------------------------------------------ історія

    private val undoStack = ArrayList<List<Shape>>()
    private val redoStack = ArrayList<List<Shape>>()

    private fun pushUndo(before: List<Shape>) {
        undoStack.add(before)
        if (undoStack.size > 300) undoStack.removeAt(0)
        redoStack.clear()
        canUndo = true; canRedo = false
        version++
    }

    private fun commit(list: List<Shape>) {
        if (list == shapes) return
        pushUndo(shapes)
        putShapes(list)
    }

    fun undo() {
        stopEditing(); cancel()
        if (undoStack.isEmpty()) return
        redoStack.add(shapes)
        putShapes(undoStack.removeAt(undoStack.lastIndex))
        selected = selected.filter { it in index }.toSet()
        canUndo = undoStack.isNotEmpty(); canRedo = true
        version++
    }

    fun redo() {
        stopEditing(); cancel()
        if (redoStack.isEmpty()) return
        undoStack.add(shapes)
        putShapes(redoStack.removeAt(redoStack.lastIndex))
        selected = selected.filter { it in index }.toSet()
        canUndo = true; canRedo = redoStack.isNotEmpty()
        version++
    }

    // ------------------------------------------------------------ камера

    private val scalePx get() = zoom * density
    fun toPage(s: Offset) = Offset((s.x - panX) / scalePx, (s.y - panY) / scalePx)
    fun toScreen(p: Offset) = Offset(p.x * scalePx + panX, p.y * scalePx + panY)

    fun onViewSize(w: Float, h: Float) { viewW = w; viewH = h }

    fun panBy(d: Offset) { panX += d.x; panY += d.y }

    fun zoomAt(s: Offset, factor: Float) {
        val nz = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val f = nz / zoom
        panX = s.x - (s.x - panX) * f
        panY = s.y - (s.y - panY) * f
        zoom = nz
    }

    private val viewCenter get() = Offset(viewW / 2f, viewH / 2f)

    fun zoomIn() {
        val next = ZOOM_STEPS.firstOrNull { it > zoom + 0.001f } ?: MAX_ZOOM
        zoomAt(viewCenter, next / zoom)
    }

    fun zoomOut() {
        val next = ZOOM_STEPS.lastOrNull { it < zoom - 0.001f } ?: MIN_ZOOM
        zoomAt(viewCenter, next / zoom)
    }

    fun resetZoom() = zoomAt(viewCenter, 1f / zoom)

    /** Зсуває полотно так, щоб фігура була видна над клавіатурою (низ видимої області — [bottomPx]). */
    fun ensureVisible(id: String, bottomPx: Float) {
        val s = index[id] ?: return
        val b = pageBounds(s, find).inflate(12f)
        val top = toScreen(b.topLeft).y
        val bottom = toScreen(b.bottomRight).y
        val minTop = 72f * density
        if (bottom > bottomPx) panY -= min(bottom - bottomPx, max(0f, top - minTop))
        else if (top < minTop) panY += minTop - top
    }

    fun zoomToFit() {
        val b = shapes.map { pageBounds(it, find) }.reduceOrNull { a, r -> a.union(r) } ?: run {
            zoom = 1f; panX = viewW / 2f; panY = viewH / 2f; return
        }
        fitRect(b, 1f)
    }

    fun zoomToSelection() {
        val b = selectedShapes.map { pageBounds(it, find) }.reduceOrNull { a, r -> a.union(r) } ?: return
        fitRect(b, 2f)
    }

    private fun fitRect(b: Rect, maxZoom: Float) {
        if (viewW <= 0f) return
        // місце між верхньою панеллю і панеллю інструментів
        val top = 64f * density; val bottom = 84f * density; val side = 16f * density
        val aw = viewW - 2 * side; val ah = viewH - top - bottom
        val z = min(aw / (max(b.width, 1f) * density), ah / (max(b.height, 1f) * density)).coerceIn(MIN_ZOOM, maxZoom)
        zoom = z
        panX = viewW / 2f - b.center.x * z * density
        panY = top + ah / 2f - b.center.y * z * density
    }

    // ------------------------------------------------------------ інструменти і стиль

    fun selectTool(t: ToolItem) {
        stopEditing(); cancel()
        if (t.tool == Tool.IMAGE) return
        item = t
        if (t in ToolItem.overflow) slotItem = t
        if (t.tool != Tool.SELECT && t.tool != Tool.HAND && t.tool != Tool.LASER) selected = emptySet()
    }

    fun pickSlot(t: ToolItem) { slotItem = t }

    /** Стиль, який показує панель: стиль виділеної фігури або поточний для нових. */
    val shownStyle: Style get() = selectedShapes.firstOrNull()?.style ?: style

    fun applyStyle(f: (Style) -> Style) {
        style = f(style)
        if (selected.isEmpty()) return
        val list = shapes.map { if (it.id in selected) relayout(it.copy(style = f(it.style))) else it }
        if (editingId != null) putShapes(list) else commit(list)
    }

    // ------------------------------------------------------------ виділення і дії

    fun selectAll() {
        stopEditing()
        item = ToolItem.SELECT
        selected = shapes.map { it.id }.toSet()
    }

    fun clearSelection() { selected = emptySet() }

    fun deleteSelected() {
        stopEditing()
        if (selected.isEmpty()) return
        commit(removeShapes(shapes, selected))
        selected = emptySet()
    }

    fun duplicate() {
        stopEditing()
        val sel = selectedShapes
        if (sel.isEmpty()) return
        val ids = sel.associate { it.id to newId() }
        val off = Offset(24f, 24f)
        val copies = sel.map { s ->
            if (s.isBox) s.copy(id = ids.getValue(s.id), x = s.x + off.x, y = s.y + off.y)
            else {
                val g = arrowGeom(s, find)
                val sb = s.startBinding?.let { ids[it] }
                val eb = s.endBinding?.let { ids[it] }
                val a = if (s.startBinding != null && sb == null) g.start else s.points[0]
                val b = if (s.endBinding != null && eb == null) g.end else s.points[1]
                s.copy(id = ids.getValue(s.id), points = listOf(a + off, b + off), startBinding = sb, endBinding = eb)
            }
        }
        commit(shapes + copies)
        selected = copies.map { it.id }.toSet()
    }

    fun bringToFront() = reorder { list -> list.filter { it.id !in selected } + list.filter { it.id in selected } }
    fun sendToBack() = reorder { list -> list.filter { it.id in selected } + list.filter { it.id !in selected } }

    fun bringForward() = reorder { list ->
        val l = list.toMutableList()
        for (i in l.size - 2 downTo 0) {
            if (l[i].id in selected && l[i + 1].id !in selected) { val t = l[i]; l[i] = l[i + 1]; l[i + 1] = t }
        }
        l
    }

    fun sendBackward() = reorder { list ->
        val l = list.toMutableList()
        for (i in 1 until l.size) {
            if (l[i].id in selected && l[i - 1].id !in selected) { val t = l[i]; l[i] = l[i - 1]; l[i - 1] = t }
        }
        l
    }

    private fun reorder(f: (List<Shape>) -> List<Shape>) {
        stopEditing()
        if (selected.isEmpty()) return
        commit(f(shapes))
    }

    fun clearAll() {
        stopEditing(); cancel()
        commit(emptyList())
        selected = emptySet()
    }

    /** Видаляє фігури; стрілки, прив'язані до них, «відклеюються» і лишаються на місці. */
    private fun removeShapes(list: List<Shape>, ids: Set<String>): List<Shape> {
        val idx = list.associateBy { it.id }
        val f: (String) -> Shape? = { idx[it] }
        return list.filter { it.id !in ids }.map { s ->
            if (s.type == ShapeType.ARROW && (s.startBinding in ids || s.endBinding in ids)) {
                val g = arrowGeom(s, f)
                s.copy(
                    points = listOf(
                        if (s.startBinding in ids) g.start else s.points[0],
                        if (s.endBinding in ids) g.end else s.points[1],
                    ),
                    startBinding = s.startBinding.takeUnless { it in ids },
                    endBinding = s.endBinding.takeUnless { it in ids },
                )
            } else s
        }
    }

    fun addImage(name: String, w: Int, h: Int) {
        stopEditing()
        val c = toPage(viewCenter)
        val maxW = viewW / scalePx * 0.7f
        val maxH = viewH / scalePx * 0.5f
        val k = min(1f, min(maxW / w, maxH / h))
        val iw = w * k; val ih = h * k
        val s = Shape(newId(), ShapeType.IMAGE, x = c.x - iw / 2f, y = c.y - ih / 2f, w = iw, h = ih, image = name)
        commit(shapes + s)
        item = ToolItem.SELECT
        selected = setOf(s.id)
    }

    // ------------------------------------------------------------ текст

    private var editBase: List<Shape>? = null

    /** Перераховує розміри фігур з текстом (текст, стікер, підпис фігури). */
    fun relayout(s: Shape): Shape {
        val m = measurer ?: return s
        return when (s.type) {
            ShapeType.TEXT -> {
                val r = measureText(m, s.text, s.style, null, TextAlign.Start)
                s.copy(w = max(r.size.width.toFloat(), 4f) * s.scale, h = r.size.height * s.scale)
            }
            ShapeType.NOTE -> {
                val r = measureText(m, s.text, s.style, NOTE_SIZE - 2 * LABEL_PAD, TextAlign.Center)
                s.copy(w = NOTE_SIZE, h = max(NOTE_SIZE, r.size.height + 2 * LABEL_PAD))
            }
            ShapeType.GEO -> {
                if (s.text.isBlank()) s
                else {
                    val r = measureText(m, s.text, s.style, max(s.w - 2 * LABEL_PAD, 20f), TextAlign.Center)
                    if (r.size.height + 2 * LABEL_PAD > s.h) s.copy(h = r.size.height + 2 * LABEL_PAD) else s
                }
            }
            else -> s
        }
    }

    fun relayoutAll() = putShapes(shapes.map(::relayout))

    fun startEditing(id: String, base: List<Shape> = shapes) {
        val s = index[id] ?: return
        editBase = base
        editingId = id
        selected = setOf(id)
        item = ToolItem.SELECT
        editValue = TextFieldValue(s.text, TextRange(s.text.length))
    }

    fun onEditChange(v: TextFieldValue) {
        editValue = v
        val id = editingId ?: return
        putShapes(shapes.map { if (it.id == id) relayout(it.copy(text = v.text)) else it })
    }

    fun stopEditing() {
        val id = editingId ?: return
        editingId = null
        var list = shapes
        val s = index[id]
        if (s != null && s.type == ShapeType.TEXT && s.text.isBlank()) {
            list = removeShapes(list, setOf(id))
            selected = emptySet()
        }
        putShapes(list)
        val base = editBase
        editBase = null
        if (base != null && base != list) pushUndo(base)
    }

    private fun createText(p: Offset) {
        val base = shapes
        val s = relayout(Shape(newId(), ShapeType.TEXT, x = p.x, y = p.y - fontSize(style) * 0.65f, style = style))
        putShapes(shapes + s)
        startEditing(s.id, base)
    }

    private fun createNote(p: Offset) {
        val base = shapes
        val st = if (style.color == Palette.BLACK) style.copy(color = Palette.YELLOW) else style
        val s = relayout(
            Shape(newId(), ShapeType.NOTE, x = p.x - NOTE_SIZE / 2f, y = p.y - NOTE_SIZE / 2f, w = NOTE_SIZE, h = NOTE_SIZE, style = st),
        )
        putShapes(shapes + s)
        startEditing(s.id, base)
    }

    // ------------------------------------------------------------ дотики

    private sealed class Op {
        object Idle : Op()
        /** Палець опущено в режимі вибору; ще невідомо — тап, перетягування чи рамка. */
        class Pointing(val onSelection: Boolean) : Op()
        class Translate(val base: List<Shape>, val ids: Set<String>) : Op()
        class Brush(val origin: Offset) : Op()
        class Resize(val base: List<Shape>, val handle: Handle, val frame: Frame, val grab: Offset, val ids: Set<String>) : Op()
        class Rotate(val base: List<Shape>, val center: Offset, val start: Float, val ids: Set<String>) : Op()
        class ArrowEnd(val base: List<Shape>, val id: String, val which: Int) : Op()
        class Freehand(val base: List<Shape>, val id: String) : Op()
        class Create(val base: List<Shape>, val origin: Offset, val startBinding: String? = null) : Op() { var id: String? = null }
        class Erase(val base: List<Shape>, var last: Offset) : Op()
        class Pan(var last: Offset) : Op()
        object Laser : Op()
        object Tap : Op()
    }

    private var op: Op = Op.Idle
    private var downPage = Offset.Zero
    private var downScreen = Offset.Zero
    private var moved = false
    private var lastTapTime = 0L
    private var lastTapPos = Offset.Zero

    private val tol get() = 10f / zoom

    fun shapeAt(p: Offset): Shape? = shapes.asReversed().firstOrNull { hitTest(it, p, tol, find) }

    /** Фігура, до якої може прив'язатися кінець стрілки. */
    private fun bindTargetAt(p: Offset, exclude: String?): Shape? = shapes.asReversed().firstOrNull {
        it.id != exclude && (it.type == ShapeType.GEO || it.type == ShapeType.NOTE || it.type == ShapeType.TEXT || it.type == ShapeType.IMAGE) &&
            hitTest(it, p, 0f, find)
    }

    fun selectionFrame(): Frame? {
        val sel = selectedShapes
        if (sel.isEmpty()) return null
        if (sel.size == 1) {
            val s = sel[0]
            if (!s.isBox) return null
            return Frame(
                s.center(), s.w, s.h, s.rotation,
                cornersOnly = s.type == ShapeType.TEXT || s.type == ShapeType.IMAGE,
                resizable = s.type != ShapeType.NOTE,
            )
        }
        val b = sel.map { pageBounds(it, find) }.reduce { a, r -> a.union(r) }
        return Frame(b.center, b.width, b.height, 0f, cornersOnly = false, resizable = true)
    }

    /** Ручки стрілки/лінії: 0 — початок, 1 — кінець, 2 — вигин (тільки стрілка). */
    fun arrowHandles(s: Shape): List<Pair<Int, Offset>> = when (s.type) {
        ShapeType.ARROW -> arrowGeom(s, find).let { listOf(0 to it.start, 1 to it.end, 2 to it.mid) }
        ShapeType.LINE -> listOf(0 to s.points[0], 1 to s.points[1])
        else -> emptyList()
    }

    fun pointerDown(p: Offset, s: Offset, time: Long) {
        downPage = p; downScreen = s; moved = false
        op = when (item.tool) {
            Tool.SELECT -> beginSelect(p)
            Tool.HAND -> Op.Pan(s)
            Tool.DRAW, Tool.HIGHLIGHT -> {
                val type = if (item.tool == Tool.DRAW) ShapeType.DRAW else ShapeType.HIGHLIGHT
                val sh = Shape(newId(), type, x = p.x, y = p.y, points = listOf(Offset.Zero), style = style)
                val base = shapes
                putShapes(shapes + sh)
                Op.Freehand(base, sh.id)
            }
            Tool.ERASER -> Op.Erase(shapes, p).also { eraseAlong(p, p) }
            Tool.ARROW -> Op.Create(shapes, p, bindTargetAt(p, null)?.id)
            Tool.LINE, Tool.GEO -> Op.Create(shapes, p)
            Tool.TEXT, Tool.NOTE -> Op.Tap
            Tool.LASER -> { addLaser(p); Op.Laser }
            Tool.IMAGE -> Op.Idle
        }
    }

    private fun beginSelect(p: Offset): Op {
        val f = selectionFrame()
        val grabR = 18f / zoom
        if (f != null) {
            if (distance(p, f.rotateHandle(zoom)) < grabR) {
                return Op.Rotate(shapes, f.center, angleOf(p - f.center), selected)
            }
            if (f.resizable) {
                val h = Handle.entries.filter { f.showsHandle(it, zoom) }
                    .minByOrNull { distance(p, f.point(it.hx, it.hy)) }
                if (h != null && distance(p, f.point(h.hx, h.hy)) < grabR) {
                    return Op.Resize(shapes, h, f, f.point(h.hx, h.hy) - p, selected)
                }
            }
        }
        val single = selectedShapes.singleOrNull()
        if (single != null && !single.isBox) {
            arrowHandles(single).minByOrNull { distance(p, it.second) }?.let { (i, pos) ->
                if (distance(p, pos) < grabR) return Op.ArrowEnd(shapes, single.id, i)
            }
        }
        val hit = shapeAt(p)
        if (hit != null) {
            if (hit.id !in selected) selected = setOf(hit.id)
            return Op.Pointing(onSelection = true)
        }
        if (f != null && selected.size > 1) {
            val local = (p - f.center).rotate(-f.rotation)
            if (abs(local.x) <= f.w / 2f && abs(local.y) <= f.h / 2f) return Op.Pointing(onSelection = true)
        }
        return Op.Pointing(onSelection = false)
    }

    fun pointerMove(p: Offset, s: Offset) {
        val o = op
        val continuous = o is Op.Freehand || o is Op.Erase || o is Op.Laser || o is Op.Pan
        if (!moved) {
            if (!continuous && distance(s, downScreen) < 6f * density) return
            moved = true
            if (o is Op.Pointing) {
                op = if (o.onSelection) {
                    translating = true
                    Op.Translate(shapes, selected)
                } else {
                    selected = emptySet()
                    Op.Brush(downPage)
                }
            }
        }
        when (val cur = op) {
            is Op.Translate -> translate(cur, p)
            is Op.Brush -> {
                val r = rectOf(cur.origin, p)
                brush = r
                selected = shapes.filter { brushHits(it, r, find) }.map { it.id }.toSet()
            }
            is Op.Resize -> resize(cur, p)
            is Op.Rotate -> rotate(cur, p)
            is Op.ArrowEnd -> dragArrowHandle(cur, p)
            is Op.Freehand -> {
                val sh = index[cur.id] ?: return
                val lp = p - Offset(sh.x, sh.y)
                if (distance(lp, sh.points.last()) < 1f / zoom) return
                putShapes(shapes.map { if (it.id == cur.id) it.copy(points = it.points + lp) else it })
            }
            is Op.Create -> updateCreate(cur, p)
            is Op.Erase -> { eraseAlong(cur.last, p); cur.last = p }
            is Op.Pan -> { panBy(s - cur.last); cur.last = s }
            Op.Laser -> addLaser(p)
            else -> Unit
        }
    }

    fun pointerUp(p: Offset, s: Offset, time: Long) {
        when (val o = op) {
            is Op.Pointing -> if (!moved) {
                if (!o.onSelection) selected = emptySet()
                // подвійний тап: редагування тексту або новий текст на порожньому місці
                if (time - lastTapTime < 350 && distance(s, lastTapPos) < 28f * density) {
                    lastTapTime = 0
                    onDoubleTap(p)
                } else {
                    lastTapTime = time; lastTapPos = s
                }
            }
            is Op.Translate -> finish(o.base)
            is Op.Brush -> Unit
            is Op.Resize -> finish(o.base)
            is Op.Rotate -> finish(o.base)
            is Op.ArrowEnd -> finish(o.base)
            is Op.Freehand -> {
                val sh = index[o.id]
                if (sh != null) {
                    var n = normalizeFreehand(sh)
                    val pts = sh.points
                    var length = 0f
                    for (i in 1 until pts.size) length += distance(pts[i - 1], pts[i])
                    // лінія, що повернулася в початок, вважається замкненою (її можна залити)
                    if (pts.size > 8 && length > 80f && distance(pts.first(), pts.last()) < max(14f, length * 0.06f)) {
                        n = n.copy(closed = true)
                    }
                    putShapes(shapes.map { if (it.id == o.id) n else it })
                }
                finish(o.base)
            }
            is Op.Create -> finishCreate(o, p)
            is Op.Erase -> {
                if (erasing.isNotEmpty()) {
                    putShapes(removeShapes(shapes, erasing))
                    selected = selected - erasing
                    erasing = emptySet()
                    finish(o.base)
                }
            }
            Op.Tap -> {
                val hit = shapeAt(p)
                when (item.tool) {
                    Tool.TEXT -> if (hit != null && hit.type == ShapeType.TEXT) startEditing(hit.id) else createText(p)
                    Tool.NOTE -> if (hit != null && hit.type == ShapeType.NOTE) startEditing(hit.id) else createNote(p)
                    else -> Unit
                }
            }
            else -> Unit
        }
        op = Op.Idle
        brush = null
        bindHint = null
        translating = false
    }

    /** Другий палець торкнувся екрана: скасовуємо поточну дію (почнеться масштабування). */
    fun cancel() {
        when (val o = op) {
            is Op.Translate -> putShapes(o.base)
            is Op.Resize -> putShapes(o.base)
            is Op.Rotate -> putShapes(o.base)
            is Op.ArrowEnd -> putShapes(o.base)
            is Op.Freehand -> putShapes(o.base)
            is Op.Create -> putShapes(o.base)
            is Op.Erase -> erasing = emptySet()
            else -> Unit
        }
        op = Op.Idle
        brush = null
        bindHint = null
        translating = false
    }

    private fun finish(base: List<Shape>) {
        if (base != shapes) pushUndo(base)
    }

    private fun onDoubleTap(p: Offset) {
        val hit = shapeAt(p)
        when {
            hit != null && hit.hasText -> startEditing(hit.id)
            hit == null -> createText(p)
        }
    }

    // ------------------------------------------------------------ перетягування, розмір, поворот

    private fun translate(o: Op.Translate, p: Offset) {
        val d = p - downPage
        val baseIdx = o.base.associateBy { it.id }
        val baseFind: (String) -> Shape? = { baseIdx[it] }
        putShapes(o.base.map { s -> if (s.id in o.ids) moveShape(s, d, o.ids, baseFind) else s })
    }

    private fun moveShape(s: Shape, d: Offset, ids: Set<String>, baseFind: (String) -> Shape?): Shape {
        if (s.isBox) return s.copy(x = s.x + d.x, y = s.y + d.y)
        if (s.type == ShapeType.LINE) return s.copy(points = s.points.map { it + d })
        // стрілка, яку тягнуть без її фігури, відклеюється від неї
        val g = arrowGeom(s, baseFind)
        var a = s.points[0]; var b = s.points[1]
        var sb = s.startBinding; var eb = s.endBinding
        if (sb != null && sb !in ids) { a = g.start; sb = null }
        if (eb != null && eb !in ids) { b = g.end; eb = null }
        return s.copy(points = listOf(a + d, b + d), startBinding = sb, endBinding = eb)
    }

    private fun resize(o: Op.Resize, p: Offset) {
        val f = o.frame
        val local = (p + o.grab - f.center).rotate(-f.rotation)
        var l = -f.w / 2f; var r = f.w / 2f; var t = -f.h / 2f; var b = f.h / 2f
        val minS = 4f
        val h = o.handle
        if (h.hx == 1) r = max(local.x, l + minS) else if (h.hx == -1) l = min(local.x, r - minS)
        if (h.hy == 1) b = max(local.y, t + minS) else if (h.hy == -1) t = min(local.y, b - minS)
        val single = if (o.ids.size == 1) o.base.firstOrNull { it.id in o.ids } else null
        val lockAspect = f.cornersOnly || single?.type == ShapeType.IMAGE
        if (lockAspect && h.hx != 0 && h.hy != 0) {
            val k = max((r - l) / f.w, (b - t) / f.h)
            val nw = f.w * k; val nh = f.h * k
            if (h.hx == 1) r = l + nw else l = r - nw
            if (h.hy == 1) b = t + nh else t = b - nh
        }
        val nw = r - l; val nh = b - t
        if (single != null) {
            val c = f.center + Offset((l + r) / 2f, (t + b) / 2f).rotate(f.rotation)
            putShapes(o.base.map { if (it.id == single.id) resizeBox(it, nw, nh, c) else it })
        } else {
            val from = Rect(f.center.x - f.w / 2f, f.center.y - f.h / 2f, f.center.x + f.w / 2f, f.center.y + f.h / 2f)
            val to = Rect(f.center.x + l, f.center.y + t, f.center.x + r, f.center.y + b)
            putShapes(o.base.map { if (it.id in o.ids) mapShape(it, from, to) else it })
        }
    }

    private fun resizeBox(s: Shape, nw: Float, nh: Float, c: Offset): Shape {
        val sx = nw / max(s.w, 0.001f); val sy = nh / max(s.h, 0.001f)
        val moved = s.copy(x = c.x - nw / 2f, y = c.y - nh / 2f, w = nw, h = nh)
        return when (s.type) {
            ShapeType.TEXT -> moved.copy(scale = s.scale * sx)
            ShapeType.DRAW, ShapeType.HIGHLIGHT -> moved.copy(points = s.points.map { Offset(it.x * sx, it.y * sy) })
            ShapeType.GEO -> relayout(moved)
            else -> moved
        }
    }

    private fun mapShape(s: Shape, from: Rect, to: Rect): Shape {
        val sx = to.width / max(from.width, 0.001f); val sy = to.height / max(from.height, 0.001f)
        fun m(p: Offset) = Offset(to.left + (p.x - from.left) * sx, to.top + (p.y - from.top) * sy)
        if (!s.isBox) return s.copy(points = s.points.map(::m), bend = s.bend * (sx + sy) / 2f)
        val c = m(s.center())
        return when (s.type) {
            ShapeType.NOTE -> s.copy(x = c.x - s.w / 2f, y = c.y - s.h / 2f)
            ShapeType.TEXT, ShapeType.IMAGE -> { val k = min(sx, sy); resizeBox(s, s.w * k, s.h * k, c) }
            else -> resizeBox(s, max(s.w * sx, 1f), max(s.h * sy, 1f), c)
        }
    }

    private fun rotate(o: Op.Rotate, p: Offset) {
        var delta = angleOf(p - o.center) - o.start
        val single = if (o.ids.size == 1) o.base.firstOrNull { it.id in o.ids } else null
        // м'яке «прилипання» до кратних 15°
        val target = (single?.rotation ?: 0f) + delta
        val step = (PI / 12).toFloat()
        val snapped = (target / step).roundToInt() * step
        if (abs(snapped - target) < 0.05f) delta = snapped - (single?.rotation ?: 0f)
        putShapes(o.base.map { s ->
            if (s.id !in o.ids) s
            else if (s.isBox) {
                val c = o.center + (s.center() - o.center).rotate(delta)
                s.copy(x = c.x - s.w / 2f, y = c.y - s.h / 2f, rotation = normAngle(s.rotation + delta))
            } else {
                s.copy(points = s.points.map { o.center + (it - o.center).rotate(delta) })
            }
        })
    }

    private fun normAngle(a: Float): Float {
        var r = a
        val twoPi = (2 * PI).toFloat()
        while (r > PI) r -= twoPi
        while (r <= -PI) r += twoPi
        return if (abs(r) < 1e-4f) 0f else r
    }

    private fun dragArrowHandle(o: Op.ArrowEnd, p: Offset) {
        val s0 = o.base.firstOrNull { it.id == o.id } ?: return
        val baseIdx = o.base.associateBy { it.id }
        val updated = when (o.which) {
            0, 1 -> {
                val other = if (o.which == 0) s0.endBinding else s0.startBinding
                val target = if (s0.type == ShapeType.ARROW) bindTargetAt(p, s0.id)?.takeIf { it.id != other } else null
                bindHint = target?.id
                val pts = s0.points.toMutableList()
                // кінець, що лишається прив'язаним, бере точку з геометрії, щоб нічого не стрибало
                pts[o.which] = p
                if (o.which == 0) s0.copy(points = pts, startBinding = target?.id) else s0.copy(points = pts, endBinding = target?.id)
            }
            else -> {
                val a = s0.startBinding?.let { baseIdx[it]?.center() } ?: s0.points[0]
                val b = s0.endBinding?.let { baseIdx[it]?.center() } ?: s0.points[1]
                val mid = (a + b) / 2f
                var bend = dot(p - mid, (b - a).norm().perp())
                if (abs(bend) < 6f / zoom) bend = 0f
                s0.copy(bend = bend)
            }
        }
        putShapes(o.base.map { if (it.id == o.id) updated else it })
    }

    // ------------------------------------------------------------ створення фігур

    private fun updateCreate(o: Op.Create, p: Offset) {
        val id = o.id ?: newId().also { o.id = it }
        val shape = when (item.tool) {
            Tool.GEO -> {
                val r = rectOf(o.origin, p)
                Shape(id, ShapeType.GEO, r.left, r.top, max(r.width, 1f), max(r.height, 1f), geo = item.geo ?: Geo.RECTANGLE, style = style)
            }
            Tool.ARROW -> {
                val end = bindTargetAt(p, null)?.takeIf { it.id != o.startBinding }
                bindHint = end?.id
                Shape(id, ShapeType.ARROW, points = listOf(o.origin, p), style = style, startBinding = o.startBinding, endBinding = end?.id)
            }
            else -> Shape(id, ShapeType.LINE, points = listOf(o.origin, p), style = style)
        }
        putShapes(o.base + shape)
    }

    private fun finishCreate(o: Op.Create, p: Offset) {
        var id = o.id
        if (id == null) {
            // простий тап фігурою — фігура стандартного розміру з центром під пальцем
            if (item.tool != Tool.GEO) return
            val geo = item.geo ?: Geo.RECTANGLE
            val w = if (geo == Geo.ARROW_RIGHT) 140f else 100f
            val h = 100f
            id = newId()
            putShapes(o.base + Shape(id, ShapeType.GEO, p.x - w / 2f, p.y - h / 2f, w, h, geo = geo, style = style))
        }
        finish(o.base)
        selected = setOf(id)
        item = ToolItem.SELECT
    }

    private fun eraseAlong(a: Offset, b: Offset) {
        val steps = max(1, min(40, (distance(a, b) / (4f / zoom)).toInt()))
        val add = HashSet<String>()
        for (i in 0..steps) {
            val q = a + (b - a) * (i.toFloat() / steps)
            for (s in shapes) if (s.id !in erasing && s.id !in add && hitTest(s, q, 6f / zoom, find)) add.add(s.id)
        }
        if (add.isNotEmpty()) erasing = erasing + add
    }

    private fun addLaser(p: Offset) {
        laser.add(p to System.nanoTime() / 1_000_000)
    }

    /** Кадр анімації лазера: прибираємо старі точки хвоста. */
    fun tickLaser(nowMs: Long) {
        laserNow = nowMs
        while (laser.isNotEmpty() && nowMs - laser[0].second > LASER_MS) laser.removeAt(0)
    }

    // ------------------------------------------------------------ збереження

    fun toJson(): JSONObject = JSONObject().apply {
        put("shapes", JSONArray().apply { shapes.forEach { put(it.toJson()) } })
        put("panX", panX.toDouble()); put("panY", panY.toDouble()); put("zoom", zoom.toDouble())
        put("dark", dark); put("grid", grid)
        put("style", style.toJson())
    }

    fun restore(o: JSONObject) {
        val arr = o.optJSONArray("shapes") ?: JSONArray()
        putShapes(List(arr.length()) { shapeFromJson(arr.getJSONObject(it)) })
        panX = o.optDouble("panX", 0.0).toFloat()
        panY = o.optDouble("panY", 0.0).toFloat()
        zoom = o.optDouble("zoom", 1.0).toFloat().coerceIn(MIN_ZOOM, MAX_ZOOM)
        dark = o.optBoolean("dark", false)
        grid = o.optBoolean("grid", false)
        o.optJSONObject("style")?.let { style = styleFromJson(it) }
    }

    fun loadDemo(undoable: Boolean = false) {
        stopEditing(); cancel()
        val demo = demoShapes().map(::relayout)
        if (undoable) commit(demo) else putShapes(demo)
        selected = emptySet()
        item = ToolItem.SELECT
        needsFit = true
        if (viewW > 0f) { zoomToFit(); needsFit = false }
    }

    companion object {
        const val MIN_ZOOM = 0.1f
        const val MAX_ZOOM = 8f
        val ZOOM_STEPS = listOf(0.1f, 0.25f, 0.5f, 1f, 2f, 4f, 8f)
    }
}

/** Приклад-дошка, яку видно при першому запуску. */
private fun demoShapes(): List<Shape> {
    val note1 = newId(); val ellipse = newId(); val rect = newId(); val star = newId()
    val squiggle = List(70) { i ->
        val t = i / 69f
        Offset(t * 150f, 26f + 22f * sin(t * 14f) * (1f - t * 0.6f) + t * 10f)
    }
    val underline = List(24) { i -> val t = i / 23f; Offset(t * 214f, 4f * sin(t * 3f)) }
    return listOf(
        Shape(newId(), ShapeType.HIGHLIGHT, 28f, 50f, 214f, 8f, points = underline,
            style = Style(color = Palette.YELLOW, size = StrokeSize.L)),
        Shape(newId(), ShapeType.TEXT, 24f, 0f, text = "Малювалка",
            style = Style(size = StrokeSize.XL, font = FontKind.DRAW)),
        Shape(newId(), ShapeType.TEXT, 28f, 78f, text = "нескінченне полотно для твоїх ідей",
            style = Style(color = Palette.GREY, size = StrokeSize.S)),
        Shape(note1, ShapeType.NOTE, 14f, 136f, NOTE_SIZE, NOTE_SIZE, rotation = -0.05f,
            text = "Привіт! 👋\nМалюй пальцем або обери інструмент унизу",
            style = Style(color = Palette.YELLOW, size = StrokeSize.S)),
        Shape(ellipse, ShapeType.GEO, 250f, 150f, 130f, 92f, geo = Geo.ELLIPSE, text = "Ідея 💡",
            style = Style(color = Palette.RED, fill = Fill.SEMI, size = StrokeSize.S)),
        Shape(newId(), ShapeType.ARROW, points = listOf(Offset(210f, 230f), Offset(252f, 196f)), bend = -28f,
            startBinding = note1, endBinding = ellipse, style = Style(size = StrokeSize.M)),
        Shape(star, ShapeType.GEO, 268f, 306f, 108f, 104f, geo = Geo.STAR,
            style = Style(color = Palette.ORANGE, fill = Fill.SOLID, size = StrokeSize.M)),
        Shape(rect, ShapeType.GEO, 24f, 392f, 168f, 100f, geo = Geo.RECTANGLE, text = "План",
            style = Style(color = Palette.BLUE, fill = Fill.PATTERN, size = StrokeSize.M)),
        Shape(newId(), ShapeType.ARROW, points = listOf(Offset(190f, 420f), Offset(270f, 380f)), bend = -26f,
            startBinding = rect, endBinding = star, style = Style(color = Palette.BLUE, dash = Dash.DASHED, size = StrokeSize.M)),
        Shape(newId(), ShapeType.NOTE, 196f, 470f, NOTE_SIZE, NOTE_SIZE, rotation = 0.05f,
            text = "Два пальці — рух і масштаб 🤏\nПодвійний тап — текст",
            style = Style(color = Palette.LIGHT_GREEN, size = StrokeSize.S)),
        Shape(newId(), ShapeType.DRAW, 26f, 540f, 150f, 70f, points = squiggle,
            style = Style(color = Palette.VIOLET, size = StrokeSize.L)),
        Shape(newId(), ShapeType.GEO, 22f, 650f, 160f, 96f, geo = Geo.CLOUD, text = "Мрії",
            style = Style(color = Palette.LIGHT_BLUE, fill = Fill.SEMI, size = StrokeSize.S)),
        Shape(newId(), ShapeType.GEO, 262f, 700f, 84f, 74f, geo = Geo.HEART,
            style = Style(color = Palette.LIGHT_RED, fill = Fill.SOLID, size = StrokeSize.M)),
    )
}
