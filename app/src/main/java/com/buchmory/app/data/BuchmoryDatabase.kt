package com.buchmory.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun fromEpochDay(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun toEpochDay(date: LocalDate?): Long? = date?.toEpochDay()
}

@Database(
    entities = [Book::class, ReadingSession::class, Memo::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class BuchmoryDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun sessionDao(): SessionDao
    abstract fun memoDao(): MemoDao

    companion object {
        @Volatile
        private var instance: BuchmoryDatabase? = null

        fun get(context: Context): BuchmoryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BuchmoryDatabase::class.java,
                    "buchmory.db",
                ).build().also { instance = it }
            }
    }
}
