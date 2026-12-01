package com.example.erp.data

/**
 * Which rates get four decimals instead of two.
 *
 * The setting used to be a single on/off switch, which meant a reader who
 * wanted the extra precision on the dollar had to accept it on the euro and the
 * parallel rate too. It is now a per-rate choice: every rate, none, or any
 * combination of the sources the app knows.
 *
 * Stored as one plain string on purpose. [ALL] and [NONE] are sentinels, and
 * anything else is a comma-separated list of source ids. A single id written by
 * an older build reads back as a list of one, so the migration needs no
 * versioning, and a new source needs no schema change.
 */
object HighPrecision {

    /** Four decimals on every rate. */
    const val ALL = "all"

    /** Two decimals everywhere, the same as the old switch turned off. */
    const val NONE = "none"

    private const val SEPARATOR = ","

    /**
     * Whether [source] shows four decimals under [scope].
     *
     * A missing source is never precise: there is no rate to format, and
     * guessing one would put four decimals on whichever quote happened to be
     * first in the list.
     */
    fun appliesTo(scope: String, source: String?): Boolean = when {
        source.isNullOrBlank() -> false
        scope == ALL -> true
        scope.isBlank() || scope == NONE -> false
        else -> idsOf(scope).any { it.equals(source, ignoreCase = true) }
    }

    /**
     * The known sources [scope] turns on.
     *
     * [known] is the app's own list, in display order: the answer is a subset of
     * it, so a stored id this build no longer serves cannot leave a checkbox
     * that no rate ever backs.
     */
    fun sourcesOf(scope: String, known: List<String>): Set<String> = when {
        scope == ALL -> known.toSet()
        scope.isBlank() || scope == NONE -> emptySet()
        else -> {
            val ids = idsOf(scope)
            known.filter { id -> ids.any { it.equals(id, ignoreCase = true) } }.toSet()
        }
    }

    /**
     * The scope that describes [sources].
     *
     * The two sentinels are kept whenever they still describe the answer:
     * "all" makes a source the app gains later precise without another visit to
     * the setting, and "none" reads better than an empty string.
     */
    fun scopeOf(sources: Collection<String>, known: List<String>): String {
        val on = known.filter { id -> sources.any { it.equals(id, ignoreCase = true) } }
        return when {
            on.isEmpty() -> NONE
            on.size == known.size -> ALL
            else -> on.joinToString(SEPARATOR)
        }
    }

    private fun idsOf(scope: String): List<String> =
        scope.split(SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }
}
