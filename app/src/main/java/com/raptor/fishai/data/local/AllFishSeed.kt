package com.raptor.fishai.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase

internal object AllFishSeed {
    private const val SQL_ASSET_PATH = "allFish.sql"
    private val SCIENTIFIC_NAME_NULL_TAIL =
        Regex(",\\s*NULL\\s*,\\s*NULL\\s*,\\s*NULL\\s*\\)$", RegexOption.IGNORE_CASE)

    fun seedIfEmpty(context: Context, db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `allFish` (
                `Fish Id` INTEGER NOT NULL,
                `Common Name` TEXT NOT NULL,
                `Scientific Name` TEXT NOT NULL,
                `a` TEXT,
                `b` TEXT,
                PRIMARY KEY(`Fish Id`)
            )
            """.trimIndent()
        )

        val rowCount = db.query("SELECT COUNT(*) FROM allFish").use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        if (rowCount > 0L) return

        context.assets.open(SQL_ASSET_PATH).bufferedReader().use { reader ->
            val sql = reader.readText().replace("\uFEFF", "")
            db.beginTransaction()
            try {
                sql.split(';')
                    .asSequence()
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .map { statement -> normalizeScientificName(statement) }
                    .forEach { statement -> db.execSQL("$statement;") }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    private fun normalizeScientificName(statement: String): String {
        if (!statement.startsWith("INSERT", ignoreCase = true)) return statement
        return statement.replace(SCIENTIFIC_NAME_NULL_TAIL, ", '', NULL, NULL)")
    }
}




