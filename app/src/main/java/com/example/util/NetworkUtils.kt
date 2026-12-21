package com.example.util

import android.webkit.MimeTypeMap
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URLEncoder
import java.text.DecimalFormat
import java.util.Locale

object NetworkUtils {
  data class LocalAddressInfo(val ip: String, val interfaceName: String, val isHotspotLikely: Boolean)

  /**
   * Returns the best LAN IPv4 address for local Wi-Fi or hotspot transfer.
   * Prefers wlan/ap/swlan interfaces over cellular or virtual bridges.
   */
  fun findLocalIpv4(): LocalAddressInfo? {
    return runCatching {
        val candidates = mutableListOf<LocalAddressInfo>()
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        while (interfaces.hasMoreElements()) {
          val nif = interfaces.nextElement()
          if (!nif.isUp || nif.isLoopback || nif.isVirtual) continue
          val name = nif.name.lowercase(Locale.ROOT)
          val addrs = nif.inetAddresses
          while (addrs.hasMoreElements()) {
            val addr = addrs.nextElement()
            if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
              val ip = addr.hostAddress ?: continue
              val hotspot = name.startsWith("ap") || name.startsWith("swlan") || ip.startsWith("192.168.43.") || ip.startsWith("172.20.10.")
              candidates.add(LocalAddressInfo(ip, name, hotspot))
            }
          }
        }
        candidates.minByOrNull { info ->
          when {
            info.interfaceName.startsWith("wlan") -> 0
            info.interfaceName.startsWith("ap") || info.interfaceName.startsWith("swlan") -> 1
            info.interfaceName.startsWith("eth") || info.interfaceName.startsWith("en") -> 2
            info.interfaceName.startsWith("rmnet") || info.interfaceName.startsWith("ccmni") -> 9
            else -> 5
          }
        }
      }
      .getOrNull()
  }

  /**
   * Parses a friendly device name from the HTTP User-Agent header.
   * Specifically recognizes iPhone 5s / iOS 12 Safari browsers.
   */
  fun describeDevice(userAgent: String?): String {
    if (userAgent.isNullOrBlank()) return "Local browser"
    val ua = userAgent
    val iosVersion =
      Regex("OS (\\d+)[_.](\\d+)").find(ua)?.let { "${it.groupValues[1]}.${it.groupValues[2]}" }
    return when {
      ua.contains("iPhone", ignoreCase = true) -> {
        if (iosVersion != null) "iPhone • iOS $iosVersion" else "iPhone"
      }
      ua.contains("iPad", ignoreCase = true) -> {
        if (iosVersion != null) "iPad • iOS $iosVersion" else "iPad"
      }
      ua.contains("iPod", ignoreCase = true) -> "iPod touch"
      ua.contains("Macintosh", ignoreCase = true) -> "Mac"
      ua.contains("Windows", ignoreCase = true) -> "Windows PC"
      ua.contains("Android", ignoreCase = true) -> "Android"
      ua.contains("Linux", ignoreCase = true) -> "Linux"
      else -> "Local device"
    }
  }

  fun sanitizeFileName(rawName: String?): String {
    val base =
      (rawName ?: "file")
        .replace('\\', '/')
        .substringAfterLast('/')
        .replace(Regex("[\\u0000-\\u001F\\u007F:*?\"<>|]"), "_")
        .trim()
        .trimStart('.')
    if (base.isEmpty()) return "received_${System.currentTimeMillis()}"
    return if (base.length > 140) {
      val ext = base.substringAfterLast('.', "")
      if (ext.isNotEmpty() && ext.length <= 10) {
        base.take(128) + "." + ext
      } else {
        base.take(140)
      }
    } else {
      base
    }
  }

  fun guessMimeType(fileName: String, fallback: String? = null): String {
    if (!fallback.isNullOrBlank() && fallback != "application/octet-stream") {
      return fallback
    }
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val fromMap =
      if (ext.isNotEmpty()) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) else null
    if (!fromMap.isNullOrBlank()) return fromMap
    return when (ext) {
      "heic", "heif" -> "image/heic"
      "jpg", "jpeg" -> "image/jpeg"
      "png" -> "image/png"
      "gif" -> "image/gif"
      "webp" -> "image/webp"
      "mov" -> "video/quicktime"
      "mp4", "m4v" -> "video/mp4"
      "m4a" -> "audio/mp4"
      "mp3" -> "audio/mpeg"
      "wav" -> "audio/wav"
      "pdf" -> "application/pdf"
      "zip" -> "application/zip"
      "txt", "log", "md" -> "text/plain"
      "json" -> "application/json"
      "csv" -> "text/csv"
      else -> fallback?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
    }
  }

  fun encodeRfc5987(value: String): String {
    return URLEncoder.encode(value, "UTF-8").replace("+", "%20")
  }

  fun formatBytes(bytes: Long): String {
    if (bytes < 0) return "0 B"
    if (bytes < 1024) return "$bytes B"
    val df = DecimalFormat("#.#")
    val kb = bytes / 1024.0
    if (kb < 1024) return "${df.format(kb)} KB"
    val mb = kb / 1024.0
    if (mb < 1024) return "${df.format(mb)} MB"
    val gb = mb / 1024.0
    return "${DecimalFormat("#.##").format(gb)} GB"
  }

  fun isImageMime(mimeType: String): Boolean = mimeType.startsWith("image/", ignoreCase = true)

  fun isVideoMime(mimeType: String): Boolean = mimeType.startsWith("video/", ignoreCase = true)

  fun isAudioMime(mimeType: String): Boolean = mimeType.startsWith("audio/", ignoreCase = true)

  fun generatePin(): String {
    val num = (1000..9999).random()
    return num.toString()
  }

  fun escapeJson(input: String): String {
    val sb = StringBuilder(input.length + 16)
    for (ch in input) {
      when (ch) {
        '"' -> sb.append("\\\"")
        '\\' -> sb.append("\\\\")
        '\b' -> sb.append("\\b")
        '\u000C' -> sb.append("\\f")
        '\n' -> sb.append("\\n")
        '\r' -> sb.append("\\r")
        '\t' -> sb.append("\\t")
        else -> {
          if (ch.code < 0x20) {
            sb.append(String.format(Locale.ROOT, "\\u%04x", ch.code))
          } else {
            sb.append(ch)
          }
        }
      }
    }
    return sb.toString()
  }
}
