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

# Both search surfaces must share one canonical alias map and resolver.
if source.count("private val labAliasMap=mapOf(") != 1:
    sys.exit("ERROR: Expected exactly one canonical labAliasMap")
if "resolveLabAliasCodes(normalizedQuery)" not in source:
    sys.exit("ERROR: General laboratory category search is not using the shared resolver")
if "val aliasCodes=resolveLabAliasCodes(q)" not in source:
    sys.exit("ERROR: Laboratory calculator is not using the shared resolver")

match = re.search(
    r"private\s+val\s+labAliasMap\s*=\s*mapOf\((.*?)\n\s*\)",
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

# Critical search regressions: these must work in the general search and lab calculator.
required_queries = {
    "fbs": ["800400"],
    "fastingbloodsugar": ["800400"],
    "قندناشتا": ["800400"],
    "قندخونناشتا": ["800400"],
    "cbc": ["802000"],
    "amh": ["803510"],
    "antidsdna": ["803505"],
    "g6pd": ["800580"],
    "folicacid": ["801125"],
    "pth": ["801500"],
    "ntprobnp": ["803660"],
    "bloodgas": ["801080", "801082"],
    "covidrapid": ["805120"],
    "psa": ["801820"],
    "freepsa": ["801825"],
    "betahcg": ["801590", "801591"],
    "freebetahcg": ["801620"],
}
for query, expected in required_queries.items():
    actual = aliases.get(query)
    if actual != expected:
        errors.append(f"search regression for {query}: expected {expected}, got {actual}")

# Non-laboratory clinical aliases must resolve only to existing gynecology tariff codes.
clinical_match = re.search(
    r"private\\s+val\\s+clinicalAliasMap\\s*=\\s*mapOf\\((.*?)\\n\\s*\\)",
    source,
    flags=re.DOTALL,
)
if not clinical_match:
    errors.append("missing clinicalAliasMap")
else:
    clinical_entries = dict(
        (alias, re.findall(r'"(\\d{6})"', raw_codes))
        for alias, raw_codes in re.findall(r'"([^"]+)"\\s+to\\s+listOf\\(([^)]*)\\)', clinical_match.group(1))
    )
    expected_dc = ["501795", "501785", "502190", "502195", "502210", "502218"]
    for alias in ("d&c", "dc", "dilatationandcurettage", "dilationandcurettage", "دیلاتاسیونکورتاژ", "اتساعوکورتاژ"):
        if clinical_entries.get(alias) != expected_dc:
            errors.append(f"D&C alias regression for {alias}: expected {expected_dc}, got {clinical_entries.get(alias)}")
    for alias, codes in clinical_entries.items():
        if not codes:
            errors.append(f"clinical alias has no target code: {alias}")
        for code in codes:
            if code not in database_codes:
                errors.append(f"clinical alias target code does not exist: {alias} -> {code}")
            if not code.startswith(("501", "502")):
                errors.append(f"non-gynecology code mapped from clinical alias {alias}: {code}")

if 'cat.title=="زنان و زایمان" && code in gynecologyAliasCodes' not in source:
    errors.append("D&C alias results are not explicitly scoped to the gynecology category")

print(f"Laboratory aliases checked: {len(aliases)}")
print(f"Distinct target codes checked: {len(targets)}")
print(f"Required search regressions checked: {len(required_queries)}")
print(f"Tariff records available: {len(database_codes)}")

if errors:
    print("VALIDATION FAILED:")
    for error in errors:
        print(f" - {error}")
    sys.exit(1)

print("PASS: alias targets exist in the 1405 database and required search regressions are mapped.")
