package io.github.rdilipkumar.companion.connectors.vault

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class VaultEntry(val path: String, val modifiedMs: Long, val sizeBytes: Long)

interface VaultFiles {
  val name: String

  val key: String

  fun readText(path: String): String?

  /** Writes the whole file. A crash part way leaves the old text or the new, never an empty file. */
  fun writeText(path: String, text: String)

  fun listMarkdown(folder: String = ""): List<VaultEntry>

  /**
   * Writes [after] only if the file still holds [before] (null: no file), so an edit made meanwhile by another app,
   * like Obsidian sync, isn't overwritten. Throws IOException when it changed.
   */
  fun replaceText(path: String, before: String?, after: String) {
    if (readText(path) != before) {
      throw IOException("$path was changed by another app (maybe a sync) just now, so nothing was written. Try again.")
    }
    writeText(path, after)
  }
}

class DirectoryVaultFiles(private val root: File) : VaultFiles {
  override val name: String = root.name

  override val key: String = root.canonicalPath

  override fun readText(path: String): String? {
    val file = resolve(path)
    return if (file.isFile) file.readText() else null
  }

  override fun writeText(path: String, text: String) {
    val file = resolve(path)
    val parent = file.parentFile ?: throw IOException("No folder for $path")
    if (!parent.isDirectory && !parent.mkdirs()) throw IOException("Could not make the folder for $path")
    val part = File(parent, ".${file.name}.part")
    part.writeText(text)
    try {
      Files.move(part.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (e: IOException) {
      part.delete()
      throw IOException("Could not save $path: ${e.message}", e)
    }
  }

  override fun listMarkdown(folder: String): List<VaultEntry> {
    val start = if (folder.isEmpty()) root else resolve(folder)
    if (!start.isDirectory) return emptyList()
    return start.walkTopDown()
      .onEnter { it == start || !it.name.startsWith(".") }
      .filter { it.isFile && it.name.endsWith(".md") }
      .map { VaultEntry(it.relativeTo(root).invariantSeparatorsPath, it.lastModified(), it.length()) }
      .toList()
  }

  private fun resolve(path: String): File {
    val file = File(root, path).canonicalFile
    if (!file.path.startsWith(root.canonicalFile.path)) throw IOException("$path is outside the vault")
    return file
  }
}
