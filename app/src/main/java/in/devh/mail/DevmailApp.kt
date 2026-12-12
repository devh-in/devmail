package `in`.devh.mail

import `in`.devh.mail.core.model.Brand
import android.app.Application
import android.webkit.WebView
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import `in`.devh.mail.data.worker.ActionQueueManager
import `in`.devh.mail.push.PushNotificationManagerImpl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
@HiltAndroidApp
class DevmailApp : Application(), Configuration.Provider, coil.ImageLoaderFactory {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var actionQueueManager: ActionQueueManager
    @Inject lateinit var pushManager: PushNotificationManagerImpl
    @Inject lateinit var themeSync: `in`.devh.mail.theme.ProfileThemeSync

    /** Profile pictures are kept for a day whatever the server says, so lists don't fetch them on every open. */
    override fun newImageLoader(): coil.ImageLoader = coil.ImageLoader.Builder(this).okHttpClient {
        okhttp3.OkHttpClient.Builder().addNetworkInterceptor { chain ->
            val res = chain.proceed(chain.request())
            if (chain.request().url.host != "profile.${Brand.DOMAIN}" || !res.isSuccessful) res
            else res.newBuilder().removeHeader("Pragma").removeHeader("Expires").header("Cache-Control", "max-age=86400").build()
        }.build()
    }.build()

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        // Some servers report a blank Content-Transfer-Encoding; read it as 7bit instead of failing.
        // Must be set before jakarta.mail.internet.MimeUtility is first loaded, so it goes ahead of
        // super.onCreate() (which runs Hilt injection).
        System.setProperty("mail.mime.ignoreunknownencoding", "true")
        super.onCreate()
        CrashHandler.install(this)


        initializeMailcap()
        actionQueueManager.start()
        // The server only pushes to people with no chat connection, so while the app is open it notifies itself.
        `in`.devh.mail.feature.chat.ChatState.notify = { conv, m, account ->
            `in`.devh.mail.push.IncomingCalls.chat(this, buildMap {
                put("conv", m.conv); put("id", "chat:${m.conv}")
                put("title", if (conv.kind == "dm") m.senderName else "${m.senderName} in ${conv.name}")
                put("body", m.body.ifBlank { m.file?.name.orEmpty() }.take(180))
                account?.let { put("account", it) }
            })
        }
        // Per-account theme <-> profile.devh.in.
        themeSync.start()
        // Renew push registration on every launch (also picks up a rotated FCM token).
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { pushManager.registerAll() }

        // ponytail: warm up Chromium engine so first WebView creation is faster
        Thread {
            try { WebView(applicationContext) } catch (_: Exception) {}
        }.start()
    }

    private fun initializeMailcap() {
        val mc = jakarta.activation.CommandMap.getDefaultCommandMap() as jakarta.activation.MailcapCommandMap
        mc.addMailcap("text/html;; x-java-content-handler=org.eclipse.angus.mail.handlers.text_html")
        mc.addMailcap("text/xml;; x-java-content-handler=org.eclipse.angus.mail.handlers.text_xml")
        mc.addMailcap("text/plain;; x-java-content-handler=org.eclipse.angus.mail.handlers.text_plain")
        mc.addMailcap("multipart/*;; x-java-content-handler=org.eclipse.angus.mail.handlers.multipart_mixed")
        mc.addMailcap("message/rfc822;; x-java-content-handler=org.eclipse.angus.mail.handlers.message_rfc822")
        jakarta.activation.CommandMap.setDefaultCommandMap(mc)
    }
}