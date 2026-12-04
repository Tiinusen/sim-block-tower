#!/usr/bin/env python3
"""Offline integrity checker for the A1 architecture package, not a NeoForge build.
Run with python ARKITEKTUR/VERIFIERING/kontrollera_architektur.py from anywhere.
"""
from pathlib import Path
import hashlib, json, sys
ROOT = Path(__file__).resolve().parents[2]
manifest = ROOT / "ARKITEKTUR/VERIFIERING/SHA256-ARKITEKTUR-A1.txt"
errors = []
checked = 0
for lineno, line in enumerate(manifest.read_text(encoding="utf-8").splitlines(), 1):
    if not line.strip() or line.startswith('#'):
        continue
    if '  ' not in line:
        errors.append(f"manifest line {lineno}: wrong format")
        continue
    expected, rel = line.split('  ', 1)
    p = ROOT / rel
    if not p.is_file():
        errors.append(f"MISSING: {rel}")
        continue
    actual = hashlib.sha256(p.read_bytes()).hexdigest()
    if actual != expected:
        errors.append(f"SHA256 MISMATCH: {rel}")
    checked += 1
catalog = ROOT / "ARKITEKTUR/KONTRAKT/command-contract-catalog-v1.json"
try:
    data = json.loads(catalog.read_text(encoding="utf-8"))
    assert data['schemaVersion'] == 1
    assert data['documentStatus'] == 'A1_DESIGN_CANDIDATE'
    assert len(data['commandExamples']) >= 10
except Exception as ex:
    errors.append(f"CATALOG BAD: {ex}")
if errors:
    print(f"ARCHITECTURE INTEGRITY FAIL ({len(errors)}):")
    for e in errors:
        print(e)
    sys.exit(1)
print(f"ARCHITECTURE INTEGRITY PASS: {checked} file checksums and JSON catalog valid")
print("No NeoForge build or Minecraft runtime test was run by this integrity check.")
