---
id: EPIC-006
title: Propose categories with deterministic rules
status: todo
created: 2026-12-20
depends-on: [EPIC-005]
---

Stop making the user categorize everything by hand. The Categorization tab gets an action that pulls in transactions needing a category and runs rule-based tools over them. Each result is a proposal sorted by how sure the app is, and the user approves it or picks a different category. This epic introduces the proposal pipeline that every later tool plugs into, including the LLM categorizers in [EPIC-007](../EPIC-007-inference-categorization/README.md) and [EPIC-009](../EPIC-009-remote-inference-categorization/README.md).

## Concepts

- **Proposal.** A suggested change that waits for the user's decision. It has a kind, the transactions it concerns, a source (which tool produced it), its reasons, a confidence bucket, and a status. This epic ships one kind: assign a category to a transaction. The kind is a sealed type so that other features add their own, for example "this Venmo credit repays that dinner" from the paid-the-bill idea, and reuse the same queue, buckets, and review screens.
- **Confidence bucket.** `CERTAIN`, `PLAUSIBLE`, or `UNCERTAIN`. A layer reports its bucket; the pipeline does not compare raw scores across tools. A transaction no layer can place is `UNCERTAIN` and waits for manual review, as in [EPIC-005](../EPIC-005-categorization-tab/README.md). These are the stored names. The user sees the groups as Certain, Maybe, and No idea.
- **Reasons.** Why the layer suggested what it did, written for the user, for example "You put Trader Joe's under Groceries 6 times". Every proposal carries at least one. The reasons come from the layer that produced the proposal, which may give several. When no layer was certain, the card also notes what the other layers suggested, for example "Your past choices suggested Snacks". The card shows one reason as a sentence and several as a bulleted list. Reasons are kept on the device after approval and stay visible on the Approved transaction. They are not sent to the backend, so they are gone after a sign-out or reinstall, and the transaction then shows its category without them. A transaction no layer could place keeps the line from EPIC-005, reworded to say that mechanisms ran and found nothing.
- **Status.** `PENDING` or `APPROVED`. There is no rejection: the user approves the proposal or picks a different category, and either way the result is the user's choice, which no layer overwrites. A proposal the user leaves alone stays pending.
- **Layer.** A tool that turns transactions into proposals. There are at most three, run in a fixed order: deterministic, on-device LLM, remote LLM. Only the layers the user has switched on run. The first to answer `CERTAIN` wins and the later layers are not asked. When none is certain, the proposal is the `PLAUSIBLE` from the last layer that gave one.
- **Deterministic layer.** One layer to the user, layered inside: it is made of several rules. Every rule runs on every transaction; none stops the others. The layer's bucket is the highest any rule gave. When rules give that bucket to different categories, the category from the rule listed first is proposed and the bucket is `PLAUSIBLE`, because rules that disagree cannot be certain. The card notes what each rule found, so the user sees the whole logic. It matters most, because it is the only layer that learns from the user's own choices.
- **Pull-in and re-categorize.** Pull-in runs the layers over net new transactions only, those no layer has seen. Re-categorize runs the switched-on layers again over transactions that are not certain, those in Maybe and No idea, and replaces their pending proposals. It is how the user reruns with a different tool. Neither touches a transaction the user has decided. Pull-in first fetches new transactions from the user's institutions, then runs the layers.
- **Tool settings.** The user decides which layers run, one switch per layer. Each layer declares a name, a short description, whether it is on by default, and whether it can run on this device. The default is the deterministic layer on, plus the on-device LLM where the device supports it. Later tools, such as a remote LLM, appear in the same list and are off until the user turns them on. Any combination can be on, including both LLMs. The settings are kept on the device only. Switching a tool off leaves its pending proposals in place.

## Scope

