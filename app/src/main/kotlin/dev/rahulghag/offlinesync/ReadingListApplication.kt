package dev.rahulghag.offlinesync

import android.app.Application
import androidx.work.Configuration
import dev.rahulghag.offlinesync.core.database.ReadingListDatabase
import dev.rahulghag.offlinesync.core.model.ReadingListRepository
import dev.rahulghag.offlinesync.core.network.KtorReadingListApi
import dev.rahulghag.offlinesync.core.network.fake.FakeReadingListServer
import dev.rahulghag.offlinesync.core.network.fake.NetworkProfile
import dev.rahulghag.offlinesync.core.network.readingListHttpClient
import dev.rahulghag.offlinesync.core.sync.OfflineFirstReadingListRepository
import dev.rahulghag.offlinesync.core.sync.SyncEngine
import dev.rahulghag.offlinesync.core.sync.SyncWorkerFactory

class ReadingListApplication :
    Application(),
    Configuration.Provider {
    // Hand-wired: one database, one repository and one worker don't justify a DI framework yet.
    private val database by lazy { ReadingListDatabase.create(this) }

    val repository: ReadingListRepository by lazy { OfflineFirstReadingListRepository(database.readingItemDao()) }

    // The only backend there is, in every build type: the release APK is a demo, and the network toggle is the demo.
    val fakeServer: FakeReadingListServer by lazy { FakeReadingListServer(NetworkProfile.HEALTHY.conditions) }

    private val syncEngine by lazy {
        SyncEngine(
            api = KtorReadingListApi(readingListHttpClient(fakeServer.engine, FakeReadingListServer.BASE_URL)),
            outbox = database.outboxDao(),
            sync = database.syncDao(),
        )
    }

    // WorkManager's default initializer is removed in the manifest, so it asks for this on first use.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(SyncWorkerFactory { syncEngine }).build()
}
