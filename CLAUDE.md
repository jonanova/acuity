# Working on Acuity

## Version and release history

Whatever a user can notice gets an entry in `CHANGELOG.md` and a new version
number. This holds for every feature and every bug fix.

- **On a branch:** add the entry under "Unreleased" in the same commit as the
  change. Leave the number alone, or two branches would take the same one.
- **When branches are merged into `main`:** raise `AppInfo.VERSION` and turn
  "Unreleased" into that version with its date. Leave an empty "Unreleased" above.
  Do it as the last commit of the pull request, since `main` takes nothing that
  has not passed the check.
  - a new feature, or features and fixes: 1.2.0 to 1.3.0
  - bug fixes only: 1.2.0 to 1.2.1
- `AppInfo.VERSION` is the only place for the number. The packages read it, and
  `ReleaseHistoryTest` fails if the history does not start with it.
- Write entries for the listener, in simple words: what was wrong or what is new,
  not how it was done. Name the platform if it is only one.

## When a change is done

"The tests pass" is not "done". Ten faults reached the user while more than 500
tests were green, because nobody had looked at the app or listened to it. Before
you call a change done, or offer to merge, publish or install it:

1. **Find every place first.** Before you replace something (a logo, a sound, a
   sentence, a number), search for all the places it appears: Mac, Windows,
   Android, inside the app, icons, manual, README, German and English. Write the
   list down and tick it off.
2. **Keep one source.** If the same thing is written in two places, make it one
   and let both use it. The logo is `AppLogo`, texts are in `core-training`.
   `WrittenOnceTest` and `IconFilesTest` hold this.
3. **Look at every screen.** Run the tests called `*TourTest` and open all the
   pictures in `desktop/build/screens/en` and `/de` (each has `app`, `sessions` and
   `manual`), not only those of the screen you changed. Then start the built app
   and look at the change there.
4. **Use it as the listener does.** For a change to an exercise, go through some
   questions at the first and the last level, and ask: can it be heard at a normal
   volume, does the track suit it, is exactly one answer right?
5. **Prove the test.** For every fault you fix, add a check that fails with the
   fault in place. Put the fault back once and watch it fail.
6. **Say what is open.** Name what nobody has looked at or listened to. Claude
   cannot hear, so sound always needs a person. The Android screens need a device
   or an emulator. While something on this list is open, do not offer to publish:
   say what is missing and ask for that.

## Texts

Every text the listener sees is written in English and German in the same place:
`Words(en, de)`, or `tr(en, de)` on a screen. German says "du". Help pages have to
be clear to a child of ten; what only professionals need goes under "For experts".

## The check on GitHub

`.github/workflows/check.yml` runs all tests and builds the Mac, Windows and
Android app for every pull request. It also keeps the pictures of all screens, as
"Screens of the Mac app" and "Screens of the Windows app": look at both, since
letters are not equally wide there. It covers what a program can check, so 3, 4
and 6 stay with you.
