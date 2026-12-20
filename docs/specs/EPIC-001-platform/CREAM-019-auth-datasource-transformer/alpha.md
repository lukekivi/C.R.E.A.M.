## 🤖 kivi-sdlc · Campaign Alpha

**Stage:** recon ✓ · plan ✓ · work ✓ · **PR:** https://github.com/lukekivi/C.R.E.A.M./pull/27

**Summary:** Shipped in PR #27. `AuthDataSourceImpl`'s private `FirebaseUser.toDomainUser()` is now an `internal` `AuthTransformer.toUser`, injected through the impl's internal constructor and built by `RemoteDataSourceContainerImpl`. `AuthTransformerTest` covers it, and `AuthDataSourceImplTest` (added in review at the user's request) covers the impl's hand-off. No behavior change.

<details><summary>Recon</summary>

**Acceptance criteria**

- `AuthTransformer` is an `internal` class in `com.lucaskivi.cream.auth` (`:remote-datasource`) holding the `FirebaseUser` → `com.lucaskivi.cream.model.User` mapping (`displayName`, `email`, `uid`).
- `AuthDataSourceImpl` takes it through its `internal constructor`; `RemoteDataSourceContainerImpl` passes a real one, as it does `InstitutionTransformer`.
- `AuthDataSourceImpl` has no private conversion left; all five call sites (`authStateFlow`, `currentUser`, `createUserWithEmail`, `signInWithEmail`, `signInWithGoogle`) go through the transformer.
- `AuthTransformerTest` (mocking `FirebaseUser`) covers the mapping, including null `displayName` and null `email`.
- Auth behavior unchanged; `./gradlew :remote-datasource:testDebugUnitTest` passes.

**Reconnaissance findings**

