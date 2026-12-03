"""Remove only the repository-root generated output, never retained sources or evidence."""
from pathlib import Path
import shutil

root = Path(__file__).resolve().parent.parent
out = root / "dist"
if out.is_symlink():
    raise SystemExit("Refusing to clean a symlinked dist directory.")
# Windows junctions are not ordinary directories and must not redirect deletion.
if hasattr(out, "is_junction") and out.is_junction():
    raise SystemExit("Refusing to clean a junctioned dist directory.")
if out.exists():
    if not out.is_dir():
        raise SystemExit("Refusing to clean non-directory dist.")
    shutil.rmtree(out)
print("Clean: dist is absent. Source, .topics, and retained evidence were not selected.")
