package com.fleetpulse.app.data.repo

/**
 * Pure catalogue search and filtering.
 *
 * Deliberately free of Android and coroutine dependencies so the whole matching
 * contract can be covered by JVM unit tests. The catalogue is small (tens of
 * records), so loading it once and filtering synchronously is both simpler and
 * immune to stale-result races.
 */
object VehicleCatalogSearch {

    private val NON_ALPHANUMERIC = Regex("[^a-z0-9]+")
    private const val MIN_FUZZY_TOKEN_LENGTH = 4

    /** Lowercase, collapse punctuation/whitespace into single spaces. */
    fun normalize(value: String): String =
        value.lowercase().replace(NON_ALPHANUMERIC, " ").trim()

    fun tokens(query: String): List<String> =
        normalize(query).split(' ').filter { it.isNotEmpty() }

    /**
     * A query token matches when it is an exact substring of the haystack or,
     * for alphabetic tokens of 4+ characters, when a same-length alphabetic
     * haystack token differs by one substitution or one adjacent transposition
     * (e.g. "ritza" -> "rizta"). Keeping the typo tolerance token-scoped,
     * alphabetic-only, and edit-bounded avoids noisy cross-brand or numeric
     * matches (e.g. "450x" must not match "4501").
     */
    private fun tokenMatches(queryToken: String, haystack: String): Boolean {
        if (queryToken in haystack) return true
        if (queryToken.length < MIN_FUZZY_TOKEN_LENGTH) return false
        // Restrict typo tolerance to alphabetic words so numeric/code tokens
        // like "450x" or model years do not fuzzy-match unrelated numbers.
        if (!queryToken.all { it in 'a'..'z' }) return false
        return haystack.split(' ').any { candidate ->
            candidate.length == queryToken.length &&
                candidate.all { it in 'a'..'z' } &&
                isOneEditApart(queryToken, candidate)
        }
    }

    private fun isOneEditApart(a: String, b: String): Boolean {
        var firstMismatch = -1
        for (index in a.indices) {
            if (a[index] == b[index]) continue
            if (firstMismatch < 0) {
                firstMismatch = index
            } else {
                return index == firstMismatch + 1 &&
                    a[firstMismatch] == b[index] &&
                    a[index] == b[firstMismatch]
            }
        }
        return firstMismatch >= 0
    }

    private fun matchesAll(queryTokens: List<String>, haystack: String): Boolean =
        queryTokens.all { tokenMatches(it, haystack) }

    /**
     * Every searchable field of an entry, normalised. `manufacturer_id` is
     * intentionally excluded: it is an internal key, not user-facing text.
     */
    fun haystack(entry: VehicleReferenceCatalogEntry): String {
        val parts = buildList {
            add(entry.brand)
            add(entry.manufacturer)
            add(entry.model)
            add(entry.variant)
            if (entry.year != 0) add(entry.year.toString())
            addAll(entry.aliases)
            addAll(entry.searchTokens)
        }
        return normalize(parts.joinToString(" "))
    }

    /** True when every query token matches the entry's haystack (AND search). */
    fun matches(entry: VehicleReferenceCatalogEntry, query: String): Boolean {
        val queryTokens = tokens(query)
        if (queryTokens.isEmpty()) return true
        return matchesAll(queryTokens, haystack(entry))
    }

    /**
     * Relevance score for a whole query:
     * exact model/variant 100, model/variant prefix 80, brand prefix 60,
     * exact alias/search-token 40, substring anywhere 20.
     */
    fun score(entry: VehicleReferenceCatalogEntry, query: String): Int {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return 0
        val model = normalize(entry.model)
        val variant = normalize(entry.variant)
        val brand = normalize(entry.brand)
        if (normalized == model || normalized == variant) return 100
        if (model.startsWith(normalized) || variant.startsWith(normalized)) return 80
        if (brand.startsWith(normalized)) return 60
        val exactAlias = entry.aliases.any { normalize(it) == normalized } ||
            entry.searchTokens.any { normalize(it) == normalized }
        if (exactAlias) return 40
        val entryHaystack = haystack(entry)
        if (normalized in entryHaystack) return 20
        val queryTokens = tokens(query)
        return if (queryTokens.isNotEmpty() && matchesAll(queryTokens, entryHaystack)) 10 else 0
    }

    fun search(
        entries: List<VehicleReferenceCatalogEntry>,
        query: String,
        limit: Int = Int.MAX_VALUE,
    ): List<VehicleReferenceCatalogEntry> {
        val queryTokens = tokens(query)
        // Empty query keeps the caller's order (browse mode); never reshuffle.
        if (queryTokens.isEmpty()) return entries.take(limit)
        return entries
            .asSequence()
            .filter { entry -> matchesAll(queryTokens, haystack(entry)) }
            .sortedWith(
                compareByDescending<VehicleReferenceCatalogEntry> { score(it, query) }
                    .thenByDescending { it.year }
                    .thenBy { it.model.lowercase() }
                    .thenBy { it.id },
            )
            .take(limit)
            .toList()
    }

    /** Filter by stable manufacturer key; a blank id means "no filter". */
    fun filterManufacturer(
        entries: List<VehicleReferenceCatalogEntry>,
        manufacturerId: String,
    ): List<VehicleReferenceCatalogEntry> =
        if (manufacturerId.isBlank()) entries
        else entries.filter { it.manufacturerId == manufacturerId }
}
