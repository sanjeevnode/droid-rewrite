package com.sanjeevnode.droid_rewrite.presentation.personalities

/** This list with the item at [from] moved to [to] (both indices into this list). Out-of-range indices change nothing. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from == to || from !in indices || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

/** This list ordered as [orderedIds] (ids missing from it keep their order at the end); [id] gives each item's id. */
fun <T> List<T>.orderedBy(orderedIds: List<String>, id: (T) -> String): List<T> {
    val position = orderedIds.withIndex().associate { (index, value) -> value to index }
    return sortedBy { position[id(it)] ?: Int.MAX_VALUE }
}
