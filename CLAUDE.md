# Working on Acuity

## Version and release history

Whatever a user can notice gets an entry in `CHANGELOG.md` and a new version
number. This holds for every feature and every bug fix.

- **On a branch:** add the entry under "Unreleased" in the same commit as the
  change. Leave the number alone, or two branches would take the same one.
- **When branches are merged into `main`:** raise `AppInfo.VERSION` and turn
  "Unreleased" into that version with its date. Leave an empty "Unreleased" above.
  - a new feature, or features and fixes: 1.2.0 to 1.3.0
  - bug fixes only: 1.2.0 to 1.2.1
- `AppInfo.VERSION` is the only place for the number. The packages read it, and
  `ReleaseHistoryTest` fails if the history does not start with it.
- Write entries for the listener, in simple words: what was wrong or what is new,
  not how it was done. Name the platform if it is only one.
