package dev.rahulghag.offlinesync.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), ReadingListDatabase::class.java)

    @Test
    fun `1 to 2 queues the changes version 1 left pending`() {
        helper.createDatabase(DB, 1).use { db ->
            db.execSQL(insertV1("created", updatedAt = 3, status = "PENDING"))
            db.execSQL(insertV1("deleted", updatedAt = 2, status = "PENDING", deletedAt = 2))
            db.execSQL(insertV1("synced", updatedAt = 1, status = "SYNCED"))
        }

        val db = helper.runMigrationsAndValidate(DB, 2, true)

        val rows = db.query("SELECT item_id, change FROM outbox ORDER BY seq").use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0) to cursor.getString(1)) }
        }
        db.close()

        assertEquals(
            listOf("deleted" to "CREATED", "created" to "CREATED", "deleted" to "DELETED"),
            rows,
        )
    }

    @Test
    fun `2 to 3 starts every row at server version 0 and adds an empty cursor table`() {
        helper.createDatabase(DB, 2).use { db -> db.execSQL(insertV1("a", updatedAt = 1, status = "SYNCED")) }

        val db = helper.runMigrationsAndValidate(DB, 3, true)

        val version = db.query("SELECT server_version FROM reading_items WHERE id = 'a'").use { cursor ->
            cursor.moveToFirst()
            cursor.getLong(0)
        }
        val cursors = db.query("SELECT COUNT(*) FROM sync_cursor").use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }
        db.close()

        assertEquals(0L, version)
        assertEquals(0, cursors)
    }

    // The reading_items columns are the same in versions 1 and 2.
    private fun insertV1(id: String, updatedAt: Long, status: String, deletedAt: Long? = null) =
        """
        INSERT INTO reading_items (id, url, title, note, is_read, updated_at, sync_status, deleted_at)
        VALUES ('$id', 'https://example.com/$id', '', '', 0, $updatedAt, '$status', ${deletedAt ?: "NULL"})
        """

    private companion object {
        const val DB = "migration-test.db"
    }
}
