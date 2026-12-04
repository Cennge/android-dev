package com.example.android_proj.paint

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/* Інтерфейс «Малювалки»: полотно на весь екран і плаваючі панелі поверх нього (розкладка як у tldraw на телефоні). */

@Composable
fun PaintApp(editor: EditorState) {
    val theme = remember(editor.dark) { Theme(editor.dark) }
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val density = LocalDensity.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val images = remember { mutableStateMapOf<String, ImageBitmap>() }
    var showStyles by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }

    SideEffect {
        editor.measurer = measurer
        editor.density = density.density
    }

    // перший запуск: виміряти тексти і показати весь малюнок
    LaunchedEffect(Unit) {
        editor.measurer = measurer
        editor.density = density.density
        editor.relayoutAll()
        snapshotFlow { editor.viewW }.first { it > 0f }
        if (editor.needsFit) { editor.zoomToFit(); editor.needsFit = false }
    }

    // автозбереження після кожної зміни
    LaunchedEffect(Unit) {
        snapshotFlow { editor.version }.collectLatest {
            delay(400)
            val json = editor.toJson().toString()
            withContext(Dispatchers.IO) { Storage.save(ctx, json) }
        }
    }

    // завантаження вставлених картинок
    LaunchedEffect(editor.shapes) {
        for (name in editor.shapes.mapNotNull { it.image }.distinct()) {
            if (name in images) continue
            withContext(Dispatchers.IO) { Storage.loadImage(ctx, name) }?.let { images[name] = it }
        }
    }

    // текст, який редагують, не повинен ховатися під клавіатурою
    val imeBottom = WindowInsets.ime.getBottom(density)
    val editingHeight = editor.editingId?.let { editor.shapeById(it)?.h }
    LaunchedEffect(editor.editingId, imeBottom, editingHeight) {
        val id = editor.editingId ?: return@LaunchedEffect
        val reserve = (if (imeBottom > 0) 72f else 88f) * density.density
        editor.ensureVisible(id, editor.viewH - imeBottom - reserve)
    }

    // анімація згасання лазерної указки
    val laserActive = editor.laser.isNotEmpty()
    LaunchedEffect(laserActive) {
        while (laserActive && editor.laser.isNotEmpty()) withFrameNanos { editor.tickLaser(it / 1_000_000) }
    }

    // колір іконок статус-бару під тему
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !editor.dark
                isAppearanceLightNavigationBars = !editor.dark
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val r = withContext(Dispatchers.IO) { Storage.importImage(ctx, uri) }
            if (r != null) editor.addImage(r.name, r.w, r.h)
            else Toast.makeText(ctx, "Не вдалося відкрити зображення", Toast.LENGTH_SHORT).show()
        }
    }
    val pickImage = {
        showMore = false
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val export: (Boolean) -> Unit = { share ->
        scope.launch {
            val bmp = renderPng(editor.shapes, editor.find, theme, measurer, images)
            if (bmp == null) {
                Toast.makeText(ctx, "Полотно порожнє", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val uri = withContext(Dispatchers.IO) { Storage.savePng(ctx, bmp.asAndroidBitmap()) }
            when {
                uri == null -> Toast.makeText(ctx, "Не вдалося зберегти", Toast.LENGTH_SHORT).show()
                share -> ctx.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        "Поділитися малюнком",
                    ),
                )
                else -> Toast.makeText(ctx, "Збережено в галерею: Pictures/Malyuvalka", Toast.LENGTH_SHORT).show()
            }
        }
    }

    BackHandler(enabled = editor.editingId != null || showStyles || showMore || editor.selected.isNotEmpty()) {
        when {
            editor.editingId != null -> editor.stopEditing()
            showStyles || showMore -> { showStyles = false; showMore = false }
            else -> editor.clearSelection()
        }
    }

    MaterialTheme(colorScheme = if (editor.dark) darkColorScheme() else lightColorScheme()) {
        Box(Modifier.fillMaxSize().background(theme.canvas)) {
            DrawingCanvas(editor, theme, measurer, images) { showStyles = false; showMore = false }
            EditOverlay(editor, theme)

            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
                TopLeftPanel(editor, theme, Modifier.align(Alignment.TopStart), pickImage, export) { showStyles = false; showMore = false }

                Column(Modifier.align(Alignment.TopEnd), horizontalAlignment = Alignment.End) {
                    StyleButton(editor, theme, showStyles) { showStyles = !showStyles; showMore = false }
                    if (showStyles) {
                        Spacer(Modifier.height(6.dp))
                        StylePanel(editor, theme)
                    }
                }

                ZoomPanel(editor, theme, Modifier.align(Alignment.BottomStart).padding(bottom = 58.dp))

                Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.End) {
                    if (showMore) {
                        MoreTools(editor, theme) { t ->
                            showMore = false
                            if (t == ToolItem.IMAGE) { editor.pickSlot(t); pickImage() } else editor.selectTool(t)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Toolbar(editor, theme, showMore, onImage = pickImage) { showMore = !showMore; showStyles = false }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- полотно

@Composable
private fun DrawingCanvas(
    editor: EditorState,
    theme: Theme,
    measurer: androidx.compose.ui.text.TextMeasurer,
    images: Map<String, ImageBitmap>,
    onTouch: () -> Unit,
) {
    Canvas(
        Modifier
            .fillMaxSize()
            .onSizeChanged { editor.onViewSize(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(editor) { gestures(editor, onTouch) },
    ) {
        if (editor.grid) drawGrid(editor, theme)
        val ctx = RenderCtx(theme, measurer, images, editor.find, editor.editingId, editor.erasing)
        val k = editor.zoom * editor.density
        withTransform({
            translate(editor.panX, editor.panY)
            scale(k, k, Offset.Zero)
        }) {
            for (s in editor.shapes) drawShape(s, ctx)
            drawOverlays(editor, theme)
        }
    }
}

/** Один палець — дія інструмента, два пальці — переміщення і масштаб полотна. */
private suspend fun PointerInputScope.gestures(editor: EditorState, onTouch: () -> Unit) {
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false)
        onTouch()
        editor.stopEditing()
        editor.pointerDown(editor.toPage(first.position), first.position, first.uptimeMillis)
        var multi = false
        var last = first.position
        var lastTime = first.uptimeMillis
        while (true) {
            val ev = awaitPointerEvent()
            val pressed = ev.changes.filter { it.pressed }
            if (pressed.isEmpty()) {
                val t = ev.changes.firstOrNull()?.uptimeMillis ?: lastTime
                if (!multi) editor.pointerUp(editor.toPage(last), last, t)
                break
            }
            if (pressed.size >= 2) {
                if (!multi) { multi = true; editor.cancel() }
                val zoom = ev.calculateZoom()
                val pan = ev.calculatePan()
                val c = ev.calculateCentroid(useCurrent = true)
                if (pan != Offset.Zero) editor.panBy(pan)
                if (zoom != 1f && c.isSpecified()) editor.zoomAt(c, zoom)
            } else if (!multi) {
                val c = pressed[0]
                lastTime = c.uptimeMillis
                if (c.position != last) {
                    last = c.position
                    editor.pointerMove(editor.toPage(last), last)
                }
            }
            ev.changes.forEach { it.consume() }
        }
    }
}

private fun Offset.isSpecified() = this != Offset.Unspecified && !x.isNaN()

// ---------------------------------------------------------------- редагування тексту

@Composable
private fun EditOverlay(editor: EditorState, theme: Theme) {
    val id = editor.editingId ?: return
    val s = editor.shapeById(id) ?: return
    val density = LocalDensity.current
    val focus = remember(id) { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(id) {
        focus.requestFocus()
        keyboard?.show()
    }

    val z = editor.zoom * editor.density
    val st = s.style
    val fsPx = fontSize(st) * (if (s.type == ShapeType.TEXT) s.scale else 1f) * z
    val color = if (s.type == ShapeType.NOTE) theme.noteText(st.color) else if (s.type == ShapeType.GEO || s.type == ShapeType.ARROW) theme.text else theme.solid(st.color)
    val isText = s.type == ShapeType.TEXT
    val textStyle = TextStyle(
        color = color,
        fontSize = with(density) { fsPx.toSp() },
        fontFamily = fontFamily(st.font),
        fontWeight = if (st.font == FontKind.SANS) FontWeight.Medium else FontWeight.Normal,
        textAlign = if (isText) TextAlign.Start else TextAlign.Center,
        lineHeight = 1.3.em,
    )
    val (area, rotation) = when (s.type) {
        ShapeType.ARROW -> {
            val c = arrowGeom(s, editor.find).label
            Rect(c.x - 120f, c.y - 40f, c.x + 120f, c.y + 40f) to 0f
        }
        ShapeType.TEXT -> Rect(s.x, s.y, s.x + s.w, s.y + s.h) to s.rotation
        else -> Rect(s.x + LABEL_PAD, s.y + LABEL_PAD, s.x + s.w - LABEL_PAD, s.y + s.h - LABEL_PAD) to s.rotation
    }
    val tl = editor.toScreen(area.topLeft)
    Box(
        Modifier
            .offset { IntOffset(tl.x.roundToInt(), tl.y.roundToInt()) }
            .size(with(density) { (area.width * z).toDp() }, with(density) { (area.height * z).toDp() })
            .graphicsLayer { rotationZ = Math.toDegrees(rotation.toDouble()).toFloat() },
        contentAlignment = if (isText) Alignment.TopStart else Alignment.Center,
    ) {
        BasicTextField(
            value = editor.editValue,
            onValueChange = editor::onEditChange,
            textStyle = textStyle,
            cursorBrush = SolidColor(theme.selected),
            modifier = Modifier
                .focusRequester(focus)
                .then(if (isText) Modifier.wrapContentSize(Alignment.TopStart, unbounded = true) else Modifier.fillMaxWidth()),
        )
    }
}

// ---------------------------------------------------------------- панелі

private val PanelShape = RoundedCornerShape(12.dp)

@Composable
private fun Panel(theme: Theme, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .shadow(5.dp, PanelShape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.25f))
            .clip(PanelShape)
            .background(theme.panel)
            // панель «з'їдає» дотики, щоб вони не провалювалися на полотно
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } },
    ) { content() }
}

@Composable
private fun Btn(
    theme: Theme,
    selected: Boolean = false,
    soft: Boolean = false,
    enabled: Boolean = true,
    size: androidx.compose.ui.unit.Dp = 40.dp,
    onClick: () -> Unit,
    content: @Composable (Color) -> Unit,
) {
    val bg = when {
        selected && !soft -> theme.selected
        selected -> theme.hover
        else -> Color.Transparent
    }
    val tint = when {
        selected && !soft -> Color.White
        !enabled -> theme.muted.copy(alpha = 0.45f)
        else -> theme.text
    }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(8.dp)).background(bg).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content(tint) }
}

