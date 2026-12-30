package dev.kipmusic.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.Deflater

/**
 * All data and media in one ZIP file. A restore is first unpacked into a separate folder. If it is complete,
 * [applyRestore] puts it in place at the next launch, before the database opens. A broken backup never touches existing data.
 */
class Backup(private val dataDir: File) {
    private val staging = File(dataDir, "restore")
    private val ready = File(dataDir, "restore.ready")
    private val wipe = File(dataDir, "wipe")

    /** Every file that is written. The database log must be emptied beforehand. */
    suspend fun write(out: OutputStream) = withContext(Dispatchers.IO) {
        ZipOutputStream(out.buffered()).use { zip ->
            // Music, video and photos are already compressed.
            zip.setLevel(Deflater.BEST_SPEED)
            for (folder in Folders) File(dataDir, folder).walkTopDown().filter { it.isFile && wanted(it) }.forEach { file ->
                zip.putNextEntry(ZipEntry(file.relativeTo(dataDir).invariantSeparatorsPath))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry(MARK))
            zip.closeEntry()
        }
    }

    /** Unpacks and prepares the backup. Throws [IOException] for a broken or foreign file, existing data stays the same. */
    suspend fun prepareRestore(input: InputStream) = withContext(Dispatchers.IO) {
        ready.delete()
        staging.deleteRecursively()
        var complete = false
        try {
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name == MARK) { complete = true; continue }
                    val target = File(staging, entry.name)
                    val safe = target.canonicalPath.startsWith(staging.canonicalPath + File.separator)
                    if (!safe || Folders.none { entry.name.startsWith("$it/") }) throw IOException("Unknown backup")
                    target.parentFile!!.mkdirs()
                    target.outputStream().use { zip.copyTo(it) }
                }
            }
            if (!complete || !File(staging, "databases/$DB_NAME").exists()) throw IOException("Backup incomplete")
            ready.createNewFile()
        } catch (e: Exception) {
            staging.deleteRecursively()
            throw e as? IOException ?: IOException(e)
        }
    }

    /** Puts a prepared backup in place. Called while the app starts, before any file is opened. */
    fun applyRestore(): Boolean {
        if (!ready.exists()) return false
        for (folder in Folders) {
            val from = File(staging, folder)
            val to = File(dataDir, folder)
            // If interrupted, the remaining folders are moved at the next launch.
            if (!from.exists() && !to.exists()) continue
            if (from.exists()) {
                to.deleteRecursively()
                to.parentFile!!.mkdirs()
                if (!from.renameTo(to)) throw IOException("Backup not put in place: $folder")
            }
        }
        ready.delete()
        staging.deleteRecursively()
        return true
    }

    /** Everything goes at the next launch. */
    fun askWipe() { wipe.createNewFile() }

    /** Deletes everything if it was asked for. Called while the app starts, before any file is opened. The mark goes last, so an interrupted one is finished at the next launch. */
    fun applyWipe(): Boolean {
        if (!wipe.exists()) return false
        // "lib" belongs to the phone and leads to the program itself.
        dataDir.listFiles().orEmpty().filter { it != wipe && it.name != "lib" }.forEach { it.deleteRecursively() }
        wipe.delete()
        return true
    }

    private fun wanted(file: File) = !file.name.endsWith(".tmp") && !file.name.endsWith("-journal") &&
        (file.parentFile?.name != "databases" || file.name.startsWith(DB_NAME))

    private companion object {
        val Folders = listOf("databases", "files/datastore", "files/music", "files/covers", "files/media", "files/voice")
        const val MARK = "kipmusic"
    }
}

const val DB_NAME = "kipmusic.db"
