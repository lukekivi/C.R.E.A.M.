---
id: CREAM-019
title: Move the auth datasource conversion into a transformer
status: todo
created: 2026-12-20
depends-on: [CREAM-018]
---

`AuthDataSourceImpl` in `:remote-datasource` converts `FirebaseUser` into the cross-module `User` with a private `toDomainUser()` extension. STYLE.md's datasource transformer rule (and the line CREAM-018 adds atop the Transformers section) says that conversion belongs in a `<Feature>Transformer`, the way `InstitutionRemoteDataSourceImpl` uses `InstitutionTransformer`.

## Scope

- Add an `internal` `AuthTransformer` in `com.lucaskivi.cream.auth` with the `FirebaseUser` → `User` mapping.
- Inject it through `AuthDataSourceImpl`'s internal constructor; the remote datasource container passes the real one.
- Add `AuthTransformerTest`, mocking `FirebaseUser`.

## Out of scope

- An `AuthDataSourceImpl` test. None exists today, and mocking `FirebaseAuth` tasks is its own piece of work.
- Changing auth behavior.

## Done when

- `AuthDataSourceImpl` has no private conversion; every call site goes through `AuthTransformer`.
- `AuthTransformerTest` covers the mapping, including null `displayName` and `email`, and the `:remote-datasource` tests pass.
