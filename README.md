# offline-first-sync

An Android app that works fully offline and syncs when the network comes back — without losing anyone's edits.

Room is the source of truth, WorkManager drives sync, and conflicts are resolved deterministically. The domain is a simple shared reading list; the interesting part is the data layer.

Work in progress — see [ROADMAP.md](ROADMAP.md).

## Modules

`:app` wires two feature modules (`:feature:list`, `:feature:detail`) over four core modules (`:core:model`,
`:core:database`, `:core:network`, `:core:sync`). Features never see the database or the network; why is in
[ADR 0001](docs/adr/0001-module-boundaries.md).

## Data

Each item row carries `sync_status`, `updated_at` and a `deleted_at` tombstone, so local edits and deletes survive
until the server has seen them. Why the bookkeeping lives on the row: [ADR 0002](docs/adr/0002-tombstones-and-sync-status.md).
The Room schema is exported to `core/database/schemas/` and checked in, and migrations are tested against it.

Every local write also queues an entry in an `outbox` table, in the same transaction: which item, and what changed
(created, read flag, deleted). Sync reads the outbox one item at a time, so several edits between syncs go out as one
request. Why kinds rather than payloads, and how an
edit made during a push survives it: [ADR 0005](docs/adr/0005-outbox.md).

## Sync

`SyncWorker` runs `SyncEngine`: push every queued change, then pull changes since the stored cursor, a page at a
time. Each server answer is applied in one Room transaction, so a run can die anywhere and the next one carries on.
Network failures and 5xx back off exponentially from 30 seconds. Why it's built this way:
[ADR 0006](docs/adr/0006-sync-worker.md).

A push based on a stale version gets a 409 and is merged per field: a field this device changed keeps the local
value, every other field takes the server's, and a delete from either side beats an edit. Device clocks play no
part; the later arrival at the server wins. Trade-offs: [ADR 0007](docs/adr/0007-last-writer-wins-per-field.md).

A sync starts after every local write, when the app comes to the foreground, when the network comes back while it's
there, and on pull-to-refresh. Writes join whatever request is already queued; the other three mean someone is
waiting, so they skip any backoff still pending. Why the split: [ADR 0008](docs/adr/0008-sync-triggers.md).

## Screens

The list and detail screens are MVI: one `StateFlow` of state built from Room, one `onIntent` entry point. Adding,
marking read and deleting write to Room and come back through the same flow; nothing on screen waits for the
network. Details in [ADR 0003](docs/adr/0003-mvi-screens-over-room.md).

## Network

`:core:network` is a Ktor client plus an in-process fake server behind Ktor's `MockEngine`; there is no real
backend. Records carry a server-assigned version, writes say which version they were based on, and a stale write
gets a `409` with the server's copy instead of overwriting it. The fake can be slow, offline, return 503s, or apply
a write and lose the response. The chip in the bottom corner of the app switches it between Healthy, Flaky and
Offline; it ships in release builds too, because the release APK is a demo and the network toggle is the point of
it. Protocol and reasoning: [ADR 0004](docs/adr/0004-fake-backend-on-ktor-mock-engine.md).

## Building

```bash
./gradlew build -PwarningsAsErrors=true   # compile, lint, unit tests
./gradlew buildHealth                     # unused / undeclared dependencies
./gradlew :app:installDebug
```

Needs JDK 21 and Android SDK platform 37.2 (`sdk.dir` in `local.properties`).

There's no `build-logic/` here. Convention plugins and the `libs` catalog come from
[android-build-logic](https://github.com/rahul-0402/android-build-logic), and the UI is built with
[compose-design-system](https://github.com/rahul-0402/compose-design-system). Both are pinned in `gradle.properties`.

## Known limitations

- The design system is pulled from JitPack at a commit, not from Maven Central, until its 1.0.0 is published.
  Switching is a coordinate change in `settings.gradle.kts`.
- There's no navigation library yet, so detail ViewModels stay alive until the activity finishes.
- The fake server keeps its state in memory, so killing the app resets the "server" (and its network profile to
  Healthy) but not Room.
- Connectivity is only watched while the app is in the foreground, and there's no periodic sync, so remote changes
  made while the app is in the background show up the next time it opens (ADR 0008).
- Room, KSP, Robolectric, Ktor and WorkManager are declared in this repo's `settings.gradle.kts`, not the shared catalog, because no
  other repo uses them yet.
- DAO tests run on Robolectric, which downloads a large Android SDK jar from Maven Central on first run. CI caches
  it; a fresh machine behind a shared IP can hit Central's rate limit.
