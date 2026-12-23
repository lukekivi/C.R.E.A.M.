---
id: EPIC-007
title: Propose categories with on-device inference
status: todo
created: 2026-12-20
depends-on: [EPIC-006]
---

Cover the transactions the rules cannot place. An LLM categorizer, starting with on-device Gemini Nano, joins the proposal pipeline from [EPIC-006](../EPIC-006-deterministic-categorization/README.md) as one more proposer that runs after the deterministic ones. It follows [ADR 0002](../../decisions/0002-pluggable-transaction-categorization.md) as amended by EPIC-006: the model sits behind a task-level interface in its own module, so swapping models never reaches the repository or the UI.

## Scope

- A new `:inference-datasource` module with the `TransactionCategorizer` interface, the `OnDeviceTransactionCategorizer` implementation, and a factory.
- `:data`: a proposer that wraps the categorizer and is added to the proposer list after the deterministic ones.
- How an LLM answer maps to a confidence bucket.
- The model writes its own reasons for each proposal, one or several. The prompt tells it how: what a reason may be based on, how long it is, and how many to give. That guidance is written down next to the prompt.
- What the tab shows while inference runs, and when the device cannot run the model.
- `evals/`: a way to measure the categorizer against transactions with known categories, covering both the category and the reasons given for it.

## Out of scope

- A hosted model and the Firebase Function that would proxy it.
- Re-categorizing transactions the user has already decided.
- Other inference tasks such as summaries or insights.

## Done when

- On a supported device, pulling in produces proposals for transactions that no deterministic proposer placed, labelled as coming from the on-device model and showing the model's own reasons.
- On an unsupported device, pulling in still works, and those transactions stay under No idea.
- The pull-in action shows progress while inference runs and can be left without losing finished proposals.
- An eval run reports how often the categorizer's answer matches the known category, and how often its reasons are supported by the transaction.
- The repository tests run against a fake `TransactionCategorizer`, with no model.

## Open questions

- **Confidence.** Is every LLM answer Maybe, or can the model earn Certain?
- **Judging reasons.** The evals judge reasons as well as categories. How: hand review of a sample, or a rule such as "every reason must cite something in the transaction or the user's past choices"?
- **When inference runs.** Only while the tab is open, or in the background after pull-in?
- **Eval data.** Hand-labelled Sandbox transactions, or the user's own approved choices?
- **Past choices as context.** Does the model see the user's earlier choices to match their habits?
- **Hosted model.** What result on-device would make a hosted model the next step?
