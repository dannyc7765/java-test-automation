# Results

These files are written by the scripts named in them. Nothing is edited by hand.

- [bug-injection.md](bug-injection.md): which deliberately broken copies of the API the tests caught.
- [repeat-runs.md](repeat-runs.md): 10 full runs on new containers.
- [commit-bdfbb20.md](commit-bdfbb20.md): the suite against the API commit before its three bugs were fixed.

## Missed bugs

**Fixed: the first bug injection caught 9 of 12.** It missed the removed product lock (bug 2). The overselling test sent its purchases together, but they did not overlap inside the API. The two shared-row tests now hold a database lock until every request is waiting on the contested row, then release them. The next run caught it.

**Still missed:**

- **Login timing (bug 11).** The answer is correct and only its speed changes. A timing check would be unreliable on a busy machine, so there is none.
- **Database balance rule removed (bug 12).** The API checks the balance itself, so no request reaches this second safety net. The suite tests behavior through the API and does not test the schema directly.
