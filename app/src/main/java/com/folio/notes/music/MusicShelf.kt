package com.folio.notes.music

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Shelf order; a set list always keeps its own running order instead. Kept Android-free beside the
 * models so the smoke test can exercise ordering and search without a device.
 */
internal enum class MusicSort(val label: String) {
    ADDED("Recently added"),
    TITLE("Title A–Z"),
    TITLE_DESC("Title Z–A"),
    COMPOSER("Composer A–Z"),
    PART("Instrument A–Z"),
    PAGES("Most pages"),
    SHORTEST("Fewest pages"),
    SHORTEST_DURATION("Shortest duration"),
    LONGEST_DURATION("Longest duration"),
    MARKS("Most rehearsal marks"),
    RECENT("Recently played"),
}

/** Restores the saved shelf order; an unknown or missing value falls back to title order. */
internal fun musicSort(raw: String?): MusicSort =
    runCatching { MusicSort.valueOf(raw ?: "") }.getOrDefault(MusicSort.TITLE)

/** A tempo marking offered as a one-tap metronome preset. */
internal data class MusicTempo(val label: String, val bpm: Int)

internal val MusicTempos = listOf(
    MusicTempo("Largo", 50), MusicTempo("Adagio", 66), MusicTempo("Andante", 80),
    MusicTempo("Moderato", 100), MusicTempo("Allegro", 132), MusicTempo("Presto", 176),
)

/** The marking nearest [bpm], so the metronome can name whatever tempo the user dials in. */
internal fun nearestTempo(bpm: Int): MusicTempo =
    MusicTempos.minByOrNull { abs(it.bpm - bpm) } ?: MusicTempos.first()

/** The tempo name shown beside the BPM readout; ties fall to the slower marking. */
internal fun tempoName(bpm: Int): String = nearestTempo(bpm).label

/**
 * Everything the shelf can narrow to besides the search text. Kept a value type so the held state,
 * the saved preference and the pure ranking function all agree on one shape.
 */
internal data class MusicFilter(
    val favoritesOnly: Boolean = false,
    val annotatedOnly: Boolean = false,
    val unfinishedOnly: Boolean = false,
    val composer: String = "",
    val part: String = "",
) {
    val active: Boolean get() = favoritesOnly || annotatedOnly || unfinishedOnly || composer.isNotBlank() || part.isNotBlank()
    /** The same scope with one composer picked (or cleared when [name] is blank). */
    fun withComposer(name: String) = copy(composer = if (composer.equals(name, true)) "" else name)
    /** The same scope with one instrument or part picked; picking the current one clears it. */
    fun withPart(name: String) = copy(part = if (part.equals(name, true)) "" else name)
}

// Unicode separators too, so a pasted no-break space still splits terms (as Files search does).
private val musicQueryWhitespace = Regex("[\\s\\p{Z}]+")

/**
 * Every whitespace-separated term must match somewhere — title, composer, part, rehearsal notes or
 * a rehearsal-mark name — so "shostakovich cello" narrows the shelf rather than widening it.
 */
internal fun MusicScore.matchesQuery(query: String): Boolean = musicQueryMatcher(query)(this)

/** [matchesQuery] with the query split once, for filtering a whole shelf. */
internal fun musicQueryMatcher(query: String): (MusicScore) -> Boolean {
    val terms = query.trim().split(musicQueryWhitespace).filter { it.isNotEmpty() }
    if (terms.isEmpty()) return { true }
    return { score ->
        terms.all { term ->
            score.title.contains(term, true) || score.composer.contains(term, true) || score.part.contains(term, true) ||
                score.notes.contains(term, true) || score.marks.any { it.name.contains(term, true) }
        }
    }
}

/** 0 until a score has been opened; otherwise how far through it the saved page sits. */
internal fun MusicScore.readingProgress(): Float =
    if (opened <= 0 || pages < 2) 0f else ((page + 1).toFloat() / pages).coerceIn(0f, 1f)

/** Opened at least once, so it has a place to continue from. */
internal fun MusicScore.isStarted(): Boolean = opened > 0

