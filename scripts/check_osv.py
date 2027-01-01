#!/usr/bin/env python3
"""Fail when a component in Gradle verification metadata has an OSV advisory."""

from __future__ import annotations

import json
import re
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
METADATA = ROOT / "gradle" / "verification-metadata.xml"
OSV_BATCH_URL = "https://api.osv.dev/v1/querybatch"
BATCH_SIZE = 100
RETRIES = 3


def components() -> list[tuple[str, str, str]]:
    text = METADATA.read_text(encoding="utf-8")
    return sorted(set(re.findall(
        r'<component group="([^"]+)" name="([^"]+)" version="([^"]+)"',
        text,
    )))


def query_batch(batch: list[dict]) -> list[dict]:
    payload = json.dumps({"queries": batch}).encode()
    for attempt in range(1, RETRIES + 1):
        request = urllib.request.Request(
            OSV_BATCH_URL,
            data=payload,
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                return json.load(response)["results"]
        except (urllib.error.URLError, TimeoutError) as error:
            if attempt == RETRIES:
                raise
            print(f"OSV request failed ({error}); retrying...", file=sys.stderr)
            time.sleep(attempt * 2)
    raise RuntimeError("unreachable")


def main() -> int:
    coords = components()
    if not coords:
        print("No Maven components found in verification metadata.", file=sys.stderr)
        return 1

    queries = [
        {
            "package": {"ecosystem": "Maven", "name": f"{group}:{name}"},
            "version": version,
        }
        for group, name, version in coords
    ]
    results: list[dict] = []
    for start in range(0, len(queries), BATCH_SIZE):
        results.extend(query_batch(queries[start:start + BATCH_SIZE]))
        time.sleep(0.2)
    if len(results) != len(queries):
        print("OSV returned an unexpected number of results.", file=sys.stderr)
        return 1

    vulnerable: list[tuple[str, str, list[str]]] = []
    for (group, name, version), result in zip(coords, results):
        ids = [vulnerability["id"] for vulnerability in result.get("vulns", [])]
        if ids:
            vulnerable.append((f"{group}:{name}", version, ids))

    if not vulnerable:
        print(f"OSV scan clean: {len(coords)} components.")
        return 0

    print(f"OSV found advisories for {len(vulnerable)} component(s):")
    for coordinate, version, ids in vulnerable:
        print(f"  {coordinate}:{version}: {', '.join(ids)}")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
