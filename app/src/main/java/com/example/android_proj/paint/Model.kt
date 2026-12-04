package com.example.android_proj.paint

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/*
 * Модель документа «Малювалки».
 *
 * Документ — це просто впорядкований список фігур (порядок = z-індекс).
 * Фігури незмінні (data class), тому скасування/повторення — це стек знімків списку.
 * Координати сторінки — «одиниці полотна»: при масштабі 100 % одна одиниця = 1 dp.
 */

enum class ShapeType { DRAW, HIGHLIGHT, GEO, TEXT, NOTE, ARROW, LINE, IMAGE }

enum class Geo(val title: String) {
    RECTANGLE("Прямокутник"),
    ELLIPSE("Еліпс"),
    TRIANGLE("Трикутник"),
    DIAMOND("Ромб"),
    HEXAGON("Шестикутник"),
    STAR("Зірка"),
    CLOUD("Хмара"),
    HEART("Серце"),
    ARROW_RIGHT("Стрілка-фігура"),
    X_BOX("Хрестик"),
    CHECK_BOX("Галочка"),
}

enum class Fill(val title: String) { NONE("Без заливки"), SEMI("Напівпрозора"), SOLID("Суцільна"), PATTERN("Штрихування") }

enum class Dash(val title: String) { DRAW("Від руки"), DASHED("Пунктир"), DOTTED("Крапки"), SOLID("Суцільна") }

/** Товщина лінії і розмір шрифту — як S / M / L / XL у tldraw. */
enum class StrokeSize(val label: String, val stroke: Float, val font: Float) {
    S("S", 2f, 18f), M("M", 3.5f, 24f), L("L", 5f, 36f), XL("XL", 10f, 44f)
}

enum class FontKind(val title: String) { DRAW("Від руки"), SANS("Без зарубок"), SERIF("З зарубками"), MONO("Моноширинний") }

/** 12 кольорів палітри: варіант для світлої і темної теми. */
enum class Palette(val title: String, private val light: Long, private val dark: Long) {
    BLACK("Чорний", 0xFF1D1D1D, 0xFFF2F2F2),
    GREY("Сірий", 0xFF9FA8B2, 0xFF9398B0),
    LIGHT_VIOLET("Бузковий", 0xFFE085F4, 0xFFE599F7),
    VIOLET("Фіолетовий", 0xFFAE3EC9, 0xFFB94DD8),
    BLUE("Синій", 0xFF4465E9, 0xFF5B7BFA),
    LIGHT_BLUE("Блакитний", 0xFF4BA1F1, 0xFF4DABF7),
    YELLOW("Жовтий", 0xFFF1AC4B, 0xFFFFC034),
    ORANGE("Помаранчевий", 0xFFE16919, 0xFFF76707),
    GREEN("Зелений", 0xFF099268, 0xFF0CA678),
    LIGHT_GREEN("Салатовий", 0xFF4CB05E, 0xFF40C057),
    LIGHT_RED("Рожевий", 0xFFF87777, 0xFFFF8787),
    RED("Червоний", 0xFFE03131, 0xFFF03E3E);

    fun color(dark: Boolean) = Color(if (dark) this.dark else light)
}

data class Style(
    val color: Palette = Palette.BLACK,
    val fill: Fill = Fill.NONE,
    val dash: Dash = Dash.DRAW,
    val size: StrokeSize = StrokeSize.M,
    val font: FontKind = FontKind.DRAW,
    val opacity: Float = 1f,
)

/**
 * Одна фігура. Для «коробкових» фігур (GEO, NOTE, TEXT, IMAGE, DRAW, HIGHLIGHT) діють x, y, w, h і rotation
 * (поворот навколо центру). Для DRAW/HIGHLIGHT [points] — точки лінії в локальних координатах коробки.
 * Для ARROW/LINE [points] — два кінці у координатах сторінки; стрілка може бути «прив'язана» до фігур.
 */
data class Shape(
    val id: String,
    val type: ShapeType,
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f,
    val rotation: Float = 0f,
    val style: Style = Style(),
    val geo: Geo = Geo.RECTANGLE,
    val text: String = "",
    val points: List<Offset> = emptyList(),
    val bend: Float = 0f,
    val startBinding: String? = null,
    val endBinding: String? = null,
    val closed: Boolean = false,
    val scale: Float = 1f,
    val image: String? = null,
) {
    val isBox get() = type != ShapeType.ARROW && type != ShapeType.LINE
    val hasText get() = type == ShapeType.GEO || type == ShapeType.NOTE || type == ShapeType.TEXT || type == ShapeType.ARROW
}

