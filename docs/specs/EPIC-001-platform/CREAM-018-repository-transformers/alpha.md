## 🤖 kivi-sdlc · Campaign Alpha

**Stage:** recon ✓ · plan ✓ · work ✓ · **PR:** https://github.com/lukekivi/C.R.E.A.M./pull/26

**Summary:** Added a "Repository transformers" rule to STYLE.md (mixed inputs included) and moved `toDomainUser()` into `AuthRepositoryTransformer.toUser` and the two sync-state joins into `InstitutionRepositoryTransformer`; both internal, built inline by `DataContainer`, mocked in the impl tests. No behavior change.

<details><summary>Recon</summary>

**Acceptance criteria**

- STYLE.md's Transformers section has a "Repository transformers" subsection saying what goes in one (state the repository doesn't own → state it owns; conversions between its own private state stay private extensions), its `<Feature>RepositoryTransformer` name, how `DataContainer` builds and injects it, and how it and the impl tests are tested.
- STYLE.md no longer contradicts the new rule (the Datasource-transformers bullet allowing a private/internal extension "outside datasource impls and screens" is reconciled with it).
- `toDomainUser()` no longer lives as a private extension in `AuthRepositoryImpl`; it is in `AuthRepositoryTransformer`, injected and built by `DataContainer`.
- Every conversion in `InstitutionRepositoryImpl` the rule covers lives in `InstitutionRepositoryTransformer`; `toRefreshStatus()` and `toSyncOutcome()` stay private extensions in the impl.
- Each transformer has its own `<Feature>RepositoryTransformerTest` covering the mapping.
- `AuthRepositoryImplTest` and `InstitutionRepositoryImplTest` mock their transformers, verify inputs are handed to it and its results are returned/exposed; mapping cases are no longer asserted through the impl.
- Repository public behavior unchanged; `./gradlew :data:testDebugUnitTest` passes.

**Reconnaissance findings**

- `STYLE.md` (§ Transformers, ~L575–600) — has Datasource and UI transformer subsections; the new subsection goes alongside. Its "Outside datasource impls and screens, a conversion that nothing needs to mock can be a private or internal extension" bullet currently licenses exactly what this ticket moves.
- `data/src/main/java/com/lucaskivi/cream/data/repository/auth/AuthRepositoryImpl.kt` — private `com.lucaskivi.cream.model.User.toDomainUser()`; used by `authStateFlow`, `currentUser`, and the three sign-in/create calls.
- `data/src/main/java/com/lucaskivi/cream/data/repository/institution/InstitutionRepositoryImpl.kt` — datasources already return `:core` domain models (`LinkedInstitutionWithAccounts`, `FinancialAccount`), so there is no 1:1 model mapping. Candidate conversions: the `InstitutionWithSyncState` build in `observeInstitutionsWithAccounts` (datasource institutions + owned sync states), `RefreshStatus.toLoadState(institutions)` (owned status + datasource-derived list → exposed `InstitutionsLoadState`), `syncStateOf`, and the `TransactionsWithSyncState` build in `observeTransactions`. `toRefreshStatus`/`toSyncOutcome` are named out by the ticket. `RefreshStatus` is a private nested type, which bears on what a transformer can take.
- `data/src/main/java/com/lucaskivi/cream/data/di/DataContainer.kt` — builds both impls; will build/inject the transformers.
- `data/src/test/.../auth/AuthRepositoryImplTest.kt` (145 lines), `.../institution/InstitutionRepositoryImplTest.kt` (1317 lines) — impl tests to switch to mocked transformers.
- Precedents: `remote-datasource/.../institution/InstitutionTransformer.kt` (+ impl test mocking it, quoted in STYLE.md), `local-datasource/.../institution/InstitutionEntityTransformer.kt`, `app/.../screens/*/…UiTransformer.kt`.
- Anchors: ticket commit `418428b`; recent `:data` history `698bff9`, `94a4d80`, `0e43769`, `b01160c`. No PR/ticket refs beyond CREAM-018.

