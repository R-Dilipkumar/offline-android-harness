package io.github.rdilipkumar.companion.connectors.data

import org.junit.Assert.assertEquals
import org.junit.Test

class QueryToolsTest {
  @Test
  fun oneValueAloneSoAWorkflowCanPassItOn() {
    assertEquals("+919876543210", QueryTools.render(listOf("data1"), listOf(listOf("+919876543210"))))
    assertEquals("Nothing found.", QueryTools.render(listOf("data1"), emptyList()))
    assertEquals(
      "display_name=Mom; data1=+91 98765 43210\ndisplay_name=Mom Work; data1=044 1234",
      QueryTools.render(listOf("display_name", "data1"), listOf(listOf("Mom", "+91 98765 43210"), listOf("Mom Work", "044 1234"))),
    )
  }
}