- `remote-datasource/src/main/java/com/lucaskivi/cream/auth/AuthDataSourceImpl.kt` — private `FirebaseUser.toDomainUser()` at the bottom of the class; used 5×. Constructor is already `internal` with one param (`firebaseAuth`). Its KDoc says "Instantiate via [authDataSource]", which looks stale (the container constructs it) — noted only, not in scope unless `/plan` folds it in.
- `remote-datasource/src/main/java/com/lucaskivi/cream/remote/RemoteDataSourceContainerImpl.kt` — builds `AuthDataSourceImpl(firebaseAuth = FirebaseAuth.getInstance())`; already passes `transformer = InstitutionTransformer()` to the institution impl, the pattern to mirror.
- `remote-datasource/src/main/java/com/lucaskivi/cream/institution/InstitutionTransformer.kt` + `remote-datasource/src/test/java/com/lucaskivi/cream/institution/InstitutionTransformerTest.kt` — reference transformer and test.
- `STYLE.md` § Transformers / Datasource transformers (~L575–587) — the rule this ticket applies; the lead line (from CREAM-018, PR #26) says datasource impls keep conversions in transformers. The subsection's wording is about "raw payloads (callable responses, API bodies)"; a `FirebaseUser` SDK object is covered by the lead line, no STYLE.md change is in scope.
- `remote-datasource/build.gradle.kts` — MockK, JUnit Jupiter, coroutines-test already on the test classpath. No existing test mocks `FirebaseUser`; there is no `AuthDataSourceImplTest` (out of scope per ticket).
- Recent commits on the auth/container files: `22816e6`, `2c8ff7a`, `e3adc44` (internal constructors + MockK tests); no ticket keys. Depends-on CREAM-018 is merged (`e2bf45e` on main).

</details>

<details><summary>Plan</summary>

**Goal**

Move the `FirebaseUser` → `User` conversion out of `AuthDataSourceImpl` and into a tested `AuthTransformer` that is injected like `InstitutionTransformer`. Auth behavior does not change.

**Approaches considered**

- *Internal `AuthTransformer` class injected through the impl's constructor* (chosen). This is what STYLE.md § Transformers requires: its lead line says datasource impls keep their conversions in transformers. It mirrors `InstitutionTransformer`, and a future `AuthDataSourceImplTest` will be able to mock it.
- *A shared `internal` extension function (`FirebaseUser.toUser()`)*: rejected. The lead line limits the extension-function option to places outside datasource impls, repository impls and screens, and an impl test couldn't mock it.

**Structural decisions**

- `internal class AuthTransformer` in `com.lucaskivi.cream.auth` (`:remote-datasource`), with one method, `fun toUser(firebaseUser: FirebaseUser): User` (`com.lucaskivi.cream.model.User`). It is named `to<Target>`, matching `AuthRepositoryTransformer.toUser`. The class KDoc follows `InstitutionTransformer`'s.
- `AuthDataSourceImpl internal constructor(firebaseAuth: FirebaseAuth, transformer: AuthTransformer)`. Parameters are alphabetical, with `transformer` last.
- Impl KDoc: add `@param transformer Converts Firebase users into domain models.` (or similar). Since this KDoc is being edited anyway, drop the stale "Instantiate via [authDataSource]…" sentence (there is no such function), so it matches `InstitutionRemoteDataSourceImpl`'s KDoc.
- `RemoteDataSourceContainerImpl` passes `transformer = AuthTransformer()` inline, the same way the institution impl gets `InstitutionTransformer()`.
- Call sites: delete the private `toDomainUser()`. `authStateFlow` and `currentUser` become `?.let { transformer.toUser(it) }`. `createUserWithEmail`, `signInWithEmail` and `signInWithGoogle` become `transformer.toUser(… .user!!)`. Keep the `!!` and the `catching` wrapping so failure behavior stays the same.
- No STYLE.md change. The CREAM-018 lead line already covers SDK objects.

**Test strategy**

- New `remote-datasource/src/test/java/com/lucaskivi/cream/auth/AuthTransformerTest.kt` with `private val transformer = AuthTransformer()` and `@Nested inner class ToUser`. Use Setup/Test/Verify sections, with an `expected` `User` val.
  - `maps display name, email, and uid`: `mockk<FirebaseUser>` with `every { displayName }`, `email` and `uid` stubbed. Assert against `expected`.
  - `keeps null display name and email`: stub `displayName` and `email` to return null. Assert against `expected` with null fields.
- No `confirmVerified`. The `FirebaseUser` mock only stands in for a data value and is not a collaborator (STYLE § Confirm verified).
- No `AuthDataSourceImplTest`; the ticket puts it out of scope.

**Implementation tasks**

- [x] Add `AuthTransformer` and `AuthTransformerTest`.
- [x] Inject the transformer into `AuthDataSourceImpl`: update the constructor and KDoc, route all 5 call sites through it, and delete `toDomainUser()`.
- [x] Have `RemoteDataSourceContainerImpl` pass `AuthTransformer()`.

**Related code**

- `remote-datasource/src/main/java/com/lucaskivi/cream/auth/AuthDataSourceImpl.kt`: the conversion moves out of here, and its constructor and KDoc change.
- `remote-datasource/src/main/java/com/lucaskivi/cream/remote/RemoteDataSourceContainerImpl.kt`: builds the impl.
- `remote-datasource/src/main/java/com/lucaskivi/cream/institution/InstitutionTransformer.kt` and `InstitutionRemoteDataSourceImpl.kt`: the transformer, injection and KDoc precedent.
- `remote-datasource/src/test/java/com/lucaskivi/cream/institution/InstitutionTransformerTest.kt`: the test-shape precedent.
- `remote-datasource/src/main/java/com/lucaskivi/cream/model/User.kt`: the target type.
- `STYLE.md` § Transformers, § Tests, § Confirm verified, § Declaration order.

**Validation**

- `./gradlew :remote-datasource:testDebugUnitTest` passes.
- Run the repo's lint/static-analysis task, if one is configured.
- Style review against STYLE.md is clean.
- Auth behavior is unchanged: the mapping is identical and the call-site semantics (`!!`, `catching`, null propagation) are preserved.

**Open questions**

- None.

</details>

<details><summary>Work notes</summary>

- **Shipped**: branch `refactor/auth-datasource-transformer`, PR https://github.com/lukekivi/C.R.E.A.M./pull/27. Commits:
  - `11be3ab` Move the auth datasource conversion into a transformer: `AuthTransformer`, impl injection + KDoc, container wiring, `AuthTransformerTest`.
- **Decisions**:
  - Single code commit: transformer, its only caller and its test can't stand apart (contributing.md "ships with its first caller").
  - Test builds the `FirebaseUser` mock via a private `firebaseUser(displayName, email, uid)` helper (`mockk { every { this@mockk.x } returns x }`), no KDoc on it; no `tearDown`/`confirmVerified` since the mock is a data stand-in, not a collaborator.
  - Test names mirror `AuthRepositoryTransformerTest` (`keeps a null display name and email`, `maps display name, email, and uid`), alphabetical.
- **Deviations from plan**: the three suspend call sites bind `val firebaseUser = … .user!!` then call `transformer.toUser(firebaseUser)` instead of `transformer.toUser(… .user!!)` inline; mirrors `InstitutionRemoteDataSourceImpl`'s `val response = …; transformer.toX(response)`. Still inside `catching`, so NPE behavior is unchanged. Otherwise as planned.
- **Validation**:
  - `./gradlew :remote-datasource:testDebugUnitTest` green (27 tests, 2 new), `:remote-datasource:lintDebug` green, `:data:testDebugUnitTest` green.
  - `:app:compileDebugKotlin -x processDebugGoogleServices` green (worktree has no `google-services.json`; plain `:app` build fails on that, environmental).
  - Review agents: completeness PASS, test quality PASS, style reviewer no findings. /simplify (reuse, quality, efficiency, PHAME) all clean.
- **Soft spots**:
  - `AuthDataSourceImplTest` (added after the PR opened, at the user's request) mocks `FirebaseAuth` and `AuthTransformer`; the five call sites' hand-off is verified. `signInWithGoogle` needs `mockkStatic(GoogleAuthProvider::class)`; `authStateFlow` fires the captured listener inside `addAuthStateListener`, so `first()` also checks the listener is removed on close.
  - Null test nulls `displayName` and `email` together; no mixed case (test reviewer: minor, not blocking).
  - Kept `?.let { transformer.toUser(it) }` over `?.let(transformer::toUser)` (quality-review nit) to match the plan's wording.
- **Follow-ups**: none.

</details>
