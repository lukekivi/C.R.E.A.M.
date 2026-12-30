---
id: EPIC-010
title: Keep categories when an institution is relinked
status: todo
created: 2026-12-30
depends-on: [EPIC-008]
---

Stop the user from categorizing the same transactions twice. When an institution is disconnected and linked again, Plaid sends its transactions back under new IDs, so the app sees them as uncategorized even though [EPIC-008](../EPIC-008-category-choice-storage/README.md) still holds the user's choices for them. This epic recognises those transactions and carries the earlier choices over.

**This is a placeholder.** The scope is not designed yet. EPIC-008 stores a copy of the transaction with each choice so that this epic has what it needs to match on.

## Scope (provisional)

- Recognising a re-sent transaction as one the user already categorized, by matching it against the stored copies.
- Carrying the earlier category over to it.
- Avoiding a relink where possible, by repairing a broken connection in place of creating a new one.

## Out of scope

- Storing the choices and the transaction copies. See [EPIC-008](../EPIC-008-category-choice-storage/README.md).

## Done when

- After an institution is disconnected and linked again, the transactions the user had already categorized show their earlier categories.
- A transaction that only resembles an earlier one is not given its category.

## Open questions

- **What is matched on?** The starting idea is an exact match on account, date, amount, and description. Account IDs change on a relink too, so the account would be matched by institution, name, and last four digits. Each field needs checking against Plaid's docs.
- **Transactions that look identical.** Two charges with the same account, date, amount, and description cannot be told apart. The starting idea is to match by count, and to leave them for the user when their earlier categories differ.
- **Is the earlier category applied automatically, or proposed for the user to approve?**
- **Can a broken connection be repaired without a relink?** Plaid's update mode may keep the Item and its transaction IDs. This needs confirming in Plaid's docs.
- **Does this run on the device or the backend?**
