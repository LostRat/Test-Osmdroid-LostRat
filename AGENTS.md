# AGENTS.md

Guidance for AI coding assistants (Claude Code, Codex, Cursor, Gemini CLI, Kiro, etc.)
working in this repository. `GEMINI.md` points here for the parts that apply to every tool.

## Related repositories: use full paths, never copies

Assistants can read outside the current folder. Older tools could not, so related code
was sometimes **copied into** a repo just so the assistant could see it. The
`osmdroid-android/` folder that sat in this repo until September 2026 was exactly that:
a stale 2025 copy of the library module, not on any source set, never built.

When you need library code, **open it at its real location**:

| Project | Full path | Role |
|---------|-----------|------|
| osmdroid-lostrat fork | `F:\OSMDROID-LOSTRAT` | The library this app tests. Read its sources there. |
| Test-Osmdroid-LostRat (this repo) | `F:\ANDROIDPROJECT\TestOsmdroidLostRat` | Consumes the fork from Maven Local via `app/build.gradle.kts`. |
| upstream osmdroid clone | `F:\ANDROIDPROJECT\osmdroid` | Archived upstream, for diffing only. Do not edit. |

The dependency version the app actually builds against is in `app/build.gradle.kts`;
published artifacts are under `~/.m2/repository/com/github/lostrat/`.

## Prune copied-in reference code when you see it

If you find a folder that is a copy of another repository or module, treat it as a
candidate for removal:

1. Confirm it is not in `settings.gradle.kts` or on any source set.
2. Compare it with the real project at its full path; tell the user if anything in the
   copy is newer than the original.
3. Suggest deleting it and replacing it with a full-path pointer in this file.
4. If the user wants to keep a small piece as reference, move it under `reference/`
   (see `reference/README.md`), never under `app/src/`.

Do not delete such folders yourself; list them with full paths and let the user do it.

## Other conventions

- Never `git commit` or `git push`. Present a commit plan instead.
- Scratch code and design notes go under `reference/`; machine-specific captures and
  anything from the user's private apps go under the gitignored `reference/local/`.
  Private app code must never be committed here, even as reference.
- Archives (`*.7z`, `*.zip`) do not belong inside `app/src/`.
- Unit tests use JUnit Platform with jqwik and Robolectric (`./gradlew :app:testDebugUnitTest`).
