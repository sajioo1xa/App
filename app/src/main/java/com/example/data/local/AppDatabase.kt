package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    WebsiteEntity::class,
    PhoneProfileEntity::class,
    ProxyEntity::class,
    ScanLogEntity::class,
  ],
  version = 4,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun websiteDao(): WebsiteDao
  abstract fun phoneProfileDao(): PhoneProfileDao
  abstract fun proxyDao(): ProxyDao
  abstract fun scanLogDao(): ScanLogDao

  companion object {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `proxies` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `label` TEXT NOT NULL,
              `mode` TEXT NOT NULL,
              `protocol` TEXT NOT NULL,
              `host` TEXT NOT NULL,
              `port` INTEGER NOT NULL,
              `username` TEXT NOT NULL,
              `password` TEXT NOT NULL,
              `stickyDuration` TEXT NOT NULL,
              `stickySessionId` TEXT NOT NULL,
              `isActive` INTEGER NOT NULL,
              `lastVerifiedIp` TEXT NOT NULL,
              `lastCountry` TEXT NOT NULL,
              `lastLatencyMs` INTEGER NOT NULL,
              `lastTestError` TEXT NOT NULL,
              `lastTestedAt` INTEGER,
              `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            "ALTER TABLE `scan_logs` ADD COLUMN `proxyLabel` TEXT NOT NULL DEFAULT 'Direct'"
          )
        }
      }

    private val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE `phone_profiles` ADD COLUMN `assignedProxyId` INTEGER DEFAULT NULL"
          )
        }
      }

    private val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE `proxies` ADD COLUMN `isUsed` INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE `proxies` ADD COLUMN `usedAt` INTEGER DEFAULT NULL")
          db.execSQL("ALTER TABLE `proxies` ADD COLUMN `usedByPhoneLabel` TEXT NOT NULL DEFAULT ''")
        }
      }

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "adpulse_inspector.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
