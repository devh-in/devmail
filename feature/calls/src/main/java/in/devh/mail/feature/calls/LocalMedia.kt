package `in`.devh.mail.feature.calls

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.projection.MediaProjection
import android.os.Build
import android.os.PowerManager
import org.webrtc.*
import org.webrtc.audio.JavaAudioDeviceModule

enum class AudioRoute { Speaker, Earpiece, Bluetooth }

/**
 * Everything a call owns on the device: the WebRTC factory, mic, camera, screen capture
 * and audio routing. Created in the lobby (for the camera preview) and handed to the call.
 */
class LocalMedia(context: Context) {
    private val app = context.applicationContext
    val egl: EglBase = EglBase.create()
    val factory: PeerConnectionFactory
    private val adm: JavaAudioDeviceModule
    private val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val power = app.getSystemService(Context.POWER_SERVICE) as PowerManager

    val audioSource: AudioSource
    val audioTrack: AudioTrack

    var cameraTrack: VideoTrack? = null; private set
    private var cameraSource: VideoSource? = null
    private var camera: CameraVideoCapturer? = null
    private var cameraHelper: SurfaceTextureHelper? = null
    var frontCamera = true; private set

    var screenTrack: VideoTrack? = null; private set
    private var screenSource: VideoSource? = null
    private var screenCapturer: ScreenCapturerAndroid? = null
    private var screenHelper: SurfaceTextureHelper? = null