/** Started and left on its final page: the score is done rather than merely opened. */
internal fun MusicScore.isFinished(): Boolean = isStarted() && pages > 0 && page >= pages - 1

/** Started but not yet finished, the shelf's "come back to this" set. */
internal fun MusicScore.isUnfinished(): Boolean = isStarted() && !isFinished()

/** A short percentage for a progress bar's label; blank for a score never opened. */
internal fun MusicScore.readingProgressLabel(): String =
    if (!isStarted() || pages < 2) "" else "${(readingProgress() * 100).roundToInt()}%"

/** The title as shown anywhere it must never be empty. */
internal fun MusicScore.displayTitle(): String = title.ifBlank { "Untitled score" }

/** Pencil strokes plus typed labels, so the shelf can say how marked up a score is. */
internal fun MusicScore.annotationCount(): Int = ink.size + texts.size + pencil.sum()

/** The nearest rehearsal mark strictly after [page]; navigation never returns the current page. */
internal fun nextMark(page: Int, marks: List<MusicMark>): MusicMark? =
    marks.filter { it.page > page }.minByOrNull { it.page }

internal fun previousMark(page: Int, marks: List<MusicMark>): MusicMark? =
    marks.filter { it.page < page }.maxByOrNull { it.page }

internal fun filterRehearsalMarks(marks: List<MusicMark>, query: String): List<IndexedValue<MusicMark>> {
    // One space for any run of spaces, so "First  Coda" still finds the mark "First Coda" as a phrase.
    fun spaced(text: String) = text.trim().replace(musicQueryWhitespace, " ")
    val term = spaced(query)
    return marks.withIndex().filter { spaced(it.value.name).contains(term, ignoreCase = true) }.sortedBy { it.value.page }
}

internal fun MusicScore.withRenamedMark(target: IndexedValue<MusicMark>, draft: String): MusicScore {
    val name = draft.trim()
    if (name.isEmpty() || marks.getOrNull(target.index) !== target.value || name == target.value.name) return this
    return copy(marks = marks.toMutableList().apply { this[target.index] = target.value.copy(name = name) })
}

internal fun MusicScore.withRemovedMark(target: IndexedValue<MusicMark>): MusicScore {
    if (marks.getOrNull(target.index) !== target.value) return this
    return copy(marks = marks.toMutableList().apply { removeAt(target.index) })
}

/** The score list a set list points at, in running order and dropping ids that no longer exist. */
internal fun MusicSet.scoresIn(library: MusicLibrary): List<MusicScore> =
    scores.mapNotNull { id -> library.scores.find { it.id == id } }

internal fun MusicLibrary.withDuplicatedSet(sourceId: String, newId: String): MusicLibrary {
    val source = sets.find { it.id == sourceId } ?: return this
    val names = sets.mapTo(sortedSetOf(String.CASE_INSENSITIVE_ORDER)) { it.name }
    val name = generateSequence(1) { it + 1 }
        .map { if (it == 1) "${source.name} (copy)" else "${source.name} (copy $it)" }
        .first { it !in names }
    return copy(sets = sets + source.copy(id = newId, name = name))
}

/** Total printed pages a set list holds, the number that decides how heavy the folder is. */
internal fun MusicSet.totalPages(library: MusicLibrary): Int = scoresIn(library).sumOf { it.pages }

internal const val MUSIC_ESTIMATE_SECONDS_PER_PAGE = 30

internal fun musicDurationText(seconds: Long): String =
    "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

internal fun parseMusicDuration(text: String): Int? {
    val parts = text.trim().split(':', limit = 3)
    if (parts.size != 2 || parts[0].isEmpty() || parts[1].length != 2 ||
        parts.any { part -> part.any { it !in '0'..'9' } }) return null
    val minutes = parts[0].toIntOrNull() ?: return null
    val seconds = parts[1].toInt()
    return (minutes * 60L + seconds).takeIf { seconds < 60 && it in 1..Int.MAX_VALUE }?.toInt()
}

