---
id: EPIC-007
title: Propose categories with on-device inference
status: todo
created: 2026-12-20
depends-on: [EPIC-006]
---

Cover the transactions the rules cannot place. An LLM categorizer, starting with on-device Gemini Nano, joins the proposal pipeline from [EPIC-006](../EPIC-006-deterministic-categorization/README.md) as the second layer, after the deterministic one. It follows [ADR 0002](../../decisions/0002-pluggable-transaction-categorization.md) as amended by EPIC-006: the model sits behind a task-level interface in its own module, so swapping models never reaches the repository or the UI.

## Scope

- A new `:inference-datasource` module with the `TransactionCategorizer` interface, the `OnDeviceTransactionCategorizer` implementation, and a factory.
- `:data`: a layer that wraps the categorizer and runs after the deterministic one. It appears in the tool settings from EPIC-006, on by default where the device can run the model and shown as unavailable where it cannot.
- The model is given Plaid's detailed category for each transaction as context (synced in EPIC-006).
- The model proposes a category, and a subcategory only when it is sure of one.
- Every answer from the model is `PLAUSIBLE` at most, for now. `CERTAIN` stays with proposals backed by the user's own choices.
- The model is given the user's earlier choices as context, to match their habits. Nothing leaves the device.
- The model writes its own reasons for each proposal, one or several. The prompt tells it how: what a reason may be based on, how long it is, and how many to give. That guidance is written down next to the prompt.
- Inference keeps running after the user leaves the Categorization tab, so they can move around the app. It runs only while the app is open. When it finishes the app shows a snackbar on whatever screen the user is on, and a running inference can be cancelled. Proposals finished before a cancel are kept.
- Where the device cannot run the model, the layer is marked unsupported in tool settings and cannot be switched on.
- `evals/`: a way to measure the categorizer against transactions with known categories, covering both the category and the reasons given for it. The eval data must look real: Lucas's own transactions and choices can be used, against the category list he actually wants. Real financial data is never committed to the repository; it lives in a file on Lucas's machine that git ignores. Reasons are judged by hand: Lucas reads a sample after a run.

## Out of scope

- A remote LLM, such as an OpenAI-backed one, and the Firebase Function that would proxy it. It is [EPIC-009](../EPIC-009-remote-inference-categorization/README.md), the third layer, switched on in tool settings and able to run alongside the on-device model. It sends transaction data off the device, which the on-device model does not.
- Re-categorizing transactions the user has already decided.
- Other inference tasks such as summaries or insights.

## Done when

- On a supported device, pulling in produces proposals for transactions the deterministic layer was not certain about, labelled as coming from the on-device model and showing the model's own reasons.
- On an unsupported device, pulling in still works, those transactions stay under No idea, and tool settings marks the on-device model as unsupported.
- Switching the on-device model off in tool settings stops it running on the next pull-in.
- Inference started by pull-in keeps running while the user is on another screen, a snackbar on the current screen says when it has finished, and it can be cancelled without losing finished proposals.
- An eval run reports how often the categorizer's answer matches the known category, and lists a sample of its reasons for reading by hand.
- The repository tests run against a fake `TransactionCategorizer`, with no model.

## Open questions

- **What the model is given** (to iron out when tickets are written). The starting point is the few earlier choices most like the transaction in hand, because the model's input is small. The aim is to enable the model as far as possible; a web search for an unfamiliar merchant is one idea, though it would send data off the device.
