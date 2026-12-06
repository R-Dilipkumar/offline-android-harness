package io.github.rdilipkumar.companion.connectors.vault

import android.util.Log
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val TAG = "Companion"

class FtsVaultSearch(private val databaseFile: File) : VaultSearch {
  private val oneAtATime = Mutex()
  private var connection: SQLiteConnection? = null

  override suspend fun search(vault: VaultFiles, query: String, limit: Int): List<SearchHit> = withContext(Dispatchers.IO) {
    try {
      searchIndex(vault, query, limit)
    } catch (e: SQLiteException) {
      throw IOException("The search index failed: ${e.message}", e)
    }
  }

  private suspend fun searchIndex(vault: VaultFiles, query: String, limit: Int): List<SearchHit> =
    oneAtATime.withLock {
      val db = open()
      refresh(db, vault)
      val match = SearchWords.ftsQuery(query) ?: return@withLock emptyList()
      db.prepare(
        "SELECT path, heading, snippet(chunks, 2, '', '', '…', 24) FROM chunks WHERE chunks MATCH ? ORDER BY bm25(chunks) LIMIT ?",
      ).use { statement ->
        statement.bindText(1, match)
        statement.bindLong(2, limit.toLong())
        buildList {
          while (statement.step()) add(SearchHit(statement.getText(0), statement.getText(1), statement.getText(2)))
        }
      }
    }

  private fun open(): SQLiteConnection {
    connection?.let { return it }
    val db = BundledSQLiteDriver().open(databaseFile.path)
    val version = db.prepare("PRAGMA user_version").use { if (it.step()) it.getLong(0) else 0L }
    if (version != SCHEMA_VERSION) {
      Log.i(TAG, "Search index format $version is not $SCHEMA_VERSION: building it again")
      db.execSQL("DROP TABLE IF EXISTS files")
      db.execSQL("DROP TABLE IF EXISTS chunks")
      db.execSQL("DROP TABLE IF EXISTS meta")
    }
    db.execSQL("CREATE TABLE IF NOT EXISTS meta(name TEXT PRIMARY KEY, value TEXT NOT NULL)")
    db.execSQL("CREATE TABLE IF NOT EXISTS files(path TEXT PRIMARY KEY, modified INTEGER NOT NULL, size INTEGER NOT NULL)")
    db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS chunks USING fts5(path UNINDEXED, heading, body, tokenize='porter unicode61 remove_diacritics 2')")
    db.execSQL("PRAGMA user_version = $SCHEMA_VERSION")
    connection = db
    return db
  }

  private fun refresh(db: SQLiteConnection, vault: VaultFiles) {
    val startMs = System.currentTimeMillis()
    val indexedVault = db.prepare("SELECT value FROM meta WHERE name = 'vault'").use { if (it.step()) it.getText(0) else null }
    if (indexedVault != vault.key) {
      db.execSQL("DELETE FROM files")
      db.execSQL("DELETE FROM chunks")
      db.prepare("INSERT OR REPLACE INTO meta(name, value) VALUES('vault', ?)").use { it.bindText(1, vault.key); it.step() }
    }
    val known = db.prepare("SELECT path, modified, size FROM files").use { statement ->
      buildMap { while (statement.step()) put(statement.getText(0), statement.getLong(1) to statement.getLong(2)) }
    }
    val entries = vault.listMarkdown()
    val changed = entries.filter { known[it.path] != (it.modifiedMs to it.sizeBytes) }
    val gone = known.keys - entries.map { it.path }.toSet()
    if (changed.isEmpty() && gone.isEmpty()) return
    db.execSQL("BEGIN")
    try {
      for (path in gone) remove(db, path)
      for (entry in changed) {
        remove(db, entry.path)
        val text = vault.readText(entry.path) ?: continue
        db.prepare("INSERT INTO chunks(path, heading, body) VALUES(?, ?, ?)").use { statement ->
          for (chunk in MarkdownChunker.chunks(text)) {
            statement.bindText(1, entry.path)
            statement.bindText(2, chunk.heading)
            statement.bindText(3, chunk.text)
            statement.step()
            statement.reset()
          }
        }
        db.prepare("INSERT OR REPLACE INTO files(path, modified, size) VALUES(?, ?, ?)").use {
          it.bindText(1, entry.path)
          it.bindLong(2, entry.modifiedMs)
          it.bindLong(3, entry.sizeBytes)
          it.step()
        }
      }
      db.execSQL("COMMIT")
    } catch (e: Exception) {
      db.execSQL("ROLLBACK")
      throw e
    }
    Log.i(TAG, "Search index: ${changed.size} notes read, ${gone.size} removed, in ${System.currentTimeMillis() - startMs} ms")
  }

  private fun remove(db: SQLiteConnection, path: String) {
    db.prepare("DELETE FROM chunks WHERE path = ?").use { it.bindText(1, path); it.step() }
    db.prepare("DELETE FROM files WHERE path = ?").use { it.bindText(1, path); it.step() }
  }

  private companion object {
    const val SCHEMA_VERSION = 1L
  }
}
