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
    assertTrue(Promises.isPromise("I need to see what's on your screen first."))
    assertTrue(Promises.isPromise("I need to know what screen you are looking at to scroll."))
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
    assertFalse(Promises.isPromise("Let me check... I can't see that."))
    assertFalse(Promises.isPromise("I'll set it, but what time?"))
  }
}
