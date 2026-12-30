package dev.kipmusic.data

import dev.kipmusic.core.ListRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import kotlin.coroutines.CoroutineContext

/** Song records and their files. [undoMs] is the undo time of the design. */
class SongRepository(
    private val dao: SongDao,
    private val lists: ListDao,
    private val filesDir: File,
    scope: CoroutineScope,
    private val casts: FeedDao,
    undoMs: Long = UNDO_MS,
    private val io: CoroutineContext = Dispatchers.IO,
) {
    private val deletes = PendingDeletes(scope, undoMs) { id ->
        val song = dao.byIds(listOf(id)).firstOrNull()
        dao.delete(id)
        if (song != null) withContext(io) { deleteFiles(song) }
    }
    private val order = compareBy<Song, String>(Collator.getInstance()) { it.title }
        .thenBy { it.id }

    /** Sorted by title. Songs waiting to be deleted are hidden. */
    val songs: Flow<List<Song>> = combine(dao.all(), deletes.hidden) { all, gone ->
        all.filter { it.id !in gone }.sortedWith(order)
    }.flowOn(io)

    /** The last delete that can be undone. */
    val undoable: StateFlow<Long?> get() = deletes.undoable

    private val memberships = combine(
        lists.tags(), lists.songTags(), lists.albums(), lists.albumSongs(),
        combine(lists.moods(), lists.moodTags(), ::Pair),
    ) { tags, songTags, albums, albumSongs, (moods, moodTags) ->
        Lists(tags, songTags, albums, albumSongs, moods, moodTags)
    }

    /** Songs and the lists that collect them. */
    val music: Flow<Music> = combine(songs, memberships, casts.feeds(), casts.items()) { all, lists, feeds, items ->
        val (episodes, own) = all.partition { it.source == SOURCE_PODCAST }
        Music(own, lists.copy(feeds = feeds, feedItems = items), episodes)
    }.flowOn(io)

    suspend fun list(ref: ListRef): List<Song> = music.first().songsIn(ref)

    /** Only what can play, in the order of the list. */
    suspend fun playlist(ref: ListRef): List<Song> = list(ref).filter { !it.missing }

    suspend fun allLists(): List<ListRef> = music.first().allLists

    /** An existing tag with the same name is reused. */
    suspend fun addTag(name: String): Long =
        lists.tagByName(name.trim())?.id ?: lists.insert(Tag(name = name.trim()))

    suspend fun setTag(songId: Long, tagId: Long, on: Boolean) = setTag(listOf(songId), tagId, on)

    suspend fun setTag(songs: List<Long>, tagId: Long, on: Boolean) =
        if (on) lists.insertTags(songs.map { SongTag(it, tagId) }) else songs.chunked(500).forEach { lists.removeTag(it, tagId) }

    suspend fun addAlbum(name: String, color: Int): Long = lists.insert(Album(name = name.trim(), color = color))

    suspend fun setInAlbum(songId: Long, albumId: Long, on: Boolean) = setInAlbum(listOf(songId), albumId, on)

    /** Songs already in it keep their place, the others follow in the order given. */
    suspend fun setInAlbum(songs: List<Long>, albumId: Long, on: Boolean) {
        if (!on) return songs.chunked(500).forEach { lists.removeFromAlbum(albumId, it) }
        val from = lists.nextPosition(albumId)
        lists.insertAll(songs.mapIndexed { i, id -> AlbumSong(albumId, id, from + i) })
    }

    /** The songs leave every other album. */
    suspend fun moveTo(songs: List<Long>, albumId: Long) {
        setInAlbum(songs, albumId, true)
        songs.chunked(500).forEach { lists.removeFromOthers(albumId, it) }
    }

    /** The songs stay in the library, or those that are in no other album go too. */
    suspend fun deleteAlbum(id: Long, withSongs: Boolean = false) {
        val songs = if (withSongs) music.first().onlyIn(id) else emptyList()
        lists.deleteAlbum(id)
        songs.forEach { dao.delete(it.id) }
        withContext(io) { songs.forEach(::deleteFiles) }
    }

    suspend fun addMood(name: String, color: Int, tagIds: Set<Long>): Long {
        require(tagIds.isNotEmpty()) { "A mood needs at least one tag" }
        val id = lists.insert(Mood(name = name.trim(), color = color))
        tagIds.forEach { lists.insert(MoodTag(id, it)) }
        return id
    }

    suspend fun deleteMood(id: Long) = lists.deleteMood(id)

    // SQLite takes a limited number of variables in one query.
    suspend fun byIds(ids: List<Long>): Map<Long, Song> =
        ids.distinct().chunked(500).flatMap { dao.byIds(it) }.associateBy { it.id }

    /** Also finds a song that is waiting to be deleted. */
    suspend fun byFile(file: String): Song? = dao.byFile(file)

    suspend fun add(song: Song): Long = dao.insert(song)

    /** The music of an address, downloaded or not. */
    suspend fun byUrl(url: String): Song? = dao.byUrls(listOf(url)).firstOrNull { it.source != SOURCE_PODCAST }

    /** Ids of the songs in the order given. Those not in the library yet are added without a file. */
    private suspend fun bring(found: List<Found>, source: String): List<Long> {
        val urls = found.map { it.url }.distinct()
        suspend fun known() = urls.chunked(500).flatMap { dao.byUrls(it) }.filter { (it.source == SOURCE_PODCAST) == (source == SOURCE_PODCAST) }.associateBy { it.sourceUrl }
        val old = known()
        old.values.forEach { deletes.undo(it.id) }
        val now = System.currentTimeMillis() / 1000
        // The same video can be music and an episode.
        val mark = if (source == SOURCE_PODCAST) "$ONLINE$source:" else ONLINE
        dao.insertAll(found.distinctBy { it.url }.filter { it.url !in old }.map { Song(file = mark + it.url, title = it.title, artist = it.artist, durationSec = it.durationSec, source = source, sourceUrl = it.url, addedAt = now) })
        val all = known()
        return urls.mapNotNull { all[it]?.id }
    }

    /** Makes an album of the [chosen] entries of a playlist. */
    suspend fun addList(list: FoundList, chosen: List<Found>, color: Int): Long {
        val album = lists.insert(Album(name = list.title.trim(), color = color, sourceUrl = list.url))
        addTo(album, chosen)
        return album
    }

    /** Songs already in the album keep their place. Returns the ids of all that were given. */
    suspend fun addTo(album: Long, chosen: List<Found>): List<Long> {
        val ids = bring(chosen, SOURCE_YOUTUBE)
        val from = lists.nextPosition(album)
        lists.insertAll(ids.mapIndexed { i, id -> AlbumSong(album, id, from + i) })
        return ids
    }

    /** Adds a podcast, or what is new in one that is there already. */
    suspend fun follow(list: FoundList, color: Int): Long {
        val dated = list.entries.any { it.published != null }
        val entries = (if (dated) list.entries.sortedByDescending { it.published ?: 0 } else list.entries).distinctBy { it.url }
        val old = casts.byUrl(list.url)
        val id = old?.id ?: casts.insert(Feed(url = list.url, title = list.title.trim(), author = list.author, color = color))
        if (old != null && (old.title != list.title.trim() || old.author != list.author)) casts.update(old.copy(title = list.title.trim(), author = list.author))
        val had = casts.itemsOf(id).associateBy { it.songId }
        val ids = bring(entries, SOURCE_PODCAST)
        val dates = entries.associate { it.url to it.published }
        val songs = byIds(ids)
        // An episode that left the list stays below the others.
        val rest = had.keys - ids.toSet()
        casts.put((ids + rest).mapIndexed { i, song ->
            had[song]?.copy(position = i, published = songs[song]?.let { dates[it.sourceUrl] } ?: had[song]?.published) ?: FeedItem(song, id, i, dates[songs[song]?.sourceUrl])
        })
        return id
    }

    /** The episodes share the picture of their podcast. */
    suspend fun setFeedCover(id: Long, cover: String) {
        casts.feeds().first().find { it.id == id }?.let { casts.update(it.copy(coverFile = cover)) }
        casts.coverEpisodes(id, cover)
    }

    suspend fun setCover(id: Long, cover: String) = dao.setCover(id, cover)

    /** Deletes the podcast with its episodes at once. */
    suspend fun unfollow(id: Long) {
        val songs = byIds(casts.itemsOf(id).map { it.songId }).values
        val feed = casts.feeds().first().find { it.id == id }
        casts.delete(id)
        songs.forEach { dao.delete(it.id) }
        withContext(io) {
            songs.forEach(::deleteFiles)
            feed?.coverFile?.let { File(coversDir, it).delete() }
        }
    }

    /** Where the listener stopped in an episode. An episode heard to its end starts over. */
    suspend fun heard(id: Long, ms: Long, toEnd: Boolean) {
        val old = casts.item(id) ?: return
        casts.setHeard(id, if (toEnd) 0 else ms, toEnd || old.heard)
    }

    suspend fun stoppedAt(id: Long): Long = casts.item(id)?.stoppedMs ?: 0

    /** The file of a song that had none arrived. Its name and place stay. */
    suspend fun fill(song: Song, file: String, durationSec: Long, cover: String?) =
        dao.update(song.copy(file = file, durationSec = durationSec, coverFile = cover ?: song.coverFile))

    /** Deletes the file of a downloaded song, it can be downloaded again. A song without an address keeps it. */
    suspend fun dropFile(id: Long) {
        val song = dao.byIds(listOf(id)).firstOrNull() ?: return
        val url = song.sourceUrl ?: return
        if (song.missing) return
        dao.update(song.copy(file = (if (song.source == SOURCE_PODCAST) "$ONLINE${song.source}:" else ONLINE) + url))
        withContext(io) { fileOf(song).delete() }
    }

    suspend fun setFavorite(id: Long, on: Boolean) = setFavorite(listOf(id), on)

    suspend fun setFavorite(ids: List<Long>, on: Boolean) = ids.chunked(500).forEach { dao.setFavorite(it, on) }

    fun delete(id: Long) = delete(listOf(id))

    /** They come back together. */
    fun delete(ids: List<Long>) = deletes.delete(ids)

    /** How many songs [undoable] brings back. */
    val undoCount: Int get() = deletes.together

    /** Brings back everything that was deleted with [id]. */
    fun undoDelete(id: Long) = deletes.undoAll(id)

    fun deleteFiles(song: Song) {
        if (!song.missing) fileOf(song).delete()
        // The picture of a podcast belongs to all of its episodes.
        song.coverFile?.takeIf { !it.startsWith(FEED_COVER) }?.let { File(coversDir, it).delete() }
    }

    val musicDir: File get() = File(filesDir, "music")
    val coversDir: File get() = File(filesDir, "covers")
    fun fileOf(song: Song): File = File(musicDir, song.file)
}

