# 5. Outbox of change kinds, written with the row and coalesced on read

Status: accepted

## Context

Every local write already marks its row `PENDING` (ADR 0002). That says *that* an item needs pushing, but not
*what* the user changed, and conflict resolution needs exactly that: if this device only toggled `is_read` while
another device renamed the item, the merge should keep both. It also says nothing about order across items, or
which part of a change a push actually covered when the user edits again mid-push.

## Decision

An `outbox` table, one row per local write: `seq` (AUTOINCREMENT), `item_id`, `change`
(`CREATED` / `READ_CHANGED` / `DELETED`) and `queued_at`.

- **Written in the same transaction as the row.** `ReadingItemDao.insertLocal` / `setReadLocal` / `deleteLocal`
  are Room `@Transaction` methods that change the row and enqueue together. A write that changes nothing (marking
  read an item that already is, deleting a tombstone) queues nothing.
- **Kinds, not payloads.** An entry records what changed. The push sends the row as it is at push time, which is
  what the protocol wants anyway (whole records, ADR 0004).
- **Coalesced on read.** `OutboxDao.pendingChanges()` folds entries into one `PendingChange` per item: the set of
  kinds plus the seq range. Ten read toggles between syncs are one request.
- **Acknowledged by seq.** After a push, the drain calls `remove(itemId, upToSeq = lastSeq)`. Entries queued while
  the push was in flight have a higher seq and stay. AUTOINCREMENT matters here: plain `INTEGER PRIMARY KEY` can
  hand out the same value again once the highest row is deleted, and a late acknowledgement could then remove an
  entry it never covered.
- **Created-then-deleted is flagged, not skipped.** `PendingChange.neverAcknowledged` is true when both `CREATED`
  and `DELETED` are queued. It's tempting to drop those without a request, but the fake server can apply a create
  and lose the response (ADR 0004), and skipping the delete would leave that record on the server for every other
  device. The drain sends the delete based on version 0 instead: 404 means the create never landed, 409 returns
  the record it made.
- **Migration 1 to 2 backfills.** Version 1 rows that are still `PENDING` get queued as `CREATED` (plus `DELETED`
  for tombstones). Nothing could push in version 1, so every pending row is a create the server hasn't seen.

`sync_status` stays on the row as the cheap per-item flag for the UI. The drain keeps it in step with the outbox.

## Alternatives considered

- **No outbox, scan `PENDING` rows.** Already possible with `ReadingItemDao.pending()`. Loses which fields changed,
  so conflict resolution would have to assume every field did and let the newer timestamp win the whole record.
  That silently drops the other device's edits to fields this device never touched.
- **Outbox with full payloads (an operation log).** Replays exactly what happened, and is what you need when the
  server applies operations rather than records. Here the server stores records, so replaying ten payloads to land
  on the same final state is ten round trips for nothing, and the payloads duplicate the row.
- **One outbox row per item, updated in place.** Coalesces on write instead of read. Smaller table, but the update
  races the drain: the drain can't tell "the entry I pushed" from "the same entry, changed since". The seq range
  answers that without comparing timestamps.
- **A bitmask of changed fields instead of kinds.** More general once titles and notes are editable. With three
  writes in the app, named kinds read better in SQL and in the tests; switching is a migration on one column.
- **SQLite triggers to enqueue.** A trigger on `reading_items` would make "row changed, so enqueue"
  impossible to forget, but it can't see intent (a sync write must *not* enqueue), and logic in triggers is hard
  to test and invisible in Kotlin.

## Consequences

- Local writes must go through the `*Local` DAO methods. `upsert`, `setRead` and `markDeleted` are still public
  because sync writes server state with them, and they say in their docs that they don't enqueue.
- The outbox grows by one row per write while offline. Coalescing bounds the *requests*, not the table; a user who
  toggles one item thousands of times offline gets thousands of rows until the next sync. Acceptable here.
- The backfill rule depends on version 1 never having pushed anything. It wouldn't hold for a database that had
  synced, and isn't a pattern to copy into later migrations.
- `queued_at` is the device clock and is only for diagnostics; ordering is `seq`.
