---
id: CREAM-011
title: Run the style reviewer on every PR
status: done
created: 2026-10-26
depends-on: [CREAM-010]
---

The `.github/workflows/style-review.yml` workflow runs `scripts/style-review/ci.py` once per PR: when a non-draft PR is opened, or when a draft is first marked ready. Later pushes aren't reviewed.

## Scope

- **Runs the `claude` CLI directly** (`--agent style-reviewer`, with a pinned npm version) instead of `anthropics/claude-code-action`. This avoids depending on whether the action loads project agents, whether `gh` is authenticated inside it, or how its inline-comment MCP tool behaves. Posting is plain Python over `gh api`.
- **Inline comments:**
  - Only the 5 most important findings, as ranked by the reviewer. The summary lists the rest.
  - Format: `**category** message _(source)_`, plus a `suggestion` block when one is given.
  - Each comment carries a hidden key built from the category, the file, and the flagged line's text. A re-review skips findings that are already posted.
  - If a comment can't attach to the diff, the comments are posted one at a time, and any that still fail are listed in the summary.
- **Summary:** one comment covering every finding, updated in place on every run.
- **Skipped paths:** docs of any kind, tickets, ADRs, Claude configuration, eval fixtures, and generated or lock files are left out of the diff.
- **Once per PR:** a `check` job skips the review if the PR already has a summary comment, so toggling draft and ready doesn't re-review. To re-review, delete the summary comment and mark the PR draft then ready.
- **Model:** `claude-haiku-5-5`.

## Notes

- Verified locally: a `--dry-run` against a throwaway commit range produced correctly anchored comments (multi-line ones and suggestions included) and the summary.
- Verified live on PRs #7–#18: every PR got a summary comment, and PRs with findings got inline comments. Firestore writes aren't guarded in `ci.py`, so successful runs with findings also confirm the Google federation and the category database writes.
- Advisory only: the review is not a required check.
