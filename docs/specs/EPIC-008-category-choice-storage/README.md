---
id: EPIC-008
title: Store categorized data on the backend without losing it
status: todo
created: 2026-12-20
---

Make the user's categorized data durable. It is the most expensive thing the app produces, because every item costs the user a decision, and it is the most important, because every visualization and financial inference depends on its quality. **Categorized data must never be lost.** That requirement governs every decision in this epic and outranks simplicity.

**What gets stored is not decided yet.** This epic starts with a design step, and its first deliverable is an ADR. The scope below is provisional until that ADR is accepted.

## Why the design comes first

The backend was built on the premise that the server keeps almost nothing and the device can always refetch from Plaid:

- [ADR 0001](../../decisions/0001-cursor-owned-by-caller.md) made `syncTransactions` a stateless proxy. The only thing in Firestore is `users/{uid}/items/{itemId}`, holding the Plaid access token and institution details. ADR 0001 considered mirroring transactions into Firestore and rejected it as doubled storage and more state to keep consistent.
- The local database is a cache. Signing out clears it (CREAM-006), and a `null` cursor rebuilds it from Plaid.
- `firestore.rules` denies all client access. Everything goes through callables.

That premise holds for Plaid's data, because Plaid can always send it again. It does not hold for categorized data, which exists nowhere else. The decisions above have to be reviewed with that in mind before anything is built, along with the functions plans ADR 0001 cites and the wire formats and known gaps in `functions/README.md`.

## Ways categorized data could be lost

The design has to answer each of these. The list is a starting point and the review should add to it.

- **Sign-out, reinstall, or a new device** clears the local cache. Anything only on the device is gone.
- **Relinking an institution.** Plaid transaction IDs belong to one Item. Disconnecting and relinking gives every transaction a new ID, so data keyed by transaction ID alone no longer matches anything. This epic keeps the data; matching it to the re-sent transactions is [EPIC-010](../EPIC-010-relinked-institution-choices/README.md).
- **Disconnecting an institution.** `disconnectInstitution` deletes the Item. Whether the categorized data for its transactions goes with it has to be a deliberate choice.
- **Plaid removing or replacing a transaction.** A sync can report a transaction as removed, and a pending transaction is replaced by a posted one with a new ID.
- **Plaid's history window.** Plaid returns a limited history. A categorized transaction older than the window cannot be refetched, so its category would point at nothing unless the transaction is stored too.
- **A failed or partial save.** The device believes a choice is saved when the backend never received it.
- **Overwrites.** A later write, a bug, or a second device replaces a choice with no record of the earlier one. Accepted for now: history is not kept, and backups are the guard.
- **Category changes.** A category is renamed, merged, or removed after transactions were assigned to it. The fixed list in EPIC-005 cannot change this way, but the later epic for user-made categories can. What is stored now must survive that: removing a category must never remove the choices that point at it.
- **Account deletion and backend mistakes.** Whether there is any backup or export outside the live collection.

## Scope (provisional)

- An ADR deciding what is stored, how it is keyed, who may write it, and how each loss case above is handled. It amends or supersedes ADR 0001 where they conflict.
- `functions/` and `firestore.rules`: the storage and its access path.
- `functions/README.md`: the new data and wire formats.
- The fixed category list, stored on the backend as a nested hierarchy: each category has an ID, a kind, and the subcategories it owns, each with its own ID.
- `:remote-datasource`: a categorization datasource, exposed from the remote container. It fetches the category list and saves and fetches choices.
- Contract fixtures for anything new on the wire, following CREAM-009.

## Out of scope

- The repository, the local cache, and the UI. See [EPIC-005](../EPIC-005-categorization-tab/README.md), the first consumer.
- Storing proposals. See [EPIC-006](../EPIC-006-deterministic-categorization/README.md).
- Recognising already-categorized transactions after an institution is relinked. See [EPIC-010](../EPIC-010-relinked-institution-choices/README.md), which matches on the stored copy. This epic only stores the copy in a shape that allows it.
- Backups: Firestore point-in-time recovery, a scheduled export, and an export the user can download. Follow-up work that must be done after these epics, because it is the last guard against losing categorized data.

## Done when

- An accepted ADR records what is stored and why, and states for each loss case above whether the data survives and how.
- A choice saved for one user is returned for that user and for no other, and an unauthenticated call is rejected.
- A choice survives sign-out and sign-in, a reinstall, and disconnecting the institution, each shown by a test or a written manual check.
- A stored choice carries a copy of its transaction, with the fields [EPIC-010](../EPIC-010-relinked-institution-choices/README.md) needs to match on.
- The app can fetch the category list, and a choice naming a category that is not in the list is rejected.
- The device never treats a choice as saved before the backend has confirmed it.
- The remote datasource is covered by tests against the contract fixtures.

## Open questions

- **A copy of the transaction is stored with each choice** (decided), so the record stands on its own when Plaid no longer returns the transaction. Uncategorized transactions are still not stored. The copy holds what [EPIC-010](../EPIC-010-relinked-institution-choices/README.md) needs to match on: Plaid's transaction ID, the institution and Item, the account's ID, name, and last four digits where Plaid gives them, the date, amount, currency, description, merchant, and Plaid's detailed category. The ADR settles the exact fields and confirms each against Plaid's docs.
- **A choice is found by Plaid's transaction ID** (decided), which is stable while the institution stays linked. Recognising the same transactions after a relink is deferred to [EPIC-010](../EPIC-010-relinked-institution-choices/README.md) (decided). Until then a relink loses nothing, because the stored choices are complete, but the re-sent transactions show up as uncategorized.
- **The app writes through callables** (decided), as it does today. The server rejects a bad category, and the app marks a choice saved only once the server confirms.
- **History is not kept** (decided). The backend stores only the current category for a transaction. A change replaces it.
- **Where a category came from is not stored** (decided). The backend does not record whether the user picked it unprompted or approved a suggestion, or which tool suggested it. The reasons text from EPIC-006 is not stored either; it stays on the device.
- **Disconnecting an institution keeps its categorized data** (decided).
- **The category list lives on the backend from the start** (decided). EPIC-005's fixed list is stored there and fetched by the app, each category with its ID and its kind (spending, income, or transfer), so a save can be checked against it and the later epic for user-made categories adds to the same place. The list is a constant on the backend that every user starts with as their default, and the app fetches it through its own callable.
- **A choice refers to its category by ID** (decided), never by name, so a rename cannot orphan it. The ID never changes and is never reused. Stored choices outlive the list they were made from.
- **A stored record holds both the category and the subcategory** (decided), with the subcategory empty when the user picked only a category. The two are a nested hierarchy: a category owns its subcategories, a subcategory belongs to exactly one category, and the record nests the subcategory inside its category in the same way the list does. The server rejects a subcategory that its category does not own.
- **A category is never deleted from the backend, only retired** (decided, good for now), so an old choice always resolves. Everything else about removing categories belongs to the later epic.
- **Backup is follow-up work, outside these epics** (decided). It must not be forgotten: Firestore point-in-time recovery, a scheduled export, and possibly an export the user can download.
- **The backend will read this data itself** (decided), for the remote LLM and later reports, so it is stored in a shape the backend can query.
