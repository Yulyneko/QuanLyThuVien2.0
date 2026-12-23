# Issue tracker: GitHub + Local Markdown

Issues and specs for this repo live in GitHub Issues when `gh` is available and authenticated. When it is not (offline, no `gh`, or solo draft work), they live as markdown files under `.scratch/` in this repo.

## GitHub (primary)

Repo: `Yulyneko/QuanLyThuVien2.0` (from `git remote -v`; `gh` infers it inside the clone).

- **Create an issue**: `gh issue create --title "..." --body "..."` (use a heredoc for multi-line bodies).
- **Read an issue**: `gh issue view <number> --json number,title,body,labels,comments`.
- **List issues**: `gh issue list --state open --json number,title,body,labels,comments` with `--label` / `--state` filters.
- **Comment**: `gh issue comment <number> --body "..."`.
- **Apply / remove labels**: `gh issue edit <number> --add-label "..."` / `--remove-label "..."`.
- **Close**: `gh issue comment <number> --body "..."`, then `gh issue close <number>`.
- **Blocking**: `Blocked by: #<n>` at the top of the child body; a ticket is unblocked when every blocker is closed.

Before the first write of a session, confirm the target with `gh repo view --json nameWithOwner`. File issues only into this repo, never into `mattpocock/skills`.

## Pull requests as a triage surface

**PRs as a request surface: no.**

## Local Markdown (fallback)

- One feature per directory: `.scratch/<feature-slug>/`
- Spec: `.scratch/<feature-slug>/spec.md`
- Implementation issues: one file per ticket at `.scratch/<feature-slug>/issues/<NN>-<slug>.md`, numbered from `01`, never a single combined tickets file
- Triage state: a `Status:` line near the top of each issue file (see `triage-labels.md`)
- Comments and history: append under a `## Comments` heading at the bottom of the file

## When a skill says "publish to the issue tracker"

Use GitHub (`gh issue create`) when `gh auth status` succeeds; otherwise create the markdown file under `.scratch/<feature-slug>/`.

## When a skill says "fetch the relevant ticket"

Use GitHub (`gh issue view`) when `gh` works and a number is given; otherwise read the referenced file path.

## Wayfinding operations

Used by `/wayfinder`.

- **On GitHub**: the map is one issue labelled `wayfinder:map`; child tickets are sub-issues labelled `wayfinder:<type>` (`research` / `prototype` / `grilling` / `task`); claim with `gh issue edit <n> --add-assignee @me`; resolve with a comment then `gh issue close`.
- **Local fallback**: map is `.scratch/<effort>/map.md`; child tickets are `.scratch/<effort>/issues/NN-<slug>.md` with `Type:` and `Status:` lines and `Blocked by: NN, NN`; frontier is the first open, unblocked, unclaimed file by number; claim by setting `Status: claimed`; resolve by appending `## Answer`, setting `Status: resolved`, and adding a pointer under `## Decisions so far` in `map.md`.
