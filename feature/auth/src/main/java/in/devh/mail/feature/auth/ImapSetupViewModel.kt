package `in`.devh.mail.feature.auth

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import `in`.devh.mail.core.data.auth.AuthManager
import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.core.network.provider.imap.ImapAccountConfig
import `in`.devh.mail.core.network.provider.imap.ImapConnectionPool
import `in`.devh.mail.core.network.provider.imap.ImapProvider
import `in`.devh.mail.security.SecurityUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.mail.AuthenticationFailedException
import jakarta.mail.MessagingException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class ImapTestState {
    object Idle : ImapTestState()
    object Testing : ImapTestState()
    /** Credentials verified against the server; account still NOT created. */
    object Verified : ImapTestState()
    object Syncing : ImapTestState()
    data class Error(val message: String) : ImapTestState()
}

@HiltViewModel
class ImapSetupViewModel @Inject constructor(
    private val authManager: AuthManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _username = MutableStateFlow("")
    val username = _username.asStateFlow()
    fun setUsername(v: String) {
        _username.value = v
        invalidateVerification()
    }

    private val _domain = MutableStateFlow(ImapAccountConfig.DEFAULT_DOMAIN)
    /** Domain appended when only a username is typed. */
    val domain = _domain.asStateFlow()
    fun setDomain(v: String) {
        _domain.value = v
        invalidateVerification()
    }

    private val _password = MutableStateFlow("")
    val password = _password.asStateFlow()
    fun setPassword(v: String) {
        _password.value = v
        invalidateVerification()
    }

    private val _testState = MutableStateFlow<ImapTestState>(ImapTestState.Idle)
    val testState: StateFlow<ImapTestState> = _testState.asStateFlow()

    private var pendingProfile: UserProfile? = null

    private fun invalidateVerification() {
        pendingProfile = null
        _testState.value = ImapTestState.Idle
    }

    /** Verifies the credentials against the server without creating an account. */
    fun testCredentials() {
        if (_testState.value is ImapTestState.Testing || _testState.value is ImapTestState.Syncing) return
        val typed = _username.value.trim()
        // "naveenxd" is shorthand for "naveenxd@<selected domain>".
        val username = (if (typed.isNotEmpty() && '@' !in typed) "$typed@${_domain.value}" else typed).lowercase()
        val password = _password.value
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(username).matches() || password.isEmpty()) {
            _testState.value = ImapTestState.Error("Enter your username and password")
            return
        }
        if (ImapAccountConfig.SUPPORTED_DOMAINS.none { username.endsWith("@$it") }) {
            _testState.value = ImapTestState.Error(
                "Devmail works with " + ImapAccountConfig.SUPPORTED_DOMAINS.joinToString(", ") { "@$it" } + " addresses"
            )
            return
        }
        pendingProfile = null
        viewModelScope.launch {
            _testState.value = ImapTestState.Testing

            val config = ImapAccountConfig.devh(username)

            val pool = ImapConnectionPool(config, { password }, poolSize = 1)
            try {
                pool.withStore { }
                val provider = ImapProvider(config, password, context, pool)
                // Verify outgoing credentials before saving the account.
                try {
                    provider.testSmtpConnection()
                } catch (e: jakarta.mail.AuthenticationFailedException) {
                    _testState.value = ImapTestState.Error("SMTP: wrong username or password")
                    return@launch
                } catch (e: jakarta.mail.MessagingException) {
                    _testState.value = ImapTestState.Error("SMTP connection failed: ${e.message?.take(80)}")
                    return@launch
                }
                pendingProfile = buildProfile(config, password)
                _testState.value = ImapTestState.Verified
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AuthenticationFailedException) {
                _testState.value = ImapTestState.Error("Wrong username or password")
            } catch (e: MessagingException) {
                if (e.message?.contains("timed out") == true) {
                    _testState.value = ImapTestState.Error("Connection to mail.devh.in timed out")
                } else {
                    _testState.value = ImapTestState.Error("Could not connect: ${e.message}")
                }
            } catch (e: Exception) {
                val errorMsg = e.message ?: e.javaClass.simpleName
                _testState.value = ImapTestState.Error("Connection failed: $errorMsg")
            } finally {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable + kotlinx.coroutines.Dispatchers.IO) {
                    pool.close()
                }
            }
        }
    }

    private fun buildProfile(config: ImapAccountConfig, password: String): UserProfile {
        val encryptedConfig = SecurityUtil.encryptString(config.toJson())
        val encryptedPassword = SecurityUtil.encryptString(password)

        return UserProfile(
            id = "imap_${config.username}",
            displayName = config.username.substringBefore("@"),
            email = config.username,
            photoUrl = null,
            accessToken = encryptedConfig,
            provider = "imap",
            refreshToken = encryptedPassword
        )
    }

    fun startInitialSync(onSuccess: () -> Unit) {
        val profile = pendingProfile ?: return
        if (_testState.value is ImapTestState.Verified) {
            _testState.value = ImapTestState.Syncing
            viewModelScope.launch {
                // The account is persisted only at this final confirmation —
                // backing out anywhere earlier leaves nothing behind.
                try {
                    authManager.addAccount(profile)
                    authManager.switchAccount(profile.id)
                    authManager.dismissReauth()
                    _password.value = ""
                    pendingProfile = null
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("ImapSetup", "Failed to save account", e)
                    _testState.value = ImapTestState.Error("Could not save account: ${e.message?.take(80)}")
                    return@launch
                }
                `in`.devh.mail.core.data.worker.DeepSyncService.start(context, profile.id, 7)
                // Same credentials give a devh token for Meet, so the user never types them twice.
                // Best effort and never retried automatically: failed attempts count towards the IP limit.
                val email = profile.email
                val pw = `in`.devh.mail.security.SecurityUtil.decryptString(profile.refreshToken)
                // Push registration follows the sign-in so it can carry the devh token. App scope:
                // it must finish after this screen closes.
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO).launch {
                    if (!pw.isNullOrEmpty()) runCatching {
                        `in`.devh.mail.feature.calls.DevhSession
                            .of(context, profile.id) { email to pw }
                            .signIn(email, pw)
                    }
                    authManager.registerPush(profile)
                }
                onSuccess()
            }
        }
    }

}
