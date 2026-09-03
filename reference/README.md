# reference/

Reference code and notes kept with the repo for local development. **Nothing in this
folder is on a Gradle source set.** It is not compiled, not tested, and not maintained.
Copy a file into `app/src/...` (or a sample/test) before relying on it, and expect to
update it for current APIs.

Android Studio still indexes these files, so search and "Go to symbol" work.

## Layout

| Folder | What it holds | Tracked? |
|--------|---------------|----------|
| `notes/` | Session notes and design write-ups from the route/replay work (Oct 2025 to Feb 2026), plus `plans/`, `replay_notes/`, and `route_dev_root/`. | yes |
| `local/` | Captured diffs, bug reports, archives, and snapshots from private apps (Feb 2026 predecessors of `routelib` and `replay`). Never committed. | no (`.gitignore`) |

## Rules

- Keep the original `package` declarations so it is obvious where a file came from.
- Add a dated one-line note here when you drop something in, so future you knows why.
- If a reference file should keep working, turn it into a sample fragment or a unit test
  instead so it compiles and rots visibly.

## Log

- 2026-09-03: moved `app/src/main/route_spec` and `app/src/main/route_spec_ui` into
  `local/`. They come from a private app, were never on a source set, and never
  compiled inside this repo.
- 2026-09-03: moved 26 root-level session notes plus `plans/`, `replay_notes/`, and the
  root `route_dev/` folder into `notes/`; `git_diff_*.txt` captures into `local/`.
