package io.github.rdilipkumar.companion.connectors.data

import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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
    assertEquals("+919876543210", QueryTools.single(listOf(listOf("Mom", "+919876543210"), listOf("mom ", "98765 43210"))))
    val several = assertThrows(ToolFailure::class.java) {
      QueryTools.single(listOf(listOf("Mom", "1"), listOf("Mom Office", "2")))
    }
    assertTrue(several.message!!, "Mom, Mom Office" in several.message!!)
    assertThrows(ToolFailure::class.java) { QueryTools.single(listOf(listOf("Mom", ""))) }
  }

  @Test
  fun contactsAreListedOncePerPersonAndNumber() {
    assertEquals(
      "Mom: +91 98765 43210\nDad: 044 1234",
      QueryTools.contactLines(listOf(listOf("Mom", "+91 98765 43210"), listOf("Mom", "+919876543210"), listOf("Dad", "044 1234"))),
    )
  }

  @Test
  fun whatIsAKnownKindOrAnAddress() {
    assertEquals("contacts", QueryTools.kind("Contacts")!!.what)
    assertEquals("contacts", QueryTools.kind("people")!!.what)
    assertEquals("calendar", QueryTools.kind("calendar")!!.what)
    assertEquals(null, QueryTools.kind("content://com.example.notes/items"))
    assertThrows(ToolInputException::class.java) { QueryTools.kind("photos") }
  }
}
