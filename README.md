# NewYear2027: Lucky Survival

Current development snapshot, not a finished server pack. The old round-based implementation remains in Git history.

Free Minecraft survival with the original Lucky Block mod. Current test stack: Minecraft Java 1.21.8, Java 21, NeoForge 21.8.57 and Kotlin for Forge 5.12.0. Install the original dependencies separately from the official links in the [development notes](frost/11-lucky-survival/README.md).

- [Our current LuckyGroundwork mod JAR](frost/11-lucky-survival/LuckyGroundwork.jar), [SHA-256](frost/11-lucky-survival/SHA256SUMS.txt) and [source](frost/11-lucky-survival/groundwork).
- [Test notes](frost/11-lucky-survival/RESULTS.md) and [design for mandatory group events](frost/11-lucky-survival/EVENT-DESIGN.md).
- The current map test is unfinished. The existing map export script expects a verified site manifest; there is no finished WinterSurvival.zip here. The next target is about 1700 by 1700, rather than the prototype's 2400 by 2400. The shop, currency and group events are not represented as a finished release.
- No third-party binaries, test profiles, player data, real server configuration, logs or world saves are included. Preview and testing scripts expect downloaded dependencies and a local development layout, as described in the development notes.

## Работа вдвоём и через ChatGPT

- [AGENTS.md](AGENTS.md) — с чего начать, как делить задачи и что нельзя менять без команды.
- [STATUS.md](STATUS.md) — что подтверждено и какой следующий шаг.
- [CHANGELOG.md](CHANGELOG.md) — история проекта. Обновляйте её в каждом PR, а после push пишите в своём чате: что изменилось, что проверили и что осталось.
