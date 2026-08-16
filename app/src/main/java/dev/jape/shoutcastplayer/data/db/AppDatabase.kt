package dev.jape.shoutcastplayer.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [FavoriteStation::class, BlacklistedStation::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoritesDao(): FavoritesDao
    abstract fun blacklistDao(): BlacklistDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE favorites ADD COLUMN urlRaw TEXT")
                db.execSQL("ALTER TABLE favorites ADD COLUMN codec TEXT")
                db.execSQL("ALTER TABLE favorites ADD COLUMN language TEXT")
                db.execSQL("ALTER TABLE favorites ADD COLUMN state TEXT")
                db.execSQL("ALTER TABLE favorites ADD COLUMN lastCheckedOk INTEGER")
            }
        }
    }
}
