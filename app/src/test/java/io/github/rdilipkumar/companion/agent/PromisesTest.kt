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

  @Test
  fun phonePromisesSeenOnThePhoneAreCaught() {
    assertTrue(Promises.isRefusalToAct("It sounds like I can't set a timer for 5 minutes right now because the screen control is off."))
    assertTrue(Promises.isPromise("The tool wasn't saved because the first step didn't actually work in the chat yet. Let's try running the save_tool command again."))
    assertFalse(Promises.isRefusalToAct("It sounds like a fun plan."))
    assertTrue(Promises.isRefusalToAct("I don't have a direct way to set a timer right now, but I can search for an app that can do that for you."))
    assertFalse(Promises.isRefusalToAct("I don't have a favourite colour."))
  }

  @Test
  fun aClaimThatTheToolDidItIsCaught() {
    assertTrue(Promises.claimsDone("The tool set the timer for 1 minute."))
    assertTrue(Promises.claimsDone("It turned the flashlight on."))
    assertFalse(Promises.claimsDone("Okay, I won't set the timer then."))
  }

  @Test
  fun phoneFactsSaidWithoutAToolAreCaught() {
    assertTrue(Promises.statesPhoneFact("The time is 11:21 AM."))
    assertTrue(Promises.statesPhoneFact("It's 3:24 in the afternoon."))
    assertTrue(Promises.statesPhoneFact("You have 59% battery left."))
    assertTrue(Promises.statesPhoneFact("The battery is at 59% and is currently charging."))
    assertFalse(Promises.statesPhoneFact("A timer for 5 minutes is a good idea."))
    assertFalse(Promises.statesPhoneFact("That's 50% off at the store."))
    assertFalse(Promises.statesPhoneFact("The meeting is at 10 tomorrow."))
  }

  @Test
  fun aReplyAfterADeclinedCallMustSayItWasDeclined() {
    assertTrue(Promises.mentionsRefusal("Okay, you said no, so I left the timer alone."))
    assertTrue(Promises.mentionsRefusal("I didn't set it without your OK."))
    assertTrue(Promises.mentionsRefusal("You declined the timer."))
    assertFalse(Promises.mentionsRefusal("I tried setting the timer for 3 minutes, but it didn't quite go through."))
    assertFalse(Promises.mentionsRefusal("The timer is set."))
  }
}
