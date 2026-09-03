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
| `archive/` | Superseded code that once compiled in this repo, kept with its tests and a README per folder. Currently `2026-02-route-experiments/`. | yes |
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
- 2026-09-03: moved the `replay`, `route_dev` and `subsegment_graph` packages, their tests, and
  two layouts into `archive/2026-02-route-experiments/`; deleted four `.7z` backups of the same
  folders from the source tree. `GpxTestHarness` went to `routelib.android` instead. Moved the
  `docs/subsegment_graph/` clipboard notes into `notes/subsegment_graph/`.
- 2026-09-03: moved the never-committed `com.pdxzone.routelib` library (26 classes, 18 test
  classes, plus `GpxTestHarness` and its tests) into `local/routelib/`. It is stale relative to
  the copy developed outside this repo and nothing in the app used it.