internal fun List<MusicScore>.setDurationText(): String? {
    if (isEmpty()) return null
    val estimated = count { it.durationSeconds == null }
    val total = sumOf { it.durationSeconds?.toLong() ?: it.pages.toLong() * MUSIC_ESTIMATE_SECONDS_PER_PAGE }
    val duration = musicDurationText(total)
    return when (estimated) {
        0 -> duration
        size -> "$duration estimated (${MUSIC_ESTIMATE_SECONDS_PER_PAGE}s/page)"
        else -> "$duration partially estimated (${MUSIC_ESTIMATE_SECONDS_PER_PAGE}s/page)"
    }
}

/** The running order reversed, for the set list's "Reverse" action. */
internal fun MusicSet.reversedOrder(): MusicSet = copy(scores = scores.reversed())

/** A shuffled running order; [random] is passed in so the shelf can seed a reproducible shuffle. */
internal fun shuffledOrder(ids: List<String>, random: Random = Random.Default): List<String> = ids.shuffled(random)

/**
 * Shelf order for a plain score list. "Recently added" reads the index order: imported scores are
 * always appended, so reversing the stored order lists the newest first without another field.
 */
internal fun organizeScores(
    scores: List<MusicScore>,
    query: String,
    sort: MusicSort,
    filter: MusicFilter = MusicFilter(),
    folder: String? = null,
): List<MusicScore> {
    val composer = filter.composer.trim()
    val part = filter.part.trim()
    val matches = musicQueryMatcher(query)
    val filtered = scores
        .filter { folder == null || it.folder == folder }
        .filter { !filter.favoritesOnly || it.starred }
        .filter { !filter.annotatedOnly || it.annotationCount() > 0 }
        .filter { !filter.unfinishedOnly || it.isUnfinished() }
        .filter { composer.isEmpty() || it.composer.trim().equals(composer, true) }
        .filter { part.isEmpty() || it.part.trim().equals(part, true) }
        .filter(matches)
    return when (sort) {
        MusicSort.ADDED -> filtered.reversed()
        MusicSort.TITLE -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        MusicSort.TITLE_DESC -> filtered.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
        MusicSort.COMPOSER -> filtered.sortedWith(compareBy<MusicScore, String>(String.CASE_INSENSITIVE_ORDER) { it.composer.ifBlank { "\uFFFF" } }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        MusicSort.PART -> filtered.sortedWith(compareBy<MusicScore, String>(String.CASE_INSENSITIVE_ORDER) { it.part.ifBlank { "\uFFFF" } }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        MusicSort.PAGES -> filtered.sortedWith(compareByDescending<MusicScore> { it.pages }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        MusicSort.SHORTEST -> filtered.sortedWith(compareBy<MusicScore> { it.pages }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        MusicSort.SHORTEST_DURATION, MusicSort.LONGEST_DURATION -> {
            val durationOrder = if (sort == MusicSort.SHORTEST_DURATION) naturalOrder<Int>() else reverseOrder<Int>()
            filtered.sortedWith(compareBy<MusicScore, Int?>(nullsLast(durationOrder)) { it.durationSeconds }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        }
        MusicSort.MARKS -> filtered.sortedWith(compareByDescending<MusicScore> { it.marks.size }
            .thenByDescending { it.annotationCount() }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        MusicSort.RECENT -> filtered.sortedWith(compareByDescending<MusicScore> { it.opened }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }
}

/**
 * The distinct composers on the shelf, sorted and blank-free, for the composer filter row. Spellings
 * that differ only in case are one choice (the first spelling shown), as [organizeScores] matches them.
 */
internal fun composerNames(scores: List<MusicScore>): List<String> =
    scores.map { it.composer.trim() }.filter { it.isNotEmpty() }
        .toSortedSet(String.CASE_INSENSITIVE_ORDER).toList()

/** The distinct instruments or parts on the shelf, matched like [composerNames], for the part filter. */
internal fun partNames(scores: List<MusicScore>): List<String> =
    scores.map { it.part.trim() }.filter { it.isNotEmpty() }
        .toSortedSet(String.CASE_INSENSITIVE_ORDER).toList()
