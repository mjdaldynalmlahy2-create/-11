package com.example.core.database

import androidx.room.migration.Migration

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
     * Every migration the app knows about, oldest first.
     *
     * Currently empty because the database is still at version 1. It exists as
     * the single registration point so the first real migration only needs one
     * line here instead of a change to the builder call site.
     */
    val ALL: Array<Migration> = emptyArray()
}
