package io.github.rdilipkumar.companion.agent

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromisesTest {
  @Test
  fun repliesThatOnlyPromiseAnActionAreCaught() {
    assertTrue(Promises.isPromise("I will remember that your favorite food is dosa."))
    assertTrue(Promises.isPromise("I'll add milk to your list."))
    assertTrue(Promises.isPromise("I’ll add milk to your list."))
    assertTrue(Promises.isPromise("Let me check your notes."))
    assertTrue(Promises.isPromise("I will send that text to Obsidian for you."))
    assertTrue(Promises.isPromise("I can search your notes for that."))
    assertFalse(Promises.isPromise("I can search Spotify for music, but I don't have a tool for that."))
    assertTrue(Promises.isPromise("I need to see what's on your screen first."))
    assertTrue(Promises.isPromise("I need to know what screen you are looking at to scroll."))
    assertTrue(Promises.isPromise("I need to find the Todoist app first to add that task for you."))
    assertTrue(Promises.isPromise("I need to find your mom's number first."))
    assertTrue(Promises.isPromise("I need to check the time to see if \"earlier today\" is specific enough to find a note."))
    assertTrue(Promises.isPromise("I need to check your notes to see what you asked me."))
    assertTrue(Promises.isPromise("I need to know what app Obsidian is to search its notes."))
    assertTrue(Promises.isPromise("I need to know where you wrote about the car service to look it up."))
  }

  @Test
  fun ordinaryRepliesAreLeftAlone() {
    assertFalse(Promises.isPromise("I'll be here if you need anything."))
    assertFalse(Promises.isPromise("Let me know if you need anything else."))
    assertFalse(Promises.isPromise("I can open apps, set timers and keep notes."))
    assertFalse(Promises.isPromise("Paris is the capital of France."))
    assertFalse(Promises.isPromise("Done, I added milk to your list."))
  }

  @Test
  fun questionsAndRefusalsAreLeftAlone() {
    assertFalse(Promises.isPromise("I need to know what time you'd like it."))
    assertFalse(Promises.isPromise("I need to know which Keep list you want it on."))
    assertFalse(Promises.isPromise("I need to check with you first: home or work?"))
    assertFalse(Promises.isPromise("I need to find out: which Mom, home or work?"))
    assertFalse(Promises.isPromise("Let me check... I can't see that."))
    assertFalse(Promises.isPromise("I'll set it, but what time?"))
  }

  @Test
  fun refusalsThatAToolCouldAnswerAreRetried() {
    listOf(
      "I can't open the camera right now.",
      "I can't see the settings for the animator duration scale right now.",
      "Sorry, I cannot check your battery.",
      "I'm unable to turn on Wi-Fi from here.",
      "I don't have access to your files.",
      "Unfortunately, I'm not able to directly control the music.",
    ).forEach { assertTrue(it, Promises.isRefusalToAct(it)) }
  }

  @Test
  fun otherRefusalsAndAnswersAreLeftAlone() {
    listOf(
      "I can't help with that.",
      "I can't fly, but I can set an alarm.",
      "Paris is the capital of France.",
      "You haven't told me anything today yet.",
      "I cannot assist with hacking.",
    ).forEach { assertFalse(it, Promises.isRefusalToAct(it)) }
  }
}
