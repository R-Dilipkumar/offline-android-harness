package io.github.rdilipkumar.companion.models

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadStopsTest {
  @Test
  fun anUpdateOrAForceStopIsNotTheLoadsFault() {
    // Seen on the POCO: reinstalling records PACKAGE_UPDATED; HyperOS's memory manager records USER_REQUESTED.
    assertEquals(LoadStop.STOPPED, LoadStops.classify(ApplicationExitInfo.REASON_PACKAGE_UPDATED, 0))
    assertEquals(LoadStop.STOPPED, LoadStops.classify(ApplicationExitInfo.REASON_USER_REQUESTED, 0))
    assertEquals(LoadStop.STOPPED, LoadStops.classify(ApplicationExitInfo.REASON_USER_STOPPED, 0))
    assertEquals(LoadStop.STOPPED, LoadStops.classify(ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE, 0))
    assertEquals(LoadStop.STOPPED, LoadStops.classify(ApplicationExitInfo.REASON_SIGNALED, 9))
    assertTrue(LoadStop.entries.filter { !it.blocksAutoLoad } == listOf(LoadStop.STOPPED))
  }

  @Test
  fun crashesFreezesAndLowMemoryKeepTheGuard() {
    assertEquals(LoadStop.CRASHED, LoadStops.classify(ApplicationExitInfo.REASON_CRASH_NATIVE, 0))
    assertEquals(LoadStop.CRASHED, LoadStops.classify(ApplicationExitInfo.REASON_CRASH, 0))
    assertEquals(LoadStop.CRASHED, LoadStops.classify(ApplicationExitInfo.REASON_INITIALIZATION_FAILURE, 0))
    assertEquals(LoadStop.CRASHED, LoadStops.classify(ApplicationExitInfo.REASON_SIGNALED, 11))
    assertEquals(LoadStop.FROZE, LoadStops.classify(ApplicationExitInfo.REASON_ANR, 0))
    assertEquals(LoadStop.OUT_OF_MEMORY, LoadStops.classify(ApplicationExitInfo.REASON_LOW_MEMORY, 0))
  }

  @Test
  fun noReasonKeepsTheGuardToo() {
    assertEquals(LoadStop.UNKNOWN, LoadStops.classify(null, 0))
    assertEquals(LoadStop.UNKNOWN, LoadStops.classify(ApplicationExitInfo.REASON_UNKNOWN, 0))
  }

  @Test
  fun onlyRealProblemsGetAMessage() {
    assertNull(LoadStops.message(LoadStop.STOPPED, "e4b.gguf"))
    LoadStop.entries.filter { it.blocksAutoLoad }.forEach { assertTrue(it.name, LoadStops.message(it, "e4b.gguf")!!.contains("e4b.gguf")) }
  }
}
