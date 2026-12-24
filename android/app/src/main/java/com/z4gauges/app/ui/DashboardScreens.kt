package com.z4gauges.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.z4gauges.app.Live
import com.z4gauges.app.data.DashboardEditor
import com.z4gauges.app.data.Dashboards
import com.z4gauges.app.data.EditStep
import com.z4gauges.app.data.Metric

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
        if (main) Z4.Yellow else Z4.Button, if (main) Z4.Ground else if (enabled) Z4.White else Z4.Grey, 12.dp, enabled, onClick,
    )
}

/** Everything a gauge can show, with the value the car gives right now. */
@Composable
fun PickScreen(live: Live, editor: DashboardEditor, slot: Int, modifier: Modifier) {
    val compact = LocalCompact.current
    val gap = if (compact) 8.dp else 12.dp
    val chosen = editor.shown.gauges[slot]
    val units = LocalUnits.current
    Page(modifier, "Change ${chosen.name(units).replaceFirstChar { it.lowercase() }}", {
        PageButton("Reset all") { editor.reset() }
        PageButton("Cancel") { editor.back() }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(gap)) {
            Metric.entries.filter { editor.page.fits(slot, it) }.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().height(if (compact) 54.dp else 72.dp), Arrangement.spacedBy(gap)) {
                    row.forEach { m ->
                        val on = m == chosen
                        val v = m.value(live)
                        Row(
                            Modifier.weight(1f).fillMaxHeight().clip(CutShape(12.dp)).background(if (on) Z4.Yellow else Z4.Button)
                                .selectable(on, role = Role.RadioButton) { editor.put(slot, m) }.padding(horizontal = if (compact) 14.dp else 22.dp),
                            Arrangement.SpaceBetween, Alignment.CenterVertically,
                        ) {
                            val ink = if (on) Z4.Ground else Z4.White
                            Label(m.name(units), if (compact) 20 else 28, color = ink)
                            val text = when {
                                v != null -> if (m.unit == "h:mm") m.text(v) else "${m.text(v, units = units)} ${units.name(m.unit)}"
                                m == Metric.MUSIC -> "Buttons"
                                m == Metric.LAUNCH -> "Not timed yet"
                                m == Metric.FUEL_USE && live.now.fuelRate != null -> "After ${units.text(0.5f, "km", 1)} ${units.name("km")}"
                                else -> "No data"
                            }
                            UnitText(text, if (compact) 17 else 22, color = if (on) Z4.Ground else if (v == null) Z4.Grey else Z4.Cyan)
                        }
                    }
                }
            }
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
                        .border(if (on) 4.dp else 2.dp, if (on) Z4.Yellow else Z4.Line, shape),
                    Arrangement.spacedBy(if (compact) 8.dp else 12.dp), Alignment.CenterVertically,
                ) {
                    val units = LocalUnits.current
                    val gauges = (if (on) editor.shown else b).gauges.joinToString { it.name(units) }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = "Use this dashboard", role = Role.Button) { editor.use(i) }
                            .padding(start = if (compact) 16.dp else 26.dp),
                        Arrangement.Center,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Title(b.name, if (compact) 22 else 34, Modifier.alignByBaseline())
                            if (on) UnitText("In use", if (compact) 16 else 22, Modifier.alignByBaseline(), Z4.Yellow)
                        }
                        Label(gauges, if (compact) 16 else 22, lines = 1)
                    }
                    val button = Modifier.width(if (compact) 88.dp else 136.dp).height(if (compact) 48.dp else 64.dp)
                    val size = if (compact) 17 else 23
                    if (step.deleting == i) {
                        CutButton("Delete", button.semantics { contentDescription = "Delete ${b.name} for good" }, size, Z4.Red, Z4.Ground, 12.dp) { editor.delete(i) }
                        CutButton("Keep", button, size, corner = 12.dp) { editor.back() }
                    } else {
                        if (!on) CutButton("Use", button.semantics { contentDescription = "Use ${b.name}" }, size, Z4.Yellow, Z4.Ground, 12.dp) { editor.use(i) }
                        CutButton("Edit", button.semantics { contentDescription = "Edit ${b.name}" }, size, corner = 12.dp) { editor.editBoard(i) }
                        CutButton("Rename", button.semantics { contentDescription = "Rename ${b.name}" }, size, corner = 12.dp) { editor.go(EditStep.Name(i, b.name)) }
                        if (boards.all.size > 1)
                            CutButton("Delete", button.semantics { contentDescription = "Delete ${b.name}" }, size, ink = Z4.Red, corner = 12.dp) { editor.go(EditStep.Boards(i)) }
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
    val focus = remember { FocusRequester() }
    var field by remember { mutableStateOf(TextFieldValue(step.text, TextRange(step.text.length))) }
    val ok = editor.canSaveName(step)
    LaunchedEffect(Unit) { focus.requestFocus() }
    val taken = editor.saved.taken(step.text, step.board)
    // The title tells about a taken name, because the keyboard can cover the line below the field on a phone.
    Page(modifier, if (taken) "Name already in use" else if (step.board == null) "Name the dashboard" else "Rename dashboard", {
        PageButton("Save", main = ok, enabled = ok) { editor.saveName() }
        PageButton("Cancel") { editor.back() }
    }) {
        val shape = CutShape(16.dp)
        BasicTextField(
            field,
            {
                editor.type(it.text)
                val kept = (editor.step as? EditStep.Name)?.text ?: it.text
                // Dropping the unfinished word is only needed when the text was cut.
                field = if (kept == it.text) it else TextFieldValue(kept, TextRange(minOf(it.selection.end, kept.length)))
            },
            Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Dashboard name" }.clip(shape).background(Z4.Face)
                .border(3.dp, Z4.Cyan, shape).padding(24.dp, if (compact) 12.dp else 20.dp),
            textStyle = titleStyle(if (compact) 28 else 44), singleLine = true, cursorBrush = SolidColor(Z4.Yellow),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { editor.saveName() }),
        )
        Label("For example Track, Winter or Trip", if (compact) 20 else 26)
    }
}
