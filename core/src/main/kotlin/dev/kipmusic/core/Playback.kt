package dev.kipmusic.core

/** Çalınabilen listeler. */
public enum class ListRef { All, Favorites }

public enum class Repeat {
    Off, All, One;

    public fun next(): Repeat = entries[(ordinal + 1) % entries.size]
}

/** Sıradaki dolu liste. Başka dolu liste yoksa `null`. */
public fun neighborList(current: ListRef, nonEmpty: List<ListRef>, step: Int): ListRef? {
    val all = ListRef.entries
    return (1..all.size)
        .map { all[(current.ordinal + it * step).mod(all.size)] }
        .firstOrNull { it != current && it in nonEmpty }
}

/** Uygulama kapanınca saklanan çalma durumu. [shuffleOrder] karışık çalmada sıra numaralarının dizilişidir. */
public data class PlaybackSnapshot(
    val list: ListRef,
    val queue: List<Long>,
    val index: Int,
    val positionMs: Long,
    val shuffleOrder: List<Int>?,
    val repeat: Repeat,
) {
    /** Artık olmayan şarkıları çıkarır. Kalınan şarkı gittiyse sıradaki baştan başlar. */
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
            val list = ListRef.entries.find { it.name == parts[0] } ?: return null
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
