## 🤖 kivi-sdlc · Campaign Alpha

**Stage:** recon ✓ · plan ✓ · work ✓

**PR:** https://github.com/lukekivi/C.R.E.A.M./pull/25

**Summary:** Shipped: `androidx.room` Gradle plugin (2.8.4, catalog alias `room`) applied in `:local-datasource` with `schemaDirectory("$projectDir/schemas")`, and the v1 `CreamDatabase` schema JSON committed. The Room schema-export warning is gone. No version bump or migration.

<details><summary>Recon</summary>

**Acceptance criteria**

- The `androidx.room` Gradle plugin is applied in `:local-datasource`, its version pinned to the `room` version (2.8.4) in `gradle/libs.versions.toml`.
- `room { schemaDirectory("$projectDir/schemas") }` is set in `:local-datasource`.
- `local-datasource/schemas/com.lucaskivi.cream.institution.CreamDatabase/1.json` is generated and committed.
- A `:local-datasource` build emits no Room schema-export warning.
- `exportSchema` is not set to `false` on `@Database`.
- No database version bump, migration, or destructive fallback is added (out of scope per the spec).

**Reconnaissance findings**

- `local-datasource/build.gradle.kts` — applies `android.library` and `ksp`; `room-compiler` runs via `ksp`; the Room plugin is not applied.
- `gradle/libs.versions.toml` — `room = "2.8.4"`; `[plugins]` has no Room alias.
- `build.gradle.kts` (root) — plugins are declared with `apply false`.
- `local-datasource/src/main/java/com/lucaskivi/cream/institution/CreamDatabase.kt` — `@Database(version = 1)`, `exportSchema` left at its default.
- `docs/decisions/0001-cursor-owned-by-caller.md` — local data is a rebuildable cache (a null cursor triggers a full resync); relevant to the deferred first-bump strategy, not to this PR.

</details>

<details><summary>Plan</summary>

### Goal

Room exports the v1 schema of `CreamDatabase` to `local-datasource/schemas/`, the JSON is committed as the start of a schema history, and `:local-datasource` builds with no Room schema-export warning. No behavior change.

### Approaches considered

1. **Room Gradle plugin (`androidx.room`) with `schemaDirectory`** (chosen). This is the documented Room path and what the spec prescribes. It wires the KSP schema arg per variant and tracks the directory as a task input/output.
2. `exportSchema = false` on `@Database`. Rejected: it silences the warning but gives up the schema history that future migrations need (spec Notes).
3. KSP arg `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`. **Fallback only**: use it if the plugin fails to configure under AGP 9 built-in Kotlin + KSP 2.3.12. It yields the same JSON at the same path without the plugin. If it is used, record why in Work notes.

### Structural considerations

- Build config only. Layering, modules and public API are unchanged, and `CreamDatabase.kt` is not edited (`exportSchema` already defaults to `true`).
- The plugin alias goes in the version catalog with `version.ref = "room"`, so the plugin, runtime and compiler share one version (2.8.4).
- The root `build.gradle.kts` declares the plugin `apply false`, like every other plugin there. Only `:local-datasource` applies it.
- The schema path `$projectDir/schemas` is per module, per the spec. Room writes `<dir>/com.lucaskivi.cream.institution.CreamDatabase/1.json`.
- No `androidTest` assets wiring and no `MigrationTestHelper`. Those belong to the change that first bumps the version.

### Implementation plan

- [x] `gradle/libs.versions.toml` `[plugins]`: add `room = { id = "androidx.room", version.ref = "room" }`.
- [x] Root `build.gradle.kts`: add `alias(libs.plugins.room) apply false`.
- [x] `local-datasource/build.gradle.kts`: add `alias(libs.plugins.room)` to `plugins {}`, and a top-level `room { schemaDirectory("$projectDir/schemas") }` block after `android {}`. Leave `ksp(libs.room.compiler)` as is.
- [x] Build to generate `local-datasource/schemas/com.lucaskivi.cream.institution.CreamDatabase/1.json`, and commit it.
- [ ] If the plugin fails to configure, revert the plugin edits and apply fallback 3 instead. Note it in Work notes. (not needed)

### Risks

- **Network needed:** the `androidx.room` Gradle plugin artifact is not in the local Gradle cache, so the first build must reach Google Maven. `pluginManagement` already includes `androidx.*` from `google()`.
- **AGP 9 compatibility unverified:** the Room plugin has not been tried with AGP 9.0.1 built-in Kotlin + KSP 2.3.12 (commit f664c2d moved to these versions). If it breaks configuration, use the KSP-arg fallback (approach 3).

### Validation

- `./gradlew :local-datasource:assembleDebug`: the output has no "Schema export directory was not provided" warning, and `1.json` exists.
- Run the build a second time: `git status` shows `1.json` unchanged (the export is stable).
- `./gradlew :local-datasource:testDebugUnitTest` and `./gradlew :app:assembleDebug` pass.
- `.gitignore` does not exclude `schemas/` (checked: it doesn't). The JSON shows up as a tracked addition.
- Grep: `exportSchema` is absent from `CreamDatabase.kt`, and the diff has no `version =` change or `fallbackToDestructiveMigration`.

### Related code

- `gradle/libs.versions.toml`: `room = "2.8.4"`. The new plugin alias goes here.
- `build.gradle.kts`: root plugin declarations (`apply false`).
- `local-datasource/build.gradle.kts`: applies `android.library` + `ksp` and runs `room-compiler` via `ksp`. The plugin and `room {}` block go here.
- `local-datasource/src/main/java/com/lucaskivi/cream/institution/CreamDatabase.kt`: `@Database(version = 1)`, whose schema gets exported. Not edited.
- `settings.gradle.kts`: `pluginManagement` `google()` content filter includes `androidx.*`, so the plugin resolves.

### Open questions

None.

</details>

<details><summary>Work notes</summary>

- The Room Gradle plugin configured cleanly under AGP 9.0.1 built-in Kotlin + KSP 2.3.12, so the KSP-arg fallback (`room.schemaLocation`) was not used. The plugin downloaded from Google Maven on the first build.
- Schema at `local-datasource/schemas/com.lucaskivi.cream.institution.CreamDatabase/1.json`, identityHash `e9d0bfd0…`. It has 3 entities (`linked_institution`, `financial_account`, `transaction`), FKs with CASCADE, and 2 indices. md5 was identical after a clean rebuild (`rm -rf local-datasource/build`), so the export is stable. The build log shows the `copyRoomSchemas` task and no Room or schema warnings.
- `CreamDatabase.kt` is not edited: `exportSchema` keeps its default (`true`), version stays 1, and there is no destructive fallback. The first-bump strategy and `MigrationTestHelper`/androidTest assets wiring are deferred to the change that bumps the version.
- Verified: `:local-datasource:assembleDebug`, `:local-datasource:testDebugUnitTest`, `:local-datasource:lintDebug` and `:data:testDebugUnitTest` all pass. `:app:assembleDebug` could not run in the worktree: `app/google-services.json` is gitignored and absent there, so `processDebugGoogleServices` fails. That is environmental and unrelated to this diff, since `:app` doesn't apply Room.
- Review: the completeness subagent (sonnet) returned PASS and confirmed `1.json` matches the entities. Test-quality review skipped because no tests were added or changed (build config only).
- Commit: one code commit, `9dc75cd` "Configure Room schema export".

</details>
