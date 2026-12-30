package dev.kipmusic.data

import dev.kipmusic.core.Band
import dev.kipmusic.core.Flat
import dev.kipmusic.core.MAX_GAIN
import org.json.JSONArray
import org.json.JSONObject

/** Mixes that come with the app. The values are in dB, from bass to treble. */
enum class Preset(val gains: List<Int>) {
    Normal(Flat),
    Bass(listOf(7, 4, 0, 0, 0)),
    Treble(listOf(0, 0, 0, 3, 6)),
    Voice(listOf(-5, -1, 3, 4, 0)),
    Energy(listOf(6, 1, -2, 3, 5)),
}

/** A mix with a name given by the user. */
data class OwnMix(val id: Long, val name: String, val gains: List<Int>) {
    val key: String get() = "own:$id"
}

/**
 * How the music sounds. A mix is known by its key: the name of a [Preset], [OwnMix.key], or [DRAFT] for one that has no name yet.
 * [chosen] is for every song without a tag in [byTag].
 */
data class Sound(
    val chosen: String = Preset.Normal.name,
    val draft: List<Int> = Flat,
    val own: List<OwnMix> = emptyList(),
    val byTag: Map<Long, String> = emptyMap(),
) {
    /** A mix that is gone sounds like nothing was changed. */
    fun gains(key: String): List<Int> =
        if (key == DRAFT) draft else own.find { it.key == key }?.gains ?: (Preset.entries.find { it.name == key } ?: Preset.Normal).gains

    /** The tag that decides about a song. Of several it is the one that got its mix first. */
    fun tagOf(tags: Set<Long>): Long? = byTag.keys.firstOrNull { it in tags }

    fun forSong(tags: Set<Long>): List<Int> = gains(tagOf(tags)?.let(byTag::getValue) ?: chosen)

    /** A mix of the user changes itself. A preset stays as it is, its copy goes on without a name. */
    fun with(band: Band, gain: Int): Sound {
        val next = gains(chosen).toMutableList().also { it[band.ordinal] = gain.coerceIn(-MAX_GAIN, MAX_GAIN) }
        return if (own.any { it.key == chosen }) copy(own = own.map { if (it.key == chosen) it.copy(gains = next) else it }) else copy(chosen = DRAFT, draft = next)
    }

    /** Gives what is heard now a name. */
    fun saved(name: String): Sound {
        val mix = OwnMix((own.maxOfOrNull { it.id } ?: 0) + 1, name.trim(), gains(chosen))
        return copy(chosen = mix.key, own = own + mix)
    }

    /** What was heard stays until another mix is chosen. */
    fun without(key: String): Sound {
        val left = copy(own = own.filter { it.key != key }, byTag = byTag.filterValues { it != key })
        return if (chosen == key) left.copy(chosen = DRAFT, draft = gains(key)) else left
    }

    /** Without a [key] the songs of the tag sound like all others. */
    fun forTag(tag: Long, key: String?): Sound = copy(byTag = if (key == null) byTag - tag else byTag + (tag to key))

    fun encode(): String = JSONObject()
        .put("chosen", chosen).put("draft", JSONArray(draft))
        .put("own", JSONArray(own.map { JSONObject().put("id", it.id).put("name", it.name).put("gains", JSONArray(it.gains)) }))
        .put("byTag", JSONArray(byTag.map { JSONArray(listOf(it.key, it.value)) }))
        .toString()

    companion object {
        const val DRAFT = "draft"

        fun decode(text: String?): Sound = runCatching {
            val j = JSONObject(text ?: return Sound())
            val own = j.getJSONArray("own").let { all -> List(all.length()) { all.getJSONObject(it) } }.map { OwnMix(it.getLong("id"), it.getString("name"), gains(it.getJSONArray("gains"))) }
            val byTag = j.getJSONArray("byTag").let { all -> List(all.length()) { all.getJSONArray(it) } }.associate { it.getLong(0) to it.getString(1) }
            Sound(j.getString("chosen"), gains(j.getJSONArray("draft")), own, byTag)
        }.getOrDefault(Sound())

        private fun gains(all: JSONArray): List<Int> = List(Band.entries.size) { all.optInt(it).coerceIn(-MAX_GAIN, MAX_GAIN) }
    }
}
