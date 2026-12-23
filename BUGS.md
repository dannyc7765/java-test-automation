# Bugs found in the purchase API

Bugs in [transactional-api-engine](https://github.com/dannyc7765/transactional-api-engine) at commit `bdfbb20`. BUG_1 and BUG_2 were found by this suite. BUG_3 was found by a manual check, and its test was added afterwards. All three are open.

The tests for these bugs state the correct behavior. While the API still answers `500` they are reported as skipped with the bug's id. Any other wrong answer fails the suite, and once the API is fixed they pass without being edited.

## BUG_1: Over-long username or email answers 500

`POST /users` accepts a username of any length, but the database column holds 100 characters (255 for email). The database refuses the row and the API answers `500 Internal Server Error`.

- **Reproduce:** register with a username of 101 characters, or an email of 256.
- **Expected:** `422`, as for other invalid fields.
- **Effect:** no account is created. The caller is told the server broke when the input was wrong.
- **Likely fix:** `max_length=100` and `max_length=255` on `UserCreateRequest`.
- **Tests:** `RegistrationTest.refusesUnstorableText`, cases 1 and 2.

## BUG_2: A NUL character in a text field answers 500

PostgreSQL text cannot contain the NUL character (`\u0000`). The API passes it through, the database driver raises an error, and the API answers `500`. This affects all three endpoints, including login, which needs no account.

- **Reproduce:** send `"username": "nul\u0000name"` to `POST /users` or `POST /auth/token`, or `"product_id": "nul\u0000sku"` to `POST /api/v1/orders/purchase`.
- **Expected:** `422`.
- **Effect:** nothing is charged or stored. Anyone can fill the error log with server errors.
- **Likely fix:** reject NUL in a shared text type used by the request models.
- **Tests:** `RegistrationTest.refusesUnstorableText` case 3, `LoginTest.refusesNul`, `PurchaseTest.refusesNul`.

## BUG_3: Text that is not valid Unicode answers 500

JSON can carry half of a surrogate pair (`"\ud800"`), which cannot be encoded as UTF-8. All three endpoints answer `500`. This was found by a manual check, not by this suite.

- **Reproduce:** send `"\ud800"` as the username, email or password to `POST /users`, as the username or password to `POST /auth/token`, or as the `product_id` or in an unknown field of `POST /api/v1/orders/purchase`.
- **Expected:** `422`.
- **Effect:** nothing is charged or stored. Anyone can fill the error log with server errors.
- **Cause:** the `422` body repeats the submitted text and cannot be encoded. At login the password is not checked at all and fails when it is hashed.
- **Tests:** `InvalidUnicodeTest`.

## Also seen, not counted as a bug

`POST /users` accepts an empty username, an empty email, and an email that is not an address. The API's README does not say these are refused, so no test fails for them.
