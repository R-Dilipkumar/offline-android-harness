package io.github.rdilipkumar.companion.connectors.custom

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class PackStoreTest {
  private val keep = ConnectorPack(
    name = "Google Keep",
    about = "Notes in Keep.",
    apps = listOf("com.google.android.keep"),
    actions = listOf(CustomTool("add_to_keep", "Adds to Keep.", CustomAction.LINK, "https://keep.google.com/#{text}", listOf(CustomParam("text", "The text.")))),
  )

  @Test
  fun installsKeepsAndRemovesAWholeConnector() {
    val folder = File(Files.createTempDirectory("packs").toFile(), "connectors")
    val store = PackStore(folder)
    store.install(keep)
    assertEquals(listOf("google-keep"), store.packs.value.map { it.slug })
    assertEquals(keep, PackStore(folder).packs.value.single().pack)
    store.install(keep.copy(version = "2"))
    assertEquals("2", store.packs.value.single().pack.version)
    store.remove("google-keep")
    assertEquals(emptyList<InstalledPack>(), store.packs.value)
  }
}
