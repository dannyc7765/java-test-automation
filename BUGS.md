# Bugs found in the purchase API

All three bugs are fixed. They were present in [transactional-api-engine](https://github.com/dannyc7765/transactional-api-engine) at commit [`bdfbb20`](https://github.com/dannyc7765/transactional-api-engine/commit/bdfbb20b0d4715243ee16e60ac4666492b00d717) and fixed in [pull request 24](https://github.com/dannyc7765/transactional-api-engine/pull/24), which is part of the commit this suite now tests.

This suite found BUG_1 and BUG_2. BUG_3 was found by a manual check, not by this suite, and its tests were added afterwards.

While the bugs were open, their tests were skipped with the bug's id. That skipping has been removed, so a `500` fails the suite. Run against the original commit, the 13 test cases for these bugs fail and the other 73 pass: [results](results/commit-bdfbb20.md).

The descriptions below are of the original commit.

## BUG_1: Over-long username or email answered 500 (fixed)

`POST /users` accepted a username of any length, but the database column holds 100 characters (255 for email). The database refused the row and the API answered `500 Internal Server Error`.

- **Reproduce:** register with a username of 101 characters, or an email of 256.
- **Expected:** `422`, as for other invalid fields.
- **Effect:** no account is created. The caller is told the server broke when the input was wrong.
- **Fix:** `max_length=100` and `max_length=255` on `UserCreateRequest`.
- **Tests:** `RegistrationTest.refusesUnstorableText`, cases 1 and 2.

## BUG_2: A NUL character in a text field answered 500 (fixed)

PostgreSQL text cannot contain the NUL character (`\u0000`). The API passed it through, the database driver raised an error, and the API answered `500`. This affected all three endpoints, including login, which needs no account.

- **Reproduce:** send `"username": "nul\u0000name"` to `POST /users` or `POST /auth/token`, or `"product_id": "nul\u0000sku"` to `POST /api/v1/orders/purchase`.
- **Expected:** `422`.
- **Effect:** nothing is charged or stored. Anyone can fill the error log with server errors.
- **Fix:** a shared text type used by the request models refuses NUL.
- **Tests:** `RegistrationTest.refusesUnstorableText` case 3, `LoginTest.refusesNul`, `PurchaseTest.refusesNul`.

## BUG_3: Text that is not valid Unicode answered 500 (fixed)

JSON can carry half of a surrogate pair (`"\ud800"`), which cannot be encoded as UTF-8. All three endpoints answered `500`. This was found by a manual check, not by this suite.

- **Reproduce:** send `"\ud800"` as the username, email or password to `POST /users`, as the username or password to `POST /auth/token`, or as the `product_id` or in an unknown field of `POST /api/v1/orders/purchase`.
- **Expected:** `422`.
- **Effect:** nothing is charged or stored. Anyone can fill the error log with server errors.
- **Cause:** the `422` body repeats the submitted text and cannot be encoded. At login the password is not checked at all and fails when it is hashed.
- **Fix:** validation errors no longer repeat the submitted text, and the login password is validated.
- **Tests:** `InvalidUnicodeTest`.

## Also seen, not counted as a bug

`POST /users` accepts an empty username, an empty email, and an email that is not an address. The API's README does not say these are refused, so no test fails for them.
