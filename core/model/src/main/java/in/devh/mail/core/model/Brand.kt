package `in`.devh.mail.core.model

/**
 * Who this build of the app is for. A white-label build (branding/whitelabel.py) rewrites these:
 * every app host is `<app>.<DOMAIN>` (mail.<DOMAIN>, chat.<DOMAIN>, ...). The Gradle build reads
 * DOMAIN from here too, for the App Links in the manifest.
 */
object Brand {
    const val DOMAIN = "devh.in"
    const val APP_NAME = "Devmail"
    const val WEBSITE = "https://devh.in"
}
