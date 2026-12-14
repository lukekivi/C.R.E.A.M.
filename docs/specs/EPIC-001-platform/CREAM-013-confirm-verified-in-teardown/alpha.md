## 🤖 kivi-sdlc · Campaign Alpha

**Stage:** recon ✓ · plan ✓ · work ✓ · **PR:** https://github.com/lukekivi/C.R.E.A.M./pull/19

**Summary:** Shipped: both institution datasource test classes now confirm their class-level mocks once, in a top-level `@AfterEach tearDown`. The remote test still confirms its per-test `callable` at the end of each Verify. Test-only change; the repository and app tests already followed the rule.

<details><summary>Recon</summary>

**Acceptance criteria**

- `InstitutionLocalDataSourceImplTest` has a top-level `@AfterEach fun tearDown()` calling `confirmVerified(dao, transformer)`; none of its 12 tests calls `confirmVerified` itself.
- `InstitutionRemoteDataSourceImplTest` has a top-level `@AfterEach fun tearDown()` calling `confirmVerified(functions, transformer)`; each of its 12 tests ends its Verify section with `confirmVerified(callable)` only (the callable is created per test by `setupCallable`/`setupFailingCallable`).
- `tearDown` sits where STYLE.md's test-class ordering puts lifecycle hooks: after properties, before tests and `@Nested` classes.
- `:local-datasource` and `:remote-datasource` unit tests pass.
- No other test changes; Verify blocks otherwise stay as they are.

**Reconnaissance findings**

- `local-datasource/src/test/java/com/lucaskivi/cream/institution/InstitutionLocalDataSourceImplTest.kt` — class-level mocks `dao`, `transformer`; 12 tests across `@Nested` inner classes, each ending in `confirmVerified(dao, transformer)`; no `@AfterEach` yet.
- `remote-datasource/src/test/java/com/lucaskivi/cream/institution/InstitutionRemoteDataSourceImplTest.kt` — class-level mocks `functions`, `transformer`; 12 tests across `@Nested` inner classes, each ending in `confirmVerified(functions, callable, transformer)`; no `@AfterEach` yet.
- `STYLE.md` "Confirm verified" (≈line 478) — the rule and its per-test-collaborator exception; "Test classes" ordering (≈line 421).
- `data/src/test/java/com/lucaskivi/cream/data/repository/institution/InstitutionRepositoryImplTest.kt` — already has `tearDown` with `confirmVerified(remote, local)`; reference shape.
- Sweep (`grep -rl confirmVerified --include='*Test.kt'`): 8 classes. `HomeViewModelTest`, `InstitutionsViewModelTest`, `InstitutionsUiTransformerTest`, `AccountDetailViewModelTest`, `AccountDetailUiTransformerTest` and `InstitutionRepositoryImplTest` confirm only in `tearDown`; only the two datasource tests above still confirm per test.

**Clarifications**

- The ticket prose lists `InstitutionRepositoryImplTest` (15 tests) in scope, but it was already converted in `047acbe` ("Track transaction sync state per institution"). It drops out of this PR's scope; the prose is left untouched by decision.
- App ViewModel/UiTransformer tests added after the ticket was written already follow the rule, so they are out of scope.
- CREAM-016 (BaseViewModel) changes ViewModel construction in `InstitutionsViewModelTest` and `AccountDetailViewModelTest`; this PR doesn't touch those files, so no conflict expected.

</details>

<details><summary>Plan</summary>

**Goal:** bring the two institution datasource test classes in line with STYLE.md "Confirm verified": class-level collaborators confirmed once in a top-level `@AfterEach tearDown`, tests no longer confirm them.

**Scope (settled in recon):** only `InstitutionLocalDataSourceImplTest` and `InstitutionRemoteDataSourceImplTest`. `InstitutionRepositoryImplTest` already converted (`047acbe`); app tests already follow the rule; ticket prose stays unedited. No file overlap with CREAM-016 (BaseViewModel, `:app`).

**Approach:** mechanical edit mirroring `InstitutionRepositoryImplTest`. No alternatives worth weighing: JUnit 5 runs an outer class's `@AfterEach` for `@Nested inner` tests, which the repository and app tests already rely on.

**Related code**

- `local-datasource/src/test/java/com/lucaskivi/cream/institution/InstitutionLocalDataSourceImplTest.kt` — 12 per-test `confirmVerified(dao, transformer)`.
- `remote-datasource/src/test/java/com/lucaskivi/cream/institution/InstitutionRemoteDataSourceImplTest.kt` — 12 per-test `confirmVerified(functions, callable, transformer)`; `callable` comes from `setupCallable`/`setupFailingCallable`.
- `data/src/test/java/com/lucaskivi/cream/data/repository/institution/InstitutionRepositoryImplTest.kt` — reference `tearDown` shape.
- `STYLE.md` "Confirm verified" (rule, per-test-collaborator exception, example literally showing `confirmVerified(functions, transformer)`) and "Declaration order" → test classes: properties, `@BeforeEach`, `@AfterEach`, tests/`@Nested`, helpers, companion.

