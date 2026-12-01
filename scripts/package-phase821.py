#!/usr/bin/env python3
"""Create the verified, portable AugmentWild 8.2.1 release candidate."""
from hashlib import sha1, sha256
from pathlib import Path
import argparse
import runpy
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
PACK = Path("distribution/augmentwild-26.3.zip")
PACK_URL = ("https://raw.githubusercontent.com/anohino88/wmdrkd/"
            "a36fcb9c13789de15d209ee269321202617ce3d5/" + PACK.as_posix())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    pack = ROOT / PACK
    installer = runpy.run_path(str(ROOT/"scripts/install-pack.py"))
    digest = installer["verified"](pack,PACK_URL)
    files = {
        "plugins/AugmentWild.jar": args.jar.read_bytes(),
        PACK.as_posix(): pack.read_bytes(),
        "README.md": (ROOT/"docs/art821/part5/install-ko.md").read_bytes(),
        "CHANGELOG.md": (ROOT/"docs/art821/part5/changes-ko.md").read_bytes(),
        "client-checklist.md": (ROOT/"docs/art821/part5/client-checklist-ko.md").read_bytes(),
    }
    for name in ("install-pack.py","prepare-visual-test.sh"):
        files["scripts/"+name] = (ROOT/"scripts"/name).read_bytes()
    with ZipFile(args.jar) as jar:
        required = {"plugin.yml","io/github/augmentwild/AugmentWildPlugin.class","art-pack.sha1"}
        if jar.testzip() or not required <= set(jar.namelist()):
            raise ValueError("Invalid plugin JAR structure")
        if jar.read("art-pack.sha1").decode().strip() != digest:
            raise ValueError("Plugin and published pack hashes differ")
    files["config.example.yml"] = (
        "# Copy settings individually when upgrading an existing server.\n"
        "arena:\n  world: world\n"
        "art:\n  url: \"" + PACK_URL + "\"\n  sha1: \"" + digest + "\"\n"
        "dev:\n  combat-lab:\n    enabled: false\n").encode()
    for label, hash_fn in (("SHA1",sha1),("SHA256",sha256)):
        output = "".join(f"{hash_fn(content).hexdigest()}  {name}\n" for name,content in sorted(files.items())
                         if not name.endswith("SUMS"))
        files[label+"SUMS"] = output.encode()
    args.output.parent.mkdir(parents=True,exist_ok=True)
    with ZipFile(args.output,"w") as archive:
        for name,content in sorted(files.items()):
            entry = ZipInfo(name,(2026,1,1,0,0,0))
            entry.create_system = 3
            entry.external_attr = (0o100755 if name.endswith(".sh") else 0o100644) << 16
            archive.writestr(entry,content,compress_type=ZIP_DEFLATED,compresslevel=9)
    with ZipFile(args.output) as archive:
        if archive.testzip() or archive.read(PACK.as_posix()) != pack.read_bytes():
            raise ValueError("Cannot read back the candidate archive")
    digest256 = sha256(args.output.read_bytes()).hexdigest()
    args.output.with_suffix(".zip.sha256").write_text(f"{digest256}  {args.output.name}\n")
    print(f"AW_RELEASE_PACKAGE pack_sha1={digest} archive_sha256={digest256}")

if __name__ == "__main__":
    main()
