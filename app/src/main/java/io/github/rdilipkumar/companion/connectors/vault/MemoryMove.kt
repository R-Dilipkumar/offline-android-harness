package io.github.rdilipkumar.companion.connectors.vault

/** Moves the memory note from a folder chosen in an earlier version into the app's own folder. Nothing is deleted. */
object MemoryMove {
  const val KEPT_PATH = "Harness/Memory (app folder, before the move).md"

  /** Copies [from]'s memory note into [to]. A different note already in [to] is kept under [KEPT_PATH]. */
  fun copy(from: VaultFiles, to: VaultFiles) {
    val moving = from.readText(MemoryNote.PATH) ?: return
    val here = to.readText(MemoryNote.PATH)
    if (here == moving) return
    if (here != null) to.writeText(KEPT_PATH, here)
    to.writeText(MemoryNote.PATH, moving)
  }
}
