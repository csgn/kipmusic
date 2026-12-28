package dev.kipmusic

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Sessiz WAV. [seed] içeriği değiştirir, böylece aynı süreli iki dosya farklı olur. */
fun wav(dir: File, name: String, sec: Int, seed: Int = name.hashCode()): File {
    val data = 8000 * 2 * sec
    val bytes = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
        .put("RIFF".toByteArray()).putInt(36 + data).put("WAVEfmt ".toByteArray())
        .putInt(16).putShort(1).putShort(1).putInt(8000).putInt(16000).putShort(2).putShort(16)
        .put("data".toByteArray()).putInt(data).putInt(seed)
    return File(dir, name).apply { writeBytes(bytes.array()) }
}

/** ID3v2.3 etiketi ve 10 saniyelik boş MP3 kareleri. */
fun mp3(dir: File, name: String, title: String?, artist: String?, cover: ByteArray?): File {
    fun size(n: Int) = ByteBuffer.allocate(4).putInt(n).array()
    fun frame(id: String, body: ByteArray) = id.toByteArray() + size(body.size) + byteArrayOf(0, 0) + body
    fun text(id: String, value: String) =
        frame(id, byteArrayOf(1, 0xFF.toByte(), 0xFE.toByte()) + value.toByteArray(Charsets.UTF_16LE))

    val tag = ByteArrayOutputStream()
    if (title != null) tag.write(text("TIT2", title))
    if (artist != null) tag.write(text("TPE1", artist))
    if (cover != null) tag.write(frame("APIC", byteArrayOf(0) + "image/png".toByteArray() + byteArrayOf(0, 3, 0) + cover))
    val length = tag.size()
    val out = ByteArrayOutputStream()
    out.write("ID3".toByteArray() + byteArrayOf(3, 0, 0))
    for (shift in listOf(21, 14, 7, 0)) out.write(length shr shift and 127)
    out.write(tag.toByteArray())
    val audio = ByteArray(417).also { it[0] = -1; it[1] = 0xFB.toByte(); it[2] = 0x90.toByte() }
    repeat(383) { out.write(audio) }
    return File(dir, name).apply { writeBytes(out.toByteArray()) }
}

fun junk(dir: File, name: String): File = File(dir, name).apply { writeText("bu bir müzik değil ".repeat(400)) }
