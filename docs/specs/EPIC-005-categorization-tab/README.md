---
id: EPIC-005
title: Categorize transactions by hand in a Categorization tab
status: todo
created: 2026-12-20
depends-on: [EPIC-008]
---

Give the user one place to turn uncategorized transactions into categorized ones. A new Categorization tab on Home lists the transactions that still need a category and lets the user pick one, and the choice is saved. Nothing is suggested yet: every transaction starts uncategorized and the user does all the work. This epic exists to get the screens and the review flow right before any tool starts proposing categories.

Categorization is the worst chore in budgeting apps, so the flow is built from the start around the shape it will have once suggestions exist: transactions grouped by how sure the app is, then reviewed one group at a time. Until [EPIC-006](../EPIC-006-deterministic-categorization/README.md) lands, everything sits in the "No idea" group.

The work runs in three steps, each one or more tickets:

1. Build the UI against fake data.
2. Show the user's real uncategorized transactions in it.
3. Save the user's category choices through the backend storage from [EPIC-008](../EPIC-008-category-choice-storage/README.md).

Steps 1 and 2 do not need EPIC-008 and can start alongside it.

## Scope

- Home becomes a tabbed screen. The existing content is one tab and Categorization is the other, with a badge counting transactions that need a category.
- `app/.../screens/categorization/`: the tab (group summary), the list of transactions in a group, and the screen for categorizing one transaction.
- The groups Certain, Maybe, No idea, and Approved are all present in the UI. Certain and Maybe stay empty in this epic.
- `:core`: the category model.
- `:local-datasource`: the user-assigned category cached on a transaction, with a Room migration. Plaid's `category` stays untouched as raw data.
- `:data`: a `CategorizationRepository` that observes transactions needing a category, saves the user's choice remotely and then locally, and restores choices into the cache after sign-in.
- Review actions: pick a category, change an earlier choice, and undo the last choice.
- Pending transactions are skipped. They appear for categorization once they post, because Plaid gives the posted transaction a new ID.

## Out of scope

- The callables and the remote datasource that store choices. See EPIC-008.
- Any suggested category, and the action that pulls in suggestions. See EPIC-006 and [EPIC-007](../EPIC-007-inference-categorization/README.md).
- Splitting one transaction across categories.
- Budgets, reports, or anything else that consumes categories.
- Saving a choice while offline. A failed save is reported and the transaction stays uncategorized.

## Done when

- A signed-in user with linked Sandbox institutions sees a Categorization tab on Home whose badge counts their uncategorized, posted transactions.
- The tab shows the four groups with counts, and every uncategorized transaction is under No idea.
- Opening No idea lists its transactions, and picking a category for one moves it to Approved.
- A choice survives an app restart, a transaction re-sync, and signing out and back in.
- A failed save tells the user and leaves the transaction under No idea.
- An approved transaction can be given a different category, and the last choice can be undone.
- Account detail shows the user's category for a transaction that has one.

## Open questions

- **Which categories can the user pick from?** A choice needs a list to choose from. The options are a fixed list we write, Plaid's taxonomy, or categories the user creates and edits. The answer also decides whether the list lives in the app or on the backend.
- **Are transfer, income, and "ignore" categories**, or a separate kind of answer?
- **Empty groups.** Show Certain and Maybe while nothing can fill them, or hide them until EPIC-006?
- **Approved.** A fourth group on the tab, or a history screen reached from it?
- **Grouping by merchant.** Should the list group a merchant's transactions so that one choice categorizes all of them?
- **Tabs.** What the existing Home content is called as a tab, and whether Institutions becomes a tab too.
- **Undo.** Only the last choice, or a longer history?
