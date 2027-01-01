# 7. Conflicts: last writer wins per field, ordered by arrival at the server, deletes beat edits

Status: accepted

## Context

A push names the server version it was based on (ADR 0004). When another device has written since, the server
answers 409 with its current copy, and the engine hands three things to a `ConflictResolver`: the local row, the
set of change kinds queued since the last acknowledged push (ADR 0005), and the server's record.

Until now the resolver pushed the local row again. That never loses this device's edits, but when this device
toggled `is_read` and another renamed the item, the rename was silently overwritten. Two devices editing
*different* fields of one item is the common case for a reading list, so the resolver has to keep both.

The server stores whole records with one version each. It has no per-field versions or timestamps, and this
project doesn't control a real backend, so whatever the rule is, the client applies it.

## Decision

**Per field, the last write to reach the server wins.** For each field:

- If this device changed it (its change kind is in the queued set), the local value goes up. The server already
  has the other device's write, so this one is the later arrival.
- Otherwise the server's value is kept, whatever the local row holds.

Today only `is_read` is editable on the device (`READ_CHANGED`); `url`, `title` and `note` always come from the
server in a conflict. Making titles editable means adding a change kind and one line in the merge.

**`CREATED` claims no fields.** A create can only conflict if it already landed and its response was lost. Any
difference between the server's copy and the local row is then someone else's later edit, and pushing the create
again would undo it.

**Deletes beat edits, from either side.** A local delete is pushed even if another device edited the record since.
An edit to a record another device deleted is dropped, and the row goes. Pure arrival order would resurrect the
record for a read toggle (the fake server accepts a PUT on a tombstone at its version), which is the more
surprising outcome: deleting is a stronger statement than marking something read.

**No write when nothing local survives.** If the merged record equals the server's (both devices marked the item
read, or a lost create that nobody touched since), the resolver takes the server's copy instead of pushing an
identical record that would only bump the version and make every other device pull it again.

**Edits made during the push keep only their own fields.** If the user taps again while a merged push is in
flight, the acknowledgement can't overwrite the row, because a newer change is queued. It now still takes the
server's `url`, `title` and `note` with the new base version. Without that, the next push sends the row whole,
pre-merge title included, with a base version the server accepts, and the other device's rename is lost after all.

## Alternatives considered

- **Whole-record last writer wins by `updated_at`.** One comparison, but device clocks drift and can be set by
  hand, and it throws away the other device's edit to any field this one never touched. The outbox exists to avoid
  exactly this (ADR 0005).
- **Per-field timestamps from device clocks.** Orders concurrent edits to the *same* field by when they happened
  rather than when they arrived. Needs the server to store a timestamp per field, and still trusts clocks. A hybrid
  logical clock fixes the trust problem but is a protocol change for a difference a user can't see on a boolean.
- **Server-side merge.** The server has both versions and is the natural place to merge; with a real backend this
  is where it would live. Here the server is a fake, and the client logic is the part being demonstrated.
- **CRDTs (an LWW-register map, or an OR-set for the list).** Merges without a server round trip and without a
  409. More machinery than a record with four fields needs, and the wire format stops being plain records.
- **Ask the user.** Right for a long note two people rewrote; wrong for a read flag. Nothing here is worth a dialog.
- **Edits beat deletes.** Keeps the other device's work, but a deleted item coming back after a sync looks like a
  bug. Reversible deletes (a trash with undo) would make this the better choice; there's no trash here.

## Consequences

- Two devices changing the same field concurrently: the one that syncs later wins, and the other device's value is
  gone without a trace. For `is_read` that's fine. For free text it wouldn't be, and editable notes would need a
  different rule for that field (keep both, or ask).
- A delete wipes out an edit made elsewhere that this device never saw. Accepted for the same reason as above.
- Pulls still skip rows with queued changes (ADR 0006). A pending row shows stale server fields until its push
  conflicts and merges, which is at most one sync run.
- The resolver is a pure function over three values, so it is tested on its own; the property-based tests in the
  proof milestone target it directly.
