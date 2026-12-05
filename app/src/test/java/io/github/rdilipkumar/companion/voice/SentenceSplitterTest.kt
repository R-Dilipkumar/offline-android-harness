package io.github.rdilipkumar.companion.voice

import io.github.rdilipkumar.companion.agent.Mood
import org.junit.Assert.assertEquals
import org.junit.Test

class SentenceSplitterTest {
  private fun split(vararg pieces: String): List<SpokenSentence> {
    val splitter = SentenceSplitter()
    return pieces.flatMap { splitter.add(it) } + splitter.finish()
  }

  @Test
  fun cutsAtSentenceEnds() {
    assertEquals(
      listOf("Hello there my friend!", "How was your day?", "I hope it went well."),
      split("Hello there my friend! How was your day? I hope it went well.").map { it.text },
    )
  }

  @Test
  fun aSentenceComesOutAsSoonAsItsDone() {
    val splitter = SentenceSplitter()
    assertEquals(emptyList<SpokenSentence>(), splitter.add("Hello there my fri"))
    assertEquals(emptyList<SpokenSentence>(), splitter.add("end."))
    assertEquals(listOf("Hello there my friend."), splitter.add(" Next").map { it.text })
  }

  @Test
  fun readsTheMoodTagEvenWhenSplitAcrossPieces() {
    val sentences = split("[ha", "ppy] Oh that is ", "great news. ", "Tell me more about it.")
    assertEquals(listOf(Mood.HAPPY, Mood.HAPPY), sentences.map { it.mood })
    assertEquals("Oh that is great news.", sentences[0].text)
  }

  @Test
  fun aLaterTagChangesTheMood() {
    val sentences = split("[happy] That is lovely. [sad] But I will miss you.")
    assertEquals(listOf(Mood.HAPPY, Mood.SAD), sentences.map { it.mood })
    assertEquals("But I will miss you.", sentences[1].text)
  }

  @Test
  fun anUnknownTagIsDropped() {
    val sentence = split("[grumpy] Well that happened.").single()
    assertEquals("Well that happened.", sentence.text)
    assertEquals(Mood.NEUTRAL, sentence.mood)
  }

  @Test
  fun doesNotCutInsideNumbersOrAbbreviations() {
    assertEquals(
      listOf("It costs 3.5 dollars at Dr. Rao's shop.", "Go there soon."),
      split("It costs 3.5 dollars at Dr. Rao's shop. Go there soon.").map { it.text },
    )
  }

  @Test
  fun shortBitsJoinTheNextSentence() {
    assertEquals(listOf("Ha! A cat running a shop?"), split("Ha! A cat running a shop?").map { it.text })
  }

  @Test
  fun removesMarkdownAndEmoji() {
    assertEquals(listOf("This is really cool"), split("**This** is _really_ cool 🐱").map { it.text })
  }

  @Test
  fun aLongClauseStartsAtAComma() {
    val first = SentenceSplitter().add("When the cat finally opened his little tea shop in the morning, everyone came")
    assertEquals(listOf("When the cat finally opened his little tea shop in the morning,"), first.map { it.text })
  }

  @Test
  fun afterTheFirstClauseAMediumSentenceStaysWhole() {
    val splitter = SentenceSplitter()
    splitter.add("Okay then. ")
    val later = splitter.add("When the cat finally opened his little tea shop in the morning, everyone came")
    assertEquals(emptyList<SpokenSentence>(), later)
  }

  @Test
  fun aShortOpenerIsSaidRightAway() {
    assertEquals(listOf("Got it."), SentenceSplitter().add("Got it. I'll add").map { it.text })
  }

  @Test
  fun aClauseKeepsItsCommaSoTheToneDoesNotDrop() {
    assertEquals(listOf("Okay,"), split("Okay,").map { it.text })
  }

  @Test
  fun justPunctuationIsNothingToSay() {
    assertEquals(emptyList<String>(), split("...").map { it.text })
  }

  @Test
  fun nothingIsLostAtTheEnd() {
    assertEquals(listOf("No full stop here"), split("No full stop here").map { it.text })
    assertEquals(emptyList<String>(), split("   ").map { it.text })
    assertEquals(emptyList<String>(), split("[happy").map { it.text })
  }
}