@Composable
private fun TopLeftPanel(
    editor: EditorState, theme: Theme, modifier: Modifier,
    onImage: () -> Unit, onExport: (Boolean) -> Unit, closePopovers: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var actions by remember { mutableStateOf(false) }
    Panel(theme, modifier) {
        Row(Modifier.padding(4.dp)) {
            Box {
                Btn(theme, selected = menu, soft = true, onClick = { closePopovers(); menu = true }) { Ico(Ic.MENU, it) }
                MainMenu(editor, theme, menu, { menu = false }, onImage, onExport)
            }
            Btn(theme, enabled = editor.canUndo, onClick = editor::undo) { Ico(Ic.UNDO, it) }
            Btn(theme, enabled = editor.canRedo, onClick = editor::redo) { Ico(Ic.REDO, it) }
            if (editor.selected.isNotEmpty()) {
                Btn(theme, onClick = editor::deleteSelected) { Ico(Ic.TRASH, it) }
                Btn(theme, onClick = editor::duplicate) { Ico(Ic.DUPLICATE, it) }
                Box {
                    Btn(theme, selected = actions, soft = true, onClick = { closePopovers(); actions = true }) { Ico(Ic.DOTS, it) }
                    Menu(theme, actions, { actions = false }) {
                        MenuRow(theme, "На передній план") { actions = false; editor.bringToFront() }
                        MenuRow(theme, "Вище") { actions = false; editor.bringForward() }
                        MenuRow(theme, "Нижче") { actions = false; editor.sendBackward() }
                        MenuRow(theme, "На задній план") { actions = false; editor.sendToBack() }
                        MenuDivider(theme)
                        MenuRow(theme, "Показати виділене") { actions = false; editor.zoomToSelection() }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainMenu(
    editor: EditorState, theme: Theme, open: Boolean, close: () -> Unit,
    onImage: () -> Unit, onExport: (Boolean) -> Unit,
) {
    Menu(theme, open, close) {
        MenuRow(theme, "Новий малюнок") { close(); editor.clearAll() }
        MenuRow(theme, "Вибрати все") { close(); editor.selectAll() }
        MenuRow(theme, "Вставити зображення") { close(); onImage() }
        MenuDivider(theme)
        MenuRow(theme, "Зберегти PNG у галерею") { close(); onExport(false) }
        MenuRow(theme, "Поділитися PNG") { close(); onExport(true) }
        MenuDivider(theme)
        MenuRow(theme, "Показати сітку", checked = editor.grid) { editor.grid = !editor.grid }
        MenuRow(theme, "Темна тема", checked = editor.dark) { editor.dark = !editor.dark }
        MenuDivider(theme)
        MenuRow(theme, "Відкрити приклад") { close(); editor.loadDemo(undoable = true) }
    }
}

@Composable
private fun Menu(theme: Theme, open: Boolean, close: () -> Unit, content: @Composable () -> Unit) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = close,
        offset = DpOffset(0.dp, 6.dp),
        shape = PanelShape,
        containerColor = theme.panel,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
    ) { content() }
}

@Composable
private fun MenuRow(theme: Theme, label: String, checked: Boolean? = null, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, color = theme.text, fontSize = 14.sp, fontFamily = InterFamily) },
        onClick = onClick,
        trailingIcon = if (checked == true) ({ Ico(Ic.CHECK, theme.text, 18.dp) }) else null,
        modifier = Modifier.height(40.dp),
    )
}

@Composable
private fun MenuDivider(theme: Theme) = HorizontalDivider(Modifier.padding(vertical = 4.dp), color = theme.divider)

@Composable
private fun StyleButton(editor: EditorState, theme: Theme, open: Boolean, onClick: () -> Unit) {
    val st = editor.shownStyle
    Panel(theme) {
        Box(Modifier.padding(4.dp)) {
            Btn(theme, selected = open, soft = true, onClick = onClick) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(theme.solid(st.color)))
            }
        }
    }
}

