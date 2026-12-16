---
description: Bring docs/ in line with what changed since the last docs update
---
Compare the code with docs/. Use `git log` since the last commit that touched docs/, and read the changed files.

Update only what is now wrong or missing: docs/status.md (built, tested, gaps, next steps), docs/decisions.md (new choices; mark reversed ones as superseded), docs/architecture.md (structure or flows), docs/SRS.md (requirements that changed, with Ghiath's approval), CLAUDE.md (new rules or gotchas). Keep the existing style: short, specific, tables where items are compared. Show the diff summary when done.
