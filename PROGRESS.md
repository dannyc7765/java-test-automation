# Progress

## Done
- Test suite, bug injection, 10 full runs, README, bug report, CI and the public Allure report.
- The API is pinned to commit `ab3e69f` in `compose.yaml`. It includes the fixes for the three bugs in `BUGS.md`.
- Tests for those bugs are no longer skipped. A `500` fails the suite.

## Verified numbers
| Number | Command |
|---|---|
| 86 test cases (76 API, 10 browser): 86 passed, 0 failed, 0 skipped | `docker compose run --build --rm tests` |
| 10 of 12 injected bugs caught (the first attempt, on the earlier API commit, caught 9; see `results/README.md`) | `python scripts/mutation_check.py` |
| 0 failures and 0 flaky tests in 10 full runs | `python scripts/repeat_runs.py 10` |
| 13 failures on the API commit before the fixes, one for each bug test case | `python scripts/check_commit.py bdfbb20b0d4715243ee16e60ac4666492b00d717` |

## History
- The suite was first published with 77 test cases, 5 of them skipped for two bugs that were open in API commit `bdfbb20` (`gh run view 51320763756`).
- Both were fixed in transactional-api-engine pull request 24, with a third bug found by a manual check.

## Next
Nothing planned.
