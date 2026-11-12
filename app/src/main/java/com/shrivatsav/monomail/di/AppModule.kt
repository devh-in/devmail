package com.shrivatsav.monomail.di

import android.content.Context
import com.shrivatsav.monomail.ScheduledEmailEvent
import com.shrivatsav.monomail.SentEmailEvent
import com.shrivatsav.monomail.core.data.auth.AccountManager
import com.shrivatsav.monomail.core.data.auth.AuthManager
import com.shrivatsav.monomail.core.data.auth.UserProfile
import com.shrivatsav.monomail.core.network.provider.EmailProvider
import com.shrivatsav.monomail.core.network.provider.ProviderCache
import com.shrivatsav.monomail.core.network.provider.imap.ImapAccountConfig
import com.shrivatsav.monomail.core.network.provider.imap.ImapProvider
import com.shrivatsav.monomail.core.data.repository.EmailRepository
import com.shrivatsav.monomail.core.data.settings.SettingsDataStore
import com.shrivatsav.monomail.security.SecurityUtil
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
        pushNotificationManager: com.shrivatsav.monomail.core.data.push.PushNotificationManager,
        database: com.shrivatsav.monomail.core.database.local.AppDatabase
    ): AuthManager = AuthManager(context, accountManager, pushNotificationManager, database)

    @Provides @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): SettingsDataStore =
        SettingsDataStore(context)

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
        require(stored.imapHost == "mail.devh.in" && stored.smtpHost == "mail.devh.in") {
            "Sign in again to connect to mail.devh.in"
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
        database: com.shrivatsav.monomail.core.database.local.AppDatabase,
        @ApplicationContext context: Context,
        accountManager: AccountManager,
        pendingActionDao: com.shrivatsav.monomail.core.database.local.PendingActionDao,
        pendingSendDao: com.shrivatsav.monomail.core.database.local.PendingSendDao
    ): EmailRepository = EmailRepository(providerFactory, database, context, accountManager, pendingActionDao, pendingSendDao)
}
