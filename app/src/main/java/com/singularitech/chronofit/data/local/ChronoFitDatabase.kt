package com.singularitech.chronofit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AppPolicyEntity::class,
        UnlockAuthorizationEntity::class,
        ExerciseSessionEntity::class,
        ScreenTimeCreditsEntity::class,
        CreditTransactionEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(ChronoFitTypeConverters::class)
abstract class ChronoFitDatabase : RoomDatabase() {
    abstract fun dao(): ChronoFitDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_policies ADD COLUMN earnScreenTimeEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_policies ADD COLUMN pushUpLockEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "UPDATE app_policies SET earnScreenTimeEnabled = 1 " +
                        "WHERE policyType = 'EARN_SCREEN_TIME' AND isEnabled = 1"
                )
                db.execSQL(
                    "UPDATE app_policies SET pushUpLockEnabled = 1 " +
                        "WHERE policyType = 'PUSHUP_TO_UNLOCK' AND isEnabled = 1"
                )
            }
        }

        fun create(context: Context): ChronoFitDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                ChronoFitDatabase::class.java,
                "chronofit.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
