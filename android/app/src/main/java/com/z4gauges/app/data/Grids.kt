package com.z4gauges.app.data

/** How a place in a grid shows its gauge. [MAIN] is a large dial that also tells the state of the oil. */
enum class Place { MAIN, DIAL, NUMBER, TILE, SMALL }

/** What a gauge looks like, for the list of gauges. */
enum class Look(val label: String) { DIAL("Dial"), BAR("Number and bar"), NUMBER("Number"), LEVEL("Level"), LIST("List"), WORD("Word"), PICTURE("Picture"), BUTTONS("Buttons") }

/** The user's choice for a gauge: numbers, or a round scale. */
enum class Style(val label: String) { DIGITAL("Digital"), ANALOG("Analog") }

/** False for gauges that have only one look. */
val Metric.hasStyles get() = when (this) {
    Metric.MUSIC, Metric.CAR, Metric.WEATHER, Metric.G_FORCE, Metric.GEAR, Metric.GEAR_MODE, Metric.DRIVE_MODE -> false
    else -> true
}

private val Place.round get() = this == Place.MAIN || this == Place.DIAL

/** What [m] is here until the user chooses. Boost and speed are easier to follow on a dial, so they are dials in a tile's place too. */
fun Place.usualStyle(m: Metric) = if (round || this == Place.TILE && (m == Metric.BOOST || m == Metric.SPEED)) Style.ANALOG else Style.DIGITAL

/** The kind of place [m] is drawn as: a dial can also be in the place of a tile or a number. The car has the frame of a dial. A small place has room only for a number. */
fun Place.drawnFor(m: Metric, style: Style? = null) =
    if (this != Place.SMALL && !round && (m == Metric.CAR || m.hasStyles && (style ?: usualStyle(m)) == Style.ANALOG)) Place.DIAL else this

/** True for numbers in the frame of a dial. */
fun Place.isDigitalDial(m: Metric, style: Style?) = round && m.hasStyles && style == Style.DIGITAL

/** How [m] looks in this place. Must tell the same as what the gauge screens draw. */
fun Place.look(m: Metric, style: Style? = null): Look {
    val place = drawnFor(m, style)
    val round = place.round
    return when {
        m == Metric.MUSIC -> Look.BUTTONS
        m == Metric.CAR -> Look.PICTURE
        m == Metric.GEAR || m == Metric.DRIVE_MODE && place != Place.SMALL -> Look.LIST
        m.wordOnly -> Look.WORD
        isDigitalDial(m, style) -> if (m == Metric.ENERGY) Look.LEVEL else Look.NUMBER
        round || m == Metric.G_FORCE -> Look.DIAL
        place == Place.SMALL -> Look.NUMBER
        m.isLevel || m == Metric.ENERGY -> Look.LEVEL
        place == Place.NUMBER -> Look.NUMBER
        m == Metric.WEATHER -> Look.PICTURE
        else -> Look.BAR
    }
}

/** From the middle of a dial to the upright side of its eight-sided frame, compared to the size of the dial. */
private const val HALF_FRAME = 0.453f

/** A dial that is moved sideways by [shift] from the middle of its place and has the size [side]. */
data class Attached(val shift: Float, val side: Float)

/** A place in a grid of 12 columns and 12 rows. */
data class Cell(val place: Place, val x: Float, val y: Float, val w: Float, val h: Float)

private fun cell(place: Place, x: Number, y: Number, w: Number, h: Number) = Cell(place, x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat())

/** [count] equal places side by side, from column [x] on. */
private fun row(place: Place, count: Int, y: Number, h: Number, x: Float = 0f) =
    List(count) { cell(place, x + it * (12f - x) / count, y, (12f - x) / count, h) }

/** A triple gauge above [count] dials. The middles of the outer dials are [apart] columns from the big one, which depends on the shape of the screen. */
private fun tripleOver(count: Int, apart: Float) =
    listOf(cell(Place.MAIN, 4, 0, 4, 7.2f), cell(Place.DIAL, 4.6f - apart, 0.85f, 2.8f, 5.5f), cell(Place.DIAL, 4.6f + apart, 0.85f, 2.8f, 5.5f)) + row(Place.DIAL, count, 7.2f, 4.8f)

