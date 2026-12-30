---
id: EPIC-009
title: Propose categories with a remote LLM
status: todo
created: 2026-12-23
depends-on: [EPIC-007]
---

Give the user a stronger model to turn to. A remote LLM, such as an OpenAI-backed one, joins the proposal pipeline from [EPIC-006](../EPIC-006-deterministic-categorization/README.md) as the third and last layer, after the deterministic layer and the on-device LLM from [EPIC-007](../EPIC-007-inference-categorization/README.md). It is off until the user switches it on in tool settings, and it can run alongside the on-device LLM.

Unlike the other two layers, this one sends transaction data off the device to a third party. That is the main thing this epic has to get right.

## Context

- [ADR 0002](../../decisions/0002-pluggable-transaction-categorization.md) foresaw a `RemoteTransactionCategorizer`. The provider's API key cannot ship in the APK, so the call goes through a Firebase Function, as Plaid's does.
- The interface, the reasons guidance, and the evals come from EPIC-007. This epic adds an implementation, not a second design.

## Scope

- `functions/`: a callable that holds the provider key, takes transactions and the category list, and returns a category and reasons for each.
- `:inference-datasource`: `RemoteTransactionCategorizer` behind the existing `TransactionCategorizer` interface, with its own prompt, batching, and output parsing.
- `:data`: the third layer, wrapping the categorizer, listed in tool settings and off by default.
- Telling the user what leaves the device before the layer can be switched on.
- What the tab shows while the remote call runs, and when it fails or there is no network.
- The evals from EPIC-007 run against this model too, so the two LLMs can be compared.

## Out of scope

- The user supplying their own API key or choosing among providers.
- Other inference tasks such as summaries or insights.
- Re-categorizing transactions the user has already decided.

## Done when

- The remote LLM appears in tool settings, off by default, and cannot be switched on without the user first seeing what data will be sent and to whom.
- Switched on, pulling in or re-categorizing produces proposals for transactions that no earlier layer was certain about, labelled as coming from the remote model and showing its reasons.
- With both LLMs on, the remote one is asked only about transactions the on-device one was not certain about.
- With no network or a failed call, pull-in still finishes, the earlier layers' proposals are kept, and the user is told the remote model did not run.
- The provider key exists only on the backend, and an unauthenticated call to the function is rejected.
- An eval run reports this model's results beside the on-device model's.

## Open questions

- **Which provider and model?** OpenAI is the example so far.
- **What is sent?** The whole transaction, or only the fields the model needs, such as merchant, description, amount, date, and Plaid's detailed category? Are the user's past choices sent as context?
- **Consent.** One notice the first time the layer is switched on, or a reminder each time it runs?
- **Cost.** Who pays for the calls, and is there a cap per pull-in or per day?
- **Confidence.** Can the remote model earn Certain, or is it always Maybe? Same question as EPIC-007, possibly a different answer.
- **Batching.** How many transactions per call, and what happens to a batch that half fails?
