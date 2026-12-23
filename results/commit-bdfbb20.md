# Suite against API commit `bdfbb20`

Command: `python scripts/check_commit.py bdfbb20b0d4715243ee16e60ac4666492b00d717`

86 test cases: 73 passed, **13 failed**, 0 skipped. Exit code 1.

Failed:

- `InvalidUnicodeTest.login(String)[1]`
- `InvalidUnicodeTest.login(String)[2]`
- `InvalidUnicodeTest.purchase(String)[1]`
- `InvalidUnicodeTest.purchase(String)[2]`
- `InvalidUnicodeTest.purchase(String)[3]`
- `InvalidUnicodeTest.registration(String)[1]`
- `InvalidUnicodeTest.registration(String)[2]`
- `InvalidUnicodeTest.registration(String)[3]`
- `LoginTest.refusesNul`
- `PurchaseTest.refusesNul`
- `RegistrationTest.refusesUnstorableText(String, String, String)[1]`
- `RegistrationTest.refusesUnstorableText(String, String, String)[2]`
- `RegistrationTest.refusesUnstorableText(String, String, String)[3]`
