package dev.jape.shoutcastplayer.di

import android.content.Context
import androidx.room.Room
import dev.jape.shoutcastplayer.data.db.AppDatabase
import dev.jape.shoutcastplayer.data.db.BlacklistDao
import dev.jape.shoutcastplayer.data.db.FavoritesDao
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
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "shoutcast_player.db"
        ).fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideFavoritesDao(database: AppDatabase): FavoritesDao {
        return database.favoritesDao()
    }

    @Provides
    @Singleton
    fun provideBlacklistDao(database: AppDatabase): BlacklistDao {
        return database.blacklistDao()
    }
}
