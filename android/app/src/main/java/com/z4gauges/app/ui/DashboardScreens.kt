package com.z4gauges.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.z4gauges.app.Live
import com.z4gauges.app.data.Dashboard
import com.z4gauges.app.data.DashboardEditor
import com.z4gauges.app.data.Dashboards
import com.z4gauges.app.data.EditStep
import com.z4gauges.app.data.Grid
import com.z4gauges.app.data.Look
import com.z4gauges.app.data.Metric
import com.z4gauges.app.data.Place
import com.z4gauges.app.data.Style
import com.z4gauges.app.data.usualStyle

@Composable
private fun Page(modifier: Modifier, title: String, buttons: @Composable () -> Unit, content: @Composable () -> Unit) {
    val compact = LocalCompact.current
    Column(modifier.padding(if (compact) 12.dp else 24.dp, if (compact) 12.dp else 20.dp), Arrangement.spacedBy(if (compact) 10.dp else 18.dp)) {
        Row(Modifier.fillMaxWidth().height(if (compact) 48.dp else 60.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Title(title, if (compact) 26 else 44, Modifier.weight(1f))
            buttons()
        }
        content()
    }
}

@Composable
private fun PageButton(text: String, main: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val compact = LocalCompact.current
    CutButton(
        text, Modifier.width(if (compact) 140.dp else 210.dp).fillMaxHeight(), if (compact) 18 else 24,
        if (main) Z4.Main else Z4.Button, if (main) Z4.Ground else if (enabled) Z4.White else Z4.Grey, 12.dp, enabled, onClick,
    )
}

/** Everything a gauge can show, with its look in this place and the value the car gives right now. */
@Composable
fun PickScreen(live: Live, editor: DashboardEditor, slot: Int, modifier: Modifier) {
    val compact = LocalCompact.current
    val gap = if (compact) 8.dp else 12.dp
    val chosen = editor.shown.gauges[slot]
    val units = LocalUnits.current
    val car = LocalCar.current
    val place = editor.shown.grid.cells[slot].place
    // Null until the user taps Digital or Analog: until then every gauge keeps its own style.
    var style by remember(slot) { mutableStateOf<Style?>(null) }
    fun styleOf(m: Metric) = style ?: editor.shown.styles[m] ?: place.usualStyle(m)
    Page(modifier, "Change ${chosen.name(units).replaceFirstChar { it.lowercase() }}", {
        // The list shows at once how each gauge looks in the chosen style.
        if (place != Place.SMALL) Row(Modifier.fillMaxHeight().selectableGroup(), Arrangement.spacedBy(4.dp)) {
            Style.entries.forEach { s ->
                val on = s == styleOf(chosen)
                Box(
                    Modifier.width(if (compact) 92.dp else 140.dp).fillMaxHeight().clip(CutShape(12.dp)).fill(if (on) Z4.Main else Z4.Button).selectable(on, role = Role.RadioButton) { style = s },
                    Alignment.Center,
                ) { Title(s.label, if (compact) 18 else 24, color = if (on) Z4.Ground else Z4.White) }
            }
        }
        PageButton("Reset all") { editor.reset() }
        PageButton("Cancel") { editor.back() }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(gap)) {
            Metric.entries.filter { editor.shown.grid.fits(slot, it) }.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().height(if (compact) 54.dp else 72.dp), Arrangement.spacedBy(gap)) {
                    row.forEach { m ->
                        val on = m == chosen
                        val v = m.value(live)
                        Row(
                            Modifier.weight(1f).fillMaxHeight().clip(CutShape(12.dp)).fill(if (on) Z4.Main else Z4.Button)
                                .selectable(on, role = Role.RadioButton) { editor.put(slot, m, style) }.padding(horizontal = if (compact) 14.dp else 22.dp),
                            Arrangement.spacedBy(if (compact) 10.dp else 16.dp), Alignment.CenterVertically,
                        ) {
                            val look = editor.shown.grid.look(slot, m, compact, styleOf(m))
                            Canvas(Modifier.size(if (compact) 24.dp else 36.dp)) { sign(look, if (on) Z4.Ground else Z4.Main) }
                            Column(Modifier.weight(1f)) {
                                Label(m.name(units), if (compact) 18 else 26, color = if (on) Z4.Ground else Z4.White)
                                Label(look.label, if (compact) 14 else 18, color = if (on) Z4.Ground else Z4.Grey)
                            }
                            val text = when {
                                v != null -> if (m.unit == "h:mm" || m.unit.isEmpty()) m.text(v) else "${m.text(v, units = units)} ${units.name(m.unit)}"
                                m == Metric.MUSIC -> ""
                                m == Metric.CAR -> car.shortName
                                m == Metric.LAUNCH -> "Not timed yet"
                                m == Metric.FUEL_USE && live.now.fuelRate != null -> "After ${units.text(0.5f, "km", 1)} ${units.name("km")}"
                                live.now.channels.isEmpty() -> "" // not connected
                                else -> "No data"
                            }
                            UnitText(text, if (compact) 17 else 22, color = if (on) Z4.Ground else if (v == null) Z4.Grey else Z4.Second)
                        }
                    }
                }
            }
        }
    }
}

