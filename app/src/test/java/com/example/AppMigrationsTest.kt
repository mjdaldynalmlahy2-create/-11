package com.example

import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.database.AppMigrations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppMigrationsTest {

    @Test
    fun `v1 to v2 migration preserves existing expense rows and adds nullable snapshot column`() {
        val sqlite = SQLiteDatabase.create(null)
        try {
            // Minimal legacy v1 expenses table with a real row to protect.
            sqlite.execSQL(
                "CREATE TABLE `expenses` (" +
                    "`id` TEXT NOT NULL, `itemName` TEXT NOT NULL, PRIMARY KEY(`id`))"
            )
            sqlite.execSQL(
                "INSERT INTO `expenses` (`id`, `itemName`) VALUES (?, ?)",
                arrayOf<Any>("expense-keep-1", "مشتريات المنزل")
            )

            // AppMigrations only calls execSQL. This adapter forwards that exact call
            // to Robolectric's SQLite engine so the production Migration is exercised.
            val supportDb = Proxy.newProxyInstance(
                SupportSQLiteDatabase::class.java.classLoader,
                arrayOf(SupportSQLiteDatabase::class.java)
            ) { proxy, method, args ->
                when (method.name) {
                    "execSQL" -> {
                        sqlite.execSQL(args!![0] as String)
                        null
                    }
                    "toString" -> "MigrationTestSupportSQLiteDatabase"
                    "hashCode" -> System.identityHashCode(proxy)
                    "equals" -> proxy === args?.get(0)
                    else -> throw UnsupportedOperationException(
                        "Unexpected SupportSQLiteDatabase call: ${method.name}"
                    )
                }
            } as SupportSQLiteDatabase

            AppMigrations.MIGRATION_1_2.migrate(supportDb)

            val column = sqlite.rawQuery("PRAGMA table_info(`expenses`)", null).use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                val typeIndex = cursor.getColumnIndexOrThrow("type")
                val notNullIndex = cursor.getColumnIndexOrThrow("notnull")
                var found: Triple<String, Int, Int>? = null
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIndex) == "baseSnapshotJson") {
                        found = Triple(
                            cursor.getString(typeIndex),
                            cursor.getInt(notNullIndex),
                            cursor.getInt(cursor.getColumnIndexOrThrow("pk"))
                        )
                    }
                }
                found
            }

            assertTrue("Migration must add baseSnapshotJson", column != null)
            assertEquals("TEXT", column!!.first)
            assertEquals("Column must remain nullable for existing records", 0, column.second)

            sqlite.rawQuery(
                "SELECT `id`, `itemName`, `baseSnapshotJson` FROM `expenses` WHERE `id` = ?",
                arrayOf("expense-keep-1")
            ).use { cursor ->
                assertTrue("Existing expense row must remain", cursor.moveToFirst())
                assertEquals("expense-keep-1", cursor.getString(0))
                assertEquals("مشتريات المنزل", cursor.getString(1))
                assertTrue("Existing rows must start with a null base snapshot", cursor.isNull(2))
                assertFalse("The migration must not delete existing data", cursor.isAfterLast)
            }
        } finally {
            sqlite.close()
        }
    }
}
