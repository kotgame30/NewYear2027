#!/usr/bin/env python3
"""Build the optional local FrostBases sound pack from user-provided Ogg Vorbis clips."""

import argparse
import json
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

SERIES = ("despicable", "phineas")
CUES = ("access_granted", "access_denied", "sensor_trip", "alarm", "power_lost",
        "install", "open", "close", "breached", "on", "off",
        "engine_start", "engine_work", "engine_stop", "contact", "fuel", "reserve", "low", "load_lost",
        "crank", "rotor", "latch", "seal", "link", "drill", "split")


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("clips", type=Path, help="Folder with despicable/ and phineas/ .ogg files")
    cli.add_argument("output", type=Path, help="New resource-pack ZIP")
    options = cli.parse_args()
    if not options.clips.is_dir():
        cli.error("The clips folder must exist.")

    sounds = {}
    files = {}
    for series in SERIES:
        for cue in CUES:
            name = f"{series}/{cue}"
            clip = options.clips / f"{name}.ogg"
            if not clip.exists():
                continue
            if not clip.is_file():
                cli.error(f"Expected an .ogg file at {clip}")
            with clip.open("rb") as raw:
                header = raw.read(64)
            ident = header.find(b"\x01vorbis")
            if not header.startswith(b"OggS") or ident < 0 or len(header) <= ident + 11:
                cli.error(f"{clip} must be an Ogg Vorbis file.")
            if header[ident + 11] != 1:
                cli.error(f"{clip} must be mono for positional audio.")
            sounds[f"device.{series}.{cue}"] = {
                "replace": True,
                "subtitle": f"subtitles.frostbases.{cue}",
                "sounds": [f"frostbases:local/{name}"],
            }
            files[f"assets/frostbases/sounds/local/{name}.ogg"] = clip

    with ZipFile(options.output, "x", ZIP_DEFLATED) as output:
        output.writestr("pack.mcmeta", json.dumps({
            "pack": {"pack_format": 34, "description": "FrostBases - local equipment sounds"}
        }))
        output.writestr("assets/frostbases/sounds.json", json.dumps(sounds, indent=2))
        for target, clip in files.items():
            output.write(clip, target)
    print(f"{options.output} ({len(files)} optional sound overrides)")


if __name__ == "__main__":
    main()
