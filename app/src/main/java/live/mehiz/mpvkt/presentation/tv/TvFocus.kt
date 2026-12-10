package live.mehiz.mpvkt.presentation.tv

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.delay

private const val FOCUS_RETRY_COUNT = 10
private const val FOCUS_RETRY_DELAY_MS = 100L

/**
 * TV kumandası için: içerik ekrana geldiğinde odağı otomatik olarak içindeki ilk
 * tıklanabilir öğeye taşır. Böylece yeni açılan ekran/menüde ok tuşları hemen çalışır.
 */
@Composable
fun AutoFocusGroup(
  modifier: Modifier = Modifier,
  initialDelayMs: Long = 0L,
  key: Any? = Unit,
  content: @Composable () -> Unit,
) {
  val requester = remember { FocusRequester() }
  var hasFocus by remember { mutableStateOf(false) }
  Box(
    modifier = modifier
      .onFocusChanged { hasFocus = it.hasFocus }
      .focusRequester(requester)
      .focusGroup(),
  ) {
    content()
  }
  LaunchedEffect(key) {
    delay(initialDelayMs)
    // İçerik (ör. LazyColumn) ilk karede henüz yerleşmemiş olabilir; birkaç kez dene
    repeat(FOCUS_RETRY_COUNT) {
      if (hasFocus) return@LaunchedEffect
      runCatching { requester.requestFocus() }
      delay(FOCUS_RETRY_DELAY_MS)
    }
  }
}

/** Kumanda odağının uğramaması gereken (görünmez ya da işlevsiz) tıklanabilir alanlar için. */
fun Modifier.notFocusable(): Modifier = focusProperties { canFocus = false }
