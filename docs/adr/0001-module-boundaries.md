# 1. Module boundaries

Status: accepted

## Context

The point of this app is the data layer: Room as the source of truth, an outbox, a sync worker and a conflict
resolver. If UI code can reach the database or the HTTP client directly, "the UI never waits on the network"
stops being a property of the architecture and becomes a convention people have to remember.

## Decision

```
:app ──> :feature:list ──┐
     └─> :feature:detail ┴─> :core:model
:core:sync ──> :core:database, :core:network ──> :core:model   (wired as the data layer lands)
```

- `:core:model`: plain Kotlin types the whole app shares. No Android, no persistence or sync fields.
- `:core:database`: Room entities, DAOs, the outbox table. Entities map to `:core:model`; they don't leak out.
- `:core:network`: Ktor client and DTOs. JVM-only, so the fake server and its tests run without Robolectric.
- `:core:sync`: the only module that knows about both sides. Owns the repository, the outbox drain and the worker.
- `:feature:*`: screens and their MVI stores. They depend on `:core:model` and a repository interface, never on
  `:core:database` or `:core:network`.
- Features don't depend on each other. `:app` owns navigation and wiring.

## Alternatives considered

- **Single module with packages.** Fastest to start, and fine for an app this size, but nothing stops a screen
  importing a DAO. The boundaries are the thing being demonstrated, so the compiler should enforce them.
- **Layer modules (`:data`, `:domain`, `:ui`).** Fewer modules, but `:data` would mix Room, Ktor and WorkManager,
  and every feature would see all of it. Splitting by responsibility keeps the sync engine testable on its own.
- **A `:core:domain` with use cases.** Each use case here would be a one-line pass-through to the repository.
  Worth adding if a rule ever needs both a repository and something else; not before.

## Consequences

- Seven modules for a small app. Build-time cost is small with the configuration cache, and every module goes
  through the same conventions, so there's no per-module setup to maintain.
- The "features never touch `:core:database`" rule is enforced by the dependency graph only as long as nobody adds
  the dependency. `buildHealth` flags unused ones, not forbidden ones; a module-graph check is a possible follow-up.