/** A small sign for [look]. */
private fun DrawScope.sign(look: Look, color: Color) {
    val s = size.minDimension
    val line = Stroke(s * 0.13f)
    fun block(x: Float, y: Float, w: Float, h: Float, faint: Boolean = false) =
        drawRect(if (faint) color.copy(alpha = 0.4f) else color, Offset(x * s, y * s), Size(w * s, h * s))
    /** The number 1. */
    fun one(x: Float, y: Float, h: Float) { block(x, y, h * 0.24f, h); block(x - h * 0.2f, y, h * 0.2f, h * 0.2f) }
    when (look) {
        Look.DIAL -> {
            drawArc(color, 135f, 270f, false, Offset(s * 0.07f, s * 0.12f), Size(s * 0.86f, s * 0.86f), style = line)
            drawLine(color, Offset(s * 0.5f, s * 0.55f), Offset(s * 0.7f, s * 0.35f), s * 0.11f)
        }
        Look.NUMBER -> { one(0.24f, 0.18f, 0.64f); one(0.68f, 0.18f, 0.64f) }
        Look.BAR -> { one(0.28f, 0.04f, 0.52f); one(0.62f, 0.04f, 0.52f); block(0f, 0.74f, 0.62f, 0.22f); block(0.62f, 0.74f, 0.38f, 0.22f, faint = true) }
        Look.LEVEL -> { block(0f, 0.55f, 0.2f, 0.35f); block(0.27f, 0.4f, 0.2f, 0.5f); block(0.54f, 0.25f, 0.2f, 0.65f, faint = true); block(0.81f, 0.1f, 0.19f, 0.8f, faint = true) }
        Look.LIST -> for (i in 0..5) block(i % 3 * 0.36f, 0.16f + i / 3 * 0.38f, 0.28f, 0.3f, faint = i != 1)
        Look.WORD -> { block(0.1f, 0.14f, 0.8f, 0.16f); block(0.42f, 0.14f, 0.16f, 0.74f) }
        Look.PICTURE -> {
            drawRect(color, Offset(s * 0.06f, s * 0.14f), Size(s * 0.88f, s * 0.72f), style = Stroke(s * 0.1f))
            drawCircle(color, s * 0.15f, Offset(s * 0.5f, s * 0.5f))
        }
        Look.BUTTONS -> for (i in 0..2) block(i * 0.36f, 0.3f, 0.28f, 0.4f, faint = i != 1)
    }
}

