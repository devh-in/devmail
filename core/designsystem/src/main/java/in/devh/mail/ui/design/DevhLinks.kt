package `in`.devh.mail.ui.design

import `in`.devh.mail.core.model.Brand

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Opens a link from inside the app. devh links the app handles (calls, chat, docs, cal, forms,
 * drive) go to the app's own screens; anything else goes to the browser or whichever app owns it.
 */
object DevhLinks {
    fun open(context: Context, url: String) {
        val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return
        if (uri.scheme == "https" && uri.host?.endsWith(".${Brand.DOMAIN}") == true) {
            val inApp = Intent(Intent.ACTION_VIEW, uri).setPackage(context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (context.packageManager.queryIntentActivities(inApp, 0).isNotEmpty() && runCatching { context.startActivity(inApp) }.isSuccess) return
        }
        // Not ours: never let it come back to this app (an unverified claim would loop).
        val out = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(out) }
    }

    /**
     * "Open on the web": the browser, even for links this app owns (which would otherwise
     * come straight back here). Returns false if nothing could open it.
     */
    fun openInBrowser(context: Context, url: String): Boolean {
        val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return false
        val browser = context.packageManager.resolveActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName?.takeIf { it != "android" && it != context.packageName }
        val i = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (browser != null && runCatching { context.startActivity(Intent(i).setPackage(browser)) }.isSuccess) return true
        return runCatching { context.startActivity(i) }.isSuccess
    }
}