**Clarifications**

- Which `InstitutionRepositoryImpl` conversions the rule covers was not settled in recon (no user reachable). The ticket names only the stay-private pair. The candidates above mix datasource state with repository-owned state (sync states, private `RefreshStatus`); `/plan` applies the rule to each and records the classification. If `/plan` finds the rule ambiguous for mixed inputs, the STYLE.md wording should resolve it, not just the code.

</details>

<details><summary>Plan</summary>

**Goal**

Give `:data` repositories the transformer pattern datasources and screens already use. STYLE.md states the rule, the conversions it covers move into tested `<Feature>RepositoryTransformer`s, and impl tests mock those transformers. No behavior change.

**Institution classification**

Rule: a transformer takes state the repository doesn't own and returns state it owns. Conversions between the repository's own state stay private.

- `InstitutionWithSyncState` build (`observeInstitutionsWithAccounts`): **transformer**. Its inputs are mixed: `LinkedInstitutionWithAccounts` comes from the datasource, and the item's `TransactionSyncState` belongs to the repo. It becomes `toInstitutionWithSyncState(institution, syncState)`. The impl resolves `syncState` with `syncStateOf` first.
- `TransactionsWithSyncState` build (`observeTransactions`): **transformer**. Its inputs are mixed: the `List<Transaction>` comes from the datasource, and the `TransactionSyncState` belongs to the repo. It becomes `toTransactionsWithSyncState(transactions, syncState)`.
- `RefreshStatus.toLoadState(institutions)`: **private**. Both inputs belong to the repo: the private `RefreshStatus` and the list it already built. A transformer couldn't take the private type anyway.
- `syncStateOf`: **private**. It reads the repo's own map and returns its own state, and its Idle default is the repo's own semantics.
- `toRefreshStatus`, `toSyncOutcome`: **private**, as the ticket says.

Decided by the user: keep `InstitutionRepositoryTransformer` even though it is thin. The rule is about ownership, not complexity, and the remote `InstitutionTransformer.toLinkToken` is a precedent for an equally trivial transformer.

**Approaches considered**

- *Per-item transformer methods, with the repo resolving its own state first* (chosen). The transformer never sees private types or the sync-state map.
- *List-level transformer that takes the sync-state map*: rejected. It would pull `syncStateOf`'s Idle default, which is the repo's own semantics, into the transformer.
- *Auth only, leaving Institution's joins private because they aren't 1:1 model mappings*: rejected. It contradicts the mixed-input rule and leaves the ticket's ambiguity unresolved.

**Structural decisions**

- Each transformer is an `internal class AuthRepositoryTransformer` / `InstitutionRepositoryTransformer` in its repository's package. Methods are named `to<Target>`. Auth's is `toUser(user: com.lucaskivi.cream.model.User): User`, which replaces `toDomainUser()`.
- `AuthRepositoryImpl` and `InstitutionRepositoryImpl` get an `internal constructor`. A public constructor can't expose an internal parameter type, and datasource impls already work this way. Nothing outside `:data` builds them.
- The `transformer` parameter goes last, keeping parameters alphabetical. Impl KDoc adds `@param transformer`, and the Auth class doc no longer says the impl does the mapping itself.
- `DataContainer` passes `AuthRepositoryTransformer()` / `InstitutionRepositoryTransformer()` inline. They are consumer-scoped, as docs/architecture.md describes, so they are not container properties. docs/architecture.md needs no change.

**STYLE.md wording**

