"""Shared helpers for the measurement scripts. Python 3.9+ standard library only."""
import os
import subprocess
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RESULTS = ROOT / "results"


def compose(project, *args, log=None, **env):
    """Run docker compose under its own project name, on free host ports, and return the exit code."""
    ports = dict(DB_PORT="0", API_PORT="0", JUICE_SHOP_PORT="0", SELENIUM_PORT="0")
    command = ["docker", "compose", "-p", project, *args]
    with open(log or os.devnull, "ab") as output:
        return subprocess.run(command, cwd=ROOT, env={**os.environ, **ports, **env}, stdin=subprocess.DEVNULL,
                              stdout=output, stderr=subprocess.STDOUT).returncode


def read_results(build_dir):
    """Return {test name: 'passed' | 'failed' | 'skipped'} from the Surefire XML reports."""
    results = {}
    for file in sorted((ROOT / build_dir / "surefire-reports").glob("TEST-*.xml")):
        for case in ET.parse(file).getroot().iter("testcase"):
            name = f"{case.get('classname').split('.')[-1]}.{case.get('name')}"
            bad = case.find("failure") is not None or case.find("error") is not None
            state = "failed" if bad else "skipped" if case.find("skipped") is not None else "passed"
            if name in results:
                raise SystemExit(f"Two test cases share the name {name}")
            results[name] = state
    return results
