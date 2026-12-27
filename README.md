# offline-first-sync

An Android app that works fully offline and syncs when the network comes back — without losing anyone's edits.

Room is the source of truth, WorkManager drives sync, and conflicts are resolved deterministically. The domain is a simple shared reading list; the interesting part is the data layer.

Work in progress — see [ROADMAP.md](ROADMAP.md).

## Modules

`:app` wires two feature modules (`:feature:list`, `:feature:detail`) over four core modules (`:core:model`,
`:core:database`, `:core:network`, `:core:sync`). Features never see the database or the network; why is in
[ADR 0001](docs/adr/0001-module-boundaries.md).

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
