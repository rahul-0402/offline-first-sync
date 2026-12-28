# 2. Sync status and tombstones on the item row

Status: accepted

## Context

Room is the source of truth and the UI never waits on the network, so every local change has to be recorded in a
way sync can find later, including deletes. A deleted row that is simply gone can't be pushed: by the time sync
runs, there's nothing left to tell the server about. And an item deleted on this device while another device edits
it needs enough left behind for conflict resolution to decide which change wins.

## Decision

`reading_items` carries three bookkeeping columns next to the user's fields:

- `sync_status` (`SYNCED` / `PENDING`): whether the row matches what the server last acknowledged. Every local
  write sets it to `PENDING`.
- `updated_at`: device time of the last local change, in epoch milliseconds. It orders pending changes, and
  `markSynced` only flips a row back to `SYNCED` if `updated_at` still matches the value that was pushed, so an edit
  made while a push is in flight isn't lost.
- `deleted_at`: non-null makes the row a tombstone. The UI queries filter it out; sync still sees it. Tombstones are
  purged once the server has acknowledged the delete.

These columns stay in `:core:database`. `ReadingItem` in `:core:model` doesn't know about them (ADR 0001).

## Alternatives considered

- **Hard delete plus a separate `deleted_ids` table.** Keeps the main table clean, but every read that needs
  "does this item exist, and was it deleted?" becomes a join or two queries, and the two tables can drift.
- **Outbox only, no status on the row.** The outbox (Milestone 3) records *what* to send; it's the right place for
  ordering and retries. But the UI also needs a cheap per-item "pending" flag, and deriving it from the outbox on
  every list emission means a join on the hottest query. The flag on the row is a small denormalisation the outbox
  drain keeps up to date.
- **A boolean `is_deleted`.** Enough to hide the row, but loses when the delete happened, which last-writer-wins
  needs when a remote edit races a local delete.
- **Hybrid logical clocks instead of wall time.** They survive clock skew between devices, which wall time doesn't.
  Here `updated_at` is only compared against itself on one device; ordering across devices will come from the
  server's record version (Milestone 2), so the extra machinery isn't needed yet.

## Consequences

- Every query that feeds the UI must filter `deleted_at IS NULL`. The DAO owns those queries, and the tests check
  that tombstones never come back from them.
- Tombstones that never get acknowledged (say, the server is gone for good) stay forever. Acceptable for a reading
  list; an app with heavy churn would want an age-based cleanup too.
- `SyncStatus` is stored by name, and the DAO's SQL uses those names. Renaming a constant is a schema migration.
- `updated_at` comes from the device clock. A user who changes the clock can reorder their own pending edits; it
  can't affect other devices.
