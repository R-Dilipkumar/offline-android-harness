package io.github.rdilipkumar.companion.models

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.io.IOException

/** Copies a folder the user picked (a document tree) into a folder of the app's own, with everything inside it. */
object FolderImporter {
  /** The picked folder's own name, used as the model's name. */
  fun folderName(resolver: ContentResolver, tree: Uri): String {
    val rootId = DocumentsContract.getTreeDocumentId(tree)
    val uri = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
    resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) return cursor.getString(0)
    }
    return rootId.substringAfterLast('/').substringAfterLast(':')
  }

  fun copy(resolver: ContentResolver, tree: Uri, target: File, onBytes: (Long) -> Unit = {}) {
    var copied = 0L
    fun walk(documentId: String, into: File) {
      if (!into.isDirectory && !into.mkdirs()) throw IOException("Could not make ${into.path}")
      val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId)
      val columns = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
      )
      val cursor = resolver.query(children, columns, null, null, null) ?: throw IOException("The folder can't be read")
      cursor.use {
        while (it.moveToNext()) {
          val id = it.getString(0)
          val name = it.getString(1)
          if (name.contains('/') || name == "." || name == "..") continue
          if (it.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
            walk(id, File(into, name))
          } else {
            val input = resolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, id))
              ?: throw IOException("Could not open $name")
            input.use { source ->
              File(into, name).outputStream().use { sink ->
                val buffer = ByteArray(BUFFER_BYTES)
                while (true) {
                  val read = source.read(buffer)
                  if (read < 0) break
                  sink.write(buffer, 0, read)
                  copied += read
                  onBytes(copied)
                }
              }
            }
          }
        }
      }
    }
    walk(DocumentsContract.getTreeDocumentId(tree), target)
  }

  private const val BUFFER_BYTES = 1 shl 16
}
