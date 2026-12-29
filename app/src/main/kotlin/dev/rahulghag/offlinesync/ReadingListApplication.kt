package dev.rahulghag.offlinesync

import android.app.Application
import dev.rahulghag.offlinesync.core.database.ReadingListDatabase
import dev.rahulghag.offlinesync.core.model.ReadingListRepository
import dev.rahulghag.offlinesync.core.network.fake.FakeReadingListServer
import dev.rahulghag.offlinesync.core.network.fake.NetworkProfile
import dev.rahulghag.offlinesync.core.sync.OfflineFirstReadingListRepository

class ReadingListApplication : Application() {
    // Hand-wired: one database and one repository don't justify a DI framework yet.
    val repository: ReadingListRepository by lazy {
        OfflineFirstReadingListRepository(ReadingListDatabase.create(this).readingItemDao())
    }

    // The only backend there is, in every build type: the release APK is a demo, and the network toggle is the demo.
    val fakeServer: FakeReadingListServer by lazy { FakeReadingListServer(NetworkProfile.HEALTHY.conditions) }
}
