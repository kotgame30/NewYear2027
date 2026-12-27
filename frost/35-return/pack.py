"""Overlay the nine W11 modules on the published W16 client/server pair."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import sys
import zipfile

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent.parent/'34-three-trials'))
import trials_pack as base

UPSTREAM = 'FrostWar-0.9.13-'
PINS = {
    base.GUEST: 'ceb922cdc38e528f19e9de7f4c35a9605ecd30e07f32fac45403ed0d2c1e1651',
    base.SERVER: '43c57574af3c76c518c2da1a86a26bd4a54c042810263156041cdc1498c4bc37'
}
VERSION = '0.9.13-W11'
NAME = f'FrostWar-{VERSION}-'
MODULES = [*base.JARS, 'FrostNorthernAtlas.jar']
RUNTIME = 'runtime-return'
PORT = '39487'


def audit(stage, out):
    # Reuse the checks for all original components, pins and the base world.
    base.NAME, base.RUNTIME, base.PORT, base.JARS = NAME, RUNTIME, PORT, MODULES
    base.verify(out, stage)
    with zipfile.ZipFile(out/(NAME+base.GUEST)) as client:
        meta = json.loads(client.read('modrinth.index.json'))
        assert meta['versionId'] == VERSION
        for jar in MODULES:
            data = client.read('overrides/mods/'+jar)
            with zipfile.ZipFile(io.BytesIO(data)) as mod:
                keys = mod.namelist()
                assert not mod.testzip() and len(set(keys)) == len(keys)
                assert not any(k.startswith(('audit/', 'qa/', 'traceaudit/')) or k.endswith(('Smoke.class', '.java', '.py', '.log', '.dat')) for k in keys)
                if jar == 'FrostNorthernAtlas.jar':
                    assert 'northatlas/ExpeditionPoints.class' in keys
                    assert b'fw/trials/ExpeditionPane' in mod.read('northatlas/AtlasScreen.class')
                if jar == 'FrostTrials.jar':
                    assert 'fw/trials/Returns.class' in keys
                    assert 'fw/trials/ExpeditionPane.class' in keys
                    assert 'assets/frosttrials/textures/item/sealed_folio.png' in keys
    with zipfile.ZipFile(out/(NAME+base.SERVER)) as pack:
        for ps in ('server.ps1','Start-DeepWinter.ps1'):
            data = pack.read(ps).decode('utf-8-sig')
            assert '$Port='+PORT in data and RUNTIME in data and 'runtime-three-trials' not in data
        assert 'Start-DeepWinter.ps1' in pack.read('Start-DeepWinter.cmd').decode()
    print('W11: paired UI, journal, items, isolated runtime, no probes.')


def build(src, stage, out):
    if out.resolve() in (src.resolve(), stage.resolve()):
        raise ValueError('Keep originals separate')
    for tail, pin in PINS.items():
        key = src/(UPSTREAM+tail)
        if base.digest(key) != pin:
            raise ValueError('Expected v0.9.13 '+key.name)
    out.mkdir(parents=True, exist_ok=True)
    mods = {name:(stage/name).read_bytes() for name in MODULES}
    with zipfile.ZipFile(src/(UPSTREAM+base.GUEST)) as client:
        meta = json.loads(client.read('modrinth.index.json'))
        meta.update(name='FROST WAR · Возвращение',versionId=VERSION,
                    summary='Три повторяемых подземелья и личный журнал походов')
        patch = {'overrides/mods/'+name:data for name,data in mods.items()}
        patch['modrinth.index.json'] = base.encode(meta)
        base.overlay(client,out/(NAME+base.GUEST),patch)
    with zipfile.ZipFile(src/(UPSTREAM+base.SERVER)) as server:
        patch = mods.copy()
        local = [row.split('  ')[1] for row in server.read('SHA256SUMS.txt').decode().splitlines() if row]
        if local[0]!='LuckyGroundwork.jar' or not set(mods).issubset(local):
            raise ValueError('Unexpected module list')
        sizes = [(k,mods[k] if k in mods else server.read(k)) for k in local]
        patch['SHA256SUMS.txt'] = ''.join(hashlib.sha256(data).hexdigest()+'  '+k+'\n' for k,data in sizes).encode()
        for filename in ('Start-DeepWinter.ps1','server.ps1'):
            text = server.read(filename).decode().replace('runtime-three-trials',RUNTIME)
            text = text.replace('$Port=39485','$Port='+PORT).replace('$Port=25565','$Port='+PORT)
            patch[filename] = text.encode()
        instructions = server.read('README.md').decode().replace('0.9.13 · Три испытания',VERSION+' · Возвращение')
        instructions = instructions.replace('runtime-three-trials',RUNTIME).replace('39485',PORT)
        instructions = instructions.split('Нужен новый мир')[0].rstrip()
        instructions += """

## Журнал походов

Откройте «Достижения» в Северном атласе или введите /dungeons. В чате доступна команда /dungeons chat.
После победы театр отдыхает 60 минут, крепость 75, оранжерея 90. Время остановки сервера входит в ожидание.
Выйдите за границу данжа. Если игроки остались внутри, восстановление подождёт.
Новый заход возвращает стражу, загадки и босса. Сундуки пополняются припасами.
Каждый участник боя получает свой набор, а за первую личную победу ещё и очко навыков.
Первая победившая группа получает один трофей этого босса. Его забирает игрок с наибольшим вкладом.
Вклад дают урон и помощь в механиках боя. При полном инвентаре добыча подождёт.
С друзьями можно вернуться за обычным набором, зельем и шансом найти фолиант.
В театре дают зелье лечения, у Рыси скорости, у Стекольщика ночного зрения.

Книгу можно передать. ПКМ позволяет её осмотреть, Shift + ПКМ изучает и расходует.
Изучение сохраняет открытие. Новые ветки и их ранги относятся к следующему этапу.
В старой оранжерее 0.9.13 не было трофея. На копии такого мира его впервые выдаст следующий бой.

Сборка для локального теста. Используйте пару Guest и Server-Setup с одной меткой W11.
Не копируйте её поверх основной игры. Для теста на старом прогрессе берите только резервную копию мира 0.9.13.
"""
        patch['README.md'] = instructions.encode()
        base.overlay(server,out/(NAME+base.SERVER),patch)
    audit(stage,out)
    (out/'SHA256SUMS.txt').write_bytes(''.join(
        base.digest(out/(NAME+tail))+'  '+NAME+tail+'\n' for tail in PINS).encode())


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ('src','stage','out'):
        parser.add_argument(arg,type=Path)
    opt = parser.parse_args()
    build(opt.src,opt.stage,opt.out)
