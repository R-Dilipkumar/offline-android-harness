package io.github.rdilipkumar.companion.models

import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SpeechInstallerTest {
  @get:Rule
  val folder = TemporaryFolder()

  private fun archive(vararg entries: Pair<String, String>): File {
    val file = File(folder.root, "test.tar.bz2")
    TarArchiveOutputStream(BZip2CompressorOutputStream(file.outputStream())).use { tar ->
      for ((name, text) in entries) {
        val bytes = text.toByteArray()
        tar.putArchiveEntry(TarArchiveEntry(name).apply { size = bytes.size.toLong() })
        tar.write(bytes)
        tar.closeArchiveEntry()
      }
    }
    return file
  }

  @Test
  fun unpacksIntoItsFinalFolderAndCleansUp() = runBlocking {
    val root = folder.newFolder("speech")
    SpeechInstaller.unpack(archive("voice/model.onnx" to "abc", "voice/sub/clip.wav" to "xyz"), root, "voice")
    assertEquals("abc", File(root, "voice/model.onnx").readText())
    assertEquals("xyz", File(root, "voice/sub/clip.wav").readText())
    assertFalse(File(root, ".unpacking-voice").exists())
  }

  @Test
  fun aPathOutOfTheFolderIsRefused() = runBlocking {
    val root = folder.newFolder("speech")
    try {
      SpeechInstaller.unpack(archive("../../evil.txt" to "no"), root, "voice")
      fail("expected a failure")
    } catch (e: IOException) {
      assertTrue(e.message!!, e.message!!.contains("Unsafe path"))
    }
    assertFalse(File(folder.root, "evil.txt").exists())
  }

  @Test
  fun aFailedUnpackLeavesNoFinalFolder() = runBlocking {
    val root = folder.newFolder("speech")
    try {
      SpeechInstaller.unpack(archive("other/model.onnx" to "abc"), root, "voice")
      fail("expected a failure")
    } catch (e: IOException) {
      assertTrue(e.message!!, e.message!!.contains("no voice folder"))
    }
    assertFalse(File(root, "voice").exists())
  }

  // Off by default because it uses the internet (18 MB). Run with HF_DOWNLOAD_TEST=1 set.
  @Test
  fun realSmallestPartInstalls() = runBlocking {
    assumeTrue(System.getenv("HF_DOWNLOAD_TEST") != null)
    val root = folder.newFolder("speech")
    SpeechInstaller.install(SpeechCatalog.WAKE_WORD, root) {}
    assertTrue(SpeechCatalog.WAKE_WORD.isInstalled(root))
    assertFalse(File(root, SpeechCatalog.WAKE_WORD.fileName).exists())
  }
}
