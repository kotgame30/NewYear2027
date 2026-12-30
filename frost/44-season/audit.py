"""Verify the assembled pair and dedicated startup without exposing the log."""
import argparse
import sys
import re
from pathlib import Path
import install


def configuration(server):
    path = server / "config" / "fw-season.properties"
    install.require(install.regular(path.parent) and install.regular(path), "L05")
    if not path.exists():
        return install.digest(b"")
    install.require(path.is_file() and path.stat().st_size <= 8192, "L05")
    return install.checksum(path)


def audit(log, on, orders=False, server=None, desk=False):
    # This file must be from the matching startup on an isolated copy. No paths or content printed.
    required = ("LUCKY INTEGRATED READY", "FROST ROTATION READY", "FROST FIELD READY",
                "FW30 W07 READY", "FROST TABLE READY", "FW30 READY", "FW30 MODULE OK",
                "FW30 LINK OK" if on else "FW30 STANDBY", "THEATRE CAMPAIGN READY",
                "SNOW THEATRE READY", "Done (")
    if orders:
        required += ("FW30 ORDERS READY",)
    errors = ("FW30 CHECK", "FROST ROTATION SERVICE CHECK", "LUCKY INTEGRATED Startup disabled",
              "Encountered an unexpected exception", "Failed to start the minecraft server",
              "FROST ROTATION CUSTOM MAP NEEDS CONFIG", "FROST ROTATION NO VENUE",
              "SERVER IS RUNNING IN OFFLINE/INSECURE MODE", "Failed to request yggdrasil public key",
              "FW30 STANDBY" if on else "FW30 LINK OK")
    present = set()
    boots = 0
    stamps = []
    last_desk = None
    with log.open(encoding="utf-8-sig", errors="replace") as stream:
        for line in stream:
            if re.search(r"\[(?:Server )?CHAT\]|<[^>]+> ", line, flags=re.I):
                continue
            if any(k in line for k in errors):
                raise install.CheckError("L03")
            table = re.search(r"\bFROST TABLE ([A-Z]+) seats=(\d+) desk=([A-Z]+)\s*$", line)
            if table:
                last_desk = table.groups()
            stamp = re.search(r"\bFW30 CONFIG ([0-9a-f]{64})\s*$", line)
            if stamp:
                stamps.append(stamp[1])
            present.update(k for k in required if k in line)
            if "FW30 MODULE OK" in line:
                boots += 1
    install.require(boots == 1, "L04")
    if server is not None:
        install.require(stamps == [configuration(server)], "L06")
    if desk:
        install.require(last_desk == ("IDLE", "0", "READY"), "L07")
    for n, key in enumerate(required):
        install.require(key in present, f"L{10+n}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--client", type=Path, required=True)
    parser.add_argument("--server", type=Path, required=True)
    parser.add_argument("--console", type=Path, required=True,
                        help="full redirected console from a single boot. Never paste the log in a report")
    parser.add_argument("--campaign", action="store_true", help="require an active link instead of rehearsal")
    parser.add_argument("--w07", action="store_true", help="verify W07 supplies in the installed server")
    parser.add_argument("--orders", action="store_true", help="require the order bridge when the matching market is installed")
    parser.add_argument("--desk", action="store_true", help="require the bound B counter in the last console table status")
    a = parser.parse_args()
    try:
        info = install.install([(False, a.client.absolute()), (True, a.server.absolute())], True, w07=a.w07)
        audit(a.console, a.campaign, a.orders, a.server, a.desk)
    except install.CheckError as ex:
        print("FW30 CHECK", ex)
        return 2
    except Exception:
        print("FW30 CHECK L00")
        return 3
    print("FW30 BOOT OK", info["version"], "campaign" if a.campaign else "standby")
    return 0


if __name__ == "__main__":
    sys.exit(main())
