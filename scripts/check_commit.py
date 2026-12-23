"""Run the whole suite against another commit of the API and record which tests fail.

    python scripts/check_commit.py bdfbb20b0d4715243ee16e60ac4666492b00d717

Used to show that the bugs in BUGS.md fail the suite. Give the full commit id.
"""
import re
import sys
from collections import Counter

from common import RESULTS, ROOT, compose, read_results

commit = sys.argv[1]
repository = re.search(r"API_SOURCE:-(\S+)#", (ROOT / "compose.yaml").read_text(encoding="utf-8"))[1]
project, build = "jta-commit", "target-commit"
log = ROOT / "target" / f"commit-{commit[:7]}.log"
log.parent.mkdir(exist_ok=True)
log.unlink(missing_ok=True)
code = compose(project, "run", "--build", "--rm", "tests", log=log, BUILD_DIR=build,
               API_SOURCE=f"{repository}#{commit}")
results = read_results(build)
compose(project, "--profile", "tests", "down", "-v")
if not results:
    raise SystemExit(f"No test results, see {log}")

count = Counter(results.values())
report = [f"# Suite against API commit `{commit[:7]}`", "", f"Command: `python scripts/check_commit.py {commit}`", "",
          f"{len(results)} test cases: {count['passed']} passed, **{count['failed']} failed**, "
          f"{count['skipped']} skipped. Exit code {code}.", "", "Failed:", ""]
report += [f"- `{name}`" for name, state in sorted(results.items()) if state == "failed"] or ["- none"]
RESULTS.mkdir(exist_ok=True)
(RESULTS / f"commit-{commit[:7]}.md").write_text("\n".join(report) + "\n", encoding="utf-8", newline="\n")
print("\n".join(report[4:]))
