package com.z4gauges.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The screens with gauges the user can change, each with its own dashboards. [gauges] are the original ones.
 * Daily and Sport: the big gauge, then top left, top right, bottom left and bottom right.
 * Track: left, middle and right, then the small ones from left to right.
 */
enum class Page(val title: String, val key: String, val gauges: List<Metric>) {
    DAILY("Daily", "dashboards", listOf(Metric.RPM, Metric.BATTERY, Metric.WEATHER, Metric.FUEL_LEVEL, Metric.MUSIC)),
    SPORT("Sport", "sport", listOf(Metric.BOOST, Metric.RPM, Metric.OIL, Metric.INTAKE, Metric.PEAK_BOOST)),
    TRACK("Track", "track", listOf(
        Metric.BOOST, Metric.SPEED, Metric.G_FORCE, Metric.LAUNCH, Metric.PEAK_BOOST, Metric.PEAK_RPM, Metric.OIL, Metric.COOLANT,
    ));

    fun fits(slot: Int, metric: Metric) = metric.small || this != TRACK || slot < 3
    fun accepts(all: List<Metric>) = all.size == gauges.size && all.toSet().size == all.size && all.withIndex().all { (i, m) -> fits(i, m) }

    /**
     * Puts [metric] in [slot]. If it is already shown elsewhere, the two change places. When the old gauge
     * is too large for that place, a gauge that is not shown yet goes there instead.
     */
    fun put(all: List<Metric>, slot: Int, metric: Metric): List<Metric> {
        val from = all.indexOf(metric)
        val old = all[slot]
        val other = if (from < 0 || fits(from, old)) old else (gauges + Metric.entries).first { it !in all && fits(from, it) }
        return all.mapIndexed { i, m -> if (i == slot) metric else if (i == from) other else m }
    }
}

/** A named set of gauges for one [Page]. */
data class Dashboard(val name: String, val gauges: List<Metric>) {
    companion object {
        const val NAME_LENGTH = 16
        fun cleanName(text: String) = text.filterNot { it.isISOControl() }.take(NAME_LENGTH).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }
    }
}

/** The saved dashboards of a page, never empty, and which of them is in use. */
data class Dashboards(val all: List<Dashboard>, val used: Int = 0) {
    constructor(page: Page) : this(listOf(Dashboard(page.title, page.gauges)))

    val current get() = all[used]

    fun replace(index: Int, board: Dashboard) = copy(all = all.mapIndexed { i, b -> if (i == index) board else b })
    fun add(board: Dashboard) = Dashboards(all + board, all.size)
    fun remove(index: Int) =
        if (all.size == 1) this
        else Dashboards(all.filterIndexed { i, _ -> i != index }, if (index == used) 0 else if (index < used) used - 1 else used)
    /** True when a dashboard other than [except] already has this name. */
    fun taken(name: String, except: Int?) = all.withIndex().any { (i, b) -> i != except && b.name.equals(name.trim(), ignoreCase = true) }

    /** The number in use on the first line, then a line for each dashboard. */
    fun save() = (listOf("$used") + all.map { b -> b.gauges.joinToString(",") { it.name } + "\t" + b.name }).joinToString("\n")

    companion object {
        const val MOST = 20

        /** Reads [save]'s text. Gauges that make no sense become the original ones, and unusable lines are left out. */
        fun load(text: String?, page: Page): Dashboards {
            val lines = text.orEmpty().split("\n")
            val all = lines.drop(1).mapNotNull { line ->
                val name = Dashboard.cleanName(line.substringAfter('\t', "")).trim()
                val gauges = line.substringBefore('\t').split(",").mapNotNull { n -> Metric.entries.firstOrNull { it.name == n } }
                if (name.isEmpty()) null else Dashboard(name, if (page.accepts(gauges)) gauges else page.gauges)
            }.take(MOST)
            return if (all.isEmpty()) Dashboards(page) else Dashboards(all, lines[0].toIntOrNull()?.takeIf { it in all.indices } ?: 0)
        }
    }
}

/** What the user is doing after pressing Edit. */
sealed interface EditStep {
    data object Gauges : EditStep
    data class Pick(val slot: Int) : EditStep
    /** The list of dashboards. [deleting] is waiting for a yes or no. */
    data class Boards(val deleting: Int? = null) : EditStep
    /** Typing a name: for dashboard [board], or for a new one when it is null. */
    data class Name(val board: Int?, val text: String) : EditStep
}

/**
 * Editing works on a draft. Done saves it to the dashboard in use; "Save as new" saves it
 * under a new name and leaves the old dashboard as it was.
 */
class DashboardEditor(val page: Page, stored: String?, private val store: (String) -> Unit) {
    var saved by mutableStateOf(Dashboards.load(stored, page))
        private set
    /** Null when not editing. */
    var step by mutableStateOf<EditStep?>(null)
        private set
    private var draft by mutableStateOf<Dashboard?>(null)
    /** The dashboard on screen, with changes that are not saved yet. */
    val shown get() = draft ?: saved.current

    private fun save(boards: Dashboards) { saved = boards; store(boards.save()) }
    private fun keepDraft() { draft?.let { if (it != saved.current) save(saved.replace(saved.used, it)) }; draft = null }

    /** Stores unfinished changes in case Android closes the app in the background. Editing goes on as before. */
    fun keepSafe() { draft?.let { store(saved.replace(saved.used, it).save()) } }

    fun edit() { draft = saved.current; step = EditStep.Gauges }
    /** Saves the changes and stops editing. */
    fun done() { keepDraft(); step = null }
    fun go(next: EditStep) { if (step != null) step = next }

    fun put(slot: Int, metric: Metric) { draft = shown.copy(gauges = page.put(shown.gauges, slot, metric)); step = EditStep.Gauges }
    fun reset() { draft = shown.copy(gauges = page.gauges); step = EditStep.Gauges }

    fun use(index: Int) { keepDraft(); save(saved.copy(used = index)); step = null }
    fun editBoard(index: Int) { if (index != saved.used) use(index).also { edit() } else step = EditStep.Gauges }
    fun delete(index: Int) {
        val wasUsed = index == saved.used
        save(saved.remove(index))
        if (wasUsed) draft = saved.current
        step = EditStep.Boards()
    }

    fun type(text: String) { (step as? EditStep.Name)?.let { step = it.copy(text = Dashboard.cleanName(text)) } }
    fun canSaveName(n: EditStep.Name) = n.text.isNotBlank() && !saved.taken(n.text, n.board) && (n.board != null || saved.all.size < Dashboards.MOST)
    fun saveName() {
        val n = step as? EditStep.Name ?: return
        if (!canSaveName(n)) return
        val name = n.text.trim()
        if (n.board == null) { save(saved.add(shown.copy(name = name))); draft = saved.current }
        else {
            save(saved.replace(n.board, saved.all[n.board].copy(name = name)))
            if (n.board == saved.used) draft = shown.copy(name = name)
        }
        step = EditStep.Boards()
    }

    /** One step back. From the gauges it saves, the same as Done. */
    fun back() {
        when (val s = step) {
            is EditStep.Name -> step = EditStep.Boards()
            is EditStep.Boards -> step = if (s.deleting != null) EditStep.Boards() else EditStep.Gauges
            is EditStep.Pick -> step = EditStep.Gauges
            else -> done()
        }
    }
}
