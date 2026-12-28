package dev.kipmusic.core

public enum class Press { Single, Double, Triple }

public enum class HeadsetAction { PlayPause, Next, Previous, Forward15, Back15, NextList, PreviousList, Favorite }

/** Çift ve üçlü basışa atanan görevler. Tek basış değiştirilemez. */
public data class HeadsetMap(
    val double: HeadsetAction = HeadsetAction.Next,
    val triple: HeadsetAction = HeadsetAction.Previous,
) {
    public fun actionFor(press: Press): HeadsetAction = when (press) {
        Press.Single -> HeadsetAction.PlayPause
        Press.Double -> double
        Press.Triple -> triple
    }

    public companion object {
        public val DoubleOptions: List<HeadsetAction> =
            listOf(HeadsetAction.Next, HeadsetAction.Forward15, HeadsetAction.NextList, HeadsetAction.Favorite)
        public val TripleOptions: List<HeadsetAction> =
            listOf(HeadsetAction.Previous, HeadsetAction.Back15, HeadsetAction.PreviousList, HeadsetAction.Favorite)
    }
}

/** Arka arkaya basışları sayar. Zamanı dışarıdan alır, kendi saati yoktur. */
public class TapCounter(public val windowMs: Long = 400) {
    private var count = 0
    private var lastMs = 0L

    /** Üçüncü basışta hemen sonuç verir, daha önce `null`. */
    public fun press(atMs: Long): Press? {
        count++
        lastMs = atMs
        return if (count == 3) finish() else null
    }

    /** Son basıştan sonra [windowMs] geçtiyse sonucu verir. */
    public fun timeout(atMs: Long): Press? =
        if (count > 0 && atMs - lastMs >= windowMs) finish() else null

    private fun finish(): Press = Press.entries[count - 1].also { count = 0 }
}
