# Roadmap

## Milestone 1 — Local-first app
- [x] Project setup using [android-build-logic](https://github.com/rahul-0402/android-build-logic) conventions and [compose-design-system](https://github.com/rahul-0402/compose-design-system)
- [x] Modules: `:app`, `:core:model`, `:core:database`, `:core:network`, `:core:sync`, `:feature:list`, `:feature:detail`
- [x] Room schema with `syncStatus`, `updatedAt` and a tombstone for deletes
- [x] MVI screens reading only from Room (UI never waits on the network)

## Milestone 2 — Fake server
- [ ] In-process fake backend (Ktor mock engine) with latency, failures and versioned records
- [ ] Toggle for offline / flaky / healthy network in a debug menu

## Milestone 3 — Sync engine
- [ ] Outbox pattern: local writes queued as pending changes
- [ ] WorkManager sync worker: push pending, pull deltas since last cursor, exponential backoff
- [ ] Conflict resolution: last-writer-wins per field, with a documented ADR on the trade-offs
- [ ] Sync triggered on connectivity change, app start and pull-to-refresh

## Milestone 4 — Proof
- [ ] Tests: repository, conflict resolver (property-based), worker with TestListenableWorkerBuilder
- [ ] Sync status in UI (pending / syncing / failed) per item
- [ ] README with sequence diagrams of the sync flow
- [ ] v1.0.0 release with APK
