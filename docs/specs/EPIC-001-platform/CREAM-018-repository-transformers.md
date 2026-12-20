---
id: CREAM-018
title: Add repository transformers
status: done
created: 2026-12-20
---

Repository impls convert datasource models into domain models with private extension functions, e.g. `toDomainUser()` in `AuthRepositoryImpl`. Those conversions are tested only through the impl, and their cases clutter the impl tests.

Give repositories the transformer pattern that datasources and screens already have: a `<Feature>RepositoryTransformer` per repository that needs one. A repository transformer takes state the repository doesn't own (datasource results and models) and turns it into state the repository owns (domain models, the state it exposes). Conversions between a repository's own private state, such as `toRefreshStatus()` and `toSyncOutcome()` in `InstitutionRepositoryImpl`, stay private extensions.

## Scope

- Add a "Repository transformers" section to STYLE.md's Transformers rules: what goes in one (the rule above), its name, how `DataContainer` builds and injects it, and how it's tested.
- Move the conversions in `AuthRepositoryImpl` and `InstitutionRepositoryImpl` that the rule covers into transformers.
- Add a test for each transformer; make the impl tests mock it.

## Out of scope

- Datasource and UI transformers.
- Changing repository behavior.

## Done when

- STYLE.md says what belongs in a repository transformer.
- Every repository conversion the rule covers lives in a transformer with its own test.
- Repository impl tests mock their transformers, and the `:data` tests pass.
