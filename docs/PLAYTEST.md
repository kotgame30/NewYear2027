# NewYear2027

Private project. This snapshot records the source overlays, map tooling and tests for the verified 0.23.4-bases playtest. It does not contain the live server, saved worlds, player files, backups, logs, credentials or binaries. The separate 0.24.0 roles and unfinished teams branch are not included.

## Snapshot

- Visual stages: visual/02-demo, visual/03-city, visual/04-signals.
- Gameplay stages: gameplay/01-contracts through gameplay/04-bases.
- The historical build scripts compile source overlays against pinned local JARs. This is a source snapshot, not a self-contained clean-clone build. Keep the existing local release directories, JDK 21, Paper 1.21.11 build 132 (and its libraries) and the original map and resource pack next to the development project. Do not fetch a similarly named baseline from an unverified source.
- Latest tested JAR SHA-256: AEA395D483A9AFA25116809F9C42C391B1FAE2A0804C8390322BBDD1337BC2A2.
- Original pinned 0.23.0 JAR SHA-256: 283A50E267DB471DC360860A8D7431A4FEABF0F463BC9D2CE443525A3EDD9432.

## Local playtest

From the full local project, change directory to gameplay/04-bases and run:

    powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\play.ps1

Wait for Done and use the localhost address printed by the launcher in Minecraft Java Edition 1.21.11. Choose a base and contract at the steward, mark ready, and use 'ny event launch 420' in the test server console. Stop with 'stop'. This isolated preview is not an Internet-facing server.
