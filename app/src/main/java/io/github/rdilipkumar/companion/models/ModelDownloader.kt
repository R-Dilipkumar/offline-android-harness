package io.github.rdilipkumar.companion.models

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

sealed interface DownloadProgress {
  data class Bytes(val doneBytes: Long, val totalBytes: Long) : DownloadProgress
  data object Checking : DownloadProgress
}

/** A failure that trying again won't fix. */
class DownloadRefused(message: String) : IOException(message)

/**
 * Downloads into "<name>.part", checks size and SHA-256, then renames, so a file with the final name
 * is always complete. A stopped download carries on from where it got to. This package is the only
 * code in the app that uses the network.
 */
object ModelDownloader {
  private const val BUFFER_BYTES = 1024 * 1024
  private const val SPARE_SPACE_BYTES = 100L * 1024 * 1024

  suspend fun download(
    url: String,
    sizeBytes: Long,
    sha256: String,
    target: File,
    retryDelayMs: Long = 5_000,
    maxFailuresInARow: Int = 6,
    onProgress: (DownloadProgress) -> Unit = {},
  ) = withContext(Dispatchers.IO) {
    target.parentFile?.mkdirs()
    val part = File(target.parentFile, target.name + ".part")
    if (part.length() > sizeBytes) part.delete()

    val freeBytes = target.parentFile?.usableSpace ?: 0L
    val neededBytes = sizeBytes - part.length() + SPARE_SPACE_BYTES
    if (freeBytes < neededBytes) {
      throw DownloadRefused("Not enough free space: needs ${neededBytes / 1_000_000} MB, has ${freeBytes / 1_000_000} MB")
    }

    var failures = 0
    while (part.length() < sizeBytes) {
      val before = part.length()
      var failure: IOException? = null
      try {
        fetch(url, part, sizeBytes, onProgress)
      } catch (e: DownloadRefused) {
        throw e
      } catch (e: IOException) {
        failure = e
      }
      if (part.length() > before) failures = 0 else failures++
      if (part.length() < sizeBytes) {
        if (failures >= maxFailuresInARow) {
          throw failure ?: IOException("Download of $url stopped at ${part.length()} of $sizeBytes bytes")
        }
        delay(retryDelayMs)
      }
    }

    onProgress(DownloadProgress.Checking)
    if (part.length() != sizeBytes) {
      part.delete()
      throw DownloadRefused("Wrong size for ${target.name}: got ${part.length()}, expected $sizeBytes")
    }
    val actualSha256 = sha256Of(part)
    if (!actualSha256.equals(sha256, ignoreCase = true)) {
      part.delete()
      throw DownloadRefused("${target.name} failed its check (hash $actualSha256), so it was deleted")
    }
    if (!part.renameTo(target)) throw IOException("Could not rename ${part.path} to ${target.name}")
  }

  private suspend fun fetch(url: String, part: File, sizeBytes: Long, onProgress: (DownloadProgress) -> Unit) {
    val startBytes = part.length()
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
      connection.connectTimeout = 30_000
      connection.readTimeout = 60_000
      connection.setRequestProperty("Accept-Encoding", "identity")
      if (startBytes > 0) connection.setRequestProperty("Range", "bytes=$startBytes-")
      val code = connection.responseCode
      val append = when {
        code == HttpURLConnection.HTTP_PARTIAL -> true
        code == HttpURLConnection.HTTP_OK -> false  // the server ignored the range, so start over
        code in 500..599 -> throw IOException("HTTP $code from $url")
        else -> throw DownloadRefused("HTTP $code from $url")
      }
      connection.inputStream.use { input ->
        FileOutputStream(part, append).use { output ->
          val buffer = ByteArray(BUFFER_BYTES)
          var doneBytes = if (append) startBytes else 0L
          while (true) {
            coroutineContext.ensureActive()
            val count = input.read(buffer)
            if (count < 0) break
            output.write(buffer, 0, count)
            doneBytes += count
            onProgress(DownloadProgress.Bytes(doneBytes, sizeBytes))
          }
        }
      }
    } finally {
      connection.disconnect()
    }
  }

  private suspend fun sha256Of(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
      val buffer = ByteArray(BUFFER_BYTES)
      while (true) {
        coroutineContext.ensureActive()
        val count = input.read(buffer)
        if (count < 0) break
        digest.update(buffer, 0, count)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }
}
