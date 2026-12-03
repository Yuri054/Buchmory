package com.buchmory.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun fromEpochDay(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun toEpochDay(date: LocalDate?): Long? = date?.toEpochDay()

    @TypeConverter
    fun fromTags(value: String): List<String> = if (value.isEmpty()) emptyList() else value.split('\n')

    @TypeConverter
    fun toTags(tags: List<String>): String = tags.joinToString("\n")
}

@Database(
    entities = [Book::class, ReadingSession::class, Memo::class, SavedWord::class],
    version = 7,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class BuchmoryDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun sessionDao(): SessionDao
    abstract fun memoDao(): MemoDao
    abstract fun wordDao(): WordDao

    companion object {
        /** Version 2 adds ISBN and description, filled in by online search. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN isbn TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE books ADD COLUMN description TEXT NOT NULL DEFAULT ''")
            }
        }

        /** Version 3 adds a target finish date. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN targetDate INTEGER")
            }
        }

        /** Version 4 adds the book format and progress unit. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN format TEXT NOT NULL DEFAULT 'PAPERBACK'")
                db.execSQL("ALTER TABLE books ADD COLUMN progressUnit TEXT NOT NULL DEFAULT 'PAGE'")
            }
        }

        /** Version 5 adds tags. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
            }
        }

        /** Version 6 adds words saved while reading. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `words` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER,
                        `word` TEXT NOT NULL,
                        `pronunciation` TEXT NOT NULL,
                        `partOfSpeech` TEXT NOT NULL,
                        `definition` TEXT NOT NULL,
                        `origin` TEXT NOT NULL,
                        `example` TEXT NOT NULL,
                        `page` INTEGER,
                        `sentAt` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_words_bookId` ON `words` (`bookId`)")
            }
        }

        /** Version 7 lets a memo have a photo of the page. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE memos ADD COLUMN photoPath TEXT")
            }
        }

        @Volatile
        private var instance: BuchmoryDatabase? = null

        fun get(context: Context): BuchmoryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BuchmoryDatabase::class.java,
                    "buchmory.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build()
                    .also { instance = it }
            }
    }
}
