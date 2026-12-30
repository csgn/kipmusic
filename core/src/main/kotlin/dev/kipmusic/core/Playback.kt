package dev.kipmusic.core

/** The lists that can be played. [name] is used in records and in items sent to the service. */
public sealed class ListRef(public val name: String) {
    public data object All : ListRef("All")
    public data object Favorites : ListRef("Favorites")
    /** The music of another app on the phone. */
    public data object Other : ListRef("Other")
    public data class Album(val id: Long) : ListRef("Album:$id")
    public data class Mood(val id: Long) : ListRef("Mood:$id")
    /** The episodes of a podcast that is listened to. */
    public data class Feed(val id: Long) : ListRef("Feed:$id")

    public companion object {
        public fun of(name: String?): ListRef? {
            val id = name?.substringAfter(':', "")?.toLongOrNull()
            return when {
                name == "All" -> All
                name == "Favorites" -> Favorites
                name == "Other" -> Other
                id != null && name.startsWith("Album:") -> Album(id)
                id != null && name.startsWith("Mood:") -> Mood(id)
                id != null && name.startsWith("Feed:") -> Feed(id)
                else -> null
            }
        }
    }
}

public enum class Repeat {
    Off, All, One;

    public fun next(): Repeat = entries[(ordinal + 1) % entries.size]
}

/** The list after [current] in [nonEmpty]. Starts over if the current list is now empty, `null` if there is no other. */
public fun neighborList(current: ListRef, nonEmpty: List<ListRef>, step: Int): ListRef? {
    val at = nonEmpty.indexOf(current)
    val next = if (at < 0) nonEmpty.firstOrNull() else nonEmpty[(at + step).mod(nonEmpty.size)]
    return next.takeIf { it != current }
}

/** The playback state kept when the app closes. [shuffleOrder] is the order of the queue indexes while shuffling. */
public data class PlaybackSnapshot(
    val list: ListRef,
    val queue: List<Long>,
    val index: Int,
    val positionMs: Long,
    val shuffleOrder: List<Int>?,
    val repeat: Repeat,
) {
    /** Removes songs that no longer exist. If the current one is gone, the next one starts from its beginning. */
    public fun keepOnly(existing: Set<Long>): PlaybackSnapshot? {
        val kept = queue.indices.filter { queue[it] in existing }
        if (kept.isEmpty()) return null
        val survived = index in kept
        val newIndex = kept.withIndex().associate { (new, old) -> old to new }
        val target = kept.firstOrNull { it >= index } ?: kept.first()
        return copy(
            queue = kept.map { queue[it] },
            index = kept.indexOf(target),
            positionMs = if (survived) positionMs else 0,
            shuffleOrder = shuffleOrder?.mapNotNull(newIndex::get),
        )
    }

    public fun encode(): String = listOf(
        list.name, queue.joinToString(","), index, positionMs, shuffleOrder?.joinToString(",").orEmpty(), repeat.name,
    ).joinToString(";")

    public companion object {
        public fun decode(text: String): PlaybackSnapshot? {
            val parts = text.split(';')
            if (parts.size != 6) return null
            val list = ListRef.of(parts[0]) ?: return null
            val queue = parts[1].split(',').map { it.toLongOrNull() ?: return null }
            val index = parts[2].toIntOrNull()?.takeIf { it in queue.indices } ?: return null
            val position = parts[3].toLongOrNull()?.takeIf { it >= 0 } ?: return null
            val order = parts[4].takeIf { it.isNotEmpty() }?.split(',')?.map { it.toIntOrNull() ?: return null }
            if (order != null && order.sorted() != queue.indices.toList()) return null
            val repeat = Repeat.entries.find { it.name == parts[5] } ?: return null
            return PlaybackSnapshot(list, queue, index, position, order, repeat)
        }
    }
}
