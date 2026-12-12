package io.github.rdilipkumar.companion.connectors.data

import org.junit.Assert.assertEquals
import org.junit.Test

class QueryToolsTest {
  @Test
  fun oneValueAloneSoAWorkflowCanPassItOn() {
    assertEquals("+919876543210", QueryTools.render(listOf("data1"), listOf(listOf("+919876543210"))))
    assertEquals(
      "display_name=Mom; data1=+91 98765 43210\ndisplay_name=Mom Work; data1=044 1234",
      QueryTools.render(listOf("display_name", "data1"), listOf(listOf("Mom", "+91 98765 43210"), listOf("Mom Work", "044 1234"))),
    )
  }

  @Test
  fun oneMatchGivesItsLastColumnOrNamesTheMatches() {
    assertEquals("+919876543210", QueryTools.single(listOf("display_name", "data1"), listOf(listOf("Mom", "+919876543210"), listOf("Mom", "98765 43210"))))
    val several = org.junit.Assert.assertThrows(io.github.rdilipkumar.companion.agent.tools.ToolFailure::class.java) {
      QueryTools.single(listOf("display_name", "data1"), listOf(listOf("Mom", "1"), listOf("Mom Office", "2")))
    }
    org.junit.Assert.assertTrue(several.message!!, "Mom, Mom Office" in several.message!!)
  }
}
