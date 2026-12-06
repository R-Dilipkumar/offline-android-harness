package io.github.rdilipkumar.companion.connectors.screen

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.EditorInfo
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private const val TAG = "Companion"

class ScreenService : AccessibilityService() {
  @Volatile private var lastEventAtMs = 0L
  @Volatile private var latest: List<ScreenItem> = emptyList()
  @Volatile private var latestReadAtMs = 0L
  @Volatile private var lastWindowChangeAtMs = 0L
  @Volatile var onGesture: ((running: Boolean) -> Unit)? = null

  override fun onServiceConnected() {
    super.onServiceConnected()
    Log.i(TAG, "Screen control connected (${System.identityHashCode(this)})")
    _current.value = this
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    val now = SystemClock.uptimeMillis()
    lastEventAtMs = now
    if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && event.packageName?.toString() != packageName) {
      lastWindowChangeAtMs = now
    }
  }

  override fun onInterrupt() = Unit

  override fun onUnbind(intent: Intent?): Boolean {
    Log.i(TAG, "Screen control unbound (${System.identityHashCode(this)})")
    if (_current.value === this) _current.value = null
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    Log.i(TAG, "Screen control stopped (${System.identityHashCode(this)})")
    if (_current.value === this) _current.value = null
    super.onDestroy()
  }

  suspend fun read(): String = withContext(Dispatchers.Default) {
    latestReadAtMs = SystemClock.uptimeMillis()
    val roots = appWindowRoots()
    val trees = roots.mapNotNull { copy(it, 0, intArrayOf(MAX_NODES)) }
    val list = ScreenItems.limit(ScreenItems.of(trees))
    latest = list.items
    ScreenItems.render(roots.firstOrNull()?.packageName?.toString()?.let(::appLabel), list)
  }

  suspend fun newScreenIfOutdated(): String? =
    if (latest.isEmpty() || lastWindowChangeAtMs > latestReadAtMs) read() else null

  fun onlyField(): ScreenItem? = latest.singleOrNull { it.role == ItemRole.FIELD }

  fun item(number: Long): ScreenItem {
    val items = latest
    if (number !in 1..items.size) throw ToolInputException("number must be from 1 to ${items.size}, got $number")
    return items[(number - 1).toInt()]
  }

  suspend fun tap(item: ScreenItem, hold: Boolean): String = withContext(Dispatchers.Default) {
    val node = fresh(item)
    val action = if (hold) AccessibilityNodeInfo.ACTION_LONG_CLICK else AccessibilityNodeInfo.ACTION_CLICK
    val target = selfOrParent(node) { if (hold) it.isLongClickable else it.isClickable }
    val done = target?.performAction(action) == true || tapAt(node, hold)
    if (!done) throw ToolFailure("Tapping ${item.describe()} didn't work.")
    settle()
    "${if (hold) "Pressed and held" else "Tapped"} ${item.describe()}.\n${read()}"
  }

  suspend fun type(item: ScreenItem, text: String, enter: Boolean): String = withContext(Dispatchers.Default) {
    if (item.role == ItemRole.TEXT || item.role == ItemRole.LIST) {
      val fields = latest.withIndex().filter { it.value.role == ItemRole.FIELD }.map { "${it.index + 1} (${it.value.describe()})" }
      val hint = if (fields.isEmpty()) "There is no field on this screen, so a button may need tapping first." else "Fields on this screen: ${fields.joinToString()}."
      throw ToolInputException("${item.describe()} is not something to type into. $hint")
    }
    var node = fresh(item)
    if (!node.isEditable) {
      val opened = selfOrParent(node) { it.isClickable }?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true || tapAt(node, false)
      if (!opened) throw ToolFailure("${item.describe()} isn't a text field, and tapping it didn't work.")
      settle()
      node = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }
        ?: throw ToolFailure("${item.describe()} isn't a text field, and tapping it didn't open one.")
    }
    node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
    val arguments = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
    if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)) throw ToolFailure("Typing into ${item.describe()} didn't work.")
    var done = "Typed \"$text\" into ${item.describe()}"
    if (enter) {
      node.refresh()
      val enterId = AccessibilityAction.ACTION_IME_ENTER.id
      done += if ((node.actionList.any { it.id == enterId } && node.performAction(enterId)) || pressKeyboardAction()) {
        " and pressed Enter"
      } else {
        ", but this field has no Enter key, so tap its search or send button instead"
      }
    }
    settle()
    "$done.\n${read()}"
  }

  suspend fun scroll(direction: String, item: ScreenItem?): String = withContext(Dispatchers.Default) {
    val target = item?.let { listItem -> selfOrParent(fresh(listItem)) { it.isScrollable } } ?: largestScrollable()
    val done = (target != null && scrollNode(target, direction)) || swipe(direction)
    if (!done) throw ToolFailure("Scrolling $direction didn't work.")
    settle()
    "Scrolled $direction.\n${read()}"
  }

  suspend fun press(button: String): String = withContext(Dispatchers.Default) {
    val action = when (button) {
      "back" -> GLOBAL_ACTION_BACK
      "home" -> GLOBAL_ACTION_HOME
      "recent_apps" -> GLOBAL_ACTION_RECENTS
      "notifications" -> GLOBAL_ACTION_NOTIFICATIONS
      "quick_settings" -> GLOBAL_ACTION_QUICK_SETTINGS
      else -> throw ToolInputException("button must be one of ${ScreenTools.buttons.joinToString()}, got \"$button\"")
    }
    if (!performGlobalAction(action)) throw ToolFailure("Pressing ${button.replace('_', ' ')} didn't work.")
    settle()
    "Pressed ${button.replace('_', ' ')}.\n${read()}"
  }

  private fun pressKeyboardAction(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    val method = inputMethod ?: return false
    val connection = method.currentInputConnection ?: return false
    val action = (method.currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
    if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
      connection.performEditorAction(action)
    } else {
      connection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
      connection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
    }
    return true
  }

  private fun appWindowRoots(): List<AccessibilityNodeInfo> {
    val screenHeight = screenBounds().height()
    return windows.filter { window ->
      when (window.type) {
        AccessibilityWindowInfo.TYPE_APPLICATION -> true
        AccessibilityWindowInfo.TYPE_SYSTEM -> Rect().also(window::getBoundsInScreen).height() > screenHeight * BIG_SYSTEM_WINDOW_SHARE
        else -> false
      }
    }.mapNotNull { it.root }.filter { it.packageName?.toString() != packageName }
  }

  @Suppress("DEPRECATION")
  private fun copy(node: AccessibilityNodeInfo, depth: Int, budget: IntArray): ScreenNode? {
    if (!node.isVisibleToUser || depth > MAX_DEPTH || budget[0]-- <= 0) return null
    val children = (0 until node.childCount).mapNotNull { index -> node.getChild(index)?.let { copy(it, depth + 1, budget) } }
    return ScreenNode(
      text = node.text?.toString()?.takeUnless { node.isShowingHintText },
      description = node.contentDescription?.toString(),
      hint = node.hintText?.toString(),
      viewId = node.viewIdResourceName,
      className = node.className?.toString(),
      clickable = node.isClickable,
      longClickable = node.isLongClickable,
      editable = node.isEditable,
      checkable = node.isCheckable,
      checked = node.isChecked,
      scrollable = node.isScrollable,
      enabled = node.isEnabled,
      selected = node.isSelected,
      password = node.isPassword,
      children = children,
      handle = node,
    )
  }

  private fun fresh(item: ScreenItem): AccessibilityNodeInfo {
    val node = item.handle as? AccessibilityNodeInfo ?: throw ToolFailure("${item.describe()} can't be touched.")
    if (!node.refresh() || !node.isVisibleToUser) {
      throw ToolFailure("The screen changed since it was read, so nothing was done. Read the screen again.")
    }
    return node
  }

  private fun selfOrParent(node: AccessibilityNodeInfo, test: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
    var current: AccessibilityNodeInfo? = node
    repeat(MAX_PARENT_STEPS) {
      val candidate = current ?: return null
      if (test(candidate)) return candidate
      current = candidate.parent
    }
    return null
  }

  private fun largestScrollable(): AccessibilityNodeInfo? {
    var best: AccessibilityNodeInfo? = null
    var bestArea = 0
    val budget = intArrayOf(MAX_NODES)
    fun walk(node: AccessibilityNodeInfo, depth: Int) {
      if (!node.isVisibleToUser || depth > MAX_DEPTH || budget[0]-- <= 0) return
      if (node.isScrollable) {
        val bounds = Rect().also(node::getBoundsInScreen)
        val area = bounds.width() * bounds.height()
        if (area > bestArea) {
          best = node
          bestArea = area
        }
      }
      for (index in 0 until node.childCount) node.getChild(index)?.let { walk(it, depth + 1) }
    }
    appWindowRoots().forEach { walk(it, 0) }
    return best
  }

  private fun scrollNode(node: AccessibilityNodeInfo, direction: String): Boolean {
    val exact = when (direction) {
      "down" -> AccessibilityAction.ACTION_SCROLL_DOWN
      "up" -> AccessibilityAction.ACTION_SCROLL_UP
      "left" -> AccessibilityAction.ACTION_SCROLL_LEFT
      "right" -> AccessibilityAction.ACTION_SCROLL_RIGHT
      else -> throw ToolInputException("direction must be one of ${ScreenTools.directions.joinToString()}, got \"$direction\"")
    }
    if (node.actionList.any { it.id == exact.id }) return node.performAction(exact.id)
    return when (direction) {
      "down" -> node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
      "up" -> node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
      else -> false
    }
  }

  private suspend fun swipe(direction: String): Boolean {
    val screen = screenBounds()
    val width = screen.width().toFloat()
    val height = screen.height().toFloat()
    val (from, to) = when (direction) {
      "down" -> PointF(width / 2, height * 0.7f) to PointF(width / 2, height * 0.3f)
      "up" -> PointF(width / 2, height * 0.3f) to PointF(width / 2, height * 0.7f)
      "right" -> PointF(width * 0.8f, height / 2) to PointF(width * 0.2f, height / 2)
      else -> PointF(width * 0.2f, height / 2) to PointF(width * 0.8f, height / 2)
    }
    return gesture(Path().apply { moveTo(from.x, from.y); lineTo(to.x, to.y) }, SWIPE_MS)
  }

  private suspend fun tapAt(node: AccessibilityNodeInfo, hold: Boolean): Boolean {
    val bounds = Rect().also(node::getBoundsInScreen)
    if (bounds.isEmpty) return false
    val path = Path().apply { moveTo(bounds.exactCenterX(), bounds.exactCenterY()) }
    return gesture(path, if (hold) HOLD_MS else TAP_MS)
  }

  private suspend fun gesture(path: Path, durationMs: Long): Boolean {
    val listener = onGesture
    withContext(Dispatchers.Main) { listener?.invoke(true) }
    try {
      return withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
          val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
          val callback = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
              if (continuation.isActive) continuation.resume(true)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
              if (continuation.isActive) continuation.resume(false)
            }
          }
          if (!dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), callback, null)) continuation.resume(false)
        }
      }
    } finally {
      withContext(Dispatchers.Main) { listener?.invoke(false) }
    }
  }

  private suspend fun settle() {
    delay(SETTLE_FIRST_MS)
    val giveUpAt = SystemClock.uptimeMillis() + SETTLE_MAX_MS
    while (SystemClock.uptimeMillis() < giveUpAt && SystemClock.uptimeMillis() - lastEventAtMs < QUIET_MS) delay(POLL_MS)
  }

  private fun screenBounds(): Rect = getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds

  private fun appLabel(packageName: String): String = try {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
  } catch (_: PackageManager.NameNotFoundException) {
    packageName
  }

  companion object {
    private val _current = MutableStateFlow<ScreenService?>(null)
    val current: StateFlow<ScreenService?> = _current.asStateFlow()

    private const val MAX_NODES = 800
    private const val MAX_DEPTH = 40
    private const val MAX_PARENT_STEPS = 6
    private const val BIG_SYSTEM_WINDOW_SHARE = 0.3
    private const val TAP_MS = 60L
    private const val HOLD_MS = 800L
    private const val SWIPE_MS = 350L
    private const val SETTLE_FIRST_MS = 400L
    private const val SETTLE_MAX_MS = 2500L
    private const val QUIET_MS = 500L
    private const val POLL_MS = 100L
  }
}
