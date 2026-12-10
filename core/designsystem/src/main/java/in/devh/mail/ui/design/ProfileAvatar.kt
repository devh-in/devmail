package `in`.devh.mail.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext

object ProfileAvatar {
    /** The active account's devh profile picture (profile.devh.in), or null if it has none. */
    @Composable
    fun remember(): ImageBitmap? {
        val ctx = LocalContext.current
        val url = DevhProfiles.avatarFor(DevhProfiles.activeEmail)
        val remote by produceState<ImageBitmap?>(null, url) {
            value = url?.let { u ->
                val r = coil.Coil.imageLoader(ctx).execute(coil.request.ImageRequest.Builder(ctx).data(u).allowHardware(false).build())
                (r as? coil.request.SuccessResult)?.drawable?.let { (it as? android.graphics.drawable.BitmapDrawable)?.bitmap?.asImageBitmap() }
            }
        }
        return remote
    }
}
