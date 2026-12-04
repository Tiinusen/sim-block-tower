"""Read-only supplemental SimBlockTower migration-profile guard.
Check primary c14n-v2 seals, local Parent identity, target digest and acyclic
rooted graph. This profile assumes the two current local roots and the current\nrelative Parent representation; legitimate future external or independent roots\nrequire profile revision, not a Tiinex schema failure. Core qualification is separate.\nNot a Tiinex authoring or currentness authority.
"""
from pathlib import Path
import base64
import hashlib
import re
import sys
import urllib.parse

def fail(msg):
    raise ValueError(msg)

def req(value, message):
    if not value:
        fail(message)

def field(text, label):
    values = re.findall(r"^  - " + re.escape(label) + r": (.+)$", text, re.M)
    req(len(values) == 1, f"expected one {label}: {values}")
    return values[0]

def link(value):
    m = re.fullmatch(r"\[([^\]]+)\]\(([^)]+)\)", value)
    req(m, f"not a Markdown link: {value}")
    return m.group(1), m.group(2)

def target(path, value):
    req("://" not in value and not value.startswith("/"), f"not a local relative path: {value}")
    return (path.parent / urllib.parse.unquote(value)).resolve()

def parse(path):
    s = re.sub(r"[ \t]+$", "", path.read_text(encoding="utf-8"), flags=re.M).rstrip()
    header, sep, body = s.partition("\n---\n\n")
    req(sep, f"missing envelope separator: {path}")
    before, sep, footer = s.partition("\n# Continuity Integrity\n")
    req(sep and "# Continuity Integrity" not in footer, f"ambiguous integrity footer: {path}")
    # Core scoped-move may emit the exact plain method ID for a Parent seal.
    # Recognize its maintained equivalent link forms as well; digest checks stay identical.
    entries = []
    for m in re.finditer(r"^- (?:sha256-base64url-c14n-v2|\[sha256-base64url-c14n-v2\]\(https://github\.com/Tiinex/docs/blob/(?:3988951208eb9a8926e84ab42625d4b42fa00c2d|053d46ce082d4ec261b82abc44ecca403d61e240)/\.topics/\.validators/sha256-base64url-c14n-v2\.validator\.md\))\n  - Towards: (.+)\n  - Value: ([A-Za-z0-9_-]{43})$", footer, re.M):
        entries.append((m.group(1), m.group(2), len(before)+len(sep)+m.start(2), len(before)+len(sep)+m.end(2)))
    own = [entry for entry in entries if entry[0] == "self"]
    req(len(own) == 1, f"missing or ambiguous self seal: {path}")
    _, declared, start, end = own[0]
    computed = base64.urlsafe_b64encode(hashlib.sha256((s[:start]+s[end:]).encode()).digest()).decode().rstrip("=")
    req(declared == computed, f"self seal mismatch: {path}")
    current = header.split("\n- Current\n")
    req(len(current) == 2, f"ambiguous Current: {path}")
    a, curr = current
    schema = link(field(curr, "Current Schema"))
    created = field(curr, "Created At")
    parents = a.split("\n- Parent\n")
    req(len(parents) in (1, 2), f"ambiguous Parent: {path}")
    other = [e for e in entries if e[0] != "self"]
    if len(parents) == 1:
        req(not other, f"orphaned Parent seal: {path}")
        return schema, created, declared, None
    parent = parents[1]
    pschema = link(field(parent, "Parent Schema"))
    pcreated = field(parent, "Created At")
    ptrace = target(path, link(field(parent, "Trace"))[1])
    origins = re.findall(r"^    - \[relative\]\(([^)]+)\)$", parent, re.M)
    req(len(origins) == 1 and target(path, origins[0]) == ptrace, f"Parent Origin differs: {path}")
    req(len(other) == 1 and target(path, link(other[0][0])[1]) == ptrace, f"Parent seal target differs: {path}")
    return schema, created, declared, (ptrace, pschema, pcreated, other[0][1])

def verify(root):
    topics = root / ".topics"
    entries = {p.resolve(): parse(p) for p in topics.rglob("*.trace.md")}
    workspace = (topics / ".workspaces/sim-block-tower.workspace.md").resolve()
    entries[workspace] = parse(workspace)
    project = (topics / "001-sim-block-tower.project.trace.md").resolve()
    req(project in entries, "missing Project")
    roots = {p for p, (_,_,_,parent) in entries.items() if parent is None}
    req(roots == {project, workspace}, f"unexpected roots: {roots}")
    req(entries[project][0][0] == "tiinex.project.v1" and entries[workspace][0][0] == "tiinex.workspace.v1", "root schema mismatch")
    for p, (_, _, _, relation) in entries.items():
        if relation is None:
            continue
        parent, schema, created, digest = relation
        req(parent in entries, f"unresolved Parent: {p} -> {parent}")
        req(entries[parent][:3] == (schema, created, digest), f"Parent identity or digest differs: {p}")
    depths = {}
    for p in entries:
        current = p
        seen = set()
        while entries[current][3] is not None:
            req(current not in seen, f"Parent cycle: {p}")
            seen.add(current)
            current = entries[current][3][0]
        req(current == (workspace if p == workspace else project), f"wrong lineage root: {p}")
        depths[p] = len(seen)
    # Check relative links separately: not semantic acceptance.
    links = 0
    for p in entries:
        for value in re.findall(r"\]\(([^)\n]+)\)", p.read_text(encoding="utf-8")):
            if "://" in value or value.startswith(("#","mailto:")):
                continue
            q = target(p, value.split("#")[0])
            req(q.is_relative_to(root) and q.exists(), f"broken/out-of-tree link: {p}: {value}")
            req(q.suffix.lower() != ".zip", f"historical ZIP dependency: {p}: {value}")
            links += 1
    print(f"LOCAL_LINEAGE_GUARD_PASS [SBT local migration profile] {len(entries)} self seals, {len(entries)-len(roots)} Parent relations, {len(roots)} roots, max depth {max(depths.values())}, {links} local links, no cycles; NOT semantic acceptance")

if __name__ == "__main__":
    try:
        verify(Path(sys.argv[1] if len(sys.argv)>1 else Path(__file__).resolve().parents[1]).resolve())
    except (ValueError, KeyError, OSError) as exc:
        sys.exit(f"LOCAL_LINEAGE_GUARD_FAIL [SBT local migration profile]: {exc}")
