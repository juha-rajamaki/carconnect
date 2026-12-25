package com.z4gauges.app.data

/** How a place in a grid shows its gauge. [MAIN] is a large dial that also tells the state of the oil. */
enum class Place { MAIN, DIAL, NUMBER, TILE, SMALL }

/** What a gauge looks like, for the list of gauges. */
enum class Look(val label: String) { DIAL("Dial"), BAR("Number and bar"), NUMBER("Number"), LEVEL("Level"), LIST("List"), WORD("Word"), PICTURE("Picture"), BUTTONS("Buttons") }

/** Boost is easier to follow on a dial than as a number with a bar, so it is a dial in a tile's place too. */
fun Place.drawnFor(m: Metric) = if (this == Place.TILE && m == Metric.BOOST) Place.DIAL else this

/** How [m] looks in this place. Must tell the same as what the gauge screens draw. */
fun Place.look(m: Metric): Look {
    val place = drawnFor(m)
    val round = place == Place.MAIN || place == Place.DIAL
    return when {
        m == Metric.MUSIC -> Look.BUTTONS
        m == Metric.CAR -> Look.PICTURE
        m == Metric.GEAR || m == Metric.DRIVE_MODE && place != Place.SMALL -> Look.LIST
        m.wordOnly -> Look.WORD
        round || m == Metric.G_FORCE -> Look.DIAL
        place == Place.SMALL -> Look.NUMBER
        m.isLevel || m == Metric.ENERGY -> Look.LEVEL
        place == Place.NUMBER -> Look.NUMBER
        m == Metric.WEATHER -> Look.PICTURE
        else -> Look.BAR
    }
}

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

    /** How [metric] looks in place number [slot]. A phone's low places have room for the driving mode in use, but not for the list of modes. */
    fun look(slot: Int, metric: Metric, phone: Boolean): Look {
        val low = phone && cells[slot].h < if (revBar) 6.1f else 5.6f
        return if (low && metric == Metric.DRIVE_MODE) Look.WORD else cells[slot].place.look(metric)
    }

    fun fits(slot: Int, metric: Metric) = metric.small || cells[slot].place != Place.SMALL

    /** Fills the places with [wanted], in that order, leaving out what does not fit. */
    fun fill(wanted: List<Metric>): List<Metric> {
        val left = (wanted + Metric.entries).distinct().toMutableList()
        return cells.indices.map { slot -> left.first { fits(slot, it) }.also { left -= it } }
    }
}
