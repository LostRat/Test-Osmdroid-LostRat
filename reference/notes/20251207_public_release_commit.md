Prepare repository for public release with copyright and documentation

Highlights:
- Add Apache 2.0 LICENSE file
- Add README.md with project overview and build instructions
- Add CONTRIBUTORS.md with author and AI attribution
- Add copyright headers to all Java source files
- Remove unused LoadGeopackageFeaturesTask.java

Details:
This commit prepares the codebase for public hosting on GitHub.
It establishes the licensing (Apache 2.0) and provides necessary documentation
for contributors and users.

- LICENSE: Standard Apache 2.0 text.
- README.md: Details the purpose of this fork (testing osmdroid-lostrat),
  build instructions, and dependencies.
- CONTRIBUTORS.md: Acknowledges the primary author (LostRat) and usage
  of AI assistants (Gemini, Claude).
- Source Headers: Updated all .java files in main, test, and androidTest
  source sets to include the standard copyright header.
- Cleanup: Deleted LoadGeopackageFeaturesTask.java as it was unused/commented out.
