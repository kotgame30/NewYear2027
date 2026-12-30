"""Exercise the ordered store with the shipped binary and an empty disposable directory."""
from argparse import ArgumentParser
import os
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory
import zipfile


def main():
    parser = ArgumentParser()
    for flag in ("jdk", "libraries", "jar"):
        parser.add_argument("--" + flag, type=lambda s: Path(s).resolve(), required=True)
    opt = parser.parse_args()
    with zipfile.ZipFile(opt.jar) as z:
        if "fw/season/RecordStore.class" not in z.namelist():
            raise ValueError("use the common JAR")
    source = Path(__file__).with_name("SaveCheck.java").resolve()
    gson = [p for p in (opt.libraries / "com/google/code/gson/gson").glob("*/gson-*.jar")
            if not p.name.endswith(("-sources.jar", "-javadoc.jar"))]
    if not gson:
        raise ValueError("missing gson in client libraries")
    with TemporaryDirectory(prefix="storage-", dir=opt.jar.parent) as temp:
        path = Path(temp)
        cp = os.pathsep.join(map(str, [opt.jar, sorted(gson)[-1], path]))
        flags = ["-Djava.io.tmpdir=" + temp, "-Duser.home=" + temp, "-XX:-UsePerfData",
                 "-Xmx128m", "-Dfile.encoding=UTF-8"]
        env = dict(os.environ, TEMP=temp, TMP=temp, TMPDIR=temp)
        javac, java = [opt.jdk / "bin" / (f + (".exe" if os.name == "nt" else "")) for f in ("javac", "java")]
        run([javac, *("-J" + f for f in flags), "--release", "21", "-encoding", "UTF-8", "-proc:none",
             "-cp", cp, "-d", temp, source], cwd=temp, env=env, check=True)
        run([java, *flags, "-ea", "-cp", cp, "fw.season.SaveCheck", path / "test"], cwd=temp, env=env, check=True)


if __name__ == "__main__":
    main()
