# NewYear2027: Lucky Survival

Current development snapshot, not a finished server pack. The old round-based implementation remains in Git history.

Free Minecraft survival with the original Lucky Block mod. Current test stack: Minecraft Java 1.21.8, Java 21, NeoForge 21.8.57 and Kotlin for Forge 5.12.0. Install the original dependencies separately from the official links in the [development notes](frost/11-lucky-survival/README.md).

- [Our current LuckyGroundwork mod JAR](frost/11-lucky-survival/LuckyGroundwork.jar), [SHA-256](frost/11-lucky-survival/SHA256SUMS.txt) and [source](frost/11-lucky-survival/groundwork).
- [Test notes](frost/11-lucky-survival/RESULTS.md) and [design for mandatory group events](frost/11-lucky-survival/EVENT-DESIGN.md).
- [WinterSurvival.zip](frost/11-lucky-survival/WinterSurvival.zip) is the playtest map. The 1700 × 1700 Overworld contains 288 original Lucky Blocks across eight districts. The shop, currency and group events are still pending.
- The approved map export is the only world archive in this snapshot. It contains clean generated terrain and the site manifest. Install third-party mods separately. Test profiles, player data, server settings and logs are omitted.

## Работа вдвоём и через ChatGPT

- [AGENTS.md](AGENTS.md) — с чего начать, как делить задачи и что нельзя менять без команды.
- [STATUS.md](STATUS.md) — что подтверждено и какой следующий шаг.
- [CHANGELOG.md](CHANGELOG.md) — история проекта. Обновляйте её в каждом PR, а после push пишите в своём чате: что изменилось, что проверили и что осталось.
