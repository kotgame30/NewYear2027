"""Build the offline local report, without duplicating Minecraft content in git."""
from lab import *
import struct,html
from profile041 import NAME
MEDIA={
 'signal':('ui-combined-puzzle','switches-run-signal-1-use','Рычаг сигнала с Glock 17'),
 'fan':('ui-combined-puzzle','switches-run-fan-3-use','Створка вентиляции'),
 'heat':('ui-combined-puzzle','switches-run-heat-6-use','Розжиг котла'),
 'steam':('ui-combined-puzzle','switches-hot-two-drain-1-use','Клапан после подачи пара'),
 'camp':('ui-combined-gates','visit-use-spot161','Белый лес · проверка лагеря'),
 'stage':('ui-combined-campaign','combined-pre-stage','Театр · контрольная камера'),
 'glock_17':('ui-combined-puzzle','view-final-glock_17','Glock 17'),
 'sks_tactical':('ui-combined-puzzle','view-final-sks_tactical','СКС'),
 'm870':('ui-combined-puzzle','view-final-m870','M870'),
 'sight':('ui-combined-puzzle','view-final-sks_tactical-ads','СКС · прицел'),
 'shot':('ui-combined-puzzle','view-final-m870-shot','M870 · выстрел'),
 'aim3':('ui-combined-puzzle','turn-final-sks_tactical-aim','СКС · прицел от третьего лица'),
 'block3':('ui-combined-puzzle','turn-final-sks_tactical-defend','После выстрела · щит и меч'),
 'back3':('ui-combined-puzzle','turn-final-m870-rearm','Рюкзак и перезарядка M870'),
 'swing3':('ui-combined-puzzle','turn-final-m870-slash-31','Better Combat · ответный удар'),
 'bench':('ui-combined-puzzle','keys-final-weapons','Станок оружейника'),
 'ammo':('ui-combined-puzzle','keys-final-cartridges','Патронный станок'),
 'bag':('ui-combined-puzzle','small-final-backpack','Рюкзак · масштаб 3'),
 'north':('ui-combined-puzzle','keys-final-northern','Атлас Северных земель'),
 'field':('ui-combined-puzzle','keys-final-survey','Полевой атлас'),
 'rank':('ui-combined-verify','poster-one-bought','Проверка старых навыков'),
 'off':('ui-namesOnlyAB','labels-both-off','Стена · скрытие выключено'),
 'on':('ui-namesOnlyAB','labels-both-on','Стена · скрытие включено'),
 'clear':('ui-namesOnlyAB','labels-both-clear-on','Прямой обзор · имена вернулись')
}
def report():
    data=json.loads((ROOT/'results.json').read_text('utf8'))
    must(data['kit']['mods']==31 and data['kit']['port']==39640,'Unexpected profile')
    gallery=''
    for key,(profile,pic,label) in MEDIA.items():
        src=QA/profile/'shots'/(pic+'.png')
        with src.open('rb') as f:header=f.read(24)
        must(header[:8]==b'\x89PNG\r\n\x1a\n' and struct.unpack('>II',header[16:])==(1360,810),'Invalid capture '+pic)
        out=allowed(ROOT/'media'/(key+'.png'))
        cp(src,out)
        gallery+=('<a class="capture" href="media/'+key+'.png"><img loading="lazy" width="1360" height="810" src="media/'+key+'.png" alt="'+label+'"><span>'+label+'</span></a>\n')
    doc=(HERE/'index.template.html').read_text('utf8')
    data['profileName']=NAME
    data['give']={}
    for line in (QA/'srv-combined-fix/foe-kit.ndjson').read_text('utf8').splitlines():
        obj=json.loads(line)
        if obj['test']=='giveItem':
            item=obj['item']
            must(item.startswith('tacz:') and all(x not in item for x in ('\n','\r',';','\\','@','/')),'Test item ID')
            data['give'][obj['id']]='give @p '+item+' '+str(obj['count'])
    must(len(data['give'])==6,'Incomplete item kit')
    guide=(HERE/'PLAY.md').read_text('utf8').replace('@@ROOT@@',str(ROOT))
    allowed(ROOT/'README.md').write_text(guide,'utf8')
    doc=doc.replace('@@ROOT@@',html.escape(str(ROOT))).replace('@@GALLERY@@',gallery)
    doc=doc.replace('@@DATA@@',json.dumps(data,ensure_ascii=False,separators=(',',':')).replace('<','\\u003c'))
    allowed(ROOT/'Index.html').write_text(doc,'utf8')
    print('Local report with',len(MEDIA),'screens and',len(data['give']),'item examples')
if __name__=='__main__':report()
