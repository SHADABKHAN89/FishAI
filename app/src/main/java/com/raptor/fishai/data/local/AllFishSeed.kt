package com.raptor.fishai.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase

internal object AllFishSeed {
    private const val SQL_ASSET_PATH = "allFish.sql"

    fun seedIfEmpty(context: Context, db: SupportSQLiteDatabase) {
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
                    .forEach { statement -> db.execSQL("$statement;") }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }
}




