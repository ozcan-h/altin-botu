package com.honeyday.app.di

import android.content.Context
import androidx.room.Room
import com.honeyday.app.data.db.HoneyDayDatabase
import com.honeyday.app.domain.ReminderScheduler
import com.honeyday.app.notifications.AlarmReminderScheduler
import com.honeyday.app.security.DatabaseKeyManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): HoneyDayDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(DatabaseKeyManager.getPassphrase(context))
        return Room.databaseBuilder(context, HoneyDayDatabase::class.java, HoneyDayDatabase.NAME)
            .openHelperFactory(factory)
            .addMigrations(*HoneyDayDatabase.MIGRATIONS)
            .addCallback(HoneyDayDatabase.SEED_CALLBACK)
            .build()
    }

    @Provides
    @Singleton
    @ApplicationScope
    fun provideAppScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds
    @Singleton
    abstract fun bindScheduler(impl: AlarmReminderScheduler): ReminderScheduler
}
