package com.z4gauges.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.z4gauges.app.ui.Theme
import com.z4gauges.app.ui.Z4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ThemeTest {
    private fun contrast(a: Color, b: Color): Float {
        val (x, y) = listOf(a.luminance(), b.luminance()).sorted()
        return (y + 0.05f) / (x + 0.05f)
    }
    private fun distance(a: Color, b: Color) = abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue)

    @Test fun everyThemeIsEasyToRead() {
        for (t in Theme.entries) {
            for (c in listOf(t.main, t.second)) { assertTrue("$t dark text", contrast(c, Z4.Ground) > 6f); assertTrue("$t on a gauge", contrast(c, t.face) > 6f) }
            for (c in listOf(t.light, t.dark, t.face, t.button)) { assertTrue("$t text", contrast(Z4.White, c) > 7f); assertTrue("$t labels", contrast(Z4.Grey, c) > 4.5f) }
            assertTrue("$t main and cold", distance(t.main, t.second) > 0.6f)
            assertTrue("$t cold and no data", distance(t.second, Z4.Grey) > 0.35f)
            assertTrue("$t warning", contrast(t.alert, t.face) > 5f)
            for (c in listOf(t.main, t.second)) assertTrue("$t looks like a warning", distance(c, t.alert) > 0.5f)
        }
    }

    @Test fun savedNamesAreFound() {
        for (t in Theme.entries) assertEquals(t, Theme.named(t.name))
        assertEquals(Theme.RACE, Theme.named(null)); assertEquals(Theme.RACE, Theme.named("GONE")); assertEquals(Theme.PURPLE, Theme.named("BLUE"))
        assertEquals(Theme.entries.size, Theme.entries.map { it.title }.toSet().size)
    }
}
