package io.github.rdilipkumar.companion.connectors.custom

import android.util.Log
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.Tool
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "Companion"

/** A connector file installed on this phone, kept whole so it can be switched, exported or removed as one. */
data class InstalledPack(val slug: String, val pack: ConnectorPack)

/** Installed connector files, one JSON file each in [folder]. A file that can't be read is skipped and reported. */
class PackStore(private val folder: File) {
  private val _packs = MutableStateFlow(load())
  val packs: StateFlow<List<InstalledPack>> = _packs.asStateFlow()

  private fun load(): List<InstalledPack> = folder.listFiles { file -> file.name.endsWith(".json") }.orEmpty()
    .sortedBy { it.name }
    .mapNotNull { file ->
      try {
        InstalledPack(file.name.removeSuffix(".json"), CustomTools.decodePack(file.readText()))
      } catch (e: ToolDraftException) {
        Log.e(TAG, "The connector ${file.name} couldn't be read", e)
        null
      } catch (e: IOException) {
        Log.e(TAG, "The connector ${file.name} couldn't be read", e)
        null
      }
    }

  fun install(pack: ConnectorPack): InstalledPack {
    if (!folder.isDirectory && !folder.mkdirs()) throw IOException("Couldn't make ${folder.path}")
    val slug = slugOf(pack.name)
    val part = File(folder, "$slug.json.part")
    part.writeText(CustomTools.encodePack(pack))
    Files.move(part.toPath(), File(folder, "$slug.json").toPath(), StandardCopyOption.REPLACE_EXISTING)
    _packs.value = load()
    return InstalledPack(slug, pack)
  }

  fun remove(slug: String) {
    val file = File(folder, "$slug.json")
    if (file.exists() && !file.delete()) throw IOException("${file.name} couldn't be removed")
    _packs.value = load()
  }

  companion object {
    fun slugOf(name: String): String = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "connector" }
  }
}

/** One installed connector file, as the model and the Actions tab see it. */
class PackConnector(private val installed: InstalledPack, private val runner: ActionRunner) : Connector {
  override val id = "pack:${installed.slug}"
  override val title = installed.pack.name
  override val description = installed.pack.about
  override val onByDefault = true
  override val toolsChangeOften = true
  val slug get() = installed.slug
  val pack get() = installed.pack
  override val tools: List<Tool> = installed.pack.actions.map { action -> Tool(CustomTools.spec(action)) { runner.run(action, it) } }
}