- Add a lead line under `## Transformers`: datasource impls, repository impls and screens keep their conversions in transformers (subsections below); elsewhere, a conversion nothing needs to mock can be a `private` or `internal` extension in the file that uses it. Remove the contradicting Datasource bullet "Outside datasource impls and screens, …".
- Add a `### Repository transformers` subsection:
  - **Purpose.** Repository impls convert state they don't own (datasource results and models) into state they own (domain models, the state they expose) in a `<Feature>RepositoryTransformer` in the repository's package, e.g. `AuthRepositoryTransformer`.
  - **Mixed inputs.** "A conversion that takes any state the repository doesn't own goes in the transformer, even when it combines that with state the repository owns. The repository resolves its own state into public values (e.g. an item's `TransactionSyncState`) before handing it over, so the transformer never sees private types. A conversion whose inputs are all the repository's own state (private types, its in-memory state, or values it has already built) stays a private extension in the impl."
  - **Wiring.** The transformer is an `internal` class. The impl takes it through an `internal constructor`, and `DataContainer` passes a fresh one.
  - **Naming.** Methods are named `to<Target>`.
  - **Testing.** `<Feature>RepositoryTransformerTest` covers the mapping. Impl tests mock the transformer, confirm it in `tearDown`, verify that datasource results (and resolved own state) are handed to it, and check that its results are returned or exposed.

**Test strategy**

- New `AuthRepositoryTransformerTest` and `InstitutionRepositoryTransformerTest`. Use `@Nested` per method and Setup/Test/Verify sections.
- `AuthRepositoryImplTest`: mock the transformer, add it to `confirmVerified`, stub `toUser(adaFromDataSource)` to return `ada`, and verify the call wherever a user is mapped.
- `InstitutionRepositoryImplTest`: mock the transformer and add it to `confirmVerified`. Add a helper that stubs both methods with `answers` building a **distinct result per input**, so `distinctUntilChanged` and the sync-state sequences that `collectLoadStates`, `observeSyncState` and `TransactionSyncStates` observe stay meaningful. Tests verify the transformer calls each emission causes, and mapping shape is no longer asserted through the impl. The user has accepted the test churn this causes.

**Implementation tasks**

- [x] STYLE.md: add the lead line, the Repository transformers subsection, and remove the contradicting bullet.
- [x] Add `AuthRepositoryTransformer` and its test. Inject it into `AuthRepositoryImpl` (internal constructor) and delete `toDomainUser()`.
- [x] Add `InstitutionRepositoryTransformer` and its test. Inject it and route the two joins through it. `toLoadState`, `syncStateOf`, `toRefreshStatus` and `toSyncOutcome` stay private.
- [x] `DataContainer`: pass both transformers inline.
- [x] Switch both impl tests to mocked transformers, as described above.

**Related code**

- `STYLE.md`: § Transformers (~L575–600).
- `data/src/main/java/com/lucaskivi/cream/data/repository/auth/AuthRepositoryImpl.kt`: `toDomainUser()` moves out.
- `data/src/main/java/com/lucaskivi/cream/data/repository/institution/InstitutionRepositoryImpl.kt`: the two joins move out.
- `data/src/main/java/com/lucaskivi/cream/data/di/DataContainer.kt`: builds the impls.
- `data/src/test/java/com/lucaskivi/cream/data/repository/auth/AuthRepositoryImplTest.kt` and `.../institution/InstitutionRepositoryImplTest.kt`: switch to mocks.
- `remote-datasource/src/main/java/com/lucaskivi/cream/institution/InstitutionTransformer.kt` and `local-datasource/.../InstitutionEntityTransformer.kt`, plus `RemoteDataSourceContainerImpl.kt` / `LocalDataSourceContainerImpl.kt`: precedents for an internal class injected inline.

**Validation**

- `./gradlew :data:testDebugUnitTest` passes.
- Repositories' public behavior is unchanged.
- A style review against STYLE.md is clean.

**Open questions**

- None open. Q1 (keep the thin Institution transformer?) was resolved by the user: keep it, because the rule is about ownership, not complexity. Q2 (`InstitutionRepositoryImplTest` churn): the user accepts it.

</details>

<details><summary>Work notes</summary>

