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
import java.util.Locale
import kotlin.coroutines.CoroutineContext

/** Şarkı kayıtları ve dosyaları. [undoMs] dizayndaki geri alma süresidir (`sureMs.geriAl`). */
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
    private val order = compareBy<Song, String>(Collator.getInstance(Locale.forLanguageTag("tr"))) { it.title }
        .thenBy { it.id }

    /** Ada göre sıralı. Silinmeyi bekleyen şarkılar görünmez. */
    val songs: Flow<List<Song>> = combine(dao.all(), deletes.hidden) { all, gone ->
        all.filter { it.id !in gone }.sortedWith(order)
    }.flowOn(io)

    /** Geri alınabilecek son silme. */
    val undoable: StateFlow<Long?> get() = deletes.undoable

    private val memberships = combine(
        lists.tags(), lists.songTags(), lists.albums(), lists.albumSongs(),
        combine(lists.kips(), lists.kipTags(), ::Pair),
    ) { tags, songTags, albums, albumSongs, (kips, kipTags) ->
        Lists(tags, songTags, albums, albumSongs, kips, kipTags)
    }

    /** Şarkılar ve onları toplayan listeler. */
    val music: Flow<Music> = combine(songs, memberships, ::Music).flowOn(io)

    suspend fun list(ref: ListRef): List<Song> = music.first().songsIn(ref)

    suspend fun allLists(): List<ListRef> = music.first().allLists

    /** Aynı ad varsa var olan etiket kullanılır. */
    suspend fun addTag(name: String): Long =
        lists.tagByName(name.trim())?.id ?: lists.insert(Tag(name = name.trim()))

    suspend fun setTag(songId: Long, tagId: Long, on: Boolean) =
        if (on) lists.insert(SongTag(songId, tagId)) else lists.removeTag(songId, tagId)

    suspend fun addAlbum(name: String, color: Int): Long = lists.insert(Album(name = name.trim(), color = color))

    suspend fun setInAlbum(songId: Long, albumId: Long, on: Boolean) =
        if (on) lists.insert(AlbumSong(albumId, songId, lists.nextPosition(albumId)))
        else lists.removeFromAlbum(albumId, songId)

    suspend fun deleteAlbum(id: Long) = lists.deleteAlbum(id)

    suspend fun addKip(name: String, color: Int, tagIds: Set<Long>): Long {
        require(tagIds.isNotEmpty()) { "Kip en az bir etiket ister" }
        val id = lists.insert(Kip(name = name.trim(), color = color))
        tagIds.forEach { lists.insert(KipTag(id, it)) }
        return id
    }

    suspend fun deleteKip(id: Long) = lists.deleteKip(id)

    // SQLite tek sorguda sınırlı sayıda değişken alır.
    suspend fun byIds(ids: List<Long>): Map<Long, Song> =
        ids.distinct().chunked(500).flatMap { dao.byIds(it) }.associateBy { it.id }

    /** Silinmeyi bekleyen şarkıyı da bulur. */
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
    val kips: List<Kip> = emptyList(),
    val kipTags: List<KipTag> = emptyList(),
)

data class Music(val songs: List<Song> = emptyList(), val lists: Lists = Lists()) {
    private val byId by lazy { songs.associateBy { it.id } }
    private val tagsOfSong by lazy { lists.songTags.groupBy({ it.songId }, { it.tagId }).mapValues { it.value.toSet() } }

    val allLists: List<ListRef>
        get() = listOf(ListRef.All, ListRef.Favorites) + lists.albums.map { ListRef.Album(it.id) } + lists.kips.map { ListRef.Kip(it.id) }

    fun songsIn(ref: ListRef): List<Song> = when (ref) {
        ListRef.All -> songs
        ListRef.Favorites -> songs.filter { it.favorite }
        is ListRef.Album -> lists.albumSongs.filter { it.albumId == ref.id }.mapNotNull { byId[it.songId] }
        is ListRef.Kip -> songsWithAny(tagsOfKip(ref.id))
    }

    /** Etiketlerden en az birini taşıyan şarkılar. */
    fun songsWithAny(tagIds: Set<Long>): List<Song> = songs.filter { song -> tagsOf(song.id).any { it in tagIds } }

    fun tagsOf(songId: Long): Set<Long> = tagsOfSong[songId].orEmpty()
    fun tagsOfKip(kipId: Long): Set<Long> = lists.kipTags.filter { it.kipId == kipId }.mapTo(HashSet()) { it.tagId }
    fun albumsOf(songId: Long): Set<Long> = lists.albumSongs.filter { it.songId == songId }.mapTo(HashSet()) { it.albumId }

    /** Albüm veya kip adı. Hazır listelerde ve silinmiş olanda `null`. */
    fun nameOf(ref: ListRef): String? = when (ref) {
        is ListRef.Album -> lists.albums.find { it.id == ref.id }?.name
        is ListRef.Kip -> lists.kips.find { it.id == ref.id }?.name
        else -> null
    }
}
