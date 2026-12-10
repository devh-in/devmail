package `in`.devh.mail.feature.chat

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.content.MediaType
import androidx.compose.foundation.content.ReceiveContentListener
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.hasMediaType
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

/** A field state that follows [text] and reports typing: image pasting needs a state-based field. */
@Composable
internal fun rememberSyncedState(text: String, onText: (String) -> Unit): TextFieldState {
    val state = rememberTextFieldState(text)
    val report by rememberUpdatedState(onText)
    var seen by remember { mutableStateOf(text) }
    LaunchedEffect(text) { if (text != seen) { seen = text; state.setTextAndPlaceCursorAtEnd(text) } }
    LaunchedEffect(state) { snapshotFlow { state.text.toString() }.collect { if (it != seen) { seen = it; report(it) } } }
    return state
}

/** Takes images pasted, dropped or inserted by the keyboard; text is pasted as usual. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.receiveImages(onImages: (List<Uri>) -> Unit): Modifier {
    val take by rememberUpdatedState(onImages)
    return contentReceiver(remember {
        ReceiveContentListener { content ->
            if (!content.hasMediaType(MediaType.Image)) content
            else {
                val uris = mutableListOf<Uri>()
                val rest = content.consume { item -> item.uri?.also { uris += it } != null }
                if (uris.isNotEmpty()) take(uris)
                rest
            }
        }
    })
}
