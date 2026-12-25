package com.z4gauges.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.z4gauges.app.Adapter
import com.z4gauges.app.data.Car
import com.z4gauges.app.data.FuelUnit
import com.z4gauges.app.data.Grid
import com.z4gauges.app.data.Page
import com.z4gauges.app.data.Units

enum class SettingsTab(val title: String) { GAUGES("Gauges"), THEME("Theme"), CAR("Car"), ADAPTER("Adapter"), UNITS("Units") }

@Composable
fun SettingsScreen(
    modifier: Modifier, tab: SettingsTab, open: (SettingsTab) -> Unit, cars: List<Car>, chosen: Car, choose: (Car) -> Unit, units: Units, use: (Units) -> Unit, adapter: Adapter, useAdapter: (Adapter) -> Unit, useTheme: (Theme) -> Unit,
    ownText: String, onText: (String) -> Unit, gridOf: (Page) -> Grid, onEdit: (Page) -> Unit, onDone: () -> Unit,
) {
    val compact = LocalCompact.current
    val gap = if (compact) 10.dp else 16.dp
    var writing by rememberSaveable { mutableStateOf(false) }
    if (writing) {
        OwnTextScreen(modifier, ownText, { onText(it); writing = false }) { writing = false }
        return
    }
    Column(modifier.padding(if (compact) 12.dp else 24.dp, if (compact) 12.dp else 20.dp), Arrangement.spacedBy(if (compact) 12.dp else 20.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Title("Settings", if (compact) 30 else 52)
            CutButton("Done", Modifier.size(if (compact) 130.dp else 180.dp, if (compact) 48.dp else 60.dp), if (compact) 20 else 24, corner = 12.dp, onClick = onDone)
        }
        Row(Modifier.fillMaxWidth().height(if (compact) 50.dp else 68.dp).selectableGroup(), Arrangement.spacedBy(if (compact) 6.dp else 12.dp)) {
            SettingsTab.entries.forEach { t ->
                val on = t == tab
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CutShape(if (compact) 12.dp else 16.dp)).fill(if (on) Z4.Main else Z4.Button).selectable(on, role = Role.Tab) { open(t) },
                    Alignment.Center,
                ) { Title(t.title, if (compact) 20 else 26, color = if (on) Z4.Ground else Z4.White) }
            }
        }
        // Each tab starts from its top.
        key(tab) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (tab == SettingsTab.GAUGES) PageCards(gridOf, onEdit)
                else if (tab == SettingsTab.THEME) Themes(useTheme)
                else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(gap)) {
                    when (tab) {
                        SettingsTab.CAR -> {
                            OwnText(ownText) { writing = true }
                            Cars(cars, chosen, choose)
                        }
                        SettingsTab.ADAPTER -> {
                            Choice("Adapter in the car", Adapter.entries.map { it.short }, adapter.ordinal, Modifier.fillMaxWidth()) { useAdapter(Adapter.entries[it]) }
                            Label("CX: OBDLink CX with Bluetooth, for the Z4 and the G20.", if (compact) 18 else 26, lines = 2)
                            Label("MHD: MHD Wi-Fi adapter, only for the Z4 with the N54. Join its Wi-Fi first.", if (compact) 18 else 26, lines = 2)
                        }
                        else -> {
                            val wide = Modifier.fillMaxWidth()
                            Choice("Speed and distance", listOf("km/h", "mph"), if (units.miles) 1 else 0, wide) { i -> use(units.copy(miles = i == 1)) }
                            Choice("Temperature", listOf("°C", "°F"), if (units.fahrenheit) 1 else 0, wide) { i -> use(units.copy(fahrenheit = i == 1)) }
                            Choice("Pressure", listOf("bar", "psi"), if (units.psi) 1 else 0, wide) { i -> use(units.copy(psi = i == 1)) }
                            Choice("Fuel use", listOf("l/100", "mpg US", "mpg UK"), units.fuel.ordinal, wide) { i -> use(units.copy(fuel = FuelUnit.entries[i])) }
                        }
                    }
                }
            }
        }
    }
}

/** The pages with the grid each one uses now. Tapping one opens it for editing. */
@Composable
private fun PageCards(gridOf: (Page) -> Grid, onEdit: (Page) -> Unit) {
    val compact = LocalCompact.current
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(if (compact) 10.dp else 16.dp)) {
        Page.entries.forEach { page ->
            val grid = gridOf(page)
            val shape = CutShape(if (compact) 14.dp else 20.dp)
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(shape).background(Z4.Face).border(2.dp, Z4.Line, shape)
                    .clickable(role = Role.Button) { onEdit(page) }.clearAndSetSemantics { contentDescription = "Edit ${page.title} gauges, ${grid.title}"; role = Role.Button; onClick { onEdit(page); true } }
                    .padding(if (compact) 14.dp else 24.dp),
                Arrangement.spacedBy(if (compact) 8.dp else 14.dp),
            ) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Title(page.title, if (compact) 24 else 36)
                    Label(grid.title, if (compact) 17 else 24)
                }
                Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { GridPicture(grid, Z4.Grey) }
                Box(Modifier.fillMaxWidth().height(if (compact) 40.dp else 60.dp).clip(CutShape(if (compact) 10.dp else 14.dp)).fill(Z4.Main), Alignment.Center) {
                    Title("Edit", if (compact) 20 else 26, color = Z4.Ground)
                }
            }
        }
    }
}

