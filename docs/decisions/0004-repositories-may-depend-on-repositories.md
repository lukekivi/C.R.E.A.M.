# ADR 0004 — Repositories may depend on other repositories

- **Status:** Accepted
- **Date:** 2026-12-20
- **Affected components:** `:data` repositories and `DataContainer`
- **Supersedes:** none. Replaces the sign-in observer, an app-wide class in `:data` that refreshed the institutions whenever `authStateFlow` emitted a new signed-in user.

## Context

Linked institutions must start loading as soon as a user is signed in, before any screen asks for them: right after a successful sign-in, and at cold start when a session was saved. A brand-new account has no linked institutions, so creating one needs no refresh.

The first design watched `AuthRepository.authStateFlow` from a long-lived observer in `DataContainer`. Review rejected it: the refresh was a side effect of a stream, far from the sign-in that caused it, and app-wide work hid in the container.

Starting the refresh from the sign-in path means `AuthRepositoryImpl` calls `InstitutionRepository`. Cold-start work needs both, and an order. Until now no repository depended on another.

## Decision

1. **A repository in `:data` may depend on another repository**, taken through its interface as a constructor parameter and wired in `DataContainer`.
2. **First cases:**
   - `AuthRepositoryImpl` → `InstitutionRepository`: a successful email or Google sign-in calls `refreshInstitutionsAsync()`. Creating an account doesn't.
   - `ColdStartRepositoryImpl` → `AuthRepository` and `InstitutionRepository`: `CreamApplication.onCreate()` calls `start()` once, which refreshes the institutions if a user is already signed in.
3. **`ColdStartRepository` owns cold-start work and its order.** Anything else that must run once when the app starts goes there, not in `DataContainer` or `CreamApplication`.

## Consequences

### Wins

- The refresh starts where its cause is: the sign-in call and the cold start. No hidden observer.
- One place says what runs at cold start, and in what order.
- Each dependency is a constructor parameter, so the graph stays readable in `DataContainer` and mockable in tests.

### Tradeoffs accepted

- **Dependency tangles.** As repositories call each other, the graph can grow cycles or long chains. `DataContainer` builds repositories in declaration order, so a cycle can't be wired there and fails to compile.
- Repository tests mock other repositories as collaborators.

## Alternatives considered

- **Lift the shared behavior into a lower layer that `:data` doesn't expose**, such as internal use-case or service classes that several repositories call. Keeps repositories independent, but adds a layer before there's a second case to justify it. Deferred.
- **Keep the sign-in observer.** Rejected in review, as above.

## Triggers to revisit

- A dependency cycle between repositories, or a repository that needs another only to reach a third.
- Several repositories sharing the same cross-repository behavior.

## Implementation references

- `data/.../repository/auth/AuthRepositoryImpl.kt`
- `data/.../repository/coldstart/ColdStartRepository.kt`, `ColdStartRepositoryImpl.kt`
- `data/.../di/DataContainer.kt`
- `app/.../CreamApplication.kt`
