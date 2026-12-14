## 🤖 kivi-sdlc · Campaign Alpha

**Stage:** recon ✓ · plan ✓ · work ✓

**PR:** https://github.com/lukekivi/C.R.E.A.M./pull/21

**Summary:** Shipped a generic `BaseViewModel<C, S, E>` (`ui/viewmodel/`) that owns UI state, one-time events, and the screen container. All six ViewModels extend it and take their `<Screen>Container` directly. Every screen has a container: Login, Main and Register get empty ones, and `AccountDetailContainer` carries `accountId`. Container dependencies are constructor params that default to the real instances, which is the test seam. STYLE.md, the `cream-viewmodel` skill, `docs/architecture.md` and the style-reviewer viewmodel fixtures describe the new pattern. No screen behavior changes.

<details><summary>Recon</summary>

**Acceptance criteria**

- `BaseViewModel` exists in `:app`, is generic over the screen container type, and holds the UI-state backing flow + read-only `uiState`, the events channel + read-only `events` flow, and whatever else every ViewModel shares.
- All six ViewModels (`AccountDetail`, `Home`, `Institutions`, `Login`, `Main`, `Register`) extend `BaseViewModel`; none declares its own `mutableUiState`/`uiState` or `eventChannel`/`events` backing fields.
- Every ViewModel takes its `<Screen>Container` as a constructor parameter (through `BaseViewModel`) and reads its consumer-scoped dependencies from it; repositories still come from `DataContainer` via the companion `factory()`. Login, Main, and Register get new containers so construction is uniform.
- `AccountDetailContainer` takes `accountId` (the nav arg) as a constructor parameter.
- Screens still handle events with `EventsEffect`, which pairs with the base class's events API without per-screen glue.
- Existing ViewModel tests (`AccountDetailViewModelTest`, `HomeViewModelTest`, `InstitutionsViewModelTest`) pass with changes only to how the ViewModel is constructed.
- STYLE.md ("UI state", "Events", "ViewModel formatting", "UI transformers"), `.claude/skills/cream-viewmodel/SKILL.md`, and `docs/architecture.md` (containers table, consumer scope, runtime parameters) describe the new pattern; the skill's "CREAM-016 will…" forward reference is gone.
- No screen's visible behavior changes; the app builds and unit tests pass.

**Reconnaissance findings**

- `app/src/main/java/com/lucaskivi/cream/screens/*/…ViewModel.kt` — six ViewModels, each with its own `mutableUiState`/`uiState` pair and `update { }` calls. Only `InstitutionsViewModel` has an `eventChannel`/`events` pair (`Channel.BUFFERED` + `receiveAsFlow`); the other five have no events today.
- `MainViewModel` holds a sealed `MainUiState` (`MutableStateFlow<MainUiState>(MainUiState.Loading)`), not a data class with defaults.
- `HomeViewModel` computes its initial state from a constructor dependency (`uiTransformer.toProfileSectionData(authRepository.currentUser)`), so initial state isn't always a constant.
- `AccountDetailViewModel` takes `accountId` directly today; `AccountDetailViewModel.factory(dataContainer, accountId)` builds `AccountDetailContainer()` with no args.
- `HomeContainer`, `InstitutionsContainer`, `AccountDetailContainer` (`screens/<screen>/`) — each holds only a `uiTransformer`; factories build the container then unpack `container.uiTransformer` into the constructor. Login, Main, Register have no container.
- `app/src/main/java/com/lucaskivi/cream/ui/event/EventsEffect.kt` — `EventsEffect(events: Flow<T>, onEvent)`; used by `InstitutionsScreen`.
- Factory call sites: `HomeScreen.kt`, `InstitutionsScreen.kt`, `AccountDetailScreen.kt`, `LoginScreen.kt`, `RegisterScreen.kt`, `screens/main/MainNavGraph.kt`.
- Tests construct ViewModels with a mocked `uiTransformer` (e.g. `HomeViewModelTest.createViewModel()`); containers today build concrete transformers internally, so tests need some way to hand the ViewModel a container carrying a mock.
- `docs/architecture.md` lines ~43, 86–101 — says screen containers are built by the factory and shows the runtime-param pattern (already anticipates `AccountContainer(accountId = route.accountId)`).
- `.claude/skills/cream-viewmodel/SKILL.md` — template and "A screen with no consumer-scoped dependencies has no container…CREAM-016 will…" paragraph.
- `evals/style-reviewer/cases/viewmodel-clean/` and `viewmodel-violations/` — `FixtureViewModel` fixtures encode the current `ViewModel()` + own `mutableUiState` pattern; a style reviewer applying the updated STYLE.md may flag them.
- Anchors: containers/EventsEffect last touched by `75550ab` (Account detail screen), `2c8ff7a` (architecture + containers), `ebacad7` (Institutions screen); skill by `6af0166`, `2c8ff7a`; spec added `7759c37`. Depends on CREAM-004 (`docs/specs/…/CREAM-004-institutions-screen.md`), which introduced events.