@Composable
private fun StylePanel(editor: EditorState, theme: Theme) {
    val st = editor.shownStyle
    Panel(theme, Modifier.width(212.dp)) {
        Column(Modifier.padding(6.dp)) {
            for (row in Palette.entries.chunked(4)) {
                Row {
                    for (p in row) {
                        Btn(theme, selected = st.color == p, soft = true, size = 50.dp, onClick = { editor.applyStyle { it.copy(color = p) } }) {
                            Box(Modifier.size(20.dp).clip(CircleShape).background(theme.solid(p)))
                        }
                    }
                }
            }

            // прозорість: 5 кроків, як у tldraw
            val steps = listOf(0.1f, 0.25f, 0.5f, 0.75f, 1f)
            val current = steps.indexOfFirst { it >= st.opacity - 0.01f }.coerceAtLeast(0)
            OpacitySlider(theme, current) { i -> editor.applyStyle { it.copy(opacity = steps[i]) } }

            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = theme.divider)
            Row {
                for (f in Fill.entries) Btn(theme, selected = st.fill == f, soft = true, size = 50.dp,
                    onClick = { editor.applyStyle { it.copy(fill = f) } }) { FillIcon(f, it) }
            }
            Row {
                for (d in Dash.entries) Btn(theme, selected = st.dash == d, soft = true, size = 50.dp,
                    onClick = { editor.applyStyle { it.copy(dash = d) } }) { DashIcon(d, it) }
            }
            Row {
                for (z in StrokeSize.entries) Btn(theme, selected = st.size == z, soft = true, size = 50.dp,
                    onClick = { editor.applyStyle { it.copy(size = z) } }) {
                    Text(z.label, color = it, fontSize = 14.sp, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = theme.divider)
            Row {
                for (f in FontKind.entries) Btn(theme, selected = st.font == f, soft = true, size = 50.dp,
                    onClick = { editor.applyStyle { it.copy(font = f) } }) {
                    Text("Aa", color = it, fontSize = if (f == FontKind.DRAW) 22.sp else 17.sp, fontFamily = fontFamily(f))
                }
            }
        }
    }
}

/** Тонкий повзунок прозорості з 5 кроками. */
@Composable
private fun OpacitySlider(theme: Theme, index: Int, onPick: (Int) -> Unit) {
    var pos by remember(index) { mutableIntStateOf(index) }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .padding(horizontal = 16.dp)
            .pointerInput(Unit) {
                fun pick(x: Float) = (x / size.width * 4f).roundToInt().coerceIn(0, 4)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pos = pick(down.position.x)
                    down.consume()
                    while (true) {
                        val c = awaitPointerEvent().changes.first()
                        if (!c.pressed) break
                        pos = pick(c.position.x)
                        c.consume()
                    }
                    onPick(pos)
                }
            },
    ) {
        val y = size.height / 2f
        val x = size.width * pos / 4f
        val track = 4.dp.toPx()
        drawLine(theme.hover, Offset(0f, y), Offset(size.width, y), track, StrokeCap.Round)
        drawLine(theme.muted, Offset(0f, y), Offset(x, y), track, StrokeCap.Round)
        drawCircle(theme.panel, 9.dp.toPx(), Offset(x, y))
        drawCircle(theme.text, 7.dp.toPx(), Offset(x, y))
    }
}

