# offline-first-sync

An Android app that works fully offline and syncs when the network comes back — without losing anyone's edits.

Room is the source of truth, WorkManager drives sync, and conflicts are resolved deterministically. The domain is a simple shared reading list; the interesting part is the data layer.

Work in progress — see [ROADMAP.md](ROADMAP.md).
