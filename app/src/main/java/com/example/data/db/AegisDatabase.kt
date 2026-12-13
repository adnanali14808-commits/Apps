package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        HiddenAppEntity::class,
        SecretNoteEntity::class,
        VaultMediaEntity::class,
        MissedNotificationEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AegisDatabase : RoomDatabase() {
    abstract fun hiddenAppDao(): HiddenAppDao
    abstract fun secretNoteDao(): SecretNoteDao
    abstract fun vaultMediaDao(): VaultMediaDao
    abstract fun missedNotificationDao(): MissedNotificationDao

    companion object {
        @Volatile
        private var INSTANCE: AegisDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE hidden_apps ADD COLUMN hideInMode2 INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE hidden_apps ADD COLUMN hideInMode3 INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS missed_notifications (
                        id TEXT NOT NULL PRIMARY KEY,
                        packageName TEXT NOT NULL,
                        appName TEXT NOT NULL,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        modeTriggered INTEGER NOT NULL,
                        receivedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AegisDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AegisDatabase::class.java,
                    "aegis_vault_secure.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
