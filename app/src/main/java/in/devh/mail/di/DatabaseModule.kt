package `in`.devh.mail.di

import android.content.Context
import `in`.devh.mail.core.database.local.AppDatabase
import `in`.devh.mail.core.database.local.EmailDao
import `in`.devh.mail.core.database.local.PendingActionDao
import `in`.devh.mail.core.database.local.ScheduledMessageDao
import `in`.devh.mail.core.database.local.PendingSendDao
import `in`.devh.mail.core.database.local.ThreadDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        AppDatabase.getDatabase(context)

    @Provides fun provideThreadDao(db: AppDatabase): ThreadDao = db.threadDao()
    @Provides fun provideEmailDao(db: AppDatabase): EmailDao = db.emailDao()
    @Provides fun provideScheduledMessageDao(db: AppDatabase): ScheduledMessageDao = db.scheduledMessageDao()
    @Provides fun providePendingActionDao(db: AppDatabase): PendingActionDao = db.pendingActionDao()
    @Provides fun providePendingSendDao(db: AppDatabase): PendingSendDao = db.pendingSendDao()
}