- `functions/`, `:remote-datasource`, `:core`, `:local-datasource`: Plaid's detailed category (`personal_finance_category`, primary and detailed) and Plaid's confidence in it are passed through `syncTransactions` and kept on the transaction. Today only the top level of Plaid's older category reaches the app.
- `:core`: the proposal, layer, and confidence models.
- `:data`: the pipeline in `CategorizationRepository` that finds transactions needing a proposal, runs the layers, and persists the results.
- `:local-datasource`: proposal storage and the tool settings.
- The deterministic layer, with these rules, listed in this order:
  - The user's past choices: a merchant the user has always put in one category is proposed in that category, as `CERTAIN` once the user has categorized it 5 times and as `PLAUSIBLE` before that.
  - Mixed merchants: when the user has put one merchant in several categories, the rule decides by amount. A gas station is the example: $30 is gas, $3 is candy. It takes the user's last 10 categorized charges at the merchant and, of those, the 5 closest in amount to the new charge. If all 5 share a category, that category is proposed as `CERTAIN`, with a reason such as "The 5 Shell charges closest to $3.19 were all Snacks". If they are mixed, the majority is proposed as `PLAUSIBLE`, and nothing is proposed when there is no majority. With fewer than 5 categorized charges at the merchant the rule uses what there is, and its answer is at most `PLAUSIBLE`.
  - Plaid's label: the rule learns which of the user's categories go with each of Plaid's detailed categories, from the user's own choices, and proposes on that basis, with a reason such as "You put 14 charges Plaid calls Groceries under Groceries". It works for a merchant the user has never seen. It proposes once the user has made 5 matching choices under that Plaid category, and its answer is at most `PLAUSIBLE`. There is no hand-written table from Plaid's categories to the app's, because the app's list changes.
  - Subcategories: every rule proposes a category, and adds a subcategory only when the evidence agrees on it. For mixed merchants the 5 closest charges are compared at both levels: the bucket comes from the category, and the subcategory is added when they agree on that too.
- `app/.../screens/categorization/`: the pull-in action, proposals shown in the Certain and Maybe groups with their source and reasons on the card, and approving a proposal or picking a different category on its card.
- An approve-all button on the Certain group and on the Maybe group, behind a confirmation dialog that states how many transactions it will approve.
- A re-categorize action on the Maybe group and on the No idea group, each rerunning its own transactions.
- A tool settings screen reached from the Categorization tab: every layer listed with its switch, and a layer that cannot run on this device shown as unavailable with the reason.
- An amendment to [ADR 0002](../../decisions/0002-pluggable-transaction-categorization.md), whose interface has no confidence and which allows only one active categorizer, picked in a factory. The user now picks which tools run, at runtime.

## Out of scope

- The LLM categorizer and the `:inference-datasource` module.
- Paid-the-bill and any other non-categorization proposal kind. This epic only leaves room for them.
- Rules the user writes or edits.
- Any layer beyond the deterministic one. This epic ships the settings and the list the others plug into.
- Reordering layers. The user switches them on and off; the order is fixed.
- Telling a merchant's categories apart by anything other than amount, such as day, time, or account.
- Combining layers so that several agreeing raise confidence and pool their reasons. It may come later; for now the first to answer `CERTAIN` wins.
- Approving Certain proposals automatically, as a setting or otherwise. The user approves them, one at a time or with the group's approve-all button.
- Running the pipeline in the background after a sync. The pull-in action is the only trigger.

## Done when

- Pulling in on the Categorization tab fills Certain and Maybe with proposals, each showing its suggested category and which tool produced it.
- Every card in Certain and Maybe says why the category was suggested: a sentence for one reason, a bulleted list for several.
- An approved proposal's reasons still show on the transaction under Approved, until the device's cache is cleared.
- Pull-in fetches new transactions from the user's institutions before proposing, and a transaction carries Plaid's detailed category and Plaid's confidence in it.
- After the user has categorized charges under one of Plaid's detailed categories, a charge at a new merchant with the same Plaid category gets a proposal that states this as its reason.
- A proposal can be approved or given a different category. Nothing can be rejected.
- Certain and Maybe can each be approved whole, after a confirmation dialog that states the count. Cancelling the dialog changes nothing.
- Categorizing a merchant once makes the next pull-in propose that category as Maybe for the same merchant, and after 5 times as Certain.
- For a merchant the user has split between two categories by amount, a new charge is proposed in the category its amount matches, and the card states the pattern.
- When no layer was certain, the card shows the last layer's suggestion and notes what the other layers suggested.
- Pulling in twice creates no duplicate proposals, leaves the proposals from the first pull-in as they were, and never changes a transaction the user has already decided.
- Re-categorize on Maybe or on No idea reruns the switched-on layers over that group and replaces its proposals. Certain and Approved are unchanged.
- Adding a rule to the deterministic layer is one new class and one line where rules are listed, shown by the second rule's PR.
- Adding a layer needs no change to the tool settings screen, and this is written down for EPIC-007 to build on.
- The deterministic layer can be switched off and on in tool settings. Switched off, it produces nothing on the next pull-in, and the choice survives an app restart.
- With every layer off, pulling in still works: everything lands under No idea and the card says no categorization mechanisms were applied.
- Adding a proposal kind requires no change to the queue, the groups, or the group list, and this is written down for the paid-the-bill work to build on.

## Open questions

- **Merchant matching** (to settle when tickets are written). What identifies "the same merchant" when Plaid returns no merchant name?
- **Proposal shape** (to settle when tickets are written). Should it be settled together with the paid-the-bill work before tickets are written?
