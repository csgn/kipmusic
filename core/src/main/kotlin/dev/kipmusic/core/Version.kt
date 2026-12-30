package dev.kipmusic.core

/** `true` when [version] comes after [than]. The numbers count one by one, a missing one is 0. Anything that is not a version is never newer. */
public fun isNewer(version: String, than: String): Boolean {
    val (a, b) = listOf(version, than).map { it.numbers() ?: return false }
    for (i in 0 until maxOf(a.size, b.size)) {
        val order = a.getOrElse(i) { 0 } compareTo b.getOrElse(i) { 0 }
        if (order != 0) return order > 0
    }
    return false
}

private fun String.numbers(): List<Int>? = removePrefix("v").split('.').map { it.toIntOrNull() ?: return null }
