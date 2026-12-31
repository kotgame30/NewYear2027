"""Approved sound cuts. Keep the credits alongside the files in the release."""
from pathlib import Path
import json

BANKS={
    "capercaillie":("alert","fan","parry","sabre","hurt","fall"),
    "bell":("step","lift","toll1","toll2","toll3","crush","hurt","fall"),
    "dancer":('mask', 'step', 'ready', 'moon', 'spin', 'sun', 'bow', 'riposte', 'hurt', 'fall'),
    "widow":('wake', 'cast', 'split', 'return', 'shatter', 'lunge', 'stab', 'hurt', 'fall'),
    "lynx":("alert","paw","focus","rune1","rune2","rune3","blade","pounce","land","hurt","fall"),
    "smith":('alert', 'step', 'stoke', 'lift', 'swing', 'forge1', 'forge2', 'forge3', 'crush', 'remove', 'set', 'hurt', 'fall'),
    "stag":('alert', 'step', 'draw', 'lock', 'loose', 'gather', 'fan', 'volley', 'brace', 'butt', 'hurt', 'fall'),
    "owl":('alert', 'step', 'raise', 'lock', 'shot', 'open', 'close', 'mark', 'shatter', 'brace', 'butt', 'hurt', 'fall'),
}

def add_sounds(blobs):
    base="assets/frostwanderers/"
    events={}
    for mob,roles in BANKS.items():
        root=Path(__file__).parent/"audio"/mob
        for i,role in enumerate(roles,1):
            name=f"{i:02}_{role.rstrip('0123456789')}"
            data=(root/(name+".ogg")).read_bytes()
            assert data[:4]==b"OggS"
            blobs[base+f"sounds/{mob}/{name}.ogg"]=data
            events[f"{mob}.{role}"]={"sounds":[f"frostwanderers:{mob}/{name}"]}
        blobs[f"META-INF/{mob}-credits.txt"]=(root/"credits.txt").read_bytes()
    blobs[base+"sounds.json"]=json.dumps(events,sort_keys=True).encode()
