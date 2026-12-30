"""Assemble the offline 3D catalogue from the actual, verified client archive."""
from verify import audit,guard
from build import src,release,eye,out,js
import base64,json,zipfile

def catalogue():
    assert release=='13'
    meta=audit()
    guard(js(out/'verified.json')==meta,'Run verify.py')
    folder=src/'release'/'Bindings'
    folder.mkdir(exist_ok=True)
    with zipfile.ZipFile(out/eye)as z:
        def data(f):return json.loads(z.read('assets/frosteye/'+f+'.json'))
        chapters=data('chapters')
        plans={v['id']:v for v in data('forge/plans')}
        items=[]
        def append(b,number):
            key=b['key'].split('.')[-1]
            name=('fragment_'+key+'_'+str(number)) if number else 'codex_'+key
            model=data('models/item/'+name)
            boxes=[]
            for e in model['elements']:
                # Faces are listed in the same order used by the local viewer.
                guard('rotation' not in e,name)
                boxes.append([e['from'],e['to']]+[e['faces'].get(side,{}).get('uv')
                         for side in ['south','north','east','west','up','down']])
            texture=base64.b64encode(z.read('assets/frosteye/textures/item/'+name+'.png')).decode()
            items.append(dict(title=b['name'],rarity=b['kind'],no=b['number'],part=number,boxes=boxes,
                              gun=plans[b['number']]['name'],tex=texture))
        for b in chapters:append(b,0)
        for b in chapters:
            if b['kind']=='rare':
                for i in range(1,4):append(b,i)
        guard(len(items)==33,'Catalogue')
        html=(src/'guide/library.html').read_text('utf-8-sig')
        assert html.count('/*ITEMS*/')==1
        dest=folder/'Library.html'
        dest.write_text(html.replace('/*ITEMS*/',json.dumps(items,ensure_ascii=False,separators=(',',':')).replace('</','<\\/')),'utf8')
        print(dest,dest.stat().st_size)
if __name__=='__main__':catalogue()
