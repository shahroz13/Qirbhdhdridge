package com.example.server

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Memory-safe streaming parser for HTTP multipart/form-data uploads.
 * Writes uploaded file bytes straight to an OutputStream without loading the file into RAM,
 * so large videos from an iPhone 5s upload cleanly without OOM errors.
 */
object MultipartParser {
  data class PartHeader(val fieldName: String, val fileName: String?, val contentType: String?)

  fun extractBoundary(contentTypeHeader: String?): String? {
    if (contentTypeHeader.isNullOrBlank()) return null
    val parts = contentTypeHeader.split(';')
    for (part in parts) {
      val trimmed = part.trim()
      if (trimmed.startsWith("boundary=", ignoreCase = true)) {
        return trimmed.substringAfter('=').trim().trim('"').takeIf { it.isNotEmpty() }
      }
    }
    return null
  }

  /**
   * Cleaner streaming entry point with explicit open/finish callbacks for each file part.
   */
  fun parseStream(
    input: InputStream,
    boundary: String,
    contentLength: Long,
    openFileTarget: (PartHeader) -> FileUploadSession?,
    onTextPart: (name: String, value: String) -> Unit,
    onProgress: (bytesRead: Long) -> Unit,
  ) {
    val firstBoundary = "--$boundary".toByteArray(Charsets.ISO_8859_1)
    val partDelimiter = "\r\n--$boundary".toByteArray(Charsets.ISO_8859_1)
    val counting = CountingBufferedStream(input, contentLength, onProgress)

    if (!skipUntilSequence(counting, firstBoundary)) return

    while (true) {
      val b1 = counting.readByte()
      val b2 = counting.readByte()
      if (b1 == -1 || b2 == -1) return
      if (b1 == '-'.code && b2 == '-'.code) return

      val headers = readPartHeaders(counting) ?: return
      val parsed = parseContentDisposition(headers["content-disposition"] ?: "", headers["content-type"])

      if (!parsed.fileName.isNullOrBlank()) {
        val session = openFileTarget(parsed)
        if (session != null) {
          var written = 0L
          var succeeded = false
          try {
            written = copyUntilDelimiter(counting, partDelimiter, session.outputStream)
            session.outputStream.flush()
            succeeded = true
          } finally {
            runCatching { session.outputStream.close() }
            session.onComplete(written, succeeded)
          }
        } else {
          copyUntilDelimiter(counting, partDelimiter, NullOutputStream)
        }
      } else {
        val baos = ByteArrayOutputStream()
        copyUntilDelimiter(counting, partDelimiter, baos)
        onTextPart(parsed.fieldName, baos.toString("UTF-8"))
      }
    }
  }

  data class FileUploadSession(
    val outputStream: OutputStream,
    val onComplete: (bytesWritten: Long, succeeded: Boolean) -> Unit,
  )

  private object NullOutputStream : OutputStream() {
    override fun write(b: Int) {}

    override fun write(b: ByteArray, off: Int, len: Int) {}
  }

