package com.example.server

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import com.example.data.TransferDirection
import com.example.data.TransferKind
import com.example.data.TransferRecord
import com.example.data.TransferRepository
import com.example.util.NetworkUtils
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.Collections
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class ActiveTransfer(
  val fileName: String,
  val direction: TransferDirection,
  val bytesTransferred: Long,
  val totalBytes: Long,
  val remoteDevice: String,
) {
  val progress: Float
    get() = if (totalBytes > 0) (bytesTransferred.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

/**
 * Lightweight, zero-dependency HTTP/1.1 server tailored for local Wi-Fi transfer
 * with iPhone 5s Safari (iOS 12.x).
 */
class LocalHttpServer(
  private val repository: TransferRepository,
  private val scope: CoroutineScope,
  private val isPinEnabled: () -> Boolean,
  private val currentPin: () -> String,
  private val onActiveTransfer: (ActiveTransfer?) -> Unit,
  private val onTransferEvent: (String) -> Unit,
) {
  private val running = AtomicBoolean(false)
  private var serverSocket: ServerSocket? = null
  private val executor = Executors.newCachedThreadPool()
  private val validTokens = Collections.synchronizedSet(mutableSetOf<String>())
  private val random = SecureRandom()

  var boundPort: Int = 0
    private set

  fun start(preferredPorts: IntRange = 8080..8090): Int? {
    if (running.get()) return boundPort
    for (port in preferredPorts) {
      val socket =
        runCatching {
            ServerSocket().apply {
              reuseAddress = true
              bind(InetSocketAddress("0.0.0.0", port))
            }
          }
          .getOrNull()
      if (socket != null) {
        serverSocket = socket
        boundPort = port
        running.set(true)
        executor.execute { acceptLoop(socket) }
        return port
      }
    }
    return null
  }

  fun stop() {
    running.set(false)
    validTokens.clear()
    runCatching { serverSocket?.close() }
    serverSocket = null
    boundPort = 0
    onActiveTransfer(null)
  }

  fun revokeSessions() {
    validTokens.clear()
  }

  private fun acceptLoop(socket: ServerSocket) {
    while (running.get() && !socket.isClosed) {
      val client =
        runCatching { socket.accept() }.getOrNull() ?: continue
      client.soTimeout = 120_000
      executor.execute { handleClient(client) }
    }
  }

  private fun handleClient(socket: Socket) {
    socket.use { s ->
      runCatching {
        val input = BufferedInputStream(s.getInputStream(), 64 * 1024)
        val output = BufferedOutputStream(s.getOutputStream(), 64 * 1024)

        val requestLine = readHeaderLine(input) ?: return
        val tokens = requestLine.split(' ')
        if (tokens.size < 2) return
        val method = tokens[0].uppercase(Locale.ROOT)
        val rawTarget = tokens[1]
        val path = rawTarget.substringBefore('?')

        val headers = mutableMapOf<String, String>()
        while (true) {
          val line = readHeaderLine(input) ?: return
          if (line.isEmpty()) break
          val idx = line.indexOf(':')
          if (idx > 0) {
            headers[line.substring(0, idx).trim().lowercase(Locale.ROOT)] =
              line.substring(idx + 1).trim()
          }
        }

        val remoteIp = s.inetAddress?.hostAddress ?: "unknown"
        val remoteDevice = NetworkUtils.describeDevice(headers["user-agent"])

        if (path == "/health") {
          sendText(output, 200, "OK", "text/plain", "ok")
          return
        }

        if (method == "POST" && path == "/api/auth") {
          handleAuth(input, output, headers)
          return
        }

        val authorized = isAuthorized(headers)
        if (!authorized) {
          if (path.startsWith("/api/")) {
            sendText(output, 401, "Unauthorized", "application/json", "{\"error\":\"pin_required\"}")
          } else {
            sendText(output, 200, "OK", "text/html; charset=utf-8", WebPortalHtml.pinPage())
          }
          return
        }

        when {
          (method == "GET" || method == "HEAD") && (path == "/" || path == "/index.html") -> {
            val deviceName = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android"
            val html = WebPortalHtml.mainPage(deviceName, isPinEnabled())
            sendBytes(
              output = output,
              status = 200,
              reason = "OK",
              contentType = "text/html; charset=utf-8",
              body = html.toByteArray(Charsets.UTF_8),
              headOnly = method == "HEAD",
            )
          }

          method == "GET" && path == "/api/state" -> handleState(output)

          (method == "GET" || method == "HEAD") && path.startsWith("/api/download/") -> {
            val id = path.removePrefix("/api/download/").substringBefore('/').trim()
            handleDownload(id, headers, output, remoteDevice, remoteIp, method == "HEAD")
          }

          method == "GET" && path.startsWith("/api/thumb/") -> {
            val id = path.removePrefix("/api/thumb/").substringBefore('/').trim()
            handleThumbnail(id, output)
          }

          method == "POST" && path == "/api/upload" -> {
            handleUpload(input, output, headers, remoteDevice, remoteIp)
          }

          method == "POST" && path == "/api/note" -> {
            handleNote(input, output, headers, remoteDevice, remoteIp)
          }

          else -> sendText(output, 404, "Not Found", "text/plain", "Not Found")
        }
      }
    }
  }

  private fun isAuthorized(headers: Map<String, String>): Boolean {
    if (!isPinEnabled()) return true
    val cookieHeader = headers["cookie"] ?: return false
    for (part in cookieHeader.split(';')) {
      val trimmed = part.trim()
      if (trimmed.startsWith("airbridge_token=")) {
        val token = trimmed.substringAfter('=')
        if (validTokens.contains(token)) return true
      }
    }
    return false
  }

  private fun handleAuth(
    input: InputStream,
    output: OutputStream,
    headers: Map<String, String>,
  ) {
    val len = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 1024) ?: 0
    val bodyBytes = readExact(input, len)
    val body = String(bodyBytes, Charsets.UTF_8)
    val pin =
      body.split('&')
        .firstOrNull { it.startsWith("pin=") }
        ?.substringAfter('=')
        ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
        ?.trim()
        ?: ""

    if (!isPinEnabled() || pin == currentPin()) {
      val token = newToken()
      validTokens.add(token)
      val html = "HTTP/1.1 303 See Other\r\n" +
        "Location: /\r\n" +
        "Set-Cookie: airbridge_token=$token; Path=/; HttpOnly; SameSite=Lax\r\n" +
        "Content-Length: 0\r\n" +
        "Connection: close\r\n\r\n"
      output.write(html.toByteArray(Charsets.ISO_8859_1))
      output.flush()
    } else {
      sendText(
        output,
        200,
        "OK",
        "text/html; charset=utf-8",
        WebPortalHtml.pinPage("Incorrect PIN. Check your Android screen and try again."),
      )
    }
  }

  private fun handleState(output: OutputStream) {
    val items = kotlinx.coroutines.runBlocking { repository.getSharedItemsSnapshot() }
    val filesJson = StringBuilder("[")
    val notesJson = StringBuilder("[")
    var firstFile = true
    var firstNote = true

    for (item in items) {
      if (item.kind == TransferKind.FILE) {
        if (!firstFile) filesJson.append(',')
        firstFile = false
        filesJson.append('{')
        filesJson.append("\"id\":\"").append(NetworkUtils.escapeJson(item.id)).append("\",")
        filesJson.append("\"name\":\"").append(NetworkUtils.escapeJson(item.displayName)).append("\",")
        filesJson.append("\"mime\":\"").append(NetworkUtils.escapeJson(item.mimeType)).append("\",")
        filesJson.append("\"size\":").append(item.sizeBytes)
        filesJson.append('}')
      } else {
        if (!firstNote) notesJson.append(',')
        firstNote = false
        notesJson.append('{')
        notesJson.append("\"id\":\"").append(NetworkUtils.escapeJson(item.id)).append("\",")
        notesJson.append("\"text\":\"").append(NetworkUtils.escapeJson(item.noteText ?: "")).append("\"")
        notesJson.append('}')
      }
    }
    filesJson.append(']')
    notesJson.append(']')

    val payload = "{\"files\":$filesJson,\"notes\":$notesJson}"
    sendText(output, 200, "OK", "application/json; charset=utf-8", payload)
  }

  private fun handleDownload(
    id: String,
    headers: Map<String, String>,
    output: OutputStream,
    remoteDevice: String,
    remoteIp: String,
    headOnly: Boolean,
  ) {
    val item = kotlinx.coroutines.runBlocking { repository.getSharedItemById(id) }
    if (item == null || item.kind != TransferKind.FILE) {
      sendText(output, 404, "Not Found", "text/plain", "File not found")
      return
    }
    val stream = repository.openSharedItemStream(item)
    if (stream == null) {
      sendText(output, 404, "Not Found", "text/plain", "File unavailable")
      return
    }

    stream.use { src ->
      val totalSize = repository.getSharedFile(item)?.length() ?: item.sizeBytes
      val rangeHeader = headers["range"]
      var start = 0L
      var end = if (totalSize > 0) totalSize - 1 else 0L
      var partial = false

      if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=") && totalSize > 0) {
        val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
        val bounds = spec.split('-')
        val reqStart = bounds.getOrNull(0)?.toLongOrNull()
        val reqEnd = bounds.getOrNull(1)?.toLongOrNull()
        if (reqStart != null && reqStart in 0 until totalSize) {
          start = reqStart
          end = if (reqEnd != null && reqEnd in start until totalSize) reqEnd else totalSize - 1
          partial = true
        }
      }

      val contentLength = if (totalSize > 0) (end - start + 1) else item.sizeBytes
      val asciiName = item.displayName.replace("\"", "_").replace(Regex("[^\\x20-\\x7E]"), "_")
      val encodedName = NetworkUtils.encodeRfc5987(item.displayName)

      val headerBuilder = StringBuilder()
      if (partial) {
        headerBuilder.append("HTTP/1.1 206 Partial Content\r\n")
        headerBuilder.append("Content-Range: bytes $start-$end/$totalSize\r\n")
      } else {
        headerBuilder.append("HTTP/1.1 200 OK\r\n")
      }
      headerBuilder.append("Content-Type: ${item.mimeType}\r\n")
      headerBuilder.append("Accept-Ranges: bytes\r\n")
      headerBuilder.append(
        "Content-Disposition: attachment; filename=\"$asciiName\"; filename*=UTF-8''$encodedName\r\n"
      )
      headerBuilder.append("Content-Length: $contentLength\r\n")
      headerBuilder.append("Connection: close\r\n\r\n")

      output.write(headerBuilder.toString().toByteArray(Charsets.ISO_8859_1))
      output.flush()
      if (headOnly) return

      if (start > 0) {
        skipFully(src, start)
      }

      val buffer = ByteArray(64 * 1024)
      var remaining = contentLength
      var sent = 0L
      var lastUpdate = 0L

      onActiveTransfer(
        ActiveTransfer(
          fileName = item.displayName,
          direction = TransferDirection.SENT,
          bytesTransferred = 0L,
          totalBytes = contentLength,
          remoteDevice = remoteDevice,
        )
      )

      try {
        while (remaining > 0) {
          val toRead = minOf(buffer.size.toLong(), remaining).toInt()
          val read = src.read(buffer, 0, toRead)
          if (read <= 0) break
          output.write(buffer, 0, read)
          remaining -= read
          sent += read
          if (sent - lastUpdate >= 64 * 1024 || remaining == 0L) {
            lastUpdate = sent
            onActiveTransfer(
              ActiveTransfer(
                fileName = item.displayName,
                direction = TransferDirection.SENT,
                bytesTransferred = sent,
                totalBytes = contentLength,
                remoteDevice = remoteDevice,
              )
            )
          }
        }
        output.flush()
      } finally {
        onActiveTransfer(null)
      }

      if (!partial || start == 0L) {
        scope.launch(Dispatchers.IO) {
          repository.incrementDownloadCount(item.id)
          repository.insertTransfer(
            TransferRecord(
              displayName = item.displayName,
              mimeType = item.mimeType,
              sizeBytes = sent,
              direction = TransferDirection.SENT,
              kind = TransferKind.FILE,
              localUriString = item.sourceUriString,
              remoteDevice = remoteDevice,
              remoteIp = remoteIp,
            )
          )
        }
        onTransferEvent("Sent ${item.displayName}")
      }
    }
  }

  private fun handleThumbnail(id: String, output: OutputStream) {
    val item = kotlinx.coroutines.runBlocking { repository.getSharedItemById(id) }
    val file = item?.let { repository.getSharedFile(it) }
    if (item == null || file == null || !NetworkUtils.isImageMime(item.mimeType)) {
      sendText(output, 404, "Not Found", "text/plain", "No preview")
      return
    }
    val thumbBytes =
      runCatching {
          val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
          BitmapFactory.decodeFile(file.absolutePath, bounds)
          var sample = 1
          while (bounds.outWidth / sample > 240 || bounds.outHeight / sample > 240) {
            sample *= 2
          }
          val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
          val bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return@runCatching null
          val baos = ByteArrayOutputStream()
          bitmap.compress(Bitmap.CompressFormat.JPEG, 78, baos)
          bitmap.recycle()
          baos.toByteArray()
        }
        .getOrNull()

    if (thumbBytes != null) {
      sendBytes(
        output = output,
        status = 200,
        reason = "OK",
        contentType = "image/jpeg",
        body = thumbBytes,
        extraHeaders = "Cache-Control: private, max-age=300\r\n",
      )
    } else {
      sendText(output, 404, "Not Found", "text/plain", "Preview unavailable")
    }
  }

  private fun handleUpload(
    input: InputStream,
    output: OutputStream,
    headers: Map<String, String>,
    remoteDevice: String,
    remoteIp: String,
  ) {
    val contentType = headers["content-type"]
    val boundary = MultipartParser.extractBoundary(contentType)
    val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
    if (boundary == null) {
      sendText(output, 400, "Bad Request", "application/json", "{\"error\":\"missing_boundary\"}")
      return
    }

    var savedCount = 0
    var activeName = "Upload"

    try {
      MultipartParser.parseStream(
        input = input,
        boundary = boundary,
        contentLength = contentLength,
        openFileTarget = { part ->
          val target = repository.createReceivedTarget(part.fileName ?: "upload", part.contentType)
          activeName = target.finalName
          onActiveTransfer(
            ActiveTransfer(
              fileName = activeName,
              direction = TransferDirection.RECEIVED,
              bytesTransferred = 0L,
              totalBytes = contentLength.coerceAtLeast(0L),
              remoteDevice = remoteDevice,
            )
          )
          MultipartParser.FileUploadSession(
            outputStream = target.outputStream,
            onComplete = { written, succeeded ->
              if (succeeded && written >= 0) {
                target.onSuccess()
                savedCount++
                scope.launch(Dispatchers.IO) {
                  repository.insertTransfer(
                    TransferRecord(
                      displayName = target.finalName,
                      mimeType = target.mimeType,
                      sizeBytes = written,
                      direction = TransferDirection.RECEIVED,
                      kind = TransferKind.FILE,
                      localUriString = target.uriString,
                      remoteDevice = remoteDevice,
                      remoteIp = remoteIp,
                    )
                  )
                }
                onTransferEvent("Received ${target.finalName}")
              } else {
                target.onAbort()
              }
            },
          )
        },
        onTextPart = { _, _ -> },
        onProgress = { bytesRead ->
          onActiveTransfer(
            ActiveTransfer(
              fileName = activeName,
              direction = TransferDirection.RECEIVED,
              bytesTransferred = bytesRead,
              totalBytes = contentLength.coerceAtLeast(0L),
              remoteDevice = remoteDevice,
            )
          )
        },
      )
    } finally {
      onActiveTransfer(null)
    }

    if (savedCount > 0) {
      sendText(output, 200, "OK", "application/json", "{\"saved\":$savedCount}")
    } else {
      sendText(output, 400, "Bad Request", "application/json", "{\"error\":\"no_file_received\"}")
    }
  }

  private fun handleNote(
    input: InputStream,
    output: OutputStream,
    headers: Map<String, String>,
    remoteDevice: String,
    remoteIp: String,
  ) {
    val len = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 64 * 1024) ?: 0
    if (len <= 0) {
      sendText(output, 400, "Bad Request", "application/json", "{\"error\":\"empty_note\"}")
      return
    }
    val text = String(readExact(input, len), Charsets.UTF_8).trim()
    if (text.isEmpty()) {
      sendText(output, 400, "Bad Request", "application/json", "{\"error\":\"empty_note\"}")
      return
    }
    val title = if (text.length > 48) text.take(45) + "…" else text
    scope.launch(Dispatchers.IO) {
      repository.insertTransfer(
        TransferRecord(
          displayName = title,
          mimeType = "text/plain",
          sizeBytes = text.toByteArray(Charsets.UTF_8).size.toLong(),
          direction = TransferDirection.RECEIVED,
          kind = TransferKind.NOTE,
          noteText = text,
          remoteDevice = remoteDevice,
          remoteIp = remoteIp,
        )
      )
    }
    onTransferEvent("Note received from $remoteDevice")
    sendText(output, 200, "OK", "application/json", "{\"ok\":true}")
  }

  private fun readHeaderLine(input: InputStream): String? {
    val sb = StringBuilder()
    while (sb.length < 8192) {
      val b = input.read()
      if (b == -1) return if (sb.isEmpty()) null else sb.toString()
      if (b == '\n'.code) {
        if (sb.isNotEmpty() && sb[sb.length - 1] == '\r') sb.deleteCharAt(sb.length - 1)
        return sb.toString()
      }
      sb.append(b.toChar())
    }
    return sb.toString()
  }

  private fun readExact(input: InputStream, count: Int): ByteArray {
    val out = ByteArray(count)
    var offset = 0
    while (offset < count) {
      val read = input.read(out, offset, count - offset)
      if (read <= 0) break
      offset += read
    }
    return if (offset == count) out else out.copyOf(offset)
  }

  private fun skipFully(input: InputStream, bytes: Long) {
    var left = bytes
    val scratch = ByteArray(16 * 1024)
    while (left > 0) {
      val read = input.read(scratch, 0, minOf(scratch.size.toLong(), left).toInt())
      if (read <= 0) break
      left -= read
    }
  }

  private fun sendText(
    output: OutputStream,
    status: Int,
    reason: String,
    contentType: String,
    body: String,
  ) {
    sendBytes(output, status, reason, contentType, body.toByteArray(Charsets.UTF_8))
  }

  private fun sendBytes(
    output: OutputStream,
    status: Int,
    reason: String,
    contentType: String,
    body: ByteArray,
    headOnly: Boolean = false,
    extraHeaders: String = "",
  ) {
    val header =
      "HTTP/1.1 $status $reason\r\n" +
        "Content-Type: $contentType\r\n" +
        "Content-Length: ${body.size}\r\n" +
        "Cache-Control: no-store\r\n" +
        extraHeaders +
        "Connection: close\r\n\r\n"
    output.write(header.toByteArray(Charsets.ISO_8859_1))
    if (!headOnly) output.write(body)
    output.flush()
  }

  private fun newToken(): String {
    val bytes = ByteArray(16)
    random.nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
  }
}
