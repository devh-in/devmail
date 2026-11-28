package `in`.devh.mail.di

import `in`.devh.mail.core.data.push.PushNotificationManager
import `in`.devh.mail.push.PushNotificationManagerImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PushModule {
    @Provides
    @Singleton
    fun providePushNotificationManager(
        impl: PushNotificationManagerImpl
    ): PushNotificationManager = impl
}
