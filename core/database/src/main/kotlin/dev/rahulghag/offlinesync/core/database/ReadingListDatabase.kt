package dev.rahulghag.offlinesync.core.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ReadingItemEntity::class, OutboxEntry::class, SyncCursor::class],
    version = 3,
    autoMigrations = [
        AutoMigration(from = 1, to = 2, spec = BackfillOutbox::class),
        // Existing rows start at server_version 0, which is right: nothing has ever been pushed.
        AutoMigration(from = 2, to = 3),
    ],
)
abstract class ReadingListDatabase : RoomDatabase() {
    abstract fun readingItemDao(): ReadingItemDao

    abstract fun outboxDao(): OutboxDao

    abstract fun syncDao(): SyncDao

    companion object {
        private const val FILE_NAME = "reading-list.db"

        fun create(context: Context): ReadingListDatabase =
            Room.databaseBuilder(context.applicationContext, ReadingListDatabase::class.java, FILE_NAME).build()
    }
}

/**
 * Version 1 had no outbox, so its pending rows have nothing queued and would never be pushed. Nothing could push in
 * version 1 either, so every pending row is a local create the server has never seen, and a pending tombstone is a
 * create followed by a delete.
 */
internal class BackfillOutbox : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            INSERT INTO outbox (item_id, change, queued_at)
            SELECT id, 'CREATED', updated_at FROM reading_items WHERE sync_status = 'PENDING' ORDER BY updated_at, id
            """,
        )
        db.execSQL(
            """
            INSERT INTO outbox (item_id, change, queued_at)
            SELECT id, 'DELETED', deleted_at FROM reading_items
            WHERE sync_status = 'PENDING' AND deleted_at IS NOT NULL ORDER BY deleted_at, id
            """,
        )
    }
}