**Clarifications**

- Spec scope names STYLE.md and the `cream-viewmodel` skill; `docs/architecture.md` also documents the container/factory pattern and would go stale, so it's included in the AC above. Whether the style-reviewer eval fixtures should be updated is left to `/plan`.
- Implementation questions deferred to `/plan`: how ViewModels with no events fit a base that holds events; how sealed and dependency-derived initial state are supplied to the base; how tests supply a container carrying mocked transformers (container interface, constructor params, or otherwise); the exact `update`/send API the base exposes and how `EventsEffect` pairs with it.

</details>

<details><summary>Plan</summary>

### Goal

One generic `BaseViewModel` owns the UI-state and events plumbing; every ViewModel takes its `<Screen>Container` (consumer-scoped deps + runtime args) directly, plus repositories from `DataContainer`. Docs, skill, and style-reviewer fixtures describe the new pattern. No behavior change.

### Approaches considered

**Test seam for containers (how tests hand the ViewModel a container carrying mocks)**

1. **Container constructor params with production defaults** (chosen) — `class HomeContainer(val uiTransformer: HomeUiTransformer = HomeUiTransformer())`. Factory calls `HomeContainer()`; tests call `HomeContainer(uiTransformer = mockTransformer)`. Objects are still only built in containers; no new types; tests keep `confirmVerified(uiTransformer)` unchanged.
2. Interface + `<Screen>ContainerImpl`, like the datasource containers. Rejected: doubles the type count for six screens; the datasource interface exists to enforce a module boundary, which screen containers (same module, same package) don't have.
3. `mockk<HomeContainer>()` of the concrete class. Rejected: mocks a plain holder, adds stubbing noise to every test, and hides construction drift.

**ViewModels without events**

1. **One base, `Nothing` as the event type for screens with no events** (chosen) — uniform base; `events: Flow<Nothing>` is inert and never collected.
2. Two bases (`BaseViewModel` + `EventfulViewModel`). Rejected: extra hierarchy for one channel field.

**Initial state** — passed as a base constructor argument (`initialUiState`), computed in the subclass's super-call from its constructor params (covers Home's dependency-derived state and Main's sealed state). Rejected an abstract `initialUiState()`: calling an open member from a base constructor runs before subclass init.

### Structural considerations

- **Placement:** `app/src/main/java/com/lucaskivi/cream/ui/viewmodel/BaseViewModel.kt`, beside `ui/event`, `ui/format`. Stays in `:app`; no layer change.
- **Contract:**

  ```kotlin
  abstract class BaseViewModel<C : Any, S, E>(
      protected val container: C,
      initialUiState: S,
  ) : ViewModel() {
      private val eventChannel = Channel<E>(Channel.BUFFERED)
      val events: Flow<E> = eventChannel.receiveAsFlow()
      private val mutableUiState = MutableStateFlow(initialUiState)
      val uiState: StateFlow<S> = mutableUiState.asStateFlow()
      protected suspend fun sendEvent(event: E)          // eventChannel.send
      protected fun updateUiState(transform: (S) -> S)   // mutableUiState.update
  }
  ```

  Type params follow the natural order container → state → events (events last, often `Nothing`), not alphabetical. `C : Any`, no marker interface (YAGNI). Full KDoc per STYLE.md; KDoc describes contract (buffered, delivered once, waits for a collector), not the Channel.
