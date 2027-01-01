"""Сверка двух архивов /frostmarket catalog. Только чтение, Python 3.10+ без пакетов."""
import argparse
import collections
import csv
import gzip
import json
from pathlib import Path


def stable(key, data):
    # NeoForge stores cures in a set. Order varies on restart, unlike ordered ingredients,
    # modifiers or inventories. Never sort arbitrary arrays or drop unknown components.
    if isinstance(data, dict):
        return {k: stable(k, v) for k, v in data.items()}
    if isinstance(data, list):
        if key == 'neoforge:cures' and all(isinstance(s, str) for s in data):
            return sorted(data)
        return [stable('', x) for x in data]
    return data


def load(path):
    with gzip.open(path, 'rt', encoding='utf-8') as stream:
        data = json.load(stream)
    if data.get('version') != 1 or any(k not in data for k in ('registry', 'recipes', 'market', 'mods', 'warnings')):
        raise ValueError(f'Некорректный снимок или другая версия {path.name}')
    return stable('', data)


def changes(old, new):
    for key in sorted(set(old) | set(new)):
        if key not in old:
            yield key, 'появился'
        elif key not in new:
            yield key, 'исчез'
        elif old[key] != new[key]:
            yield key, 'изменён'


def roots(data):
    ids = set()
    for offer in data['market'].values():
        ids.update(x.split('#')[0] for x in (offer[1], offer[4]) if x)
    return ids


def outputs(r):
    # TaCZ, vanilla, Create. Preserve the variant on the main result and extra rolls.
    ids = {r.get('result', '')}
    for node in r.get('body', {}).get('results', []):
        if isinstance(node, dict):
            key = node.get('id', node.get('item', ''))
            if isinstance(key, str):
                ids.add(key)
    return sorted(ids - {''})


def fmt(value):
    if isinstance(value, str):
        result = value
    else:
        result = json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(',', ':'))
    return ("'" + result if result.startswith(('=', '+', '-', '@')) else result)


def rows(old, new):
    a, b = old['registry'], new['registry']
    traded = roots(old) | roots(new)
    for k in sorted(set(old['mods']) ^ set(new['mods'])):
        yield 'мод', k, 'добавлен' if k in new['mods'] else 'убран', '', '', '', 'повторить сверку на сервере и клиенте'
    for k, change in changes(a, b):
        left, right = a.get(k, {}), b.get(k, {})
        props = sorted(t for t in (left.keys() | right.keys()) if left.get(t) != right.get(t))
        flags = []
        if k in traded:
            flags.append('есть в каталоге')
        if 'tags' in props:
            flags.append('сверить общий тег с точным правилом')
        if k not in b:
            flags.append('сохранить права, не подставлять воздух')
        elif right.get('trade', 'manual') != 'plain' or 'components' in props or 'defaults' in props:
            flags.append('проверить компоненты, вложения, владельца')
        yield 'предмет', k, change, ', '.join(props), {t: left[t] for t in props if t in left}, {t: right[t] for t in props if t in right}, ' · '.join(flags) or 'назначить явную ставку до включения выкупа'
    for k, change in changes(old.get('disabled', {}), new.get('disabled', {})):
        yield 'ограничение', k, change, '', old.get('disabled', {}).get(k, ''), new.get('disabled', {}).get(k, ''), 'проверить причину до возобновления выдачи'
    for k, change in changes(old['recipes'], new['recipes']):
        left, right = old['recipes'].get(k, {}), new['recipes'].get(k, {})
        products = set(outputs(left)) | set(outputs(right))
        base = {item.split('#')[0] for item in products}
        flags = []
        if base & set(a):
            flags.append('старый предмет')
        if base & traded:
            flags.append('товар рынка')
        if left and right:
            before, after = left.get('stack', {}), right.get('stack', {})
            if isinstance(before, dict) and isinstance(after, dict) and before.get('id') == after.get('id'):
                def components(stack):
                    return stack.get('components', {})
                if components(before) != components(after):
                    flags.append('изменилось содержимое варианта или компоненты, проверить старый заказ')
                if right.get('count', 0) > left.get('count', 0):
                    flags.append('больше на выходе, сверить цену за штуку и старую скупку')
            if left.get('inputs') != right.get('inputs'):
                flags.append('изменились допустимые ингредиенты')
        if any('?' in item for item in products) or not products:
            flags.append('выход проверить вручную')
        flags.append('сверить расход, тару, крафт, обратное преобразование, скидку и порцию')
        yield 'рецепт', k, change, ', '.join(sorted(products)), left, right, ' · '.join(flags)
    for k, change in changes(old['market'], new['market']):
        yield 'предложение', k, change, '', old['market'].get(k, ''), new['market'].get(k, ''), 'только для новых сделок'
    for text in new['warnings']:
        yield 'замечание', text, 'нужен разбор', '', '', '', 'не разрешать автоматическую денежную скупку'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('before', type=Path)
    parser.add_argument('after', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    a, b = load(args.before), load(args.after)
    counts = collections.Counter()
    if args.output.suffix.lower() != '.tsv':
        parser.error('Нужен новый выходной файл .tsv')
    with args.output.open('x', encoding='utf-8-sig', newline='') as stream:
        writer = csv.writer(stream, delimiter='\t')
        writer.writerow(['Группа', 'Ключ', 'Изменение', 'Поле или выход', 'Было', 'Стало', 'Действие'])
        for row in rows(a, b):
            counts[row[0]] += 1
            writer.writerow([fmt(x) for x in row])
    print(f'{args.output.name} · отличий и замечаний {sum(counts.values())}', dict(counts))


if __name__ == '__main__':
    main()
