#!/usr/bin/env python3
"""Validate the offline laboratory alias map against the 1405 tariff database."""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
KOTLIN = ROOT / "app/src/main/java/ir/medica/app/MainActivity.kt"
TARIFFS = ROOT / "app/src/main/assets/tariffs_1405.json"

source = KOTLIN.read_text(encoding="utf-8")
match = re.search(
    r"val\s+aliasMap\s*=\s*mapOf\((.*?)\n\s*\)\s*\n\s*val\s+exactAliases",
    source,
    flags=re.DOTALL,
)
if not match:
    sys.exit("ERROR: Could not locate lab aliasMap in MainActivity.kt")

entries = re.findall(r'"([^"]+)"\s+to\s+listOf\(([^)]*)\)', match.group(1))
if not entries:
    sys.exit("ERROR: No laboratory aliases were parsed")

aliases = {}
targets = set()
errors = []
for alias, raw_codes in entries:
    if alias in aliases:
        errors.append(f"duplicate alias: {alias}")
    codes = re.findall(r'"(\d{6})"', raw_codes)
    if not codes:
        errors.append(f"alias has no six-digit target code: {alias}")
    aliases[alias] = codes
    targets.update(codes)
    for code in codes:
        if not code.startswith("8"):
            errors.append(f"non-laboratory code {code} mapped from alias {alias}")

try:
    records = json.loads(TARIFFS.read_text(encoding="utf-8"))
except Exception as exc:
    sys.exit(f"ERROR: Cannot read tariff database: {exc}")

database_codes = {
    str(item.get("code", "")).strip()
    for item in records
    if isinstance(item, dict)
}
missing = sorted(targets - database_codes)
for code in missing:
    errors.append(f"alias target code does not exist in tariffs_1405.json: {code}")

print(f"Laboratory aliases checked: {len(aliases)}")
print(f"Distinct target codes checked: {len(targets)}")
print(f"Tariff records available: {len(database_codes)}")

if errors:
    print("VALIDATION FAILED:")
    for error in errors:
        print(f" - {error}")
    sys.exit(1)

print("PASS: every alias has a six-digit laboratory target present in the 1405 tariff database.")
