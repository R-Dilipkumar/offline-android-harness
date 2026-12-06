package io.github.rdilipkumar.companion.connectors.vault

import java.io.File
import java.io.IOException

data class VaultEntry(val path: String, val modifiedMs: Long, val sizeBytes: Long)

interface VaultFiles {
  val name: String

  val key: String

  fun readText(path: String): String?

  fun writeText(path: String, text: String)

  fun listMarkdown(folder: String = ""): List<VaultEntry>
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
    file.writeText(text)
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