/** The grids to choose from, each with a small picture of its places. */
@Composable
fun GridScreen(editor: DashboardEditor, modifier: Modifier) {
    val compact = LocalCompact.current
    val gap = if (compact) 10.dp else 16.dp
    Page(modifier, "Choose a grid", { PageButton("Cancel") { editor.back() } }) {
        Column(Modifier.fillMaxSize().selectableGroup(), Arrangement.spacedBy(gap)) {
            val columns = 6
            Grid.entries.chunked(columns).forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(gap)) {
                    row.forEach { grid ->
                        val on = grid == editor.shown.grid
                        val shape = CutShape(if (compact) 14.dp else 20.dp)
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(shape).background(Z4.Face).border(if (on) 4.dp else 2.dp, if (on) Z4.Main else Z4.Line, shape)
                                .selectable(on, role = Role.RadioButton) { editor.use(grid) }.padding(if (compact) 10.dp else 18.dp),
                            Arrangement.spacedBy(if (compact) 5.dp else 12.dp),
                        ) {
                            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                                GridPicture(grid, if (on) Z4.Main else Z4.Grey)
                            }
                            Title(grid.title, if (compact) 14 else 20, color = if (on) Z4.Main else Z4.White)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** A small picture of [grid], in the shape of the space for the gauges on a real page. */
@Composable
fun GridPicture(grid: Grid, color: Color) {
    val compact = LocalCompact.current
    Canvas(Modifier.aspectRatio(if (compact) 1.6f else 1.8f)) { picture(grid, compact, color) }
}

private fun DrawScope.picture(grid: Grid, phone: Boolean, color: Color) {
    val gap = 4.dp.toPx()
    val top = if (grid.revBar) size.height * 0.2f else 0f
    if (grid.revBar) drawRect(color, size = Size(size.width, top - gap))
    val column = (size.width + gap) / 12
    val row = (size.height - top + gap) / 12
    grid.shown(phone).forEach { (_, c) ->
        val at = Offset(c.x * column, top + c.y * row)
        val area = Size(c.w * column - gap, c.h * row - gap)
        when (c.place) {
            Place.MAIN, Place.DIAL -> {
                val line = 5.dp.toPx()
                drawPath(octagon(at + Offset(area.width / 2, area.height / 2), area.minDimension / 2 - line / 2), color, style = Stroke(line))
            }
            Place.NUMBER -> drawRect(color, at, area)
            Place.TILE, Place.SMALL -> drawRect(color.copy(alpha = 0.55f), at, area)
        }
    }
}

/** The saved dashboards: use, edit, rename or delete one, or save the gauges on screen as a new one. */
@Composable
fun BoardsScreen(editor: DashboardEditor, step: EditStep.Boards, modifier: Modifier) {
    val compact = LocalCompact.current
    val boards = editor.saved
    Page(modifier, "Dashboards", {
        PageButton("Save as new", main = true, enabled = boards.all.size < Dashboards.MOST) { editor.go(EditStep.Name(null, "")) }
        PageButton("Back") { editor.back() }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(if (compact) 8.dp else 14.dp)) {
            boards.all.forEachIndexed { i, b ->
                val on = i == boards.used
                val shape = CutShape(16.dp)
                Row(
                    Modifier.fillMaxWidth().height(if (compact) 68.dp else 104.dp).clip(shape).background(Z4.Face)
                        .border(if (on) 4.dp else 2.dp, if (on) Z4.Main else Z4.Line, shape),
                    Arrangement.spacedBy(if (compact) 8.dp else 12.dp), Alignment.CenterVertically,
                ) {
                    val units = LocalUnits.current
                    val gauges = (if (on) editor.shown else b).let { d -> d.grid.title + ": " + d.gauges.joinToString { it.name(units) } }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = "Use this dashboard", role = Role.Button) { editor.use(i) }
                            .padding(start = if (compact) 16.dp else 26.dp),
                        Arrangement.Center,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Title(b.name, if (compact) 22 else 34, Modifier.alignByBaseline())
                            if (on) UnitText("In use", if (compact) 16 else 22, Modifier.alignByBaseline(), Z4.Main)
                        }
                        Label(gauges, if (compact) 16 else 22, lines = 1)
                    }
                    val button = Modifier.width(if (compact) 88.dp else 136.dp).height(if (compact) 48.dp else 64.dp)
                    val size = if (compact) 17 else 23
                    if (step.deleting == i) {
                        CutButton("Delete", button.semantics { contentDescription = "Delete ${b.name} for good" }, size, Z4.Alert, Z4.Ground, 12.dp) { editor.delete(i) }
                        CutButton("Keep", button, size, corner = 12.dp) { editor.back() }
                    } else {
                        if (!on) CutButton("Use", button.semantics { contentDescription = "Use ${b.name}" }, size, Z4.Main, Z4.Ground, 12.dp) { editor.use(i) }
                        CutButton("Edit", button.semantics { contentDescription = "Edit ${b.name}" }, size, corner = 12.dp) { editor.editBoard(i) }
                        CutButton("Rename", button.semantics { contentDescription = "Rename ${b.name}" }, size, corner = 12.dp) { editor.go(EditStep.Name(i, b.name)) }
                        if (boards.all.size > 1)
                            CutButton("Delete", button.semantics { contentDescription = "Delete ${b.name}" }, size, ink = Z4.Alert, corner = 12.dp) { editor.go(EditStep.Boards(i)) }
                    }
                    Box(Modifier.width(if (compact) 4.dp else 8.dp))
                }
            }
        }
    }
}

