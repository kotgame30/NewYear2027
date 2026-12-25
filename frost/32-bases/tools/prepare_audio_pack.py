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
        "crank", "rotor", "latch", "seal", "link", "drill", "split",
        "watch_alarm", "contact_bell", "quiet_tap", "drill_call", "line_fault", "line_live",
        "black_out", "trip_ready", "trip_warning", "reload", "mist_prime", "interference",
        "escape_trip", "evacuation", "paper_pin", "paper_print",
        "sluice_fill", "sluice_return", "valve", "solder", "charged", "paper_cut", "cartridge",
        "radio_lock", "plume_smoke", "plume_resin", "plume_frost", "plume_weak")


RANGE={"watch_alarm":23,"contact_bell":13,"quiet_tap":5,"drill_call":12,"line_fault":10,"line_live":9,"black_out":9,"trip_ready":8,"trip_warning":12,"reload":9,"mist_prime":10,"interference":8,"escape_trip":14,"evacuation":24,"paper_pin":7,"paper_print":6,
    "sluice_fill":13,"sluice_return":12,"valve":10,"solder":7,"charged":7,"paper_cut":9,
    "cartridge":8,"radio_lock":6,"plume_smoke":11,"plume_resin":11,"plume_frost":11,"plume_weak":11}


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
                "sounds": [dict(name=f"frostbases:local/{name}",attenuation_distance=RANGE.get(cue,16))],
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