- **Shipped**: branch `refactor/repository-transformers`, PR https://github.com/lukekivi/C.R.E.A.M./pull/26. Commits:
  - `264e231` Add repository transformers, starting with auth: STYLE.md rule, Auth transformer, impl, `DataContainer` wiring, tests.
  - `bc32ad6` Move institution sync-state joins into a transformer.
  - Rebased onto main after CREAM-008 merged (no overlap).
- **Decisions**:
  - The STYLE.md rule lands with its first user (Auth), not as a doc-only commit. Each commit passes the `:data` tests on its own; the first was checked in isolation.
  - Auth `toUser` takes the datasource user by FQN (`com.lucaskivi.cream.model.User`), as the old extension did; main code uses no import aliases.
  - `InstitutionRepositoryImplTest` helper design: the mocked transformer answers (stubbed in `@BeforeEach`) via `transformedInstitution` / `transformedTransactions`. These build the real model types but prefix names with "transformed ". Results stay distinct per input, so `distinctUntilChanged` and the sync-state sequences stay meaningful. Expected values only match if they came out of the transformer, not an inline build. `idleChase` is built through the same helper; a new `chaseWithAccounts` property feeds `cachedChase` and the verifies.
  - Tests that collect load states verify `local.observeInstitutionsWithAccounts()` plus `toInstitutionWithSyncState(chaseWithAccounts, Idle)` at least once. Exact counts per `combine` re-emission would be brittle. Multi-emission tests verify one call per distinct (input, state) pair.
  - The `observeSyncState` probe (used by `syncStateOf` / `collectSyncStates`) adds `transformer.toTransactionsWithSyncState` to its existing `excludeRecords`, as it already did for the local reads. It is a sync-state probe, not the emission under test. `ObserveTransactions` tests verify the transformer explicitly.
  - `AuthRepositoryImplTest`: the transformer is stubbed in `setUp` (`toUser(adaFromDataSource)` returns `ada`). On failure paths, `confirmVerified` fails if the transformer is called at all. Added `AuthStateFlow` (user, then null) and `CurrentUser` (null / signed in) tests, since those paths now route through the transformer and had no coverage.
- **Deviations from plan**: `toInstitutionWithSyncState`'s first parameter is `linked`, not `institution`. Two /simplify reviewers flagged `institution.institution`, and `linked` matches the impl's lambda name. Otherwise as planned.
- **Validation**:
  - `./gradlew :data:testDebugUnitTest` is green (58 tests), before and after the rebase.
  - `:app:compileDebugKotlin` is green with `-x processDebugGoogleServices`; the worktree has no `google-services.json`.
  - Review agents: completeness PASS, test quality PASS, style reviewer no findings.
  - /simplify (reuse, quality, efficiency, PHAME): only the `linked` rename was acted on.
- **Soft spots**:
  - The probe's `excludeRecords` hides any stray `toTransactionsWithSyncState` call in tests that use it.
  - Auth's stubbed `ada` equals what an inline mapping would give, so catching a bypass there rests on `verify` + `confirmVerified`, not `assertEquals`.
  - Transformer tests use one input shape each; the transformers are pure pass-through constructors.
- **Follow-ups**: `remote-datasource` `AuthDataSourceImpl` still has a private `FirebaseUser.toDomainUser()`. The STYLE.md Transformers lead line ("datasource impls … keep their conversions in transformers") now covers it. Not new with this PR; ticketed as CREAM-019.
- **Review round 2026-12-20** — https://github.com/lukekivi/C.R.E.A.M./pull/26
  - https://github.com/lukekivi/C.R.E.A.M./pull/26#discussion_r4993799853 — fixed — `AuthStateFlow` test builds `observedRepo` in its Test section (folded into the auth commit).
  - https://github.com/lukekivi/C.R.E.A.M./pull/26#discussion_r4993799856 — pushed back — user chose to keep helper KDoc; STYLE.md now allows it (`Allow KDoc on test helpers`).
  - https://github.com/lukekivi/C.R.E.A.M./pull/26#discussion_r4993799858 — pushed back — same as above.

</details>