/** Each theme on its own page, with a dial in its colours. */
@Composable
private fun Themes(use: (Theme) -> Unit) {
    val compact = LocalCompact.current
    val gap = if (compact) 10.dp else 16.dp
    Column(Modifier.fillMaxSize().selectableGroup(), Arrangement.spacedBy(gap)) {
        Theme.entries.chunked(4).forEach { row ->
            Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(gap)) {
                row.forEach { t ->
                    val on = t == Z4.theme
                    val shape = CutShape(if (compact) 14.dp else 20.dp)
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(shape).page({ t }).border(if (on) 4.dp else 2.dp, if (on) t.main else t.line, shape).selectable(on, role = Role.RadioButton) { use(t) }.padding(if (compact) 8.dp else 16.dp),
                        Arrangement.spacedBy(if (compact) 4.dp else 10.dp), Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.weight(1f).aspectRatio(1f, true)) { themeSign(t) }
                        Title(t.title, if (compact) 17 else 26, color = if (on) t.main else Z4.White)
                    }
                }
            }
        }
    }
}

/** The user's own text on the gauge pages. Tapping it opens a page for writing. */
@Composable
private fun OwnText(text: String, onWrite: () -> Unit) {
    val compact = LocalCompact.current
    Row(Modifier.fillMaxWidth().height(if (compact) 50.dp else 72.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Label("Text on the gauge pages", if (compact) 20 else 28, Modifier.weight(1f))
        Title(text.ifEmpty { "None" }, if (compact) 22 else 34, color = if (text.isEmpty()) Z4.Grey else Z4.Main)
        CutButton("Change", Modifier.size(if (compact) 130.dp else 180.dp, if (compact) 48.dp else 64.dp).semantics { contentDescription = "Change the text on the gauge pages" }, if (compact) 20 else 26, corner = 12.dp, onClick = onWrite)
    }
}

@Composable
private fun Cars(cars: List<Car>, chosen: Car, choose: (Car) -> Unit) {
    val compact = LocalCompact.current
    val gap = if (compact) 10.dp else 16.dp
    Label(if (cars.size > 1) "Choose the picture of your car" else "Your car", if (compact) 20 else 28)
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(gap)) {
    cars.forEach { car ->
        val on = car == chosen
        val shape = CutShape(if (compact) 14.dp else 20.dp)
        Row(
            Modifier.fillMaxWidth().height(if (compact) 62.dp else 112.dp).clip(shape).background(Z4.Face)
                .border(if (on) 4.dp else 2.dp, if (on) Z4.Main else Z4.Line, shape)
                .selectable(on, role = Role.RadioButton) { choose(car) }.padding(horizontal = if (compact) 20.dp else 32.dp),
            Arrangement.spacedBy(if (compact) 18.dp else 28.dp), Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(if (compact) 24.dp else 36.dp)) {
                val line = size.width * 0.12f
                drawCircle(if (on) Z4.Main else Z4.Grey, (size.width - line) / 2, style = Stroke(line))
                if (on) drawCircle(Z4.Main, size.width * 0.26f)
            }
            Title(car.plate, if (compact) 26 else 40, Modifier.width(if (compact) 130.dp else 200.dp))
            Label(car.color, if (compact) 20 else 28, Modifier.weight(1f))
            Image(painterResource(car.picture), null, Modifier.fillMaxHeight().padding(vertical = if (compact) 6.dp else 10.dp))
        }
    }
    }
}

/** Choices side by side, of which number [chosen] is in use. TalkBack reads [name] with each. */
@Composable
private fun Choice(name: String, options: List<String>, chosen: Int, modifier: Modifier, choose: (Int) -> Unit) {
    val compact = LocalCompact.current
    Row(
        modifier.height(if (compact) 50.dp else 72.dp).selectableGroup(), Arrangement.spacedBy(if (compact) 6.dp else 10.dp), Alignment.CenterVertically,
    ) {
        Label(name, if (compact) 18 else 26, Modifier.weight(1f), lines = 2)
        options.forEachIndexed { i, text ->
            val on = i == chosen
            Box(
                Modifier.width(if (compact) 88.dp else 122.dp).fillMaxHeight().clip(CutShape(if (compact) 10.dp else 14.dp)).fill(if (on) Z4.Main else Z4.Button)
                    .selectable(on, role = Role.RadioButton) { choose(i) }.semantics { contentDescription = "$name: $text" },
                Alignment.Center,
            ) { Title(text, if (compact) 17 else 24, color = if (on) Z4.Ground else Z4.White) }
        }
    }
}
