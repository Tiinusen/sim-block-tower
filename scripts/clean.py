"""Remove only disposable output, retaining the approved dependency cache, serialized with default Build and Test."""
from native_activation import run_lock, clean_output

if __name__=='__main__':
    try:
        with run_lock(): clean_output()
    except (OSError,RuntimeError) as exc:
        raise SystemExit(str(exc))
