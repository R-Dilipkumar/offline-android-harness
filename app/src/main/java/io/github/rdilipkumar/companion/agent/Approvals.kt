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

/** [stepAside]: after Allow, the app moves out of the way, because the action touches the app behind it. */
data class ApprovalRequest(val id: Long, val question: String, val stepAside: Boolean = false)

class Approvals(
  private val shouldAsk: () -> Boolean = { true },
  private val answerWaitMs: Long = ANSWER_WAIT_MS,
) {
  private val nextId = AtomicLong()
  private val oneAtATime = Mutex()
  private val waiting = AtomicReference<Pair<Long, CompletableDeferred<Boolean>>?>(null)

  private val _pending = MutableStateFlow<ApprovalRequest?>(null)
  val pending: StateFlow<ApprovalRequest?> = _pending.asStateFlow()

  /** Whether a question that isn't [always] would be asked now, or let through because asking is off. */
  fun wouldAsk(): Boolean = shouldAsk()

  suspend fun ask(question: String, always: Boolean = false, stepAside: Boolean = false): Boolean =
    if (!always && !shouldAsk()) true else askNow(question, stepAside)

  private suspend fun askNow(question: String, stepAside: Boolean): Boolean = oneAtATime.withLock {
    val request = ApprovalRequest(nextId.incrementAndGet(), question, stepAside)
    val reply = CompletableDeferred<Boolean>()
    waiting.set(request.id to reply)
    _pending.value = request
    try {
      withTimeoutOrNull(answerWaitMs) { reply.await() } ?: false
    } finally {
      waiting.set(null)
      _pending.value = null
    }
  }

  fun answer(id: Long, allowed: Boolean) {
    waiting.get()?.takeIf { it.first == id }?.second?.complete(allowed)
  }

  private companion object {
    const val ANSWER_WAIT_MS = 120_000L
  }
}
