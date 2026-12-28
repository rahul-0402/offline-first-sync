# 3. MVI screens whose state comes only from Room

Status: accepted

## Context

"The UI never waits on the network" has to hold by construction. If a screen can call a suspend function that
might hit the network and show a spinner until it returns, someone eventually will. The screens also need to stay
correct when data changes underneath them: sync will rewrite rows, and a delete on another device will remove an
item that's open right now.

## Decision

- Each screen has a `ViewModel` exposing one `StateFlow<State>` and one `onIntent(Intent)` entry point.
- State is built from `ReadingListRepository` flows, which read Room only. Writes go through the same repository,
  land in Room as pending rows and come back through the flow. No intent handler updates the state from a result.
- Screen-local UI state that isn't persisted (the add dialog and its validation error) lives in the `ViewModel`
  next to the Room flow and is `combine`d into the same state, so the screen still renders from one object.
- Navigation away from a deleted item is driven by state: the detail screen leaves when its state is `Gone`. That
  covers a local delete and a delete that arrives through sync with the same code path, and there's no one-off
  event channel to lose during a configuration change.
- `stateIn(WhileSubscribed(5s))`: the Room query stops when nobody is looking and survives a rotation.

## Alternatives considered

- **Reducer with explicit `(State, Intent) -> State` and side-effect handlers.** Cleaner on paper. Here most
  intents are "write to Room", and the new state arrives through the flow anyway, so a reducer would mostly
  return the state unchanged. Worth it once a screen has real local state machines (multi-step forms, undo).
- **Optimistic local state updated from intents, reconciled with Room later.** Feels faster, but Room already
  answers in milliseconds, and two sources of truth for one screen is the bug this app exists to avoid.
- **A one-shot effect channel (`Channel<Effect>`) for "item deleted, go back".** Common, but events emitted while
  the UI isn't collecting are lost or need buffering rules. A state the screen reacts to can't be missed.
- **A navigation library now.** Two screens and a selected id don't need it; the cost is that detail ViewModels are
  activity-scoped until it arrives.

## Consequences

- `isLoading` only covers the gap before Room's first emission. Network state will show up later as per-item sync
  status (Milestone 4), not as screen-level loading.
- Validation lives in plain functions (`normalizeLink`) with their own tests; ViewModel tests use an in-memory
  fake repository from `:core:model`'s test fixtures, so they run on plain JUnit 5 without Robolectric.
- Detail ViewModels are keyed by item id and live until the activity finishes. Fine for a reading list; fixed by
  scoping them to a back stack entry when navigation arrives.
