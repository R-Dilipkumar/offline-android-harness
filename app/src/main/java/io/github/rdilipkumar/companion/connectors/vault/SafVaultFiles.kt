package io.github.rdilipkumar.companion.connectors.vault

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.FileNotFoundException
import java.io.IOException

class SafVaultFiles(private val resolver: ContentResolver, private val treeUri: Uri) : VaultFiles {
  private data class Child(val documentId: String, val name: String, val isFolder: Boolean, val modifiedMs: Long, val sizeBytes: Long)

  private val rootId: String = DocumentsContract.getTreeDocumentId(treeUri)

  override val name: String = rootId.substringAfterLast(':').substringAfterLast('/').ifEmpty { rootId }

  override val key: String = treeUri.toString()

  override fun readText(path: String): String? = safely {
    val text = find(path)?.let(::read)
    if (!text.isNullOrEmpty()) return@safely text
    // A save cut off part way leaves the new text in the spare copy written just before it.
    find(spareOf(path))?.let(::read)?.takeIf { it.isNotEmpty() } ?: text
  }

  private fun read(documentId: String): String? = try {
    resolver.openInputStream(documentUri(documentId))?.use { it.readBytes().toString(Charsets.UTF_8) }
      ?: throw IOException("Could not open $documentId")
  } catch (e: FileNotFoundException) {
    null
  }

  /** A hidden copy next to the file, written in full before the file itself is emptied and written. */
  private fun spareOf(path: String): String =
    path.substringBeforeLast('/', "").let { folder -> (if (folder.isEmpty()) "" else "$folder/") + ".${path.substringAfterLast('/')}.part" }

  override fun writeText(path: String, text: String) = safely {
    // Providers can't swap a file in one step, so the spare copy keeps the text safe while the file is rewritten.
    val spare = spareOf(path)
    write(spare, text)
    write(path, text)
    find(spare)?.let { DocumentsContract.deleteDocument(resolver, documentUri(it)) }
    Unit
  }

  override fun listMarkdown(folder: String): List<VaultEntry> = safely { list(folder) }

  private fun <T> safely(work: () -> T): T = try {
    work()
  } catch (e: SecurityException) {
    throw IOException("The app no longer has access to the vault folder. Choose it again in Settings.", e)
  } catch (e: IllegalArgumentException) {
    throw IOException("The vault folder can't be found any more. Choose it again in Settings.", e)
  }

  private fun write(path: String, text: String) {
    val parts = split(path)
    var parentId = rootId
    for (folder in parts.dropLast(1)) {
      val existing = children(parentId).firstOrNull { it.name == folder }
      parentId = when {
        existing == null -> create(parentId, Document.MIME_TYPE_DIR, folder)
        existing.isFolder -> existing.documentId
        else -> throw IOException("$folder in $path is a file, not a folder")
      }
    }
    val fileName = parts.last()
    val documentId = children(parentId).firstOrNull { it.name == fileName && !it.isFolder }?.documentId
      // A provider may add the type's extension to the name; a spare copy's must stay exactly as given to be found again.
      ?: create(parentId, if (fileName.endsWith(".part")) "application/octet-stream" else MARKDOWN_MIME, fileName)
    resolver.openOutputStream(documentUri(documentId), "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
      ?: throw IOException("Could not write $path")
  }

  private fun list(folder: String): List<VaultEntry> {
    val startId = if (folder.isEmpty()) rootId else find(folder) ?: return emptyList()
    val found = mutableListOf<VaultEntry>()
    fun walk(documentId: String, prefix: String) {
      for (child in children(documentId)) {
        if (child.name.startsWith(".")) continue
        val path = if (prefix.isEmpty()) child.name else "$prefix/${child.name}"
        if (child.isFolder) {
          walk(child.documentId, path)
        } else if (child.name.endsWith(".md")) {
          found += VaultEntry(path, child.modifiedMs, child.sizeBytes)
        }
      }
    }
    walk(startId, folder.trim('/'))
    return found
  }

  private fun find(path: String): String? {
    var currentId = rootId
    for (part in split(path)) {
      currentId = children(currentId).firstOrNull { it.name == part }?.documentId ?: return null
    }
    return currentId
  }

  private fun children(parentId: String): List<Child> {
    val uri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
    val columns = arrayOf(
      Document.COLUMN_DOCUMENT_ID,
      Document.COLUMN_DISPLAY_NAME,
      Document.COLUMN_MIME_TYPE,
      Document.COLUMN_LAST_MODIFIED,
      Document.COLUMN_SIZE,
    )
    val cursor = resolver.query(uri, columns, null, null, null) ?: throw IOException("The vault folder can't be read. Choose it again in Settings.")
    return cursor.use {
      buildList {
        while (it.moveToNext()) {
          add(
            Child(
              documentId = it.getString(0),
              name = it.getString(1),
              isFolder = it.getString(2) == Document.MIME_TYPE_DIR,
              modifiedMs = if (it.isNull(3)) 0 else it.getLong(3),
              sizeBytes = if (it.isNull(4)) 0 else it.getLong(4),
            ),
          )
        }
      }
    }
  }

  private fun create(parentId: String, mimeType: String, name: String): String {
    val created = DocumentsContract.createDocument(resolver, documentUri(parentId), mimeType, name)
      ?: throw IOException("Could not create $name in the vault")
    return DocumentsContract.getDocumentId(created)
  }

  private fun documentUri(documentId: String): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)

  private fun split(path: String): List<String> {
    val parts = path.split('/').filter { it.isNotEmpty() }
    if (parts.isEmpty() || parts.any { it == ".." || it == "." }) throw IOException("Not a usable vault path: $path")
    return parts
  }

  private companion object {
    const val MARKDOWN_MIME = "text/markdown"
  }
}
