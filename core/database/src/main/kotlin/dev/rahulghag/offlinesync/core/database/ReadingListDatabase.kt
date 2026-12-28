package dev.rahulghag.offlinesync.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ReadingItemEntity::class], version = 1)
abstract class ReadingListDatabase : RoomDatabase() {
    abstract fun readingItemDao(): ReadingItemDao

    companion object {
        private const val FILE_NAME = "reading-list.db"

        fun create(context: Context): ReadingListDatabase =
            Room.databaseBuilder(context.applicationContext, ReadingListDatabase::class.java, FILE_NAME).build()
    }
}
