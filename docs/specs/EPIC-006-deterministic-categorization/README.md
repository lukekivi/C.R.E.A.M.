---
id: EPIC-006
title: Propose categories with deterministic rules
status: todo
created: 2026-12-20
depends-on: [EPIC-005]
---

Stop making the user categorize everything by hand. The Categorization tab gets an action that pulls in transactions needing a category and runs rule-based tools over them. Each result is a proposal sorted by how sure the app is, and the user approves, changes, or rejects it. This epic introduces the proposal pipeline that every later tool plugs into, including the LLM categorizer in [EPIC-007](../EPIC-007-inference-categorization/README.md).

## Concepts

- **Proposal.** A suggested change that waits for the user's decision. It has a kind, the transactions it concerns, a source (which tool produced it), a confidence bucket, and a status. This epic ships one kind: assign a category to a transaction. The kind is a sealed type so that other features add their own, for example "this Venmo credit repays that dinner" from the paid-the-bill idea, and reuse the same queue, buckets, and review screens.
- **Confidence bucket.** `CERTAIN`, `MAYBE`, or `NO_IDEA`. A proposer reports its bucket; the pipeline does not compare raw scores across tools. A transaction no proposer can place stays in `NO_IDEA` for manual review, as in [EPIC-005](../EPIC-005-categorization-tab/README.md).
- **Status.** `PENDING`, `APPROVED`, or `REJECTED`. Approving writes the category to the transaction as the user's choice, which no proposer overwrites.
- **Proposer.** A tool that turns transactions into proposals. Proposers run in a fixed order and the first one to answer above `NO_IDEA` wins.

## Scope

- `:core`: the proposal, proposer, and confidence models.
- `:data`: the pipeline in `CategorizationRepository` that finds transactions needing a proposal, runs the proposers, and persists the results.
- `:local-datasource`: proposal storage.
- A proposer that maps Plaid's category to the starter category set.
- A proposer that reuses the user's past choices: a merchant the user has already categorized is proposed as `CERTAIN`.
- `app/.../screens/categorization/`: the pull-in action, proposals shown in the Certain and Maybe groups with their source, approve and reject on a proposal, and approving a whole group at once.
- An amendment to [ADR 0002](../../decisions/0002-pluggable-transaction-categorization.md), whose interface has no confidence and which allows only one active categorizer.

## Out of scope

- The LLM categorizer and the `:inference-datasource` module.
- Paid-the-bill and any other non-categorization proposal kind. This epic only leaves room for them.
- Rules the user writes or edits.
- Running the pipeline in the background after a sync. The pull-in action is the only trigger.

## Done when

- Pulling in on the Categorization tab fills Certain and Maybe with proposals, each showing its suggested category and which tool produced it.
- A proposal can be approved, changed to another category, or rejected, and a whole group can be approved in one action.
- Categorizing a merchant once makes the next pull-in propose that category as Certain for the same merchant.
- Pulling in twice creates no duplicate proposals and never changes a transaction the user has already decided.
- Adding a proposer is one new class and one line where proposers are listed, shown by the second proposer's PR.
- Adding a proposal kind requires no change to the queue, the groups, or the group list, and this is written down for the paid-the-bill work to build on.

## Open questions

- **Does pull-in also sync from Plaid**, or only process transactions already synced to the device?
- **Are proposals stored on the backend?** They can be recomputed, but rejections cannot, and a recomputed proposal would come back after a rejection.
- **Rejected proposals.** Does the transaction drop to No idea, or does the next proposer get a turn?
- **Plaid mapping confidence.** Certain or Maybe? Reserving Certain for merchants the user has already decided keeps "approve all" safe.
- **Merchant matching.** What identifies "the same merchant" when Plaid returns no merchant name?
- **Auto-approval.** Should Certain proposals be approved without review, as a setting?
- **Proposal shape.** Should it be settled together with the paid-the-bill work before tickets are written?
