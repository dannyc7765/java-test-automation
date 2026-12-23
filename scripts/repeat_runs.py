"""Run the whole suite N times, each on brand-new containers, and record every failure.

    python scripts/repeat_runs.py 10

One run at a time: two full stacks at once would compete for memory and distort the result.
"""
import subprocess
import sys
import time
from collections import Counter

from common import RESULTS, ROOT, compose, read_results

runs = int(sys.argv[1]) if len(sys.argv) > 1 else 10
lines, failures, skipped, all_names = [], Counter(), Counter(), set()
for run in range(1, runs + 1):
    project, build = "jta-repeat", "target-repeat"
    log = ROOT / "target" / f"repeat-{run}.log"
    log.parent.mkdir(exist_ok=True)
    log.unlink(missing_ok=True)
    started = time.time()
    code = compose(project, "run", "--build", "--rm", "tests", log=log, BUILD_DIR=build)
    seconds = round(time.time() - started)
    results = read_results(build)
    compose(project, "--profile", "tests", "down", "-v")
    count = Counter(results.values())
    all_names |= results.keys()
    failures.update(name for name, state in results.items() if state == "failed")
    skipped.update(name for name, state in results.items() if state == "skipped")
    lines.append(f"| {run} | {len(results)} | {count['passed']} | {count['failed']} | {count['skipped']} "
                 f"| {seconds} s | {code} |")
    print(lines[-1], flush=True)

flaky = {name: n for name, n in failures.items() if n < runs}
report = [f"# {runs} full runs", "",
          f"Command: `python scripts/repeat_runs.py {runs}`. Every run used new containers and no retries.", "",
          "| Run | Test cases | Passed | Failed | Known-bug skips | Time | Exit code |", "|---|---|---|---|---|---|---|",
          *lines, "",
          f"- Failures across all runs: **{sum(failures.values())}**",
          f"- Flaky test cases (failed in some runs, passed in others): **{len(flaky)}** of {len(all_names)}"]
report += [f"  - `{name}` failed {n} of {runs} runs" for name, n in failures.most_common()]
RESULTS.mkdir(exist_ok=True)
(RESULTS / "repeat-runs.md").write_text("\n".join(report) + "\n", encoding="utf-8", newline="\n")
print("\n".join(report[-2 - len(failures):]))
sys.exit(1 if failures else 0)
