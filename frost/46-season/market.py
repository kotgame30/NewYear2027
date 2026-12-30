"""Add two stable offers without dropping any existing merchant, order or notes."""
from pathlib import Path
import json,re
STOCK=[
    dict(id="lesser_oblivion",type="stock",item="frosteye:lesser_oblivion",name="Малый свиток забвения",amount=1,coins=8,batches=16,note="Вернёт очки одной ветки, школы или специализации. Книги останутся у тебя."),
    dict(id="greater_oblivion",type="stock",item="frosteye:greater_oblivion",name="Великий свиток забвения",amount=1,coins=24,batches=8,note="Вернёт очки всех навыков. Четыре разные победы принесут такой же свиток бесплатно.")
]
def merge(raw):
    s=raw.decode('utf-8-sig')
    orig=json.loads(s)
    lines=orig['vendors']['crow']
    new=[]
    for row in STOCK:
        present=[q for q in lines if q['id']==row['id'] or q['item']==row['item']]
        if present:
            if present!=[row]:raise ValueError('Offer collision '+row['id'])
        else:new.append(row)
    if not new:return raw
    found=re.search(r'"crow"\s*:\s*\[',s)
    if not found: raise ValueError('Missing vendor')
    start=found.end()-1
    end=start+json.JSONDecoder().raw_decode(s[start:])[1]-1
    sep='\r\n' if '\r\n' in s else '\n'
    s=s[:end].rstrip()+','+sep+(','+sep).join('      '+json.dumps(q,ensure_ascii=False) for q in new)+sep+'    '+s[end:]
    lines.extend(new)
    assert json.loads(s)==orig
    return (b'\xef\xbb\xbf' if raw.startswith(b'\xef\xbb\xbf') else b'')+s.encode('utf8')