  private fun parseContentDisposition(header: String, contentType: String?): PartHeader {
    var fieldName = ""
    var fileName: String? = null
    for (segment in header.split(';')) {
      val s = segment.trim()
      when {
        s.startsWith("name=", ignoreCase = true) -> {
          fieldName = s.substringAfter('=').trim().trim('"')
        }
        s.startsWith("filename*=", ignoreCase = true) -> {
          val raw = s.substringAfter('=').trim()
          val value = raw.substringAfter("''", raw)
          fileName = runCatching { java.net.URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
        }
        s.startsWith("filename=", ignoreCase = true) && fileName == null -> {
          fileName = s.substringAfter('=').trim().trim('"')
        }
      }
    }
    return PartHeader(fieldName = fieldName, fileName = fileName, contentType = contentType)
  }

  private fun readPartHeaders(stream: CountingBufferedStream): Map<String, String>? {
    val map = mutableMapOf<String, String>()
    while (true) {
      val line = stream.readAsciiLine() ?: return null
      if (line.isEmpty()) return map
      val colon = line.indexOf(':')
      if (colon > 0) {
        map[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
      }
    }
  }

  private fun skipUntilSequence(stream: CountingBufferedStream, seq: ByteArray): Boolean {
    var matched = 0
    while (true) {
      val b = stream.readByte()
      if (b == -1) return false
      if (b.toByte() == seq[matched]) {
        matched++
        if (matched == seq.size) return true
      } else {
        matched = if (b.toByte() == seq[0]) 1 else 0
      }
    }
  }

  /**
   * Copies bytes into [out] until [delimiter] is matched.
   * Uses a KMP failure table + holdback buffer so boundary bytes are never flushed to [out].
   */
  private fun copyUntilDelimiter(
    stream: CountingBufferedStream,
    delimiter: ByteArray,
    out: OutputStream,
  ): Long {
    val lps = buildLps(delimiter)
    val holdback = ByteArray(delimiter.size)
    val writeBuf = ByteArray(32 * 1024)
    var writePos = 0
    var matched = 0
    var totalWritten = 0L

    fun emit(byte: Byte) {
      writeBuf[writePos++] = byte
      if (writePos == writeBuf.size) {
        out.write(writeBuf, 0, writePos)
        totalWritten += writePos
        writePos = 0
      }
    }

    while (true) {
      val next = stream.readByte()
      if (next == -1) break
      val b = next.toByte()

      while (matched > 0 && b != delimiter[matched]) {
        val fallback = lps[matched - 1]
        val emitCount = matched - fallback
        for (i in 0 until emitCount) emit(holdback[i])
        if (fallback > 0) {
          System.arraycopy(holdback, emitCount, holdback, 0, fallback)
        }
        matched = fallback
      }

      if (b == delimiter[matched]) {
        holdback[matched] = b
        matched++
        if (matched == delimiter.size) {
          if (writePos > 0) {
            out.write(writeBuf, 0, writePos)
            totalWritten += writePos
          }
          return totalWritten
        }
      } else {
        emit(b)
      }
    }

    // Stream ended unexpectedly; flush buffered holdback too
    for (i in 0 until matched) emit(holdback[i])
    if (writePos > 0) {
      out.write(writeBuf, 0, writePos)
      totalWritten += writePos
    }
    return totalWritten
  }

  private fun buildLps(pattern: ByteArray): IntArray {
    val lps = IntArray(pattern.size)
    var len = 0
    var i = 1
    while (i < pattern.size) {
      if (pattern[i] == pattern[len]) {
        len++
        lps[i] = len
        i++
      } else if (len != 0) {
        len = lps[len - 1]
      } else {
        lps[i] = 0
        i++
      }
    }
    return lps
  }

  private class CountingBufferedStream(
    private val source: InputStream,
    private val maxBytes: Long,
    private val onProgress: (Long) -> Unit,
  ) {
    private val buffer = ByteArray(64 * 1024)
    private var pos = 0
    private var len = 0
    private var totalRead = 0L
    private var lastReported = 0L

    fun readByte(): Int {
      if (maxBytes in 0..totalRead) return -1
      if (pos >= len) {
        val toRead =
          if (maxBytes > 0) minOf(buffer.size.toLong(), maxBytes - totalRead).toInt()
          else buffer.size
        if (toRead <= 0) return -1
        val read = source.read(buffer, 0, toRead)
        if (read <= 0) return -1
        pos = 0
        len = read
      }
      val value = buffer[pos++].toInt() and 0xFF
      totalRead++
      if (totalRead - lastReported >= 32 * 1024 || (maxBytes > 0 && totalRead == maxBytes)) {
        lastReported = totalRead
        onProgress(totalRead)
      }
      return value
    }

    fun readAsciiLine(): String? {
      val sb = StringBuilder()
      while (true) {
        val b = readByte()
        if (b == -1) return if (sb.isEmpty()) null else sb.toString()
        if (b == '\n'.code) {
          if (sb.isNotEmpty() && sb[sb.length - 1] == '\r') sb.deleteCharAt(sb.length - 1)
          return sb.toString()
        }
        sb.append(b.toChar())
      }
    }
  }
}
