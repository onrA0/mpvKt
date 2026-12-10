package live.mehiz.mpvkt.presentation.tv

import android.app.Activity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.delay

private const val FOCUS_RETRY_COUNT = 10
private const val FOCUS_RETRY_DELAY_MS = 100L

private class FocusGroupEntry(val requester: FocusRequester) {
  var hasFocus = false
}

/**
 * Ekranda açık olan [AutoFocusGroup]'ların listesi (en son açılan en üstte).
 * Kumanda tuşu hiçbir yere ulaşmadığında odak en üstteki gruba taşınır.
 */
private object TvFocusRegistry {
  private val entries = mutableListOf<FocusGroupEntry>()

  fun add(entry: FocusGroupEntry) {
    entries.add(entry)
  }

  fun remove(entry: FocusGroupEntry) {
    entries.remove(entry)
  }

  /** Odak zaten açık bir grubun içindeyse hiçbir şey yapma; değilse en üstteki gruba ver. */
  fun focusTopGroup(): Boolean {
    if (entries.any { it.hasFocus }) return false
    for (entry in entries.asReversed().toList()) {
      val success = runCatching { entry.requester.requestFocus(FocusDirection.Enter) }.getOrDefault(false)
      if (success) return true
    }
    return false
  }
}

/**
 * TV kumandası için: içerik ekrana geldiğinde odağı otomatik olarak içindeki ilk
 * tıklanabilir öğeye taşır. Bu olmazsa, ok tuşuna basıldığında [recoverTvFocus] taşır.
 */
@Composable
fun AutoFocusGroup(
  modifier: Modifier = Modifier,
  initialDelayMs: Long = 0L,
  key: Any? = Unit,
  content: @Composable () -> Unit,
) {
  val entry = remember { FocusGroupEntry(FocusRequester()) }
  DisposableEffect(entry) {
    TvFocusRegistry.add(entry)
    onDispose { TvFocusRegistry.remove(entry) }
  }
  Box(
    modifier = modifier
      .onFocusChanged { entry.hasFocus = it.hasFocus }
      .focusRequester(entry.requester)
      .focusGroup(),
  ) {
    content()
  }
  LaunchedEffect(key) {
    delay(initialDelayMs)
    // İçerik (ör. LazyColumn) ilk karede henüz yerleşmemiş olabilir; birkaç kez dene
    repeat(FOCUS_RETRY_COUNT) {
      if (entry.hasFocus) return@LaunchedEffect
      runCatching { entry.requester.requestFocus(FocusDirection.Enter) }
      delay(FOCUS_RETRY_DELAY_MS)
    }
  }
}

/** Kumanda odağının uğramaması gereken (görünmez ya da işlevsiz) tıklanabilir alanlar için. */
fun Modifier.notFocusable(): Modifier = focusProperties { canFocus = false }

fun KeyEvent.isDpadKey(): Boolean = when (keyCode) {
  KeyEvent.KEYCODE_DPAD_UP,
  KeyEvent.KEYCODE_DPAD_DOWN,
  KeyEvent.KEYCODE_DPAD_LEFT,
  KeyEvent.KEYCODE_DPAD_RIGHT,
  KeyEvent.KEYCODE_DPAD_CENTER,
  KeyEvent.KEYCODE_ENTER,
  KeyEvent.KEYCODE_NUMPAD_ENTER,
  -> true

  else -> false
}

/**
 * Bir kumanda tuşu hiçbir öğe tarafından işlenmediyse (yani ekranda odaklı öğe yoksa)
 * Compose görünümüne Android odağını verir ve odağı açık olan menüye/ekrana taşır.
 * @return olay bu şekilde işlendiyse true
 */
fun Activity.recoverTvFocus(event: KeyEvent): Boolean {
  if (event.action != KeyEvent.ACTION_DOWN || !event.isDpadKey()) return false
  val composeView: View? = findViewById<ViewGroup>(android.R.id.content)?.getChildAt(0)
  // Android odağı Compose görünümünde değilse tuşlar Compose'a hiç ulaşmaz
  if (composeView != null && !composeView.hasFocus()) {
    composeView.requestFocus(View.FOCUS_DOWN)
  }
  return TvFocusRegistry.focusTopGroup()
}
