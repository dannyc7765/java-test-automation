# Bug-injection results

Command: `python scripts/mutation_check.py`. API commit `ab3e69f`. The unbroken API passed first (76 test cases, 0 failures).

**10 of 12 injected bugs caught.**

| # | Injected bug | Result | Tests that failed |
|---|---|---|---|
| 1 | No row lock on the wallet, so simultaneous purchases read a stale balance | Caught | `IdempotencyTest.simultaneousRetries`<br>`SimultaneousPurchaseTest.oneWalletIsNotOverspent` |
| 2 | No row lock on the product, so simultaneous purchases read stale stock | Caught | `SimultaneousPurchaseTest.stockIsNotOversold` |
| 3 | Charges the price of one unit whatever the quantity | Caught | `IdempotencyTest.retryReturnsOriginalOrder`<br>`PurchaseTest.insufficientFunds`<br>`PurchaseTest.purchases`<br>`PurchaseTest.spendsEverything`<br>`SimultaneousPurchaseTest.stockIsNotOversold` |
| 4 | Commits the wallet charge before the order is saved | Caught | `DatabaseFailureTest.rollsBackWhenConnectionDropsAfterDebit`<br>`IdempotencyTest.simultaneousRetries`<br>`SimultaneousPurchaseTest.stockIsNotOversold` |
| 5 | Reused idempotency key with a different body returns the old order | Caught | `IdempotencyTest.refusesKeyReusedForAnotherRequest` |
| 6 | Idempotency keys are shared between users | Caught | `IdempotencyTest.keysBelongToOneUser` |
| 7 | Login ignores the password | Caught | `InvalidUnicodeTest.ordinaryUnicodeWorks`<br>`LoginTest.doesNotRevealWhichUsersExist` |
| 8 | Token signatures are not checked | Caught | `AuthorizationTest.refusesBadTokens` (3 cases)<br>`AuthorizationTest.refusesTokenEditedToNameAnotherUser` |
| 9 | Expired tokens are accepted | Caught | `AuthorizationTest.refusesBadTokens` |
| 10 | Rate limit admits one purchase too many | Caught | `RateLimitTest.invalidRequestsCount`<br>`RateLimitTest.limitIsPerUser`<br>`RateLimitTest.limitsThenRecovers` |
| 11 | Login answers faster for unknown users, revealing who has an account | **Missed** | none |
| 12 | Database no longer forbids a negative wallet balance | **Missed** | none |
