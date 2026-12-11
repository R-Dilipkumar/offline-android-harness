package io.github.rdilipkumar.companion.connectors.apps

import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LinksTest {
  @Test
  fun tellsNumbersFromNames() {
    assertTrue(Links.isPhoneNumber("98765 43210"))
    assertTrue(Links.isPhoneNumber("+91 98765-43210"))
    assertTrue(Links.isPhoneNumber("(044) 2345 6789"))
    assertFalse(Links.isPhoneNumber("mom"))
    assertFalse(Links.isPhoneNumber("12"))
    assertFalse(Links.isPhoneNumber("call 98765"))
  }

  @Test
  fun keepsOnlyDigitsAndALeadingPlus() {
    assertEquals("+919876543210", Links.cleanNumber("+91 98765-43210"))
    assertEquals("04423456789", Links.cleanNumber("(044) 2345 6789"))
  }

  @Test
  fun encodesMessageTextSoItCantChangeTheLink() {
    assertEquals("https://wa.me/919876543210?text=I%27ll%20be%20there%20%26%20more", Links.whatsApp("+919876543210", "I'll be there & more"))
    assertEquals("smsto:%2B919876543210", Links.sms("+919876543210"))
    assertTrue(Links.directions("Chennai airport").endsWith("destination=Chennai%20airport"))
  }

  @Test
  fun opensOnlyWebLinks() {
    assertEquals("https://github.com", Links.webLink("github.com"))
    assertEquals("http://example.com/a?b=c", Links.webLink(" http://example.com/a?b=c "))
    assertEquals("https://localhost:8080/a", Links.webLink("localhost:8080/a"))
    listOf(
      "file:///sdcard/secret.txt", "javascript://alert(1)", "javascript:alert(1)", "mailto:a@b.com", "tel:123",
      "content://contacts/1", "https://", "two words.com x",
    ).forEach {
      assertThrows(it, ToolInputException::class.java) { Links.webLink(it) }
    }
  }
}
