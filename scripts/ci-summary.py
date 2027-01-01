#!/usr/bin/env python3
"""Write an actionable GitHub Actions summary for Android CI test/lint results.

This helper never fails the job itself: the Gradle verification step remains
the source of truth for pass/fail, while this script preserves failures and
paths in the workflow summary so a failed run is easy to diagnose.
"""

from __future__ import annotations

import os
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEST_RESULTS_DIR = ROOT / "app/build/test-results/testDebugUnitTest"
LINT_XML = ROOT / "app/build/reports/lint-results-debug.xml"
DEBUG_APK = ROOT / "app/build/outputs/apk/debug/app-debug.apk"
MAX_FAILURES = 25


def one_line(value: str | None, limit: int = 280) -> str:
    text = " ".join((value or "").split())
    if len(text) > limit:
        text = text[: limit - 1].rstrip() + "…"
    return text


def relative(path: str) -> str:
    try:
        resolved = Path(path).resolve()
        return str(resolved.relative_to(ROOT))
    except (OSError, ValueError):
        return path


def read_junit_results() -> dict:
    summary = {
        "suites": 0,
        "tests": 0,
        "failures": 0,
        "errors": 0,
        "skipped": 0,
        "failed_cases": [],
        "files": 0,
        "parse_errors": [],
    }
    if not TEST_RESULTS_DIR.is_dir():
        return summary

    for xml_file in sorted(TEST_RESULTS_DIR.glob("TEST-*.xml")):
        summary["files"] += 1
        try:
            root = ET.parse(xml_file).getroot()
        except (ET.ParseError, OSError) as exc:
            summary["parse_errors"].append(f"{xml_file.name}: {exc}")
            continue

        suites = list(root.iter("testsuite"))
        if not suites:
            suites = [root] if root.tag == "testsuite" else []
        for suite in suites:
            summary["suites"] += 1
            summary["tests"] += int(suite.attrib.get("tests", 0) or 0)
            summary["failures"] += int(suite.attrib.get("failures", 0) or 0)
            summary["errors"] += int(suite.attrib.get("errors", 0) or 0)
            summary["skipped"] += int(suite.attrib.get("skipped", 0) or 0)

            for case in suite.findall("testcase"):
                problem = case.find("failure")
                if problem is None:
                    problem = case.find("error")
                if problem is None:
                    continue
                classname = case.attrib.get("classname", "")
                name = case.attrib.get("name", "")
                message = one_line(
                    problem.attrib.get("message") or problem.text or "test failed"
                )
                summary["failed_cases"].append(f"`{classname} > {name}`: {message}")

    return summary


def read_lint_results() -> dict:
    summary = {
        "present": False,
        "counts": {},
        "errors": [],
        "parse_error": None,
    }
    if not LINT_XML.is_file():
        return summary

    summary["present"] = True
    try:
        root = ET.parse(LINT_XML).getroot()
    except (ET.ParseError, OSError) as exc:
        summary["parse_error"] = str(exc)
        return summary

    for issue in root.iter("issue"):
        severity = issue.attrib.get("severity", "Unknown")
        summary["counts"][severity] = summary["counts"].get(severity, 0) + 1
        if severity.lower() not in {"error", "fatal"}:
            continue
        location = issue.find("location")
        file_ref = ""
        line_ref = ""
        if location is not None and location.attrib.get("file"):
            file_ref = relative(location.attrib["file"])
            if location.attrib.get("line"):
                line_ref = f":{location.attrib['line']}"
        message = one_line(issue.attrib.get("message", "lint error"))
        issue_id = issue.attrib.get("id", "Lint")
        summary["errors"].append(f"`{issue_id}` at `{file_ref}{line_ref}`: {message}")

    return summary


