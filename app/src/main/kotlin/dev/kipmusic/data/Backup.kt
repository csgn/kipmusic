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
 * Bütün veri ve medya tek ZIP dosyasında. Geri yükleme önce ayrı bir klasöre açılır, eksiksiz çıkarsa
 * [applyRestore] bir sonraki açılışta, veritabanı açılmadan yerine koyar. Yarım kalan yedek var olan veriye dokunmaz.
 */
class Backup(private val dataDir: File) {
    private val staging = File(dataDir, "restore")
    private val ready = File(dataDir, "restore.ready")

    /** Yazılan bütün dosyalar. Veritabanı günlüğü önceden boşaltılmış olmalıdır. */
    suspend fun write(out: OutputStream) = withContext(Dispatchers.IO) {
        ZipOutputStream(out.buffered()).use { zip ->
            // Müzik, video ve fotoğraf zaten sıkışıktır.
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

    /** Yedeği açar ve hazırlar. Bozuk veya başka bir dosyaysa [IOException] atar, var olan veri aynı kalır. */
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
                    if (!safe || Folders.none { entry.name.startsWith("$it/") }) throw IOException("Tanınmayan yedek")
                    target.parentFile!!.mkdirs()
                    target.outputStream().use { zip.copyTo(it) }
                }
            }
            if (!complete || !File(staging, "databases/$DB_NAME").exists()) throw IOException("Yedek eksik")
            ready.createNewFile()
        } catch (e: Exception) {
            staging.deleteRecursively()
            throw e as? IOException ?: IOException(e)
        }
    }

    /** Hazır yedek varsa yerine koyar. Uygulama açılırken, hiçbir dosya açılmadan çağrılır. */
    fun applyRestore(): Boolean {
        if (!ready.exists()) return false
        for (folder in Folders) {
            val from = File(staging, folder)
            val to = File(dataDir, folder)
            // Yarıda kesilirse kalan klasörler sonraki açılışta taşınır.
            if (!from.exists() && !to.exists()) continue
            if (from.exists()) {
                to.deleteRecursively()
                to.parentFile!!.mkdirs()
                if (!from.renameTo(to)) throw IOException("Yedek yerine konamadı: $folder")
            }
        }
        ready.delete()
        staging.deleteRecursively()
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