/** The name field is at the top, so the keyboard does not cover it. */
@Composable
fun NameScreen(editor: DashboardEditor, step: EditStep.Name, modifier: Modifier) {
    val compact = LocalCompact.current
    val ok = editor.canSaveName(step)
    val taken = editor.saved.taken(step.text, step.board)
    // The title tells about a taken name, because the keyboard can cover the line below the field on a phone.
    Page(modifier, if (taken) "Name already in use" else if (step.board == null) "Name the dashboard" else "Rename dashboard", {
        PageButton("Save", main = ok, enabled = ok) { editor.saveName() }
        PageButton("Cancel") { editor.back() }
    }) {
        WritingField("Dashboard name", step.text, { editor.type(it); (editor.step as? EditStep.Name)?.text ?: it }) { editor.saveName() }
        Label("For example Track, Winter or Trip", if (compact) 20 else 26)
    }
}

/** One line of text, ready for typing. [accept] gets what was typed and returns as much of it as is kept. */
@Composable
private fun WritingField(name: String, start: String, accept: (String) -> String, onDone: () -> Unit) {
    val compact = LocalCompact.current
    val focus = remember { FocusRequester() }
    var field by remember { mutableStateOf(TextFieldValue(start, TextRange(start.length))) }
    val shape = CutShape(16.dp)
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        field,
        {
            val kept = accept(it.text)
            // Dropping the unfinished word is only needed when the text was cut.
            field = if (kept == it.text) it else TextFieldValue(kept, TextRange(minOf(it.selection.end, kept.length)))
        },
        Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = name }.clip(shape).background(Z4.Face)
            .border(3.dp, Z4.Second, shape).padding(24.dp, if (compact) 12.dp else 20.dp),
        textStyle = titleStyle(if (compact) 28 else 44), singleLine = true, cursorBrush = SolidColor(Z4.Main),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
    )
}

/** Writing the user's own text for the gauge pages. An empty one takes it away. */
@Composable
fun OwnTextScreen(modifier: Modifier, now: String, onSave: (String) -> Unit, onCancel: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(now) }
    BackHandler(onBack = onCancel)
    Page(modifier, "Text on the gauge pages", {
        PageButton("Save", main = true) { onSave(text) }
        PageButton("Cancel") { onCancel() }
    }) {
        WritingField("Text on the gauge pages", text, { Dashboard.cleanName(it).also { kept -> text = kept } }) { onSave(text) }
        Label("At most ${Dashboard.NAME_LENGTH} characters. Leave it empty for no text.", if (LocalCompact.current) 20 else 26)
    }
}
