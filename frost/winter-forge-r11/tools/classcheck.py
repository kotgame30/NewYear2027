"""Linkage checks against the exact upstream archive, including unchanged consumers."""
import struct
from functools import lru_cache

# Classes modified on purpose. The R13 pair also contains the previous weapon release.
CORE=frozenset("""Archery ArrowFlight ArrowRain Awareness ChapterPage Codex Eidolon Elixir FirearmView Firearms
Gear11 GunFlight GunMaster NightBow NightTricks Oaths Pierce Relics Rhythm Shadow Summons Tincture Transmute Workshop""".split())
WEAPONS=frozenset("""Atelier AuroraArms AuroraPaint ForgeBook ForgeLayer ForgeLore ForgeMelee ForgeWire
IronDance NorthArms Signatures SmithSeal SteelShot WolfHands""".split())
# Retire only the specialization challenge machinery. The spell interruption mixins remain live.
RETIRED={'fw/aware/'+name+'.class' for name in ('Pilgrimage','Pilgrimage$Trial','Routes11','Trials11$Run','mixin/CampMeal')}
BOOKS=frozenset("""Aim Alchemy Blades11 Cross Defense Heavy LabMenu Loadout Magic Melee Runes
SkillBook Solitary Stealth Tracker11 Trials11 Weave WinterTrials""".split())
def overlays(orig,changes,edition):
    old=set(orig.namelist())
    touched={x.split('$')[0].removesuffix('.class').split('/')[-1] for x in set(changes)&old if x.endswith('.class')}
    grant=CORE|BOOKS|({'SeasonScroll'} if edition!='11' else set())|(WEAPONS if edition=='13' else set())
    assert not touched-grant,('Unreviewed class collision',sorted(touched-grant))
    for k in ('BowRig','BowHands','BowSight','BowTrails'):
        key='fw/aware/'+k+'.class'
        assert key in old and key not in changes,('Existing archery renderer must survive',key)
def readclass(data):
    u2=struct.Struct('>H').unpack_from
    u4=struct.Struct('>I').unpack_from
    if data[:4]!=bytes.fromhex('cafebabe'):raise ValueError('not a class')
    pool=[None]*u2(data,8)[0];p=10;k=1
    while k<len(pool):
        tag=data[p];p+=1
        if tag==1:
            n=u2(data,p)[0];p+=2
            pool[k]=data[p:p+n].decode('utf8','replace');p+=n
        elif tag in (3,4):p+=4
        elif tag in (5,6):p+=8;k+=1
        elif tag in (7,8,16,19,20):
            pool[k]=(tag,u2(data,p)[0]);p+=2
        elif tag in (9,10,11,12,17,18):
            pool[k]=(tag,*struct.unpack_from('>HH',data,p));p+=4
        elif tag==15:p+=3
        else:raise ValueError(tag)
        k+=1
    name=pool[pool[u2(data,p+2)[0]][1]]
    p+=8+2*u2(data,p+6)[0]
    members=set()
    for kind in (0,1):
        m=u2(data,p)[0];p+=2
        for _ in range(m):
            access,ni,di,a=struct.unpack_from('>HHHH',data,p);p+=8
            members.add((kind,pool[ni],pool[di],bool(access&8)))
            for _ in range(a):p+=6+u4(data,p+2)[0]
    refs=set()
    for t in pool:
        if isinstance(t,tuple)and t[0] in (9,10,11):
            _,ci,dd=t
            _,n,d=pool[dd]
            refs.add((pool[pool[ci][1]],int(t[0]!=9),pool[n],pool[d]))
    return name,members,refs

def check(orig,updated,entries,edition):
    overlays(orig,entries,edition)
    removed=set();common=set()
    for key in set(entries)&set(orig.namelist()):
        if not key.endswith('.class'):continue
        name,old,_=readclass(orig.read(key))
        out,new,_=readclass(updated.read(key))
        assert name==out==key[:-6],key
        common.add(name)
        removed.update((name,*x[:3])for x in old-new)
    checked=0
    if removed:
        for key in updated.namelist():
            if not key.endswith('.class'):continue
            owner,members,refs=readclass(updated.read(key))
            checked+=len(refs)
            lost=refs&removed
            assert not lost,(owner,'Broken reference to removed method or field',sorted(lost))
    return dict(reviewed=len(common),removed=len(removed),references=checked)