const val FEED_COVER = "feed-"

data class Lists(
    val tags: List<Tag> = emptyList(),
    val songTags: List<SongTag> = emptyList(),
    val albums: List<Album> = emptyList(),
    val albumSongs: List<AlbumSong> = emptyList(),
    val moods: List<Mood> = emptyList(),
    val moodTags: List<MoodTag> = emptyList(),
    val feeds: List<Feed> = emptyList(),
    val feedItems: List<FeedItem> = emptyList(),
)

/** [episodes] are of the podcasts and no part of the music. */
data class Music(val songs: List<Song> = emptyList(), val lists: Lists = Lists(), val episodes: List<Song> = emptyList()) {
    private val byId by lazy { (songs + episodes).associateBy { it.id } }
    private val tagsOfSong by lazy { lists.songTags.groupBy({ it.songId }, { it.tagId }).mapValues { it.value.toSet() } }

    val allLists: List<ListRef>
        get() = listOf(ListRef.All, ListRef.Favorites) + lists.albums.map { ListRef.Album(it.id) } + lists.moods.map { ListRef.Mood(it.id) }

    fun songsIn(ref: ListRef): List<Song> = when (ref) {
        ListRef.All -> songs
        ListRef.Favorites -> songs.filter { it.favorite }
        ListRef.Other -> emptyList()
        is ListRef.Album -> lists.albumSongs.filter { it.albumId == ref.id }.mapNotNull { byId[it.songId] }
        is ListRef.Mood -> songsWithAny(tagsOfMood(ref.id))
        is ListRef.Feed -> lists.feedItems.filter { it.feedId == ref.id }.mapNotNull { byId[it.songId] }
    }

