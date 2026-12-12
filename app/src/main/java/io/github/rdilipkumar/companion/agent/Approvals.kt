package io.github.rdilipkumar.companion.agent

import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [stepAside]: after Allow, the app moves out of the way, because the action touches the app behind it.
 * [canAlwaysAllow]: the question also offers Always allow, which stops asking about this one thing.
 */
data class ApprovalRequest(val id: Long, val question: String, val stepAside: Boolean = false, val canAlwaysAllow: Boolean = false)

class Approvals(
  private val shouldAsk: () -> Boolean = { true },
  private val answerWaitMs: Long = ANSWER_WAIT_MS,
) {
  private val nextId = AtomicLong()
  private val oneAtATime = Mutex()
  private val waiting = AtomicReference<Pair<Long, CompletableDeferred<Answer>>?>(null)

  private enum class Answer { NO, YES, ALWAYS }

  private val _pending = MutableStateFlow<ApprovalRequest?>(null)
  val pending: StateFlow<ApprovalRequest?> = _pending.asStateFlow()

  /** Whether a question that isn't [always] would be asked now, or let through because asking is off. */
  fun wouldAsk(): Boolean = shouldAsk()

  /** [onAlwaysAllow]: offers Always allow, and is called when the user picks it. */
  suspend fun ask(question: String, always: Boolean = false, stepAside: Boolean = false, onAlwaysAllow: (() -> Unit)? = null): Boolean =
    if (!always && !shouldAsk()) true else askNow(question, stepAside, onAlwaysAllow)

  private suspend fun askNow(question: String, stepAside: Boolean, onAlwaysAllow: (() -> Unit)?): Boolean = oneAtATime.withLock {
    val request = ApprovalRequest(nextId.incrementAndGet(), question, stepAside, canAlwaysAllow = onAlwaysAllow != null)
    val reply = CompletableDeferred<Answer>()
    waiting.set(request.id to reply)
    _pending.value = request
    val answer = try {
      withTimeoutOrNull(answerWaitMs) { reply.await() } ?: Answer.NO
    } finally {
      waiting.set(null)
      _pending.value = null
    }
    if (answer == Answer.ALWAYS) onAlwaysAllow?.invoke()
    answer != Answer.NO
  }

  fun answer(id: Long, allowed: Boolean, always: Boolean = false) {
    val answer = when {
      !allowed -> Answer.NO
      always -> Answer.ALWAYS
      else -> Answer.YES
    }
    waiting.get()?.takeIf { it.first == id }?.second?.complete(answer)
  }

  private companion object {
    const val ANSWER_WAIT_MS = 120_000L
  }
}
