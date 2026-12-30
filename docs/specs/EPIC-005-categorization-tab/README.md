---
id: EPIC-005
title: Categorize transactions by hand in a Categorization tab
status: todo
created: 2026-12-20
depends-on: [EPIC-008]
---

Give the user one place to turn uncategorized transactions into categorized ones. A new Categorization tab on Home lists the transactions that still need a category and lets the user pick one, and the choice is saved. Nothing is suggested yet: every transaction starts uncategorized and the user does all the work. This epic exists to get the screens and the review flow right before any tool starts proposing categories.

Categorization is the worst chore in budgeting apps, so the flow is built from the start around the shape it will have once suggestions exist: transactions grouped by how sure the app is, then reviewed one group at a time. Until [EPIC-006](../EPIC-006-deterministic-categorization/README.md) lands, everything sits in the "No idea" group.

A group can be worked through in two ways:

- **Scan** is the zoomed-out view. It lists the group's transactions under their institution and account, so the user can see where each one came from, judge many at once, and categorize any one of them on its own.
- **Deck** is the zoomed-in view. It is a horizontal pager with one transaction per page, and in the ideal case one tap categorizes it and brings up the next.

The work runs in three steps, each one or more tickets:

1. Build the UI against fake data.
2. Show the user's real uncategorized transactions in it.
3. Save the user's category choices through the backend storage from [EPIC-008](../EPIC-008-category-choice-storage/README.md).

Steps 1 and 2 can start alongside EPIC-008. Until its category list can be fetched, the cards use a placeholder list.

## Scope

- Home becomes a tabbed screen with two tabs: Home, which holds the existing content, and Categorization. The Institutions screen stays as it is.
- `app/.../screens/categorization/`: the tab, with scan inside it, and the deck.
- The tab is one top-level view. At the top is a line about the transactions still to do, such as "$10,499 in uncategorized transactions! Let's get to it." Below it are the four groups, collapsed, in the order Certain, Maybe, No idea, Approved. Tapping a group expands it in place into its scan view, and more than one group can be expanded at once. The deck for a group can be started from the collapsed group and from inside the expanded one. All four are always shown; Certain and Maybe stay empty in this epic.
- Scan: the group's transactions under institution headings, then account headings, each with a count. Tapping a transaction pulls up its card alone, in the same pager the deck uses but holding only that card. Once it is categorized or dismissed, the user is back in scan at the same place.
- The card: one transaction with its institution and account shown, and the full category list as a scrolling list (a lazy column) to tap from. Scan and deck use the same card. Where EPIC-006 will show the reasons behind a suggestion, the card shows one line saying where the transaction stands, such as "No categorization mechanisms were applied."
- Deck: a horizontal pager over all the uncategorized transactions of one group (Certain, Maybe, or No idea), ordered by date. The user moves through the cards by swiping, in either direction. A category is chosen by tapping, and a choice brings up the next card. Approved has no deck.
- Categories: a fixed list of our own, the same for every user, stored on the backend and fetched by the app (see EPIC-008). Lucas supplies the list when the work needs it. It is every user's default, and stored choices will point at its categories for good, so it has to be a good list before it ships. Every category has a kind: spending, income, or transfer. The user cannot add to the list in this epic.
- Subcategories: a category can hold subcategories, such as Groceries inside Food. A choice is a category, optionally with one of its subcategories. The subcategory is never required, so picking only the category is always a complete choice. There are two levels and no deeper.
- Picking a subcategory: tapping a category that has subcategories immediately opens a pop-up menu of them, with a "none" option. "None" is pre-selected unless a suggestion matched one of the subcategories, in which case that one is. This is the starting point, not the final design.
- `:core`: the category model, with its subcategories.
- `:local-datasource`: the user-assigned category cached on a transaction, with a Room migration. Plaid's `category` stays untouched as raw data.
- `:data`: a `CategorizationRepository` that observes transactions needing a category, saves the user's choice remotely and then locally, and restores choices into the cache after sign-in.
- A transaction under Approved can be given a different category.
- Pending transactions are skipped. They appear for categorization once they post, because Plaid gives the posted transaction a new ID.

## Out of scope

- The callables and the remote datasource that store choices. See EPIC-008.
- Any suggested category, and the action that pulls in suggestions. See EPIC-006 and [EPIC-007](../EPIC-007-inference-categorization/README.md).
- Categories the user creates, renames, or removes. This will be its own epic, and those categories will be stored on the backend.
- Undoing the last choice in the deck. A future feature. Until then a wrong choice is fixed from Approved.
- A deck over one institution or account instead of a whole group.
- A richer description of the state at the top of the tab.
- Selecting several transactions in scan and giving them one category at once. Possibly later.
- Grouping a merchant's transactions so that one choice categorizes all of them. A future feature.
- Making Institutions a tab.
- Splitting one transaction across categories.
- Budgets, reports, or anything else that consumes categories.
- Saving a choice while offline. A failed save is reported and the transaction stays uncategorized.

## Done when

- A signed-in user with linked Sandbox institutions sees Home and Categorization tabs on Home.
- The Categorization tab states the total amount of uncategorized transactions and lists the four groups with counts, collapsed, with Approved last. Every uncategorized transaction is under No idea.
- Tapping No idea expands it in place and shows its transactions under their institution and account.
- Every card says that no categorization mechanism was applied to its transaction.
- The deck can be started from a collapsed group and from an expanded one. It pages through the group's uncategorized transactions by date, one per page, and swiping moves between them. Tapping a category saves it, moves the transaction to Approved, and shows the next one.
- The card lists every category, fetched from the backend, and any of them can be picked by scrolling to it.
- Tapping a transaction in the scan view shows only that transaction's card. Categorizing or dismissing it returns to scan at the same scroll position, and never advances to another card.
- A choice survives an app restart, a transaction re-sync, and signing out and back in.
- A failed save tells the user and leaves the transaction under No idea.
- An approved transaction can be given a different category.
- Account detail shows the user's category for a transaction that has one.

## Open questions

- **Transactions that are not spending.** A credit card payment, a salary payment, a transfer, a reimbursement, a refund, or money from selling something (paid through Venmo, say). These are as transparent as possible: each is answered with a category that names what it is, and none is hidden or ignored. Category names used in this epic are placeholders. Still to design, with care:
  - **Kinds of category** (decided for now): every category is spending, income, or transfer, and the kind decides how the transaction counts. To expand on later, including whether the kind orders the choices on the card.
  - **Refunds** (decided): a refund goes in the category of the original purchase and lowers the spending there. So a spending category can hold money coming in, and the card cannot assume money in means income.
  - **Reimbursements** (decided): treated like a refund. The repayment is given a spending category directly and lowers the spending there, whether or not the bill it repays was categorized correctly. Linking a repayment to its bill and tracking what is still owed belong to the paid-the-bill feature.
- **Does a subcategory's spending always roll up into its category?** Assumed yes.
- **A better category picker on the card.** The scrolling list is the starting point only. Search, ordering, and a short set of likely categories need their own design pass.