@Composable
private fun Toolbar(editor: EditorState, theme: Theme, moreOpen: Boolean, onImage: () -> Unit, onMore: () -> Unit) {
    Panel(theme) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            for (t in ToolItem.main + editor.slotItem) {
                Btn(theme, selected = editor.item == t, onClick = { if (t == ToolItem.IMAGE) onImage() else editor.selectTool(t) }) {
                    ToolIcon(t, it)
                }
            }
            Btn(theme, selected = moreOpen, soft = true, onClick = onMore) { Ico(Ic.CHEVRON_UP, it) }
        }
    }
}

@Composable
private fun MoreTools(editor: EditorState, theme: Theme, onPick: (ToolItem) -> Unit) {
    Panel(theme) {
        Column(Modifier.padding(4.dp)) {
            for (row in ToolItem.overflow.chunked(5)) {
                Row {
                    for (t in row) Btn(theme, selected = editor.item == t, size = 44.dp, onClick = { onPick(t) }) { ToolIcon(t, it) }
                }
            }
        }
    }
}

@Composable
private fun ZoomPanel(editor: EditorState, theme: Theme, modifier: Modifier) {
    var menu by remember { mutableStateOf(false) }
    Panel(theme, modifier) {
        Row(Modifier.padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn(theme, size = 34.dp, onClick = editor::zoomOut) { Ico(Ic.MINUS, it, 18.dp) }
            Box {
                Box(
                    Modifier.height(34.dp).width(52.dp).clip(RoundedCornerShape(8.dp)).clickable { menu = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${(editor.zoom * 100).roundToInt()}%", color = theme.text, fontSize = 13.sp, fontFamily = InterFamily, fontWeight = FontWeight.Medium)
                }
                Menu(theme, menu, { menu = false }) {
                    MenuRow(theme, "Збільшити") { editor.zoomIn() }
                    MenuRow(theme, "Зменшити") { editor.zoomOut() }
                    MenuRow(theme, "Масштаб 100%") { menu = false; editor.resetZoom() }
                    MenuRow(theme, "Показати все") { menu = false; editor.zoomToFit() }
                    if (editor.selected.isNotEmpty()) MenuRow(theme, "Показати виділене") { menu = false; editor.zoomToSelection() }
                }
            }
            Btn(theme, size = 34.dp, onClick = editor::zoomIn) { Ico(Ic.PLUS, it, 18.dp) }
        }
    }
}