    /** Songs that carry at least one of the tags. */
    fun songsWithAny(tagIds: Set<Long>): List<Song> = songs.filter { song -> tagsOf(song.id).any { it in tagIds } }

    fun tagsOf(songId: Long): Set<Long> = tagsOfSong[songId].orEmpty()
    fun tagsOfMood(moodId: Long): Set<Long> = lists.moodTags.filter { it.moodId == moodId }.mapTo(HashSet()) { it.tagId }
    /** The songs that no other album has. */
    fun onlyIn(album: Long): List<Song> {
        val others = lists.albumSongs.filter { it.albumId != album }.mapTo(HashSet()) { it.songId }
        return songsIn(ListRef.Album(album)).filter { it.id !in others }
    }

    fun albumsOf(songId: Long): Set<Long> = lists.albumSongs.filter { it.songId == songId }.mapTo(HashSet()) { it.albumId }

    /** Name of the album or mood. `null` for built-in lists and deleted ones. */
    fun nameOf(ref: ListRef): String? = when (ref) {
        is ListRef.Album -> lists.albums.find { it.id == ref.id }?.name
        is ListRef.Mood -> lists.moods.find { it.id == ref.id }?.name
        is ListRef.Feed -> lists.feeds.find { it.id == ref.id }?.title
        else -> null
    }
}