/**
 * The templates for a page: where its gauges are. The order of [cells] is the order of a dashboard's gauges,
 * the most important first. The names of the entries are saved, so they must stay the same.
 * [phoneCells] replaces [cells] on a phone; a place that is null there is not shown. [revBar] puts a bar for the revs on top.
 */
enum class Grid(val title: String, val cells: List<Cell>, private val phoneCells: List<Cell?> = cells, val revBar: Boolean = false) {
    CENTRE("Centre dial", listOf(
        cell(Place.MAIN, 3, 0, 6, 12),
        cell(Place.TILE, 0, 0, 3, 6), cell(Place.TILE, 9, 0, 3, 6), cell(Place.TILE, 0, 6, 3, 6), cell(Place.TILE, 9, 6, 3, 6),
    )),
    FIVE("Five dials", listOf(
        cell(Place.MAIN, 3, 0, 6, 12),
        cell(Place.DIAL, 0, 0, 3, 6), cell(Place.DIAL, 9, 0, 3, 6), cell(Place.DIAL, 0, 6, 3, 6), cell(Place.DIAL, 9, 6, 3, 6),
    )),
    /** Up and down by turns, so that the dials are larger than in two rows of two. Only their empty corners overlap. */
    FOUR("Four dials", List(4) { cell(Place.DIAL, it * 2.8f, if (it % 2 == 0) 0 else 4.76f, 3.6f, 7.24f) }),
    SIX_DIALS("Six dials", row(Place.DIAL, 3, 0, 6) + row(Place.DIAL, 3, 6, 6)),
    TRACK(
        "Rev bar",
        row(Place.DIAL, 3, 0, 10).mapIndexed { i, c -> if (i == 1) c.copy(place = Place.NUMBER) else c } + row(Place.SMALL, 5, 10, 2),
        listOf(cell(Place.DIAL, 0, 0, 5, 12), cell(Place.NUMBER, 5, 0, 7, 9), null) + row(Place.SMALL, 3, 9, 3, x = 5f) + listOf(null, null),
        revBar = true,
    ),
    REV_SIX("Rev bar and six", row(Place.DIAL, 3, 0, 6) + row(Place.DIAL, 3, 6, 6), revBar = true),
    /** The dials on both sides reach the edge of the one in the middle, which is drawn on top of their empty corners. */
    TRIPLE("Triple gauge", listOf(cell(Place.MAIN, 3, 0, 6, 12), cell(Place.DIAL, 0, 0, 3.63f, 12), cell(Place.DIAL, 8.37f, 0, 3.63f, 12))),
    TRIPLE_FOUR("Triple and four", listOf(
        cell(Place.MAIN, 3, 0, 6, 9.5f), cell(Place.DIAL, 0.5f, 0, 3.63f, 9.5f), cell(Place.DIAL, 7.87f, 0, 3.63f, 9.5f),
    ) + row(Place.SMALL, 4, 9.5f, 2.5f)),
    TRIPLE_DIALS("Triple + 4 dials", tripleOver(4, 2.54f), tripleOver(4, 2.8f)),
    TRIPLE_THREE("Triple + 3 dials", tripleOver(3, 2.54f), tripleOver(3, 2.8f)),
    SIDE("Side dial", listOf(cell(Place.MAIN, 0, 0, 6, 12)) + row(Place.TILE, 2, 0, 6, x = 6f) + row(Place.TILE, 2, 6, 6, x = 6f)),
    SEVEN("Dial and six", listOf(cell(Place.MAIN, 3, 0, 6, 12)) + listOf(0, 4, 8).flatMap { y -> listOf(0, 9).map { x -> cell(Place.TILE, x, y, 3, 4) } }),
    TWIN("Twin dials", listOf(cell(Place.MAIN, 0, 0, 6, 9.5f), cell(Place.DIAL, 6, 0, 6, 9.5f)) + row(Place.SMALL, 4, 9.5f, 2.5f)),
    THREE("Three dials", row(Place.DIAL, 3, 0, 8) + row(Place.TILE, 4, 8, 4)),
    SIX("Six tiles", row(Place.TILE, 3, 0, 6) + row(Place.TILE, 3, 6, 6)),
    EIGHT("Eight tiles", row(Place.TILE, 4, 0, 6) + row(Place.TILE, 4, 6, 6));

