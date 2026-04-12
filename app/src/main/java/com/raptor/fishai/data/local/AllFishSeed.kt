package com.raptor.fishai.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase

internal object AllFishSeed {
    private const val SQL_ASSET_PATH = "allFish.sql"
    private val SCIENTIFIC_NAME_NULL_TAIL_WITH_FACTS =
        Regex(",\\s*NULL\\s*,\\s*NULL\\s*,\\s*NULL\\s*,\\s*NULL\\s*\\)$", RegexOption.IGNORE_CASE)
    private val SCIENTIFIC_NAME_NULL_TAIL_LEGACY =
        Regex(",\\s*NULL\\s*,\\s*NULL\\s*,\\s*NULL\\s*\\)$", RegexOption.IGNORE_CASE)

    fun seedIfEmpty(context: Context, db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `allFish` (
                `Fish Id` INTEGER NOT NULL,
                `Common Name` TEXT NOT NULL,
                `Scientific Name` TEXT NOT NULL,
                `a` REAL,
                `b` REAL,
                `facts` TEXT,
                PRIMARY KEY(`Fish Id`)
            )
            """.trimIndent()
        )

        val rowCount = db.query("SELECT COUNT(*) FROM allFish").use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        val needsBackfill = rowCount == 0L || hasSparseMetadata(db)
        if (!needsBackfill) return

        context.assets.open(SQL_ASSET_PATH).bufferedReader().use { reader ->
            val sql = reader.readText().replace("\uFEFF", "")
            db.beginTransaction()
            try {
                executeSqlScript(db, sql)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    private fun hasSparseMetadata(db: SupportSQLiteDatabase): Boolean {
        val sparseCount = db.query(
            """
            SELECT COUNT(*)
            FROM `allFish`
            WHERE `Fish Id` != 123
              AND (
                COALESCE(TRIM(`Scientific Name`), '') = ''
                OR `a` IS NULL
                OR `b` IS NULL
                OR COALESCE(TRIM(`facts`), '') = ''
              )
            """.trimIndent()
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
        return sparseCount > 0L
    }

    private fun normalizeScientificName(statement: String): String {
        if (!statement.startsWith("INSERT", ignoreCase = true)) return statement
        return when {
            SCIENTIFIC_NAME_NULL_TAIL_WITH_FACTS.containsMatchIn(statement) -> {
                statement.replace(SCIENTIFIC_NAME_NULL_TAIL_WITH_FACTS, ", '', NULL, NULL, NULL)")
            }
            SCIENTIFIC_NAME_NULL_TAIL_LEGACY.containsMatchIn(statement) -> {
                statement.replace(SCIENTIFIC_NAME_NULL_TAIL_LEGACY, ", '', NULL, NULL)")
            }
            else -> statement
        }
    }

    private fun executeSqlScript(db: SupportSQLiteDatabase, script: String) {
        val statement = StringBuilder()
        var inSingleQuotedText = false
        var i = 0

        while (i < script.length) {
            val ch = script[i]
            when {
                ch == '\'' -> {
                    statement.append(ch)
                    if (inSingleQuotedText) {
                        val isEscapedQuote = i + 1 < script.length && script[i + 1] == '\''
                        if (isEscapedQuote) {
                            statement.append(script[i + 1])
                            i += 1
                        } else {
                            inSingleQuotedText = false
                        }
                    } else {
                        inSingleQuotedText = true
                    }
                }

                ch == ';' && !inSingleQuotedText -> {
                    executeStatement(db, statement.toString())
                    statement.setLength(0)
                }

                else -> statement.append(ch)
            }
            i += 1
        }

        executeStatement(db, statement.toString())
    }

    private fun executeStatement(db: SupportSQLiteDatabase, rawStatement: String) {
        val statement = rawStatement.trim()
        if (statement.isBlank() || isTransactionControlStatement(statement)) return
        db.execSQL(normalizeScientificName(statement))
    }

    private fun isTransactionControlStatement(statement: String): Boolean {
        val normalized = statement.trim().uppercase()
        return normalized == "BEGIN TRANSACTION" || normalized == "COMMIT" || normalized == "END TRANSACTION"
    }
}




