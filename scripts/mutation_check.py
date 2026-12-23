"""Prove the API tests catch bugs: break a temporary copy of the API one way at a time and run them.

    python scripts/mutation_check.py

Each broken copy gets its own database and API containers. The API's repository is never changed.
"""
import re
import shutil
import subprocess
import sys
import tempfile
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from common import RESULTS, ROOT, compose, read_results

PARALLEL = 4  # each needs about 1 GB of memory
SOURCE = re.search(r"API_SOURCE:-(\S+)#(\w+)}", (ROOT / "compose.yaml").read_text(encoding="utf-8"))

# (what is broken, file, original text, broken text). The original text must occur exactly once.
BUGS = [
    ("No row lock on the wallet, so simultaneous purchases read a stale balance", "src/main.py",
     "SELECT wallet_balance FROM users WHERE user_id = %s FOR NO KEY UPDATE;",
     "SELECT wallet_balance FROM users WHERE user_id = %s;"),
    ("No row lock on the product, so simultaneous purchases read stale stock", "src/main.py",
     "SELECT stock, price FROM products WHERE product_id = %s FOR NO KEY UPDATE;",
     "SELECT stock, price FROM products WHERE product_id = %s;"),
    ("Charges the price of one unit whatever the quantity", "src/main.py",
     'total_amount = (product["price"] * request.quantity)', 'total_amount = (product["price"] * 1)'),
    ("Commits the wallet charge before the order is saved", "src/main.py",
     "            (total_amount, str(user_id)),\n        )\n",
     "            (total_amount, str(user_id)),\n        )\n        conn.commit()\n"),
    ("Reused idempotency key with a different body returns the old order", "src/main.py",
     'if (original["item_id"], original["quantity"]) != (request.product_id, request.quantity):', "if False:"),
    ("Idempotency keys are shared between users", "src/main.py",
     '"WHERE user_id = %s AND idempotency_key = %s;",', '"WHERE %s <> \'\' AND idempotency_key = %s;",'),
    ("Login ignores the password", "src/main.py", "if not user or not password_ok:", "if not user:"),
    ("Token signatures are not checked", "src/auth.py", 'options={"require": ["exp", "sub"]}',
     'options={"require": ["exp", "sub"], "verify_signature": False, "verify_exp": True}'),
    ("Expired tokens are accepted", "src/auth.py", 'options={"require": ["exp", "sub"]}',
     'options={"require": ["exp", "sub"], "verify_exp": False}'),
    ("Rate limit admits one purchase too many", "src/rate_limit.py",
     "if len(hits) >= PURCHASE_LIMIT:", "if len(hits) > PURCHASE_LIMIT:"),
    ("Login answers faster for unknown users, revealing who has an account", "src/main.py",
     'verify_password(payload.password, user["password_hash"] if user else DUMMY_HASH)',
     'bool(user) and verify_password(payload.password, user["password_hash"])'),
    ("Database no longer forbids a negative wallet balance", "init.sql",
     "DEFAULT 0.00 CHECK (wallet_balance >= 0)", "DEFAULT 0.00"),
]


def check(number, folder):
    """Run the API tests against one copy. Copy 0 is unbroken and must pass."""
    project, build = f"jta-mutant-{number}", f"target-mutant-{number}"
    log = ROOT / "target" / f"mutant-{number}.log"
    log.unlink(missing_ok=True)
    shutil.rmtree(ROOT / build, ignore_errors=True)
    shutil.copytree(ROOT / "target" / "test-classes", ROOT / build / "test-classes")
    env = dict(API_SOURCE=folder.as_posix(), BUILD_DIR=build, TEST_GROUPS="api", log=log)
    try:
        if compose(project, "up", "--build", "-d", "--wait", "db", "api", **env) != 0:
            raise SystemExit(f"Copy {number} did not start, see {log}")
        compose(project, "run", "--rm", "--no-deps", "tests", "sh", "mvnw", "-B", "-ntp", "-o", "surefire:test",
                "-Dgroups=api", f"-DbuildDir={build}", **env)
        results = read_results(build)
    finally:
        compose(project, "--profile", "tests", "down", "-v", "--rmi", "local", **env)
        shutil.rmtree(ROOT / build, ignore_errors=True)
    if not results:
        raise SystemExit(f"Copy {number} produced no test results, see {log}")
    failed = sorted(name for name, state in results.items() if state == "failed")
    print(f"copy {number}: {len(failed)} of {len(results)} failed", flush=True)
    return failed, len(results)


def main():
    print("Compiling the tests", flush=True)
    log = ROOT / "target" / "mutant-compile.log"
    log.parent.mkdir(exist_ok=True)
    if compose("jta-mutant-compile", "run", "--rm", "--no-deps", "tests", "sh", "mvnw", "-B", "-ntp",
               "test-compile", "surefire:help", log=log) != 0:
        raise SystemExit(f"The tests did not compile, see {log}")
    compose("jta-mutant-compile", "--profile", "tests", "down")

    with tempfile.TemporaryDirectory(prefix="api-copies-", ignore_cleanup_errors=True) as temp:
        original = Path(temp, "0")
        subprocess.run(["git", "clone", "-q", "-c", "core.autocrlf=false", SOURCE[1], str(original)], check=True)
        subprocess.run(["git", "-C", str(original), "checkout", "-q", SOURCE[2]], check=True)
        copies = [original]
        for number, (_, file, old, new) in enumerate(BUGS, 1):
            copy = Path(temp, str(number))
            shutil.copytree(original, copy, ignore=shutil.ignore_patterns(".git"))
            text = (copy / file).read_text(encoding="utf-8")
            if text.count(old) != 1:
                raise SystemExit(f"Bug {number}: expected its original text exactly once in {file}")
            (copy / file).write_text(text.replace(old, new), encoding="utf-8", newline="\n")
            copies.append(copy)
        with ThreadPoolExecutor(PARALLEL) as pool:
            outcomes = list(pool.map(check, range(len(copies)), copies))

    if outcomes[0][0]:
        raise SystemExit(f"The unbroken API failed {outcomes[0][0]}, so nothing below would mean anything")
    caught = sum(bool(failed) for failed, _ in outcomes[1:])
    report = ["# Bug-injection results", "",
              f"Command: `python scripts/mutation_check.py`. API commit `{SOURCE[2][:7]}`. The unbroken API passed "
              f"first ({outcomes[0][1]} test cases, 0 failures).", "",
              f"**{caught} of {len(BUGS)} injected bugs caught.**", "",
              "| # | Injected bug | Result | Tests that failed |", "|---|---|---|---|"]
    for number, ((bug, *_), (failed, _)) in enumerate(zip(BUGS, outcomes[1:]), 1):
        methods = Counter(re.split(r"[\[({ ]", name)[0] for name in failed)
        tests = "<br>".join(f"`{name}`" + (f" ({n} cases)" if n > 1 else "") for name, n in methods.items())
        report.append(f"| {number} | {bug} | {'Caught' if failed else '**Missed**'} | {tests or 'none'} |")
    RESULTS.mkdir(exist_ok=True)
    (RESULTS / "bug-injection.md").write_text("\n".join(report) + "\n", encoding="utf-8", newline="\n")
    print(report[4])


if __name__ == "__main__":
    sys.exit(main())
