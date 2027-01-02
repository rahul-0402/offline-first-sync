# 8. What starts a sync: writes join, waiting people skip the backoff

Status: accepted

## Context

ADR 0006 built one unique sync request and left open what enqueues it. Four things should: a local write, the app
coming to the foreground, the network coming back, and the user pulling to refresh. They don't all want the same
thing from WorkManager. A write can ride along with whatever is already queued. The other three mean someone is
looking at the screen now, and a request that is 8 minutes into an exponential backoff from a flaky network earlier
is the wrong answer for them.

## Decision

**Features see a `SyncTrigger` in `:core:model`, not WorkManager.** It has `isSyncing`, `requestSync()` and
`syncNow()`. `SyncScheduler` in `:core:sync` implements it. The list screen and the debug menu depend on the
interface and are tested against a fake.

**Writes call `requestSync()`: `KEEP`.** The repository calls it after each write is stored. A burst of taps
collapses into one request, and a write during a run is picked up by the engine's drain loop (ADR 0006).

**Foreground, network back and pull-to-refresh call `syncNow()`: `REPLACE` if the request is waiting, `KEEP` if it
is running.** `ENQUEUED` covers both "backing off" and "waiting for the network". Replacing it drops the backoff
and the run starts as soon as the constraint allows. A running request is left alone, because cancelling it throws
away a push in flight. The state is read, then the request enqueued, so a run can start in between and get
replaced; the engine commits each step, so that costs a repeated request, not data.

**Foreground is the process lifecycle.** `ProcessLifecycleOwner` reaching `STARTED` is "the app opened", not
`Application.onCreate` (a process can live for days in the background) and not an activity's `onStart` (rotation
would sync).

**Connectivity is watched only while the app is in the foreground.** `ForegroundSyncTriggers` runs under
`repeatOnLifecycle(STARTED)`: sync on arrival, then on every offline-to-online edge of the default network, counting
only validated networks so a captive portal isn't "back online". In the background, a queued request already waits on
WorkManager's `CONNECTED` constraint, and there's no one to show fresh remote data to.

**The debug menu counts leaving Offline as the network coming back.** The fake server's Offline is simulated, so the
device callback never sees it. Without this, switching back to Healthy would leave the demo waiting out a backoff.

**The refresh indicator shows a running sync, whoever started it.** `isSyncing` is true only while the unique work is
`RUNNING`. A pull while the device is offline enqueues a request and the indicator goes away again, because nothing
is happening yet.

## Alternatives considered

- **`REPLACE` for every trigger.** Simpler, but a write during a run would cancel the run. ADR 0006 rejected this for
  the same reason.
- **`KEEP` for every trigger.** Pull-to-refresh after a flaky spell would do nothing visible for minutes. The user
  would pull again, and again nothing.
- **A `CONNECTIVITY_ACTION` broadcast receiver.** Deprecated, and not delivered to manifest receivers since API 24.
  A default network callback is the supported route, and only while something is collecting.
- **Watching connectivity for the whole process.** Keeps a callback registered in the background for a job the
  network constraint already does.
- **Keeping the indicator up until the pulled sync finishes.** Offline, that is a spinner with no end. Showing only
  what is running is honest, at the cost of the indicator snapping back when the pull can't start a run.
- **A periodic request as well.** Still useful as a safety net for remote changes while the app sits in the
  background for days. Left out until there's a reason: nothing here needs fresh data before the app is opened.

## Consequences

- Every trigger goes through one unique request, so any number of them at once is still one run.
- Remote changes made while the app is in the background arrive when it next opens, not before.
- `isSyncing` doesn't say what a run is doing or whether the last one failed. Per-item status (pending, syncing,
  failed) is the next UI roadmap item.
