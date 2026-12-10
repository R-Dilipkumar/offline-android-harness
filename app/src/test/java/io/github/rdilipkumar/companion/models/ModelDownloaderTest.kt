package io.github.rdilipkumar.companion.models

import java.io.File
import java.io.IOException
import java.net.ServerSocket
import java.security.MessageDigest
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelDownloaderTest {
  @get:Rule
  val folder = TemporaryFolder()

  private val content = ByteArray(3_000_000) { (it % 251).toByte() }
  private val contentHash = sha256(content)
  private lateinit var server: TinyServer
  private lateinit var target: File
  private val part get() = File(target.parentFile, target.name + ".part")

  @Before
  fun setUp() {
    server = TinyServer(content)
    target = File(folder.root, "model.gguf")
  }

  @After
  fun tearDown() {
    server.close()
  }

  private fun download(hash: String = contentHash, size: Long = content.size.toLong()) = runBlocking {
    ModelDownloader.download(server.url, size, hash, target, retryDelayMs = 0, maxFailuresInARow = 3)
  }

  @Test
  fun freshDownloadEndsUpComplete() {
    download()
    assertArrayEquals(content, target.readBytes())
    assertFalse(part.exists())
    assertEquals(listOf(null), server.rangesSeen)
  }

  @Test
  fun carriesOnFromAnEarlierPart() {
    part.writeBytes(content.copyOf(1_000_000))
    download()
    assertArrayEquals(content, target.readBytes())
    assertEquals(listOf("bytes=1000000-"), server.rangesSeen)
  }

  @Test
  fun startsOverIfTheServerIgnoresTheRange() {
    server.honorRange = false
    part.writeBytes(content.copyOf(1_000_000))
    download()
    assertArrayEquals(content, target.readBytes())
  }

  @Test
  fun aDroppedConnectionCarriesOn() {
    server.dropAfterBytes = 1_000_000
    download()
    assertArrayEquals(content, target.readBytes())
    assertTrue("should have retried", server.rangesSeen.size >= 2)
  }

  @Test
  fun aWrongHashDeletesTheFileAndFails() {
    try {
      download(hash = "0".repeat(64))
      fail("expected a failure")
    } catch (e: DownloadRefused) {
      assertTrue(e.message!!, e.message!!.contains("failed its check"))
    }
    assertFalse(target.exists())
    assertFalse(part.exists())
  }

  @Test
  fun anHttpRefusalIsNotRetried() {
    server.statusLine = "HTTP/1.1 404 Not Found"
    try {
      download()
      fail("expected a failure")
    } catch (e: DownloadRefused) {
      assertTrue(e.message!!, e.message!!.contains("404"))
    }
    assertEquals(1, server.rangesSeen.size)
  }

  @Test
  fun aFullDiskIsRefusedUpFront() {
    try {
      download(size = Long.MAX_VALUE / 2)
      fail("expected a failure")
    } catch (e: DownloadRefused) {
      assertTrue(e.message!!, e.message!!.contains("free space"))
    }
    assertEquals(0, server.rangesSeen.size)
  }

  // Off by default because it uses the internet (59 MB). Hugging Face redirects to a file host, so
  // this proves redirects and resuming work for real. Run with HF_DOWNLOAD_TEST=1 set.
  @Test
  fun realHuggingFaceFile() {
    assumeTrue(System.getenv("HF_DOWNLOAD_TEST") != null)
    val sizeBytes = 59_678_240L
    val sha256 = "d19a11e4fd5019967d9296f77f4d3e139c8903909f70c3a9cf009c9af4b9b88d"
    val url = "https://huggingface.co/ggml-org/gemma-4-E4B-it-GGUF/resolve/a69f018d7678a2b9f5e705f8903d6fb29b9b25dc/mtp-gemma-4-E4B-it-Q4_0.gguf"
    val file = File(folder.root, "real.gguf")
    // Fetch the start by hand, so the real download has to resume a part file.
    val startBytes = java.net.URL(url).openStream().use { it.readNBytes(5_000_000) }
    File(folder.root, "real.gguf.part").writeBytes(startBytes)
    runBlocking { ModelDownloader.download(url, sizeBytes, sha256, file) }
    assertEquals(sizeBytes, file.length())
  }

  private fun sha256(bytes: ByteArray) =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

  /** A tiny HTTP file server that can misbehave. android.jar has no HTTP server class for tests. */
  private class TinyServer(private val content: ByteArray) {
    private val socket = ServerSocket(0)
    val url = "http://127.0.0.1:${socket.localPort}/model.gguf"
    val rangesSeen = mutableListOf<String?>()
    var honorRange = true
    var dropAfterBytes: Int? = null
    var statusLine: String? = null

    init {
      thread(isDaemon = true) {
        try {
          while (true) socket.accept().use(::answer)
        } catch (_: IOException) {
          // closed at the end of the test
        }
      }
    }

    private fun answer(client: java.net.Socket) {
      val reader = client.getInputStream().bufferedReader()
      var range: String? = null
      while (true) {
        val line = reader.readLine() ?: return
        if (line.isEmpty()) break
        if (line.startsWith("Range:", ignoreCase = true)) range = line.substringAfter(':').trim()
      }
      rangesSeen += range
      val out = client.getOutputStream()
      statusLine?.let {
        out.write("$it\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
        return
      }
      val start = if (honorRange) range?.substringAfter('=')?.substringBefore('-')?.toInt() ?: 0 else 0
      val status = if (range != null && honorRange) "206 Partial Content" else "200 OK"
      out.write("HTTP/1.1 $status\r\nContent-Length: ${content.size - start}\r\nConnection: close\r\n\r\n".toByteArray())
      val drop = dropAfterBytes
      dropAfterBytes = null
      val count = if (drop != null) drop else content.size - start
      out.write(content, start, count)
      out.flush()
    }

    fun close() = socket.close()
  }
}