    /** True when one of the dials tells the state of the oil and the connection. */
    val hasMain = cells.any { it.place == Place.MAIN }

    /** The places on this kind of screen, each with its number. */
    fun shown(phone: Boolean): List<Pair<Int, Cell>> = (if (phone) phoneCells else cells).mapIndexedNotNull { i, c -> c?.let { i to it } }

    /**
     * The size and move of the dial in place number [slot], when it is beside the main dial: attached to it, as in the triple gauge,
     * and as large as fits in its rows. Null for anything else. [column] and [row] are the size of a cell, and [gap] is the space between places.
     */
    fun attached(slot: Int, metric: Metric, column: Float, row: Float, gap: Float, style: Style? = null): Attached? {
        val c = cells[slot]
        val main = cells.firstOrNull { it.place == Place.MAIN }
        if (main == null || this == TWIN || c.place.drawnFor(metric, style) != Place.DIAL) return null
        if (c.y >= main.y + main.h || c.y + c.h <= main.y) return null // below or above it
        val right = c.x == main.x + main.w
        if (!right && c.x + c.w != main.x) return null
        fun side(of: Cell) = minOf(of.w * column, of.h * row) - gap
        val dx = kotlin.math.abs(c.x + c.w / 2 - main.x - main.w / 2) * column
        val dy = kotlin.math.abs(c.y + c.h / 2 - main.y - main.h / 2) * row
        // How far the middles are when the frames touch with their upright or their slanted sides. A little less hides the seam, but not the scale.
        fun touch(side: Float): Float {
            val reach = (side(main) + side) * HALF_FRAME - side * 0.02f
            return minOf(reach, reach * 1.4142f - dy)
        }
        // The frame may fill the height of the place, but not go past its outer edge.
        val outer = dx + (c.w * column - gap) / 2
        val least = side(c)
        val most = maxOf(least, (c.h * row - gap) / (2 * HALF_FRAME))
        val size = (0..20).map { most + (least - most) * it / 20 }.firstOrNull { touch(it) + it * HALF_FRAME <= outer } ?: least
        return Attached((dx - touch(size)).coerceAtLeast(0f) * if (right) -1 else 1, size)
    }

    /**
     * The place of the tile that shares its column beside the main dial with the music gauge in [slot], or null. The music needs little height,
     * so that tile gets the rest. A dial would not get larger from it.
     */
    fun besideMusic(slot: Int, drawn: (Int) -> Place): Int? {
        val c = cells[slot]
        if (c.place != Place.TILE || cells.none { it.place == Place.MAIN }) return null
        fun tile(match: (Cell) -> Boolean) = cells.indices.firstOrNull { it != slot && cells[it].x == c.x && cells[it].w == c.w && match(cells[it]) && drawn(it) == Place.TILE }
        return tile { it.y == c.y + c.h } ?: tile { it.y + it.h == c.y }
    }

    /** How [metric] looks in place number [slot]. A phone's low places have room for the driving mode in use, but not for the list of modes. */
    fun look(slot: Int, metric: Metric, phone: Boolean, style: Style? = null): Look {
        val low = phone && cells[slot].h < if (revBar) 6.1f else 5.6f
        return if (low && metric == Metric.DRIVE_MODE) Look.WORD else cells[slot].place.look(metric, style)
    }

    fun fits(slot: Int, metric: Metric) = metric.small || cells[slot].place != Place.SMALL

    /** Fills the places with [wanted], in that order, leaving out what does not fit. */
    fun fill(wanted: List<Metric>): List<Metric> {
        val left = (wanted + Metric.entries).distinct().toMutableList()
        return cells.indices.map { slot -> left.first { fits(slot, it) }.also { left -= it } }
    }
}
