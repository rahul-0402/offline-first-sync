package dev.rahulghag.offlinesync

import android.app.Application
import dev.rahulghag.offlinesync.core.database.ReadingListDatabase
import dev.rahulghag.offlinesync.core.model.ReadingListRepository
import dev.rahulghag.offlinesync.core.sync.OfflineFirstReadingListRepository

class ReadingListApplication : Application() {
    // Hand-wired: one database and one repository don't justify a DI framework yet.
    val repository: ReadingListRepository by lazy {
        OfflineFirstReadingListRepository(ReadingListDatabase.create(this).readingItemDao())
    }
}
