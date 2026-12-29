# 4. Fake backend on Ktor's MockEngine, with server-assigned versions

Status: accepted

## Context

There's no real backend, and there won't be one: the project is about the client's data layer. But the sync engine
(Milestone 3) needs something to talk to that behaves like a server where it matters: it is slow, it fails, it
sometimes applies a write and then loses the response, and other devices change records under you. It also needs a
protocol that lets the client notice those other changes instead of overwriting them.

## Decision

**Transport.** `:core:network` has a real Ktor client (`KtorReadingListApi`) and an in-process server
(`FakeReadingListServer`) that answers through Ktor's `MockEngine`. The client is built the same way whatever the
engine is, so serialization, URL building and status handling are the code a real server would exercise. Swapping
in a real backend means passing a different engine and base URL.

**Protocol.** Three routes: `GET items?since=&limit=`, `PUT items/{id}`, `DELETE items/{id}?baseVersion=`.

- The server keeps one revision counter. Every accepted change takes the next value as that record's `version`.
- Writes carry the `baseVersion` they were made against (0 for a new record). A stale base gets `409` with the
  server's current record in the body, so the client has everything it needs to resolve the conflict without a
  second request.
- Deletes become tombstones with a new version, and are never purged, so "changes since my cursor" includes them.
- Because versions come from one counter, the cursor for delta pulls is just the highest version seen. Pages are
  capped; `hasMore` says to ask again.

**Failure injection.** `NetworkConditions` sets latency, offline, a 503 rate (nothing happens on the server) and a
lost-response rate (the write is applied, then the client gets an `IOException`). The second one is the important
case: the retry arrives with the old base version and comes back as a conflict against the client's own write.

## Alternatives considered

- **A hand-written fake of `ReadingListApi`.** Simplest, but skips JSON and HTTP status mapping entirely, which is
  where client bugs tend to be. It also can't lose a response after applying a write in any realistic way.
- **OkHttp `MockWebServer`.** Real sockets and real HTTP, which is more faithful, but it runs a server thread, ties
  the client to OkHttp, and pulling it into the app (the fake is the app's only backend) is a heavier dependency
  than `ktor-client-mock`.
- **Embedded Ktor server (`ktor-server-cio`) on localhost.** Same fidelity argument as MockWebServer, plus port
  management on a phone. Not worth it for a fake.
- **Timestamps instead of versions.** `updatedAt` from the client's clock can't order changes across devices
  (ADR 0002). Server time could, but two writes in the same millisecond still need a tiebreak, and the client would
  need a separate cursor anyway. A counter gives ordering, conflict detection and the cursor in one number.
- **Per-record ETags with `If-Match`.** Same check, expressed in headers. Equivalent, but a per-record version
  doesn't give a global cursor, so pulls would need something extra.

## Consequences

- The fake ships in `:core:network`'s main source set, not test fixtures, because the app itself runs against it.
  A real backend would move it to a debug-only module.
- Server state is in memory. Killing the app resets the "server" while Room keeps its rows, so the client will see
  writes rejected with 404 for records the server forgot. That's a fake-server artifact, but it means sync has to
  treat 404 as a permanent failure for that change rather than retrying it forever.
- Tombstones on the server grow without bound. Fine for a fake; a real server would expire them after a window
  longer than any client is expected to stay offline, and force a full resync for clients older than that.
- The protocol has no auth, no batching and no field-level patches. Conflict resolution (Milestone 3) compares
  whole records, field by field, on the client.
