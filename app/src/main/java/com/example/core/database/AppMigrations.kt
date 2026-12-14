package com.example.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Central registry of Room schema migrations.
 *
 * Rules for every future schema change:
 *  1. Bump [AppDatabase] `version` by exactly one.
 *  2. Add a `Migration(oldVersion, newVersion)` implementation below.
 *  3. Register it in [ALL] — the database builder applies this array, so a
 *     migration that is written but not registered is silently never run.
 *  4. Commit the exported schema JSON produced under
 *     `app/schemas/` by the Room KSP processor (exportSchema = true).
 *
 * The app deliberately never calls `fallbackToDestructiveMigration()`:
 * dropping the user's expense history on upgrade is not an acceptable
 * recovery path for a personal-finance app.
 */
object AppMigrations {

    /**
     * v1 → v2: adds `expenses.baseSnapshotJson`, the common ancestor used by the
     * three-way field merge in [com.example.core.sync.SyncEngine.mergeExpense].
     *
     * Nullable with no default backfill on purpose: existing rows simply have no
     * ancestor yet, and the merge falls back to whole-record conflict detection
     * until the row is edited once (which captures a snapshot).
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `expenses` ADD COLUMN `baseSnapshotJson` TEXT")
        }
    }

    /**
     * Every migration the app knows about, oldest first.
     *
     * The database builder applies exactly this array, so a migration that is
     * written but not registered here is silently never run.
     */
    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
