package `in`.devh.mail.core.network.provider.imap

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

/**
 * Data model for IMAP/SMTP server configuration.
 * Serialized to JSON and stored encrypted in UserProfile.accessToken.
 */
data class ImapAccountConfig(
    @SerializedName("imapHost") val imapHost: String,
    @SerializedName("imapPort") val imapPort: Int,
    @SerializedName("imapSsl") val imapSsl: Boolean,
    @SerializedName("imapStartTls") val imapStartTls: Boolean,
    
    @SerializedName("smtpHost") val smtpHost: String,
    @SerializedName("smtpPort") val smtpPort: Int,
    @SerializedName("smtpSsl") val smtpSsl: Boolean,
    @SerializedName("smtpStartTls") val smtpStartTls: Boolean,
    
    @SerializedName("username") val username: String,
    
    @SerializedName("displayName") val displayName: String = ""
) {
    /**
     * The SMTP settings actually used at send time, after fallbacks and
     * normalization:
     * - blank host falls back to the IMAP host (most providers serve SMTP
     *   on the same hostname)
     * - port is derived (465 SSL / 587 STARTTLS) when SMTP was left at
     *   setup defaults (blank host or port <= 0)
     * - 587 is the IANA STARTTLS submission port: a stored 587+SSL config
     *   (the setup UI defaults SSL on) normalizes to STARTTLS, since
     *   implicit TLS on 587 fails the handshake on most servers
     */
    fun effectiveSmtp(): EffectiveSmtp {
        val host = smtpHost.ifBlank { imapHost }
        val port = if (smtpHost.isBlank() || smtpPort <= 0) {
            if (smtpSsl) 465 else 587
        } else {
            smtpPort
        }
        val startTls = smtpStartTls || (smtpPort == 587 && smtpSsl)
        val useSsl = smtpSsl && !(smtpPort == 587 && !smtpStartTls)
        return EffectiveSmtp(host, port, startTls, useSsl)
    }

    /** A sender's FROM domain to use as the SMTP HELO hostname. */
    fun heloDomain(from: String): String =
        from.substringAfterLast("@").ifBlank { effectiveSmtp().host }

    fun toJson(): String = Gson().toJson(this)

    companion object {
        /** Mail domains hosted on mail.devh.in; all of them sign in against the same server. */
        val SUPPORTED_DOMAINS = listOf("devh.in", "reviewbanchlabs.com", "satyendra.in")
        const val DEFAULT_DOMAIN = "devh.in"

        fun fromJson(json: String): ImapAccountConfig = Gson().fromJson(json, ImapAccountConfig::class.java)

        fun devh(username: String): ImapAccountConfig = ImapAccountConfig(
            imapHost = "mail.devh.in", imapPort = 993, imapSsl = true, imapStartTls = false,
            smtpHost = "mail.devh.in", smtpPort = 465, smtpSsl = true, smtpStartTls = false,
            username = username
        )
    }
}

/** Resolved SMTP settings used by the transport. */
data class EffectiveSmtp(val host: String, val port: Int, val startTls: Boolean, val useSsl: Boolean)