    private var proximity: PowerManager.WakeLock? = null
    var route: AudioRoute = AudioRoute.Speaker; private set
    private var released = false
    var onCameraError: (String) -> Unit = {}
    @Volatile var capturerStarted: Boolean? = null; private set
    @Volatile var framesCaptured = 0L; private set
    /** "camera2" or "camera1", for the on-screen diagnostics. */
    var cameraApi = ""; private set
    private var useCamera1 = false
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    init {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(app).createInitializationOptions())
        adm = JavaAudioDeviceModule.builder(app)
            .setUseHardwareAcousticEchoCanceler(JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported())
            .setUseHardwareNoiseSuppressor(JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported())
            .createAudioDeviceModule()
        factory = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
        audioSource = factory.createAudioSource(MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
        })
        audioTrack = factory.createAudioTrack("mic", audioSource).also { it.setEnabled(false) }
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        setRoute(AudioRoute.Speaker)
    }

    fun setMicEnabled(on: Boolean) = audioTrack.setEnabled(on)

    // ── camera ──────────────────────────────────────────────────────────────

    /** Starts the camera (creating it on first use). Returns false if there is none. */
    fun startCamera(): Boolean {
        if (released) return false
        if (androidx.core.content.ContextCompat.checkSelfPermission(app, android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            onCameraError("Camera permission is off"); return false
        }
        if (cameraTrack == null) {
            cameraSource = factory.createVideoSource(false)
            cameraTrack = factory.createVideoTrack("cam", cameraSource)
        }
        if (camera == null && !openCapturer()) return false
        runCatching { camera?.startCapture(1280, 720, 30) }.onFailure { onCameraError("Couldn't start the camera"); return false }
        cameraTrack?.setEnabled(true)
        watchFirstFrame()
        return true
    }

    /** Camera2 on devices with a LEGACY camera HAL, and on some others, opens but delivers no frames; Camera1 works there. */
    private fun openCapturer(): Boolean {
        if (!useCamera1 && !Camera2Enumerator.isSupported(app)) useCamera1 = true
        val en: CameraEnumerator = if (useCamera1) Camera1Enumerator(true) else Camera2Enumerator(app)
        cameraApi = if (useCamera1) "camera1" else "camera2"
        val name = en.deviceNames.firstOrNull { en.isFrontFacing(it) == frontCamera } ?: en.deviceNames.firstOrNull() ?: return false
        frontCamera = en.isFrontFacing(name)
        val helper = SurfaceTextureHelper.create("cam", egl.eglBaseContext)
        val cap = en.createCapturer(name, object : CameraVideoCapturer.CameraEventsHandler {
            // this@LocalMedia: a bare onCameraError(...) here resolves to this handler's own method and recurses
            override fun onCameraError(errorDescription: String?) { this@LocalMedia.onCameraError("Camera error: $errorDescription") }
            override fun onCameraDisconnected() { this@LocalMedia.onCameraError("Camera disconnected") }
            override fun onCameraFreezed(errorDescription: String?) { this@LocalMedia.onCameraError("Camera froze") }
            override fun onCameraOpening(cameraName: String?) {}
            override fun onFirstFrameAvailable() {}
            override fun onCameraClosed() {}
        })
        if (cap == null) { helper.dispose(); return false }
        val inner = cameraSource!!.capturerObserver
        capturerStarted = null; framesCaptured = 0
        cap.initialize(helper, app, object : CapturerObserver {
            override fun onCapturerStarted(success: Boolean) { capturerStarted = success; inner.onCapturerStarted(success) }
            override fun onCapturerStopped() { inner.onCapturerStopped() }
            override fun onFrameCaptured(frame: VideoFrame) { framesCaptured++; inner.onFrameCaptured(frame) }
        })
        cameraHelper = helper; camera = cap
        return true
    }

    private fun closeCapturer() {
        runCatching { camera?.stopCapture() }
        camera?.dispose(); camera = null
        cameraHelper?.dispose(); cameraHelper = null
    }

    private val firstFrameCheck = Runnable {
        if (released || useCamera1 || cameraTrack?.enabled() != true || framesCaptured > 0) return@Runnable
        android.util.Log.w("DevhCam", "camera2 gave no frames in ${FIRST_FRAME_MS}ms, retrying with camera1")
        closeCapturer(); useCamera1 = true
        if (openCapturer()) runCatching { camera?.startCapture(1280, 720, 30) }.onFailure { onCameraError("Couldn't start the camera") }
    }

    private fun watchFirstFrame() {
        main.removeCallbacks(firstFrameCheck)
        if (!useCamera1) main.postDelayed(firstFrameCheck, FIRST_FRAME_MS)
    }

    fun stopCamera() {
        main.removeCallbacks(firstFrameCheck)
        runCatching { camera?.stopCapture() }
        cameraTrack?.setEnabled(false)
    }

    fun flipCamera(done: (Boolean) -> Unit = {}) {
        camera?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFront: Boolean) { frontCamera = isFront; done(isFront) }
            override fun onCameraSwitchError(error: String?) {}
        })
    }

    // ── screen share ────────────────────────────────────────────────────────

    fun startScreen(permission: Intent, onStopped: () -> Unit): Boolean {
        if (released || screenTrack != null) return false
        val capturer = ScreenCapturerAndroid(permission, object : MediaProjection.Callback() {
            override fun onStop() { onStopped() }
        })
        screenHelper = SurfaceTextureHelper.create("screen", egl.eglBaseContext)
        screenSource = factory.createVideoSource(true)
        capturer.initialize(screenHelper, app, screenSource!!.capturerObserver)
        val dm = app.resources.displayMetrics
        val scale = 1280f / maxOf(dm.widthPixels, dm.heightPixels)
        val w = (dm.widthPixels * scale).toInt() and 1.inv()
        val h = (dm.heightPixels * scale).toInt() and 1.inv()
        capturer.startCapture(w, h, 15)
        screenCapturer = capturer
        screenTrack = factory.createVideoTrack("screen", screenSource).also { it.setEnabled(true) }
        return true
    }

    fun stopScreen() {
        runCatching { screenCapturer?.stopCapture() }
        runCatching { screenCapturer?.dispose() }
        screenCapturer = null
        screenTrack?.dispose(); screenTrack = null
        screenSource?.dispose(); screenSource = null
        screenHelper?.dispose(); screenHelper = null
    }

    // ── audio routing ───────────────────────────────────────────────────────

    fun availableRoutes(): List<AudioRoute> {
        val out = mutableListOf(AudioRoute.Speaker)
        if (app.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TELEPHONY)) out += AudioRoute.Earpiece
        if (bluetoothDevice() != null) out += AudioRoute.Bluetooth
        return out
    }

    private fun bluetoothDevice(): AudioDeviceInfo? =
        if (Build.VERSION.SDK_INT >= 31) audioManager.availableCommunicationDevices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
        } else audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }

    fun setRoute(r: AudioRoute) {
        route = r
        if (Build.VERSION.SDK_INT >= 31) {
            val want = when (r) {
                AudioRoute.Speaker -> audioManager.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                AudioRoute.Earpiece -> audioManager.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                AudioRoute.Bluetooth -> bluetoothDevice()
            }
            if (want != null) audioManager.setCommunicationDevice(want) else audioManager.clearCommunicationDevice()
        } else {
            @Suppress("DEPRECATION") run {
                if (r == AudioRoute.Bluetooth) { audioManager.startBluetoothSco(); audioManager.isBluetoothScoOn = true; audioManager.isSpeakerphoneOn = false }
                else { audioManager.stopBluetoothSco(); audioManager.isBluetoothScoOn = false; audioManager.isSpeakerphoneOn = r == AudioRoute.Speaker }
            }
        }
        updateProximity()
    }

    fun cycleRoute(): AudioRoute {
        val routes = availableRoutes()
        val next = routes[(routes.indexOf(route) + 1).mod(routes.size)]
        setRoute(next)
        return next
    }

    /** Earpiece + no camera: turn the screen off against the ear. */
    private fun updateProximity() {
        val want = route == AudioRoute.Earpiece && cameraTrack?.enabled() != true
        if (want && proximity == null && power.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            proximity = power.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "devh:proximity").also { it.acquire(4 * 60 * 60 * 1000L) }
        } else if (!want) { proximity?.let { if (it.isHeld) it.release() }; proximity = null }
    }

    fun refreshProximity() = updateProximity()

    fun release() {
        if (released) return
        released = true
        proximity?.let { if (it.isHeld) it.release() }
        stopScreen()
        main.removeCallbacks(firstFrameCheck)
        closeCapturer()
        cameraTrack?.dispose(); cameraSource?.dispose()
        audioTrack.dispose(); audioSource.dispose()
        factory.dispose()
        adm.release()
        egl.release()
        if (Build.VERSION.SDK_INT >= 31) audioManager.clearCommunicationDevice()
        else @Suppress("DEPRECATION") run { audioManager.isSpeakerphoneOn = false; audioManager.stopBluetoothSco() }
        audioManager.mode = AudioManager.MODE_NORMAL
    }

    private companion object { const val FIRST_FRAME_MS = 3000L }
}