fun newId(): String = UUID.randomUUID().toString().substring(0, 12)

const val NOTE_SIZE = 200f

/** Кольори інтерфейсу і полотна для світлої / темної теми. */
class Theme(val dark: Boolean) {
    val canvas = if (dark) Color(0xFF101011) else Color(0xFFF9FAFB)
    val panel = if (dark) Color(0xFF212327) else Color.White
    val text = if (dark) Color(0xFFF2F2F2) else Color(0xFF1D1D1D)
    val muted = if (dark) Color(0xFF8D9299) else Color(0xFF6B7280)
    val hover = if (dark) Color(0xFF34373C) else Color(0xFFEEF0F2)
    val divider = if (dark) Color(0xFF34373C) else Color(0xFFE8EAED)
    val selected = Color(0xFF2F80ED)
    val grid = if (dark) Color(0xFF3A3C40) else Color(0xFFCDD1D6)
    val laser = Color(0xFFFF2133)

    fun solid(p: Palette) = p.color(dark)
    fun semi(p: Palette) = lerp(solid(p), canvas, 0.88f)
    fun pastel(p: Palette) = lerp(solid(p), canvas, 0.55f)
    fun pattern(p: Palette) = lerp(solid(p), canvas, 0.35f)
    fun highlight(p: Palette) = if (dark) lerp(solid(p), Color.White, 0.1f) else lerp(solid(p), Color.White, 0.15f)
    fun note(p: Palette) = if (dark) lerp(solid(p), Color(0xFF101011), 0.35f) else lerp(solid(p), Color.White, 0.45f)
    fun noteText(p: Palette) = if (note(p).luminance() > 0.22f) Color(0xFF1D1D1D) else Color(0xFFF7F7F7)
}

// ---------------------------------------------------------------- збереження в JSON

fun Shape.toJson(): JSONObject = JSONObject().apply {
    put("id", id); put("type", type.name)
    put("x", x.toDouble()); put("y", y.toDouble()); put("w", w.toDouble()); put("h", h.toDouble())
    put("r", rotation.toDouble())
    put("color", style.color.name); put("fill", style.fill.name); put("dash", style.dash.name)
    put("size", style.size.name); put("font", style.font.name); put("op", style.opacity.toDouble())
    put("geo", geo.name); put("text", text)
    put("pts", JSONArray().apply { points.forEach { put(it.x.toDouble()); put(it.y.toDouble()) } })
    put("bend", bend.toDouble())
    startBinding?.let { put("sb", it) }
    endBinding?.let { put("eb", it) }
    put("closed", closed); put("scale", scale.toDouble())
    image?.let { put("img", it) }
}

fun shapeFromJson(o: JSONObject): Shape {
    val arr = o.optJSONArray("pts") ?: JSONArray()
    val pts = ArrayList<Offset>(arr.length() / 2)
    var i = 0
    while (i + 1 < arr.length()) {
        pts.add(Offset(arr.getDouble(i).toFloat(), arr.getDouble(i + 1).toFloat())); i += 2
    }
    return Shape(
        id = o.getString("id"),
        type = ShapeType.valueOf(o.getString("type")),
        x = o.optDouble("x").toFloat(), y = o.optDouble("y").toFloat(),
        w = o.optDouble("w").toFloat(), h = o.optDouble("h").toFloat(),
        rotation = o.optDouble("r", 0.0).toFloat(),
        style = Style(
            color = Palette.valueOf(o.optString("color", "BLACK")),
            fill = Fill.valueOf(o.optString("fill", "NONE")),
            dash = Dash.valueOf(o.optString("dash", "DRAW")),
            size = StrokeSize.valueOf(o.optString("size", "M")),
            font = FontKind.valueOf(o.optString("font", "DRAW")),
            opacity = o.optDouble("op", 1.0).toFloat(),
        ),
        geo = Geo.valueOf(o.optString("geo", "RECTANGLE")),
        text = o.optString("text", ""),
        points = pts,
        bend = o.optDouble("bend", 0.0).toFloat(),
        startBinding = if (o.has("sb")) o.getString("sb") else null,
        endBinding = if (o.has("eb")) o.getString("eb") else null,
        closed = o.optBoolean("closed", false),
        scale = o.optDouble("scale", 1.0).toFloat(),
        image = if (o.has("img")) o.getString("img") else null,
    )
}

fun Style.toJson(): JSONObject = Shape(id = "", type = ShapeType.GEO, style = this).toJson()
fun styleFromJson(o: JSONObject): Style = shapeFromJson(o.put("id", "").put("type", "GEO")).style
