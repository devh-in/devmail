package `in`.devh.mail.feature.calls

import android.content.Context
import android.graphics.SurfaceTexture
import android.view.TextureView
import org.webrtc.EglBase
import org.webrtc.EglRenderer
import org.webrtc.GlRectDrawer
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * WebRTC video sink on a TextureView. Unlike SurfaceViewRenderer it is an ordinary view in the
 * hierarchy, so Compose clipping, layering and alpha cannot turn it black.
 */
internal class TextureVideoView(context: Context) : TextureView(context), VideoSink, TextureView.SurfaceTextureListener {
    private val renderer = EglRenderer("devh-video-${System.identityHashCode(this)}")
    private var started = false
    private var fill = true
    private var frameW = 0
    private var frameH = 0
    var onFrameSize: ((Int, Int) -> Unit)? = null

    init { surfaceTextureListener = this }

    fun start(shared: EglBase.Context) {
        if (started) return
        started = true
        renderer.init(shared, EglBase.CONFIG_PLAIN, GlRectDrawer())
        if (isAvailable) surfaceTexture?.let { renderer.createEglSurface(it) }
    }

    fun setMirror(mirror: Boolean) = renderer.setMirror(mirror)

    fun setFill(value: Boolean) { fill = value; updateAspect() }

    private fun updateAspect() {
        renderer.setLayoutAspectRatio(if (fill && height > 0) width.toFloat() / height else 0f)
    }

    override fun onFrame(frame: VideoFrame) {
        val w = frame.rotatedWidth
        val h = frame.rotatedHeight
        if (w != frameW || h != frameH) {
            frameW = w; frameH = h
            post { onFrameSize?.invoke(w, h) }
        }
        renderer.onFrame(frame)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { super.onSizeChanged(w, h, oldw, oldh); updateAspect() }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) { if (started) renderer.createEglSurface(st) }
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        val latch = CountDownLatch(1)
        renderer.releaseEglSurface { latch.countDown() }
        latch.await(500, TimeUnit.MILLISECONDS)
        return true
    }

    fun release() { if (started) { started = false; renderer.release() } }
}
