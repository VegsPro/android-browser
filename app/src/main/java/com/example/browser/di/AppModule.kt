package com.example.browser.di

import android.content.Context
import androidx.room.Room
import com.example.browser.data.local.BrowserDatabase
import com.example.browser.data.repository.BookmarkRepository
import com.example.browser.data.repository.HistoryRepository
import com.example.browser.data.repository.SettingsRepository
import com.example.browser.data.repository.TabRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BrowserDatabase {
        return Room.databaseBuilder(
            context,
            BrowserDatabase::class.java,
            "browser_db"
        ).fallbackToDestructiveMigration().build()
    }

    @Provides
    @Singleton
    fun provideHistoryRepository(db: BrowserDatabase): HistoryRepository =
        HistoryRepository(db.historyDao())

    @Provides
    @Singleton
    fun provideBookmarkRepository(db: BrowserDatabase): BookmarkRepository =
        BookmarkRepository(db.bookmarkDao())

    @Provides
    @Singleton
    fun provideTabRepository(db: BrowserDatabase): TabRepository =
        TabRepository(db.tabDao())

    @Provides
    @Singleton
    fun provideSettingsRepository(@ApplicationContext context: Context): SettingsRepository =
        SettingsRepository(context)
}
