"""Re-run selected historical geometry and source checks, not Minecraft."""
from pathlib import Path
import hashlib, json, shutil, subprocess, sys
ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent

def verify(item):
    p = ROOT / item['path']
    if hashlib.sha256(p.read_bytes()).hexdigest() != item['sha256']:
        raise ValueError(f'Historical input changed: {p}')
    return p

def main(output):
    manifest = json.loads((HERE/'source-manifest.json').read_text())
    for item in manifest['files']:
        verify(item)
    for p in sorted((HERE/'standalone').glob('*.py')):
        subprocess.run([sys.executable, '-B', p], cwd=output, check=True, timeout=30)
    for profile, spec in manifest['profiles'].items():
        target = output/profile
        (target/'VERIFIERING').mkdir(parents=True, exist_ok=True)
        for item in spec['inputs']:
            p = target/item['member']
            p.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(verify(item), p)
        for rel in spec['scripts']:
            src = ROOT/rel
            dest = target/'VERIFIERING'/src.name
            shutil.copyfile(src, dest)
            subprocess.run([sys.executable, '-B', dest], cwd=target, check=True, timeout=30)
    subprocess.run([sys.executable, '-B', HERE/'frozen-releases/run_checks.py', output/'frozen-releases'], cwd=output, check=True, timeout=90)
    subprocess.run([sys.executable, '-B', HERE/'v53-comparison/verify.py'], cwd=output, check=True, timeout=30)
    print('HISTORICAL_TRANSPORT_STATIC_CHECK_PASS; NO_NATIVE_PROOF')

if __name__ == '__main__':
    main(Path(sys.argv[1]).resolve())
