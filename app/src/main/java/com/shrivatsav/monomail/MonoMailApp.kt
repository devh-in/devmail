package com.shrivatsav.monomail
import android.app.Application
import android.webkit.WebView
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.shrivatsav.monomail.data.worker.ActionQueueManager
import com.shrivatsav.monomail.push.PushNotificationManagerImpl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
@HiltAndroidApp
class MonoMailApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var actionQueueManager: ActionQueueManager
    @Inject lateinit var pushManager: PushNotificationManagerImpl

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)


        initializeMailcap()
        actionQueueManager.start()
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