def build_summary() -> str:
    reference_outcome = os.environ.get("REFERENCE_OUTCOME") or "unknown"
    outcome = os.environ.get("VERIFY_OUTCOME") or "unknown"
    sha = os.environ.get("WORKFLOW_SHA") or os.environ.get("GITHUB_SHA") or "unknown"
    ref = os.environ.get("WORKFLOW_REF") or os.environ.get("GITHUB_REF") or "unknown"
    tests = read_junit_results()
    lint = read_lint_results()

    lines = [
        "## FleetPulse Android CI summary",
        "",
        f"- Ref: `{ref}`",
        f"- Commit: `{sha}`",
        f"- Reference-data validation outcome: **{reference_outcome}**",
        f"- Verification step outcome: **{outcome}**",
    ]

    if outcome == "success" and DEBUG_APK.is_file():
        lines.append(
            f"- Debug APK produced: `{DEBUG_APK.relative_to(ROOT)}` ({DEBUG_APK.stat().st_size:,} bytes)"
        )
    elif outcome == "success":
        lines.append("- Debug APK: missing even though verification succeeded")
    else:
        lines.append(
            "- Debug APK: not reported because the verification step did not succeed"
        )

    lines += ["", "### JVM unit tests"]
    if tests["files"] == 0:
        lines.append(
            "No JUnit XML reports were produced. The build likely failed during "
            "configuration, Kotlin compilation, or before tests ran; check the "
            "`Run CI verification` step log."
        )
    else:
        lines.append(
            f"- {tests['tests']} tests in {tests['files']} files "
            f"({tests['failures']} failures, {tests['errors']} errors, "
            f"{tests['skipped']} skipped)"
        )
        if tests["failed_cases"]:
            lines.append("- Failed tests:")
            for item in tests["failed_cases"][:MAX_FAILURES]:
                lines.append(f"  - {item}")
            remaining = len(tests["failed_cases"]) - MAX_FAILURES
            if remaining > 0:
                lines.append(f"  - … and {remaining} more (see test reports artifact)")
        for parse_error in tests["parse_errors"][:5]:
            lines.append(f"- Report parse warning: {parse_error}")
        lines.append(
            "- Reports: `app/build/reports/tests/testDebugUnitTest/index.html` "
            "and `app/build/test-results/testDebugUnitTest/`"
        )

    lines += ["", "### Android lint"]
    if not lint["present"]:
        lines.append(
            "No lint XML report was produced (lint may not have run after an "
            "earlier failure); check the `Run CI verification` step log."
        )
    elif lint["parse_error"]:
        lines.append(f"Could not parse lint report: {lint['parse_error']}")
    else:
        counts = lint["counts"]
        total_warnings = sum(
            count for severity, count in counts.items() if severity.lower() == "warning"
        )
        total_errors = counts.get("Error", 0) + counts.get("Fatal", 0)
        other = sum(counts.values()) - total_warnings - total_errors
        lines.append(
            f"- {total_errors} errors, {total_warnings} warnings, {other} informational"
        )
        if lint["errors"]:
            lines.append("- Lint errors:")
            for item in lint["errors"][:MAX_FAILURES]:
                lines.append(f"  - {item}")
        lines.append(
            "- Reports: `app/build/reports/lint-results-debug.html` / `.xml` / `.txt`"
        )

    next_steps = []
    if reference_outcome not in {"success", "unknown"}:
        next_steps.append(
            "- Run `./scripts/check-reference-assets.sh` locally to see the dataset "
            "validation or asset-parity error (both `validate_database.py` copies "
            "and `diff -rq vehicle-reference app/src/main/assets/vehicle-reference`)."
        )

    if outcome != "success":
        if outcome != "skipped":
            next_steps.append(
                "- Open the failed `Run CI verification` step log for the exact "
                "Gradle task and compiler/test error."
            )
        next_steps.append(
            "- Download the `fleetpulse-test-lint-reports-<run-id>-<sha>` artifact "
            "when reports were produced."
        )
        next_steps.append(
            "- The debug APK is only uploaded and reported as available after the "
            "verification step succeeds."
        )

    if next_steps:
        lines += ["", "### Next steps", *next_steps]

    return "\n".join(lines) + "\n"


def main() -> int:
    try:
        summary = build_summary()
    except Exception as exc:  # defensive: never turn a reporting hiccup into a build failure
        summary = (
            "## FleetPulse Android CI summary\n\n"
            f"Summary generation failed: {one_line(str(exc))}\n"
            "See the `Run CI verification` step log and uploaded reports.\n"
        )
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary_path:
        try:
            path = Path(summary_path)
            path.parent.mkdir(parents=True, exist_ok=True)
            with path.open("a", encoding="utf-8") as handle:
                handle.write(summary)
        except OSError as exc:
            print(f"warning: could not write GITHUB_STEP_SUMMARY: {exc}", file=sys.stderr)
    print(summary, end="")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
