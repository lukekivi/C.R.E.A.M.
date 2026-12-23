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
- **Relinking an institution.** Plaid transaction IDs belong to one Item. Disconnecting and relinking gives every transaction a new ID, so data keyed by transaction ID alone no longer matches anything.
- **Disconnecting an institution.** `disconnectInstitution` deletes the Item. Whether the categorized data for its transactions goes with it has to be a deliberate choice.
- **Plaid removing or replacing a transaction.** A sync can report a transaction as removed, and a pending transaction is replaced by a posted one with a new ID.
- **Plaid's history window.** Plaid returns a limited history. A categorized transaction older than the window cannot be refetched, so its category would point at nothing unless the transaction is stored too.
- **A failed or partial save.** The device believes a choice is saved when the backend never received it.
- **Overwrites.** A later write, a bug, or a second device replaces a choice with no record of the earlier one.
- **Category changes.** A category is renamed, merged, or removed after transactions were assigned to it. The fixed list in EPIC-005 cannot change this way, but the later epic for user-made categories can. What is stored now must survive that: removing a category must never remove the choices that point at it.
- **Account deletion and backend mistakes.** Whether there is any backup or export outside the live collection.

## Scope (provisional)

- An ADR deciding what is stored, how it is keyed, who may write it, and how each loss case above is handled. It amends or supersedes ADR 0001 where they conflict.
- `functions/` and `firestore.rules`: the storage and its access path.
- `functions/README.md`: the new data and wire formats.
- The fixed category list, stored on the backend, each category with an ID and a kind.
- `:remote-datasource`: a categorization datasource, exposed from the remote container. It fetches the category list and saves and fetches choices.
- Contract fixtures for anything new on the wire, following CREAM-009.

## Out of scope

- The repository, the local cache, and the UI. See [EPIC-005](../EPIC-005-categorization-tab/README.md), the first consumer.
- Storing proposals. See [EPIC-006](../EPIC-006-deterministic-categorization/README.md).

## Done when

- An accepted ADR records what is stored and why, and states for each loss case above whether the data survives and how.
- A choice saved for one user is returned for that user and for no other, and an unauthenticated call is rejected.
- A choice survives sign-out and sign-in, a reinstall, and disconnecting and relinking the institution, each shown by a test or a written manual check.
- The app can fetch the category list, and a choice naming a category that is not in the list is rejected.
- The device never treats a choice as saved before the backend has confirmed it.
- The remote datasource is covered by tests against the contract fixtures.

## Open questions

- **What is stored?** Only transaction ID and category, a snapshot of the transaction with each choice, or every transaction? ADR 0001 rejected the last option for sync state; the reasons need weighing again for data that cannot be refetched.
- **What identifies a transaction across a relink?** Transaction ID does not. A snapshot of merchant, amount, date, and account could, but accounts get new IDs too.
- **Callables or direct Firestore access?** Callables match the existing rule. Opening the rules for this data would give offline writes and live updates, and would put durability in the Firestore SDK instead of our code.
- **Is history kept?** Only the current choice, or every change with its time and source, so that an overwrite can be undone?
- **Is the source of a choice stored with it?** That is, whether the user picked the category unprompted or approved a tool's suggestion, and which tool. The reasons text from EPIC-006 is not stored; it stays on the device.
- **What happens on disconnect?** Keep the categorized data, delete it, or ask?
- **The category list lives on the backend from the start** (decided). EPIC-005's fixed list is stored there and fetched by the app, each category with its ID and its kind (spending, income, or transfer), so a save can be checked against it and the later epic for user-made categories adds to the same place. The list is a constant on the backend that every user starts with as their default, and the app fetches it through its own callable.
- **A choice refers to its category by ID** (decided), never by name, so a rename cannot orphan it. The ID never changes and is never reused. Stored choices outlive the list they were made from.
- **What happens to choices when a category is removed?** Belongs to the later epic and needs a lot of thought there, but the stored shape here must allow an answer, such as keeping the removed category readable or sending its transactions back for review.
- **Is there a backup or export** outside the live collection?
- **Does the backend need to read this data itself** for future inference or reports, or is it only a store for the device?
