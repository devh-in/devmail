package `in`.devh.mail.ui.design

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.File

/** A picture the user chose for themselves. Kept in the app's private storage only; never synced or uploaded. */
object ProfileAvatar {
    private var version by mutableIntStateOf(0)
    private const val FILE = "profile_avatar.jpg"
    private const val MAX_PX = 384

    private fun file(ctx: Context) = File(ctx.filesDir, FILE)

    fun exists(ctx: Context): Boolean = file(ctx).exists()

    /** Reads [uri], scales it down and stores it. Returns false if it could not be read as an image. */
    fun save(ctx: Context, uri: Uri): Boolean = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > MAX_PX * 2 || bounds.outHeight / sample > MAX_PX * 2) sample *= 2
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        if (bmp == null) false else {
            val side = minOf(bmp.width, bmp.height)
            val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
            val out = Bitmap.createScaledBitmap(square, minOf(side, MAX_PX), minOf(side, MAX_PX), true)
            file(ctx).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            version++
            true
        }
    } catch (e: Exception) { false }

    fun clear(ctx: Context) { file(ctx).delete(); version++ }

    /** The active account's devh profile picture (profile.devh.in) if it has one, else the local picture. */
    @Composable
    fun remember(): ImageBitmap? {
        val ctx = LocalContext.current
        val v = version
        val local = remember(v) { file(ctx).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() } }
        val url = DevhProfiles.avatarFor(DevhProfiles.activeEmail)
        val remote by produceState<ImageBitmap?>(null, url) {
            value = url?.let { u ->
                val r = coil.Coil.imageLoader(ctx).execute(coil.request.ImageRequest.Builder(ctx).data(u).allowHardware(false).build())
                (r as? coil.request.SuccessResult)?.drawable?.let { (it as? android.graphics.drawable.BitmapDrawable)?.bitmap?.asImageBitmap() }
            }
        }
        return remote ?: local
    }
}
