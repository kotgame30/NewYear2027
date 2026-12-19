"""Run only the verified scripts on disposable marker fixtures, without installing anything."""
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile


def snapshot(root):
    return {p.relative_to(root): p.read_bytes() for p in root.rglob("*") if p.is_file()}


def check(shell, package):
    with zipfile.ZipFile(package) as archive:
        for name in ("Start-DeepWinter.ps1", "server.ps1"):
            for party in (False, True):
                with tempfile.TemporaryDirectory() as tmp:
                    folder = Path(tmp)
                    script = folder / name
                    script.write_bytes(archive.read(name))
                    rt = folder / ("runtime-party" if party else "runtime")
                    world = rt / "Frost1211"
                    world.mkdir(parents=True)
                    (rt / "frost-1211.marker").write_text("Frost1211")
                    (rt / ".party-server").write_text("party")
                    if not party:
                        (world / ".lodge-only").write_text("lodge-1")
                    (world / "level.dat").write_bytes(b"fixture")
                    before = snapshot(folder)
                    args = [shell, "-NoProfile", "-File", script, "-PrepareOnly"]
                    if party:
                        args.append("-Party")
                    result = subprocess.run(args, cwd=folder, timeout=18, stdout=subprocess.PIPE,
                                            stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
                    expected = b"Never reuse" if party else b"Party saves require"
                    if not result.returncode or expected not in result.stdout or snapshot(folder) != before:
                        raise RuntimeError(f"Unexpected result {name}, party={party}")
                    print("GUARD PASS", name, party, "foreign save refused before setup")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("python guards.py <pwsh> <verified-server-setup.zip>")
    check(*sys.argv[1:])
