package dev.kipmusic.core

public enum class Press { Single, Double, Triple }

public enum class HeadsetAction { PlayPause, Next, Previous, Forward15, Back15, NextList, PreviousList, Favorite }

/** Actions assigned to double and triple press. A single press cannot be changed. */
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

/** Counts presses in a row. Time is passed in, it has no clock of its own. */
public class TapCounter(public val windowMs: Long = 400) {
    private var count = 0
    private var lastMs = 0L

    /** Gives the result at once on the third press, `null` before that. */
    public fun press(atMs: Long): Press? {
        count++
        lastMs = atMs
        return if (count == 3) finish() else null
    }

    /** Gives the result once [windowMs] has passed since the last press. */
    public fun timeout(atMs: Long): Press? =
        if (count > 0 && atMs - lastMs >= windowMs) finish() else null

    private fun finish(): Press = Press.entries[count - 1].also { count = 0 }
}