- **Subclass shape:** `class HomeViewModel(private val authRepository, container: HomeContainer, private val institutionRepository) : BaseViewModel<HomeContainer, HomeUiState, Nothing>(container = container, initialUiState = HomeUiState(profile = container.uiTransformer.toProfileSectionData(authRepository.currentUser)))`. Constructor params alphabetical (`container` slots in). `container` is a plain param (base holds the `protected val`). Consumer-scoped deps read as `container.uiTransformer`; no per-VM `uiTransformer` alias property. Reads of current state use `uiState.value`.
- **Containers:**
  - `HomeContainer`, `InstitutionsContainer`: `uiTransformer` moves to a constructor `val` with its current construction as default.
  - `AccountDetailContainer(val accountId: String, val uiTransformer: AccountDetailUiTransformer = AccountDetailUiTransformer(...))`. `AccountDetailViewModel` drops its `accountId` param and reads `container.accountId`. Factory signature unchanged: `factory(dataContainer, accountId)` builds `AccountDetailContainer(accountId = accountId)`.
  - New empty `LoginContainer`, `MainContainer`, `RegisterContainer` (one file each in their screen package, KDoc saying they hold the screen's consumer-scoped dependencies, none yet).
  - Container params with defaults are the test seam; the production path never passes them.
- **Factories:** keep the existing `ViewModelProvider.Factory` object shape; each builds `<Screen>Container(...)` and passes `container = container` with repositories from `dataContainer`. Factory signatures unchanged, so no screen/call-site edits. (Not folding factories into a shared helper: out of the ticket's "state and events" scope, and it would rewrite the skill template's core for no requested gain.)
- **EventsEffect:** unchanged. The base exposes `events: Flow<E>`, so `EventsEffect(viewModel.events) { … }` already pairs with no glue. Rejected an overload taking the ViewModel: couples `ui/event` to `ui/viewmodel` to save one property access.
- **PHAME:** hierarchy unchanged (`:app` only). Abstraction: the base holds only plumbing every VM shares. Encapsulation: backing fields become `private` in the base, mutation only via `protected` helpers; `container` is `protected`, not public.

### Implementation plan

- [x] Add `ui/viewmodel/BaseViewModel.kt` per the contract above.
- [x] Containers: convert `HomeContainer`, `InstitutionsContainer`, `AccountDetailContainer` to constructor-param form (add `accountId` to AccountDetail); add `LoginContainer`, `MainContainer`, `RegisterContainer`. Container KDoc documents constructor properties via `@property`; keep the "Built by … factory, lives as long as the ViewModel" line.
- [x] Move each ViewModel onto `BaseViewModel` (AccountDetail, Home, Institutions, Login, Main, Register): delete `mutableUiState`/`uiState`/`eventChannel`/`events`, replace `mutableUiState.update` → `updateUiState`, `eventChannel.send` → `sendEvent`, `uiTransformer.` → `container.uiTransformer.`; add `container` param + `@param container` KDoc; update factory to build the container and pass it. Remove now-unused imports. Event type `Nothing` for all but Institutions (`InstitutionsEvent`). Main passes `initialUiState = MainUiState.Loading`.
- [x] Tests: in the three `*ViewModelTest.createViewModel()` helpers only, pass `container = <Screen>Container(uiTransformer = uiTransformer)` (AccountDetail: `accountId = ACCOUNT_ID` on the container instead of the VM). No other test edits.
- [x] STYLE.md:
  - "Backing properties": keep the `mutableX`/`x` rule; note ViewModels inherit theirs from `BaseViewModel` and don't declare them; swap the example off `LoginUiState` to a neutral type.
  - "ViewModel formatting": example extends `BaseViewModel<FooContainer, FooUiState, Nothing>` with the multi-line super call.
  - "UI state" example: `BaseViewModel` + `initialUiState`, `updateUiState { it.copy(…) }`; "Who creates it?" defaults are the `initialUiState` passed to the base.
  - "Events": base exposes `events`; send with `sendEvent`; screens with no events use `Nothing`; `EventsEffect(viewModel.events)` example kept.
  - "UI transformers": constructed by the screen container, read via `container.uiTransformer`; testing note: VM tests pass `<Screen>Container(uiTransformer = mock)`.
- [x] `.claude/skills/cream-viewmodel/SKILL.md`: pattern steps (every ViewModel extends `BaseViewModel`, takes its container; container holds consumer-scoped deps + runtime args, constructor params defaulting to real instances), templates for container and ViewModel, remove the "no container… CREAM-016 will…" paragraph, update key rules (transformer via container; tests pass a container with mocks; events via `sendEvent`).
- [x] `docs/architecture.md`: Containers table row for `<Screen>Container` (every ViewModel has one, possibly empty; holds consumer-scoped deps and runtime args; the ViewModel takes it directly); Consumer scope (provided via the screen container the ViewModel takes as a constructor param); Runtime dependencies (factory takes the runtime param and passes it to the container's constructor; ViewModel reads it from the container; fix the example to `AccountDetailContainer(accountId = accountId)`); Adding a dependency step 6 (drop "If the screen has none, add one").
- [x] Style-reviewer fixtures (decision: **update**, because the clean case asserts zero findings and would now fail against the new STYLE.md/skill, turning a correct reviewer into a false-positive regression):
  - `evals/style-reviewer/cases/viewmodel-clean/`: rewrite `FixtureViewModel` to extend `BaseViewModel<FixtureContainer, FixtureUiState, Nothing>`, add `FixtureContainer.kt` beside it, factory builds it. Still zero expected findings.
  - `evals/style-reviewer/cases/viewmodel-violations/`: leave the file (its planted violations still violate). Add `allowed` entries for findings the new rules now justify there: ViewModel extends `ViewModel()` instead of `BaseViewModel` / declares its own state backing field / takes no container (span lines 22–37). Keep "underscore backing property" expected (the `mutableX` rule stays). Re-check line numbers if nothing else changes (none should).

### Validation

- `./gradlew :app:testDebugUnitTest` — the three ViewModel tests and transformer tests pass; diff of test files limited to `createViewModel()` bodies.
- `./gradlew :app:assembleDebug` — builds.
- Grep: no `mutableUiState`/`eventChannel` under `app/src/main/.../screens`; every `*ViewModel` extends `BaseViewModel`; no `CREAM-016 will` in the skill.
- Optional (local, costs API): `python scripts/style-review/eval.py` on the two viewmodel cases.
- Manual smoke (if a device is available): login, home, institutions link/refresh, account detail open — unchanged.

### Related code

- `app/src/main/java/com/lucaskivi/cream/screens/*/*ViewModel.kt` — the six ViewModels to move.
- `app/src/main/java/com/lucaskivi/cream/screens/{home,institutions,accountdetail}/*Container.kt` — become constructor-param containers.
- `app/src/main/java/com/lucaskivi/cream/ui/event/EventsEffect.kt` — unchanged; consumer of `events`.
- `app/src/test/java/com/lucaskivi/cream/screens/*/*ViewModelTest.kt` — `createViewModel()` only.
- `STYLE.md`, `.claude/skills/cream-viewmodel/SKILL.md`, `docs/architecture.md` — docs.
- `evals/style-reviewer/cases/viewmodel-{clean,violations}/` — fixtures.

### Impact

- No screen composable or factory signature changes; no `:data`/datasource changes. No overlap with CREAM-013 (datasource tests only).

</details>

<details><summary>Work notes</summary>

**Commit:** "Move ViewModels onto a BaseViewModel" on `refactor/base-view-model`. It is one commit: code, tests, docs, eval fixtures, and this campaign file.

**Deviations from the plan**
- **Added `BaseViewModelTest`** (`app/src/test/.../ui/viewmodel/`), which the plan didn't have. The test-quality reviewer pointed out that the existing `InstitutionsViewModelTest` OpenLink test (`events.first()` after `linkInstitution()`) would still pass with a rendezvous channel or a replaying SharedFlow. So nothing pinned the base's contract: an event sent before a collector exists arrives, events keep their order, and each is delivered only once. The test also pins the initial state and `updateUiState`. It is a new file, so the "existing tests change only in construction" rule still holds.
- **Reordered the `viewmodel-clean` fixture's functions alphabetically** (`hasUser`, `join`, then the new `startLoading`). The old order (`join` before `hasUser`) broke the declaration-order rule in a case that asserts zero findings. The fixture also gained `startLoading()` to show `updateUiState`.
- **`viewmodel-violations` allowed entries:** "extends ViewModel / no container" at lines 22–22 and "declares its own UI state backing fields" at 31–37. The fixture's Kotlin file is unchanged.
- **Wording of the empty containers' KDoc:** "It has none, so it is empty, but every ViewModel takes one." It used to say "none yet", which /simplify's quality reviewer called future-intent wording.

**Rejected alternatives**
- These were raised in review and skipped, because the plan already decided them:
  - Splitting into `BaseViewModel` plus an `EventViewModel`, so event-less screens don't carry an inert `Flow<Nothing>`.
  - A `NoContainer` object or a nullable `C` instead of empty containers.
  - Keeping `accountId` on the ViewModel instead of the container. The ticket puts it on the container.
- **Making containers `internal`** (PHAME reviewer): skipped. `:app` uses no `internal` anywhere, and the ViewModel constructors would then have to be `internal` too.

**Gotchas**
- **Shadowing:** in subclasses, `container` is both the constructor param (seen in `init` blocks and the super-call) and the inherited `protected val` (seen in methods). They are the same object and the type is the concrete container either way. Don't add `val` to the subclass param, or it redeclares the base property.
- **Home's initial state** is computed in the super-call, `container.uiTransformer.toProfileSectionData(authRepository.currentUser)`. That's why `HomeViewModelTest.setUp` stubs `authRepository.currentUser` and `toProfileSectionData(null)` before construction.
- **Factory signatures are unchanged.** Login, Main and Register factories switched from expression bodies to block bodies to build their container.
- **Local build setup:** a fresh worktree has no `app/src/google-services.json` or `local.properties` (both gitignored). Copy them from the main checkout or the build fails at `processDebugGoogleServices`.
- **eval.py** needs Python ≥ 3.10 (`/opt/homebrew/bin/python3.13`); the system `python3` 3.9 fails on `str | None`. It also reviews `HEAD`, so commit before running it.

**Validation**
- `./gradlew :app:testDebugUnitTest :app:assembleDebug`: green. The baseline was green before the change. `BaseViewModelTest` adds 5 tests, all passing.
- Review subagents: completeness PASS; style-reviewer no findings. Test quality flagged the missing base test, now added.
- /simplify: reuse and efficiency clean. Quality and PHAME raised only Low findings; the KDoc reword was applied and the rest skipped, as above.
- Grep: no `mutableUiState` or `eventChannel` under `screens/`, every `*ViewModel` extends `BaseViewModel`, and no "CREAM-016 will" remains in the skill.
- `eval.py --runs 1 viewmodel-clean viewmodel-violations`, run once after the change only:
  - clean passed with 0 false positives.
  - violations scored 79% recall with 0 false positives. The misses were companion KDoc (line 24) and line 42's parameters and expression body, all planted lines the change doesn't touch. It was a single run with no before-run, so variance can't be ruled out.
- No manual device smoke test.

**Soft spots / follow-ups**
- Login, Register and Main have no ViewModel tests. This predates the change.
- PHAME suggestion, out of scope: extract the Google credential plumbing in `LoginViewModel.signInWithGoogle` into a provider on `LoginContainer`.

- **Review round 2026-12-18** — https://github.com/lukekivi/C.R.E.A.M./pull/21. This overrides the Plan's `Nothing`-for-E and `BUFFERED`/suspending `sendEvent` decisions.
  - https://github.com/lukekivi/C.R.E.A.M./pull/21#discussion_r4978253137 — fixed — `Nothing` is no longer used as E. Every screen with no events gets its own empty `sealed interface <Screen>Event`. Updated the ViewModels, STYLE, SKILL, and the eval fixture.
  - https://github.com/lukekivi/C.R.E.A.M./pull/21#discussion_r4978388741 — fixed — dropped the "[Nothing] for [E]" line from the BaseViewModel KDoc.
  - https://github.com/lukekivi/C.R.E.A.M./pull/21#discussion_r4978387592 — fixed — the BaseViewModel KDoc now says only what the base holds and no longer describes subclasses.
  - https://github.com/lukekivi/C.R.E.A.M./pull/21#discussion_r4978371214 — fixed — cut every container's KDoc, plus the SKILL template's and the eval fixture's, to a one-line "what it is". It no longer covers why a container is empty, who builds it, or how long it lives. Lifetime guidance stays in SKILL step 4.
  - https://github.com/lukekivi/C.R.E.A.M./pull/21#discussion_r4978417784 — fixed — events now use `Channel.UNLIMITED` with a non-suspending `trySend`, so `handleLinkToken` no longer suspends. The ignored `ChannelResult` can only fail on a closed channel, and nothing closes it.
  - https://github.com/lukekivi/C.R.E.A.M./pull/21#discussion_r4978345510 — pushed back — containers stay `class`. A container holds dependencies and has no value semantics, and an empty one can't be a `data class`.
  - https://github.com/lukekivi/C.R.E.A.M./pull/21#discussion_r4908030466 — fixed — `AccountDetailViewModelTest.createViewModel` extracts `container` into a local val. The sibling helpers were already single-line.

</details>
