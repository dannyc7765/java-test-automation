# Java Test Automation Suite

[![Tests](https://github.com/dannyc7765/java-test-automation/actions/workflows/tests.yml/badge.svg)](https://github.com/dannyc7765/java-test-automation/actions/workflows/tests.yml) [Latest Allure report](https://dannyc7765.github.io/java-test-automation/)

Automated tests for two applications, both run locally in Docker:

- **A purchase API**, my own [transactional-api-engine](https://github.com/dannyc7765/transactional-api-engine) (FastAPI and PostgreSQL). REST Assured sends the requests, and JDBC checks what each one did to the database.
- **A web shop**, [OWASP Juice Shop](https://github.com/juice-shop/juice-shop) v20.2.0. Selenium drives registration, login, search, basket and checkout in Chrome.

Built with Java 21, Maven, JUnit 5, REST Assured, Selenium, JDBC, Docker Compose, Allure and GitHub Actions.

## Results

| Result | Command |
|---|---|
| 86 test cases: 76 for the API, 10 for the shop. All pass, none are skipped. | `docker compose run --build --rm tests` |
| 10 of 12 bugs deliberately put into the API were caught. [Which ones, and the 2 missed](results/README.md) | `python scripts/mutation_check.py` |
| 0 failures in 10 full runs, each on new containers, with no retries. [Every run](results/repeat-runs.md) | `python scripts/repeat_runs.py 10` |
| 2 real bugs found in the API, both [since fixed](BUGS.md). A third, found by a manual check, was fixed with them. On the API commit before the fixes, the 13 test cases for the three bugs fail. [Which ones](results/commit-bdfbb20.md) | `python scripts/check_commit.py bdfbb20b0d4715243ee16e60ac4666492b00d717` |

## Run it

You need Docker with Compose. Nothing else has to be installed.

```bash
git clone https://github.com/dannyc7765/java-test-automation.git
cd java-test-automation
docker compose run --build --rm tests
```

This builds the API from a pinned commit, starts PostgreSQL, the API, Juice Shop and Chrome, then runs every test. Afterwards:

- The report is in `target/allure-report`. Browsers block it when opened as a file, so serve it: `docker run --rm -p 8080:80 -v "./target/allure-report:/usr/share/nginx/html:ro" nginx:alpine`, then open http://localhost:8080.
- Screenshots of failed browser tests are in `target/screenshots`.
- `docker compose down` stops the containers.

To run only half, set `TEST_GROUPS` to `api` or `ui`. If port 3000, 4444, 5439 or 8000 is taken, set `JUICE_SHOP_PORT`, `SELENIUM_PORT`, `DB_PORT` or `API_PORT`.

To run from an IDE with Java 21, start the applications with `docker compose up -d --wait`, then run `./mvnw test`. The scripts in the results table need Python 3.9 or later.

## What is tested

| Area | Examples |
|---|---|
| Registration and login | Passwords stored only as salted hashes, taken names refused, 8 simultaneous sign-ups for one name |
| Tokens | Missing, expired, unsigned, wrongly signed, and edited to name another user |
| Purchases | Exact charge, stock and order row; last cent and last unit; statuses 201, 401, 402, 404, 409, 422, 429 and 503 |
| Idempotency keys | Retries charge once, even 10 at a time; a used key is refused for a different order |
| Unusual text | Over-long names, NUL characters and invalid Unicode refused; emoji and accented letters accepted |
| Rate limit | 20 purchases per user per 3 seconds, and admission again after `Retry-After` |
| Simultaneous purchases | 15 purchases of $30 from a $100 wallet: exactly 3 succeed and $10 is left |
| Lost database connection | The connection is cut after the wallet is charged but before the commit; the charge is rolled back |
| Web shop | Registration, login, failed login, search, basket changes, and checkout through to the saved order |

Tests of refused purchases also compare the balance, stock and orders in the database before and after.

## How it is built

- **Independent tests.** Each test creates its own users and products, so all of them run in parallel.
- **Real collisions.** The shared-wallet and shared-stock tests hold a database lock until every request is waiting on the same row, then release them together.
- **No fixed sleeps in browser tests.** Page objects wait for a condition. The rate-limit test does wait, for the time the API's `Retry-After` header asks for.
- **Nothing is skipped or retried.** Any wrong answer, including a server error, fails the suite.
- **Safe public reports.** Passwords and tokens are removed from the requests attached to the report.

| Folder | Contents |
|---|---|
| `src/test/java/dev/dannyc/tests/api` | API tests |
| `src/test/java/dev/dannyc/tests/ui` | Browser tests, with page objects in `pages` |
| `src/test/java/dev/dannyc/tests/support` | API clients, database access, test data, screenshots |
| `scripts` | Bug injection, repeated runs, and runs against another API commit |

GitHub Actions runs the suite on every push and publishes the report from `main`, including when tests fail.

## Known limitations

- Bug injection covers the API only. The browser tests have not been checked that way.
- Browser tests run in Chrome only.
- Juice Shop runs with its `quiet` setting, which turns off its welcome banner and hacking-challenge pop-ups. Its products are shared, read-only test data.
- The API does not pin every Python library, so a later build of the same commit could behave differently.
- The API allows 20 purchases per 10 seconds by default. These tests use the 3-second window from its own Compose file.
- The database password and token key in `compose.yaml` are throwaway values for local containers, copied from the API's public Compose file.

## Built with Claude Code

This project was built with [Claude Code](https://claude.com/claude-code) under my direction. I set the requirements, the quality rules and what counts as done. Claude Code wrote the code and ran the checks.

## License

MIT. See [LICENSE](LICENSE).