**Decisions**

- `tearDown` placement: directly after the last property (`dataSource` / `sut`), before the first `@Nested` class.
- Argument order follows STYLE.md's example and the existing per-test calls: `confirmVerified(dao, transformer)` and `confirmVerified(functions, transformer)`.
- Remote tests replace `confirmVerified(functions, callable, transformer)` with `confirmVerified(callable)` as the last line of Verify; nothing else in Verify changes.
- `task`/`result` mocks inside `setupCallable` stay unconfirmed (library internals, excluded by the rule).
- `response` and `SyncTransactions.delta` are data values, not collaborators; no change.
- Imports: add `org.junit.jupiter.api.AfterEach` in both files (alphabetical, before `Assertions`); `io.mockk.confirmVerified` stays used.

**Implementation plan**

- [x] `InstitutionLocalDataSourceImplTest`: add `@AfterEach fun tearDown() { confirmVerified(dao, transformer) }` after `dataSource`; delete the 12 per-test calls; add the `AfterEach` import.
- [x] `InstitutionRemoteDataSourceImplTest`: add `@AfterEach fun tearDown() { confirmVerified(functions, transformer) }` after `sut`; change the 12 per-test calls to `confirmVerified(callable)`; add the `AfterEach` import.
- [x] One commit (imperative subject + haiku body per AGENTS.md); campaign file rides along in the working tree, not committed on its own.

**Validation**

- `./gradlew :local-datasource:testDebugUnitTest :remote-datasource:testDebugUnitTest` passes.
- `grep -c confirmVerified` → local file: 1 call (tearDown) + import; remote file: 1 tearDown call + 12 `confirmVerified(callable)` + import.
- `grep -rn "confirmVerified(" --include='*Test.kt'` shows no remaining per-test confirms of class-level mocks anywhere.
- Style review against STYLE.md (ordering, no other Verify edits).

**Impact:** test-only; no production, schema, or API change.

</details>

<details><summary>Work notes</summary>

- **Shipped**: branch `test/confirm-verified-in-teardown`, PR https://github.com/lukekivi/C.R.E.A.M./pull/19, one commit "Confirm datasource mocks once in tearDown" (the 2 test files + this campaign file).
- **Decisions**: none beyond the plan. `tearDown` goes directly after the last property (`dataSource` / `sut`), before the first `@Nested`. `AfterEach` import added before `Assertions.*`.
- **Deviations from plan**: none.
- **Validation**:
  - `./gradlew :local-datasource:testDebugUnitTest :remote-datasource:testDebugUnitTest` is green (12 local + 12 remote institution datasource tests, plus the rest of both modules).
  - Mutation check: deleting one nested `coVerify` in the local test made that test fail through `tearDown`, so the outer `@AfterEach` does run for `@Nested inner` tests. Reverted afterwards.
  - grep: the local file has 1 `confirmVerified` call; the remote file has 1 in `tearDown` + 12 `confirmVerified(callable)`.
  - Reviews: completeness PASS, test-quality PASS, style-reviewer no findings.
  - The repo has no lint/formatter task to run.
- **Soft spots**:
  - Inside `setupCallable`, the `task`/`result` mocks are still never confirmed. That predates this change and is left alone on purpose (library internals, excluded by the rule).
  - The ticket prose still lists `InstitutionRepositoryImplTest`. It was already converted in `047acbe`, and by decision the prose was not edited.
- **Gotchas**:
  - The worktree has no `local.properties`; export `ANDROID_HOME=$HOME/Library/Android/sdk` before running gradle.
  - `gh`'s active account (`lucas-livefront`) can't create PRs on `lukekivi/C.R.E.A.M.`. Use `GH_TOKEN=$(gh auth token --user lukekivi) gh ...` without switching the global account.
- **Follow-ups**: none.
- **Review round 2026-12-17** — https://github.com/lukekivi/C.R.E.A.M./pull/19
  - https://github.com/lukekivi/C.R.E.A.M./pull/19#discussion_r4968899687 — fixed — multi-mock `confirmVerified` now puts one mock per line with a trailing comma and the closing paren on its own line (9fb0559).
  - https://github.com/lukekivi/C.R.E.A.M./pull/19#discussion_r4968900940 — fixed — applied to every multi-mock `confirmVerified` in :app, :data, :local-datasource and :remote-datasource, and added to STYLE.md's Confirm verified rule and example (9fb0559).
- **Review round 2 2026-12-18** — https://github.com/lukekivi/C.R.E.A.M./pull/19
  - https://github.com/lukekivi/C.R.E.A.M./pull/19#discussion_r4977962364 — fixed — dropped the two-or-more condition; every `confirmVerified` (incl. single-mock `callable` calls) puts one mock per line, trailing comma, closing paren on its own line; STYLE.md rule and example updated.

</details>
