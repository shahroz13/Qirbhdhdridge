package com.example.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.util.NetworkUtils
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class TransferRepository(private val context: Context, private val dao: TransferDao) {
  val transfers: Flow<List<TransferRecord>> = dao.observeTransfers()
  val sharedItems: Flow<List<SharedItemEntity>> = dao.observeSharedItems()

  private val sharedCacheDir: File by lazy {
    File(context.cacheDir, "shared").apply { mkdirs() }
  }

  private val legacyReceivedDir: File by lazy {
    File(context.filesDir, "received").apply { mkdirs() }
  }

  suspend fun getSharedItemsSnapshot(): List<SharedItemEntity> =
    withContext(Dispatchers.IO) { dao.getSharedItemsSnapshot() }

  suspend fun getSharedItemById(id: String): SharedItemEntity? =
    withContext(Dispatchers.IO) { dao.getSharedItemById(id) }

  suspend fun incrementDownloadCount(id: String) =
    withContext(Dispatchers.IO) { dao.incrementDownloadCount(id) }

  suspend fun insertTransfer(record: TransferRecord): Long =
    withContext(Dispatchers.IO) { dao.insertTransfer(record) }

  suspend fun deleteTransfer(id: Long) = withContext(Dispatchers.IO) { dao.deleteTransfer(id) }

  suspend fun clearTransfers() = withContext(Dispatchers.IO) { dao.clearTransfers() }

  suspend fun addSharedNote(text: String): SharedItemEntity =
    withContext(Dispatchers.IO) {
      val clean = text.trim()
      val id = UUID.randomUUID().toString().replace("-", "").take(12)
      val title = if (clean.length > 48) clean.take(45) + "…" else clean
      val item =
        SharedItemEntity(
          id = id,
          displayName = title,
          mimeType = "text/plain",
          sizeBytes = clean.toByteArray(Charsets.UTF_8).size.toLong(),
          kind = TransferKind.NOTE,
          noteText = clean,
        )
      dao.upsertSharedItem(item)
      dao.insertTransfer(
        TransferRecord(
          displayName = title,
          mimeType = "text/plain",
          sizeBytes = item.sizeBytes,
          direction = TransferDirection.SENT,
          kind = TransferKind.NOTE,
          noteText = clean,
          remoteDevice = "Shared to Safari",
          remoteIp = "Local queue",
        )
      )
      item
    }

  /**
   * Copies the selected URI into app cache so the local HTTP server can stream it
   * reliably (even after temporary Photo Picker grants expire).
   */
  suspend fun addSharedFileFromUri(uri: Uri): SharedItemEntity? =
    withContext(Dispatchers.IO) {
      runCatching {
          val meta = queryUriMetadata(uri)
          val id = UUID.randomUUID().toString().replace("-", "").take(12)
          val safeName = NetworkUtils.sanitizeFileName(meta.displayName)
          val mime = NetworkUtils.guessMimeType(safeName, meta.mimeType)
          val targetFile = File(sharedCacheDir, "${id}_$safeName")

          var copiedBytes = 0L
          val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
          input.use { src ->
            targetFile.outputStream().use { dst ->
              val buffer = ByteArray(64 * 1024)
              while (true) {
                val read = src.read(buffer)
                if (read <= 0) break
                dst.write(buffer, 0, read)
                copiedBytes += read
              }
            }
          }

          val item =
            SharedItemEntity(
              id = id,
              displayName = safeName,
              mimeType = mime,
              sizeBytes = copiedBytes,
              kind = TransferKind.FILE,
              sourceUriString = uri.toString(),
              cachedFilePath = targetFile.absolutePath,
            )
          dao.upsertSharedItem(item)
          item
        }
        .getOrNull()
    }

  suspend fun removeSharedItem(item: SharedItemEntity) =
    withContext(Dispatchers.IO) {
      item.cachedFilePath?.let { path -> runCatching { File(path).delete() } }
      dao.deleteSharedItem(item.id)
    }

  suspend fun clearSharedItems() =
    withContext(Dispatchers.IO) {
      val current = dao.getSharedItemsSnapshot()
      current.forEach { item ->
        item.cachedFilePath?.let { path -> runCatching { File(path).delete() } }
      }
      dao.clearSharedItems()
    }

  fun openSharedItemStream(item: SharedItemEntity): InputStream? {
    val cached = item.cachedFilePath?.let(::File)
    if (cached != null && cached.exists() && cached.isFile) {
      return FileInputStream(cached)
    }
    val uriStr = item.sourceUriString ?: return null
    return runCatching { context.contentResolver.openInputStream(Uri.parse(uriStr)) }.getOrNull()
  }

  fun getSharedFile(item: SharedItemEntity): File? {
    val f = item.cachedFilePath?.let(::File) ?: return null
    return if (f.exists() && f.isFile) f else null
  }

  /**
   * Opens a zero-permission writable target for an uploaded file from iPhone 5s.
   * On Android 10+, writes into public Downloads/AirBridge via MediaStore.
   * On Android 7-9, writes into internal received directory exposed via FileProvider.
   */
  data class ReceivedTarget(
    val finalName: String,
    val mimeType: String,
    val outputStream: OutputStream,
    val uriString: String,
    val onSuccess: () -> Unit,
    val onAbort: () -> Unit,
  )

  fun createReceivedTarget(rawFileName: String, rawMimeType: String?): ReceivedTarget {
    val safeName = NetworkUtils.sanitizeFileName(rawFileName)
    val mime = NetworkUtils.guessMimeType(safeName, rawMimeType)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val values =
        ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, safeName)
          put(MediaStore.Downloads.MIME_TYPE, mime)
          put(
            MediaStore.Downloads.RELATIVE_PATH,
            "${Environment.DIRECTORY_DOWNLOADS}/AirBridge",
          )
          put(MediaStore.Downloads.IS_PENDING, 1)
        }
      val uri =
        context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
      if (uri != null) {
        val stream = context.contentResolver.openOutputStream(uri, "w")
        if (stream != null) {
          return ReceivedTarget(
            finalName = safeName,
            mimeType = mime,
            outputStream = stream,
            uriString = uri.toString(),
            onSuccess = {
              val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
              runCatching { context.contentResolver.update(uri, doneValues, null, null) }
            },
            onAbort = { runCatching { context.contentResolver.delete(uri, null, null) } },
          )
        } else {
          runCatching { context.contentResolver.delete(uri, null, null) }
        }
      }
    }

    // Fallback for API 24-28 or if MediaStore insert was unavailable.
    val uniqueFile = resolveUniqueFile(legacyReceivedDir, safeName)
    val authority = "${context.packageName}.fileprovider"
    val contentUri = FileProvider.getUriForFile(context, authority, uniqueFile)
    return ReceivedTarget(
      finalName = uniqueFile.name,
      mimeType = mime,
      outputStream = uniqueFile.outputStream(),
      uriString = contentUri.toString(),
      onSuccess = {},
      onAbort = { runCatching { uniqueFile.delete() } },
    )
  }

  private fun resolveUniqueFile(dir: File, fileName: String): File {
    var candidate = File(dir, fileName)
    if (!candidate.exists()) return candidate
    val dot = fileName.lastIndexOf('.')
    val base = if (dot > 0) fileName.substring(0, dot) else fileName
    val ext = if (dot > 0) fileName.substring(dot) else ""
    var idx = 1
    while (candidate.exists()) {
      candidate = File(dir, "${base}_$idx$ext")
      idx++
    }
    return candidate
  }

  private data class UriMetadata(val displayName: String, val mimeType: String?)

  private fun queryUriMetadata(uri: Uri): UriMetadata {
    var name: String? = null
    runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) name = cursor.getString(idx)
          }
        }
    }
    val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
    val fallbackName =
      uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "file_${System.currentTimeMillis()}"
    return UriMetadata(displayName = name ?: fallbackName, mimeType = mime)
  }
}
