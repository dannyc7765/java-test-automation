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

## Next
1. Daniel approves the README and file list.
2. Create the public repository, push, set GitHub Pages to deploy from GitHub Actions, and get CI green.
3. Hand over links, verified numbers and four resume bullets.
