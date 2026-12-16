---
description: Show the latest CI and pack-build runs and explain any failure
---
Check GitHub Actions for GhiathMutlak/badiya, following "Read CI" in docs/runbook.md.

1. List the latest runs of each workflow (CI, Screenshots, Build map packs) with status, conclusion and commit.
2. For every failed run on the latest commit, fetch the failing job's log and pull out the real error lines (`e: `, `error:`, `What went wrong`, `make: ***`, Python tracebacks).
3. Explain the cause in two or three sentences and propose the smallest fix. If it is clearly a bug in this repo, make the fix, run the matching local checks, and say what you changed. If it is outside the repo (a network or runner problem), say so and suggest a re-run.
$ARGUMENTS
