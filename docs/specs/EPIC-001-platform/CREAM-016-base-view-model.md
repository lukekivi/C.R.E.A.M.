---
id: CREAM-016
title: Add a BaseViewModel for what every ViewModel repeats
status: todo
created: 2026-11-14
depends-on: [CREAM-004]
---

Every ViewModel repeats the same scaffolding: a `mutableUiState` / `uiState` pair, the `update { }` calls on it, and now (since CREAM-004) an `events` flow backed by a `Channel`. Move what's common into a `BaseViewModel` that the ViewModels extend, so each one only declares its own state, events, and behavior.

Screens with consumer-scoped dependencies (UI transformers) have a screen container (`HomeContainer`, `InstitutionsContainer`) that the companion `factory()` builds and then unpacks into the ViewModel's constructor. Have the ViewModel take its container directly instead.

## Scope

- A `BaseViewModel` holding the state and events plumbing, plus anything else every ViewModel shares.
- ViewModels take their screen container as a constructor parameter (through `BaseViewModel`) and read their consumer-scoped dependencies from it. Repositories are still passed in from `DataContainer`. Give every ViewModel a container, so construction is uniform. `BaseViewModel` is generic over the container type. A container that needs a runtime argument (a nav arg) takes it as a constructor parameter.
- Move the existing ViewModels onto it.
- Screens handle events with `EventsEffect`; make it pair naturally with whatever events API the base class exposes.
- Update STYLE.md and the `cream-viewmodel` skill to match.

## Out of scope

- Changing what any screen does.

## Done when

- No ViewModel declares its own state or events backing fields.
- Every ViewModel takes its screen container.
- Existing ViewModel tests pass unchanged, apart from construction.
