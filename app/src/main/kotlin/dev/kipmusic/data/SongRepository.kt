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
    val music: Flow<Music> = combine(songs, memberships, ::Music).flowOn(io)

    suspend fun list(ref: ListRef): List<Song> = music.first().songsIn(ref)

    suspend fun allLists(): List<ListRef> = music.first().allLists

    /** An existing tag with the same name is reused. */
    suspend fun addTag(name: String): Long =
        lists.tagByName(name.trim())?.id ?: lists.insert(Tag(name = name.trim()))

    suspend fun setTag(songId: Long, tagId: Long, on: Boolean) =
        if (on) lists.insert(SongTag(songId, tagId)) else lists.removeTag(songId, tagId)

    suspend fun addAlbum(name: String, color: Int): Long = lists.insert(Album(name = name.trim(), color = color))

    suspend fun setInAlbum(songId: Long, albumId: Long, on: Boolean) =
        if (on) lists.insert(AlbumSong(albumId, songId, lists.nextPosition(albumId)))
        else lists.removeFromAlbum(albumId, songId)

    suspend fun deleteAlbum(id: Long) = lists.deleteAlbum(id)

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

    suspend fun setFavorite(id: Long, on: Boolean) = dao.setFavorite(id, on)

    fun delete(id: Long) = deletes.delete(id)

    fun undoDelete(id: Long) = deletes.undo(id)

    fun deleteFiles(song: Song) {
        fileOf(song).delete()
        song.coverFile?.let { File(coversDir, it).delete() }
    }

    val musicDir: File get() = File(filesDir, "music")
    val coversDir: File get() = File(filesDir, "covers")
    fun fileOf(song: Song): File = File(musicDir, song.file)
}

data class Lists(
    val tags: List<Tag> = emptyList(),
    val songTags: List<SongTag> = emptyList(),
    val albums: List<Album> = emptyList(),
    val albumSongs: List<AlbumSong> = emptyList(),
    val moods: List<Mood> = emptyList(),
    val moodTags: List<MoodTag> = emptyList(),
)

data class Music(val songs: List<Song> = emptyList(), val lists: Lists = Lists()) {
    private val byId by lazy { songs.associateBy { it.id } }
    private val tagsOfSong by lazy { lists.songTags.groupBy({ it.songId }, { it.tagId }).mapValues { it.value.toSet() } }

    val allLists: List<ListRef>
        get() = listOf(ListRef.All, ListRef.Favorites) + lists.albums.map { ListRef.Album(it.id) } + lists.moods.map { ListRef.Mood(it.id) }

    fun songsIn(ref: ListRef): List<Song> = when (ref) {
        ListRef.All -> songs
        ListRef.Favorites -> songs.filter { it.favorite }
        ListRef.Other -> emptyList()
        is ListRef.Album -> lists.albumSongs.filter { it.albumId == ref.id }.mapNotNull { byId[it.songId] }
        is ListRef.Mood -> songsWithAny(tagsOfMood(ref.id))
    }

    /** Songs that carry at least one of the tags. */
    fun songsWithAny(tagIds: Set<Long>): List<Song> = songs.filter { song -> tagsOf(song.id).any { it in tagIds } }

    fun tagsOf(songId: Long): Set<Long> = tagsOfSong[songId].orEmpty()
    fun tagsOfMood(moodId: Long): Set<Long> = lists.moodTags.filter { it.moodId == moodId }.mapTo(HashSet()) { it.tagId }
    fun albumsOf(songId: Long): Set<Long> = lists.albumSongs.filter { it.songId == songId }.mapTo(HashSet()) { it.albumId }

    /** Name of the album or mood. `null` for built-in lists and deleted ones. */
    fun nameOf(ref: ListRef): String? = when (ref) {
        is ListRef.Album -> lists.albums.find { it.id == ref.id }?.name
        is ListRef.Mood -> lists.moods.find { it.id == ref.id }?.name
        else -> null
    }
}
