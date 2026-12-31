# 6. One sync run: push the outbox, then pull pages, each step its own transaction

Status: accepted

## Context

The outbox (ADR 0005) records what the user changed, and the server (ADR 0004) takes versioned writes and hands out
changes since a cursor. Something has to run the two against each other in the background, survive the process
dying at any point, back off when the network is bad, and not turn a lost response into a duplicate or a lost
delete.

## Decision

**A plain `SyncEngine`, wrapped by a thin `SyncWorker`.** The engine takes the API and two DAOs and returns
`Synced`, `RetryLater` or `Failed`. The worker maps those to WorkManager's success, retry and failure. Everything
interesting is tested against the fake server and an in-memory Room database without WorkManager in the way.

**Push first, then pull.** Pulling first would fetch records this device is about to overwrite, skip them because
their rows are pending, and fetch them again next time. Pushing first means most conflicts are found by the push,
which carries the server's copy in the 409.

**Each server answer is applied in one Room transaction.** `SyncDao.acknowledge` removes the outbox entries the push
covered and writes the row; `applyPulled` writes a page and its cursor together. A crash between the server's
answer and the commit loses only the answer, and both sides are safe to repeat: a push names its base version, so a
repeat comes back as a conflict against itself, and a pull restarts from the last stored cursor.

**The row remembers the server's version.** `server_version` (schema 3) is the base the next push names. Before
this, the client had no way to say what it was editing.

**Pull doesn't touch pending rows.** If a pulled record has local changes queued, the row stays as it is and the
cursor still moves. The next push names an old base, gets a 409 with the newer record, and the conflict is resolved
there, in one place.

**404 is not an error.** For a delete, it means the server never had the record (a create that never landed), so
the tombstone goes. For a write, it means the server forgot a record this device pushed before (the fake loses its
state with the process), so the row is pushed again as new.

**Conflicts go through a `ConflictResolver`.** For now it pushes the local row again on top of the server's version.
That is right for the conflicts sync causes itself (a lost response) and never drops this device's edits, but it
overwrites another device's change to a field this device didn't touch. The per-field merge is the next roadmap item
and plugs in here.

**One unique request, `KEEP`, exponential backoff from 30 s, network required.** Repeated requests collapse into
the one already queued or running. A request made mid-run would be dropped by `KEEP`, so the engine drains the
outbox in a loop until a pass finds nothing it hasn't tried this run. After 10 failed attempts the worker gives up
and the next trigger starts over, instead of retrying at WorkManager's 5 hour cap forever.

## Alternatives considered

- **`PeriodicWorkRequest`.** Fifteen minutes is the floor, so edits would sit for up to that long on a good
  network. Sync here is driven by events (a write, the app opening, connectivity), which is what one-time unique
  work is for. A periodic safety net can be added on top later without changing the engine.
- **`APPEND_OR_REPLACE` instead of `KEEP`.** Chains a run behind the current one so no request is lost, but every
  trigger during a slow run adds another link, and each link is a full pull. Draining in a loop gets the same
  result with one run.
- **`REPLACE`.** Cancels the running sync on every new request. With a user tapping through the list, sync could
  be cancelled indefinitely.
- **Cursor in DataStore.** Separate storage means the cursor and the rows it covers can't commit together, which is
  exactly the crash window this design closes.
- **Logic in the worker.** Tests would need `TestListenableWorkerBuilder` for every protocol case, and the worker
  would mix scheduling concerns with protocol handling.

## Consequences

- Nothing triggers a sync yet. Connectivity, app start and pull-to-refresh are a separate roadmap item; until then
  `SyncScheduler.requestSync()` is only called from tests.
- The network constraint is about the device's network, while the fake server's "offline" is simulated. With the
  debug toggle on Offline, a run starts, fails to connect and backs off, which is what a captive portal would do.
- A change the server refuses for good (a 4xx other than 404 and 409) stays queued and is tried again every run.
  It doesn't block other items. The failed state per item belongs to the sync-status UI item.
- A write racing another device between the 409 and the retry is left queued for the next run rather than looped
  on, so a run always ends.
