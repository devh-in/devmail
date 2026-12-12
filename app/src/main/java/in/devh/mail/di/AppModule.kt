package `in`.devh.mail.di

import `in`.devh.mail.core.model.Brand

import android.content.Context
import `in`.devh.mail.ScheduledEmailEvent
import `in`.devh.mail.SentEmailEvent
import `in`.devh.mail.core.data.auth.AccountManager
import `in`.devh.mail.core.data.auth.AuthManager
import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.core.network.provider.EmailProvider
import `in`.devh.mail.core.network.provider.ProviderCache
import `in`.devh.mail.core.network.provider.imap.ImapAccountConfig
import `in`.devh.mail.core.network.provider.imap.ImapProvider
import `in`.devh.mail.core.data.repository.EmailRepository
import `in`.devh.mail.core.data.settings.SettingsDataStore
import `in`.devh.mail.security.SecurityUtil
import dagger.Module
import kotlin.jvm.JvmSuppressWildcards
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableSharedFlow
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun provideAccountManager(@ApplicationContext context: Context): AccountManager =
        AccountManager(context)

    @Provides @Singleton
    fun provideAuthManager(
        @ApplicationContext context: Context,
        accountManager: AccountManager,
        pushNotificationManager: `in`.devh.mail.core.data.push.PushNotificationManager,
        database: `in`.devh.mail.core.database.local.AppDatabase
    ): AuthManager = AuthManager(context, accountManager, pushNotificationManager, database)

    @Provides @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): SettingsDataStore =
        SettingsDataStore(context)

    @Provides @Singleton
    fun provideThemeStore(
        @ApplicationContext context: Context,
        settings: SettingsDataStore,
        accountManager: AccountManager,
    ): `in`.devh.mail.core.data.settings.ThemeStore = `in`.devh.mail.core.data.settings.ThemeStore(context, settings, accountManager)

    @Provides @Singleton
    fun provideProfileThemeSync(
        @ApplicationContext context: Context,
        accountManager: AccountManager,
        themeStore: `in`.devh.mail.core.data.settings.ThemeStore,
        settings: SettingsDataStore,
    ): `in`.devh.mail.theme.ProfileThemeSync = `in`.devh.mail.theme.ProfileThemeSync(context, accountManager, themeStore, settings)

    @Provides @Singleton
    fun provideSentEmailEvents(): MutableSharedFlow<SentEmailEvent> =
        MutableSharedFlow(replay = 1, extraBufferCapacity = 1, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)

    @Provides @Singleton
    fun provideScheduledEmailEvents(): MutableSharedFlow<ScheduledEmailEvent> =
        MutableSharedFlow(replay = 0)

    @Provides @Singleton
    fun provideProviderFactory(
        @ApplicationContext context: Context,
        authManager: AuthManager
    ): (UserProfile) -> EmailProvider {
        return { profile ->
            ProviderCache.getOrCreate(profile.id) {
                createImapProvider(profile, context, authManager)
            }
        }
    }

    private fun createImapProvider(profile: UserProfile, context: Context, authManager: AuthManager): ImapProvider = try {
        require(profile.provider == "imap") { "Sign in again with your Devh Mail password" }
        val configJson = SecurityUtil.decryptString(profile.accessToken)
            ?: throw IllegalStateException("Cannot decrypt IMAP config")
        val stored = ImapAccountConfig.fromJson(configJson)
        require(stored.imapHost == "mail.${Brand.DOMAIN}" && stored.smtpHost == "mail.${Brand.DOMAIN}") {
            "Sign in again to connect to mail.${Brand.DOMAIN}"
        }
        val config = ImapAccountConfig.devh(profile.email)
        val password = SecurityUtil.decryptString(profile.refreshToken)
            ?: throw IllegalStateException("Cannot decrypt IMAP password")
        android.util.Log.i("AppModule", "IMAP provider for ${profile.id}: smtpHost='${config.smtpHost}' smtpPort=${config.smtpPort} ssl=${config.smtpSsl} startTls=${config.smtpStartTls}")
        ImapProvider(config, password, context)
    } catch (e: Exception) {
        android.util.Log.e("AppModule", "Failed to create IMAP provider for ${profile.id}", e)
        authManager.notifyReauthRequired(profile.email, "imap")
        throw e
    }

    @Provides @Singleton
    fun provideEmailRepository(
        providerFactory: (@JvmSuppressWildcards (UserProfile) -> EmailProvider),
        database: `in`.devh.mail.core.database.local.AppDatabase,
        @ApplicationContext context: Context,
        accountManager: AccountManager,
        pendingActionDao: `in`.devh.mail.core.database.local.PendingActionDao,
        pendingSendDao: `in`.devh.mail.core.database.local.PendingSendDao
    ): EmailRepository = EmailRepository(providerFactory, database, context, accountManager, pendingActionDao, pendingSendDao)
}
