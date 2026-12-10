package io.github.rdilipkumar.companion.models

import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import kotlin.coroutines.coroutineContext

/** Downloads a speech model and unpacks it. It only gets its final name once it's complete. */
object SpeechInstaller {
  suspend fun install(part: SpeechPart, root: File, onProgress: (DownloadProgress) -> Unit) = withContext(Dispatchers.IO) {
    root.mkdirs()
    val download = File(root, part.fileName)
    ModelDownloader.download(part.url, part.sizeBytes, part.sha256, download, onProgress = onProgress)
    if (part.fileName.endsWith(".tar.bz2")) {
      onProgress(DownloadProgress.Checking)
      unpack(download, root, part.installedAs)
      download.delete()
    }
  }

  /** Unpacks [archive], whose files sit in a top folder called [folderName], to root/[folderName]. */
  internal suspend fun unpack(archive: File, root: File, folderName: String) {
    val temp = File(root, ".unpacking-$folderName")
    temp.deleteRecursively()
    temp.mkdirs()
    val tempPrefix = temp.canonicalPath + File.separator
    TarArchiveInputStream(BZip2CompressorInputStream(BufferedInputStream(archive.inputStream()))).use { tar ->
      while (true) {
        coroutineContext.ensureActive()
        val entry = tar.nextEntry ?: break
        val out = File(temp, entry.name)
        if (!out.canonicalPath.startsWith(tempPrefix)) throw IOException("Unsafe path in ${archive.name}: ${entry.name}")
        if (entry.isDirectory) {
          out.mkdirs()
        } else {
          out.parentFile?.mkdirs()
          out.outputStream().use { tar.copyTo(it) }
        }
      }
    }
    val unpacked = File(temp, folderName)
    if (!unpacked.isDirectory) throw IOException("${archive.name} has no $folderName folder in it")
    val target = File(root, folderName)
    target.deleteRecursively()
    if (!unpacked.renameTo(target)) throw IOException("Could not move $folderName into place")
    temp.deleteRecursively()
  }
}
