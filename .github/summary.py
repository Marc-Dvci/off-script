"""Writes the test counts of this run as a table for the run page."""
import glob
import xml.etree.ElementTree as xml

print("### Tests\n\n| Suite | Tests | Failed | Skipped |\n|---|---:|---:|---:|")
for name, folder in (
    ("Rules on the JVM", "core/build/test-results/jvmTest"),
    ("The same rules in JavaScript", "core/build/test-results/jsNodeTest"),
    ("Booth server", "booth/build/test-results/test"),
):
    suites = [xml.parse(path).getroot() for path in glob.glob(f"{folder}/*.xml")]
    counts = [sum(int(suite.get(key, 0)) for suite in suites) for key in ("tests", "failures", "skipped")]
    print(f"| {name} | {counts[0]} | {counts[1]} | {counts[2]} |")
