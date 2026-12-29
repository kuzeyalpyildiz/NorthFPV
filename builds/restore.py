"""Run python restore.py from any directory to restore the APK beside this file."""
from pathlib import Path
from hashlib import sha256

base = Path(__file__).resolve().parent
digest, name = (base / "SHA256SUMS").read_text().split()
output = base / name
parts = sorted(base.glob(name + ".part*"))
data = b"".join(p.read_bytes() for p in parts)
if sha256(data).hexdigest() != digest:
    raise SystemExit("APK checksum mismatch. Check that all parts are present.")
if output.exists() and output.read_bytes() != data:
    raise SystemExit("A different APK already exists. Move it before restoring.")
output.write_bytes(data)
print("Verified", output)
