# Progress

## Done
- Test suite, bug injection, 10 full runs, README, bug report and CI workflow.
- The API is pinned to commit `bdfbb20` in `compose.yaml` and was not changed.

## Verified numbers
| Number | Command |
|---|---|
| 77 test cases (67 API, 10 browser): 72 passed, 5 known-bug skips, 0 failed | `docker compose run --build --rm tests` |
| 10 of 12 injected bugs caught (the first attempt caught 9; see `results/README.md`) | `python scripts/mutation_check.py` |
| 0 failures and 0 flaky tests in 10 full runs | `python scripts/repeat_runs.py 10` |

## Published
- Public repository, GitHub Actions and the Allure report on GitHub Pages. The first CI run passed: 77 cases, 72 passed, 5 skipped, 0 failed (`gh run view 51320763756`).

## Next
1. The fix for both API bugs is a pull request in transactional-api-engine. It is merged only after Daniel approves.
2. After the merge: update the pinned commit in `compose.yaml`, rerun every command above, and update `README.md`, `BUGS.md`, `results/` and this file.
