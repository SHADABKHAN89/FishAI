package com.raptor.fishai.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [AllFishEntity::class, PreviousCatchEntity::class, RecommendationEntity::class],
    version = 9,
    exportSchema = false
)
abstract class FishAiDatabase : RoomDatabase() {

    abstract fun allFishDao(): AllFishDao
    abstract fun previousCatchDao(): PreviousCatchDao
    abstract fun recommendationDao(): RecommendationDao

    companion object {
        private const val DB_NAME = "fish_ai.db"
        private const val TAG = "FishAiDatabase"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `previousCatch` (
                        `Catch Id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `Fish Id` INTEGER NOT NULL,
                        `Time & Date Created` INTEGER NOT NULL,
                        `Time & Date Modified` INTEGER NOT NULL,
                        `Folder Location` TEXT,
                        `Classification Image Location` TEXT,
                        `Freshness Image Location` TEXT,
                        `Latitude` REAL,
                        `Longitude` REAL,
                        `Freshness Score` REAL,
                        `AI Confidence` REAL,
                        `Length` REAL,
                        FOREIGN KEY(`Fish Id`) REFERENCES `allFish`(`Fish Id`) ON UPDATE NO ACTION ON DELETE NO ACTION
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_previousCatch_Fish Id` ON `previousCatch` (`Fish Id`)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `previousCatch` ADD COLUMN `Weight` REAL")
                db.execSQL("ALTER TABLE `previousCatch` ADD COLUMN `Note` TEXT")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys=OFF")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `allFish_new` (
                        `Fish Id` INTEGER NOT NULL,
                        `Common Name` TEXT NOT NULL,
                        `Scientific Name` TEXT NOT NULL,
                        `a` TEXT,
                        `b` TEXT,
                        PRIMARY KEY(`Fish Id`)
                    )
                    """.trimIndent()
                )

                if (tableExists(db, "allFish")) {
                    val columns = getColumnNames(db, "allFish")
                    if (columns.isNotEmpty()) {
                        val fishIdExpr = if ("Fish Id" in columns) "`Fish Id`" else "rowid"
                        val commonNameExpr = if ("Common Name" in columns) "COALESCE(`Common Name`, '')" else "''"
                        val scientificNameExpr = if ("Scientific Name" in columns) "COALESCE(`Scientific Name`, '')" else "''"
                        val aExpr = if ("a" in columns) "`a`" else "NULL"
                        val bExpr = if ("b" in columns) "`b`" else "NULL"

                        db.execSQL(
                            """
                            INSERT OR REPLACE INTO `allFish_new` (`Fish Id`, `Common Name`, `Scientific Name`, `a`, `b`)
                            SELECT $fishIdExpr, $commonNameExpr, $scientificNameExpr, $aExpr, $bExpr
                            FROM `allFish`
                            """.trimIndent()
                        )
                    }
                    db.execSQL("DROP TABLE `allFish`")
                }

                db.execSQL("ALTER TABLE `allFish_new` RENAME TO `allFish`")
                db.execSQL("PRAGMA foreign_keys=ON")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `previousCatch` ADD COLUMN `Location Name` TEXT")
                db.execSQL(
                    "UPDATE `previousCatch` SET `Location Name` = `Folder Location` WHERE `Location Name` IS NULL"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys=OFF")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `allFish_new` (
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

                if (tableExists(db, "allFish")) {
                    val columns = getColumnNames(db, "allFish")
                    val fishIdExpr = if ("Fish Id" in columns) "`Fish Id`" else "rowid"
                    val commonNameExpr = if ("Common Name" in columns) "COALESCE(`Common Name`, '')" else "''"
                    val scientificNameExpr = if ("Scientific Name" in columns) "COALESCE(`Scientific Name`, '')" else "''"
                    val aExpr = if ("a" in columns) "CAST(`a` AS REAL)" else "NULL"
                    val bExpr = if ("b" in columns) "CAST(`b` AS REAL)" else "NULL"
                    val factsExpr = if ("facts" in columns) "`facts`" else "NULL"

                    db.execSQL(
                        """
                        INSERT OR REPLACE INTO `allFish_new` (`Fish Id`, `Common Name`, `Scientific Name`, `a`, `b`, `facts`)
                        SELECT $fishIdExpr, $commonNameExpr, $scientificNameExpr, $aExpr, $bExpr, $factsExpr
                        FROM `allFish`
                        """.trimIndent()
                    )

                    db.execSQL("DROP TABLE `allFish`")
                }

                db.execSQL("ALTER TABLE `allFish_new` RENAME TO `allFish`")
                db.execSQL("PRAGMA foreign_keys=ON")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys=OFF")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `allFish_new` (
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

                if (tableExists(db, "allFish")) {
                    val columns = getColumnNames(db, "allFish")
                    val fishIdExpr = if ("Fish Id" in columns) "`Fish Id`" else "rowid"
                    val commonNameExpr = if ("Common Name" in columns) "COALESCE(`Common Name`, '')" else "''"
                    val scientificNameExpr = if ("Scientific Name" in columns) "COALESCE(`Scientific Name`, '')" else "''"
                    val aExpr = if ("a" in columns) "CAST(`a` AS REAL)" else "NULL"
                    val bExpr = if ("b" in columns) "CAST(`b` AS REAL)" else "NULL"
                    val factsExpr = if ("facts" in columns) "`facts`" else "NULL"

                    db.execSQL(
                        """
                        INSERT OR REPLACE INTO `allFish_new` (`Fish Id`, `Common Name`, `Scientific Name`, `a`, `b`, `facts`)
                        SELECT $fishIdExpr, $commonNameExpr, $scientificNameExpr, $aExpr, $bExpr, $factsExpr
                        FROM `allFish`
                        """.trimIndent()
                    )

                    db.execSQL("DROP TABLE `allFish`")
                }

                db.execSQL("ALTER TABLE `allFish_new` RENAME TO `allFish`")
                db.execSQL("PRAGMA foreign_keys=ON")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys=OFF")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `allFish_new` (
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

                if (tableExists(db, "allFish")) {
                    val columns = getColumnNames(db, "allFish")
                    val fishIdExpr = if ("Fish Id" in columns) "`Fish Id`" else "rowid"
                    val commonNameExpr = if ("Common Name" in columns) "COALESCE(`Common Name`, '')" else "''"
                    val scientificNameExpr = if ("Scientific Name" in columns) "COALESCE(`Scientific Name`, '')" else "''"
                    val aExpr = if ("a" in columns) "CAST(`a` AS REAL)" else "NULL"
                    val bExpr = if ("b" in columns) "CAST(`b` AS REAL)" else "NULL"
                    val factsExpr = if ("facts" in columns) "`facts`" else "NULL"

                    db.execSQL(
                        """
                        INSERT OR REPLACE INTO `allFish_new` (`Fish Id`, `Common Name`, `Scientific Name`, `a`, `b`, `facts`)
                        SELECT $fishIdExpr, $commonNameExpr, $scientificNameExpr, $aExpr, $bExpr, $factsExpr
                        FROM `allFish`
                        """.trimIndent()
                    )

                    db.execSQL("DROP TABLE `allFish`")
                }

                db.execSQL("ALTER TABLE `allFish_new` RENAME TO `allFish`")
                db.execSQL("PRAGMA foreign_keys=ON")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recommendation` (
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `score` REAL NOT NULL,
                        `sourceCatchCount` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `generatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`type`)
                    )
                    """.trimIndent()
                )
            }
        }

        private fun tableExists(db: SupportSQLiteDatabase, tableName: String): Boolean {
            return db.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
                arrayOf(tableName)
            ).use { cursor -> cursor.moveToFirst() }
        }

        private fun getColumnNames(db: SupportSQLiteDatabase, tableName: String): Set<String> {
            return db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                if (nameIndex == -1) return@use emptySet()

                val columnNames = mutableSetOf<String>()
                while (cursor.moveToNext()) {
                    columnNames.add(cursor.getString(nameIndex))
                }
                columnNames
            }
        }

        @Volatile
        private var instance: FishAiDatabase? = null

        fun getInstance(context: Context): FishAiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FishAiDatabase::class.java,
                    DB_NAME
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        try {
                            AllFishSeed.seedIfEmpty(context.applicationContext, db)
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to prepopulate allFish onCreate", e)
                        }
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        try {
                            AllFishSeed.seedIfEmpty(context.applicationContext, db)
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to prepopulate allFish onOpen", e)
                        }
                    }
                }).build().also { instance = it }
            }
        }
    }
}

