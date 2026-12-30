"""Compile the walkable street for a private Minecraft copy.
All electrical machines in this drawing are real mod blocks. Nothing here
powers, shoots, moves, affects or reveals an entity on behalf of a device.
"""
from pathlib import Path
import json
import re
import workshop
import field14 as lib
from field14_catalog import gallery, STATION
from field14 import N, B, I, cmd, kit, post, wire, box, p, f
ROOT=Path(__file__).resolve().parents[1]/'field14'/'resources'
FAMILY={k:name for _,_,k,name,*_ in gallery()}
PLANS={}
INDEX=[]
X=139
BASE=144
DARK="deepslate_tiles"
SKIN="smooth_stone"
TUFF="polished_tuff"
GLASS="light_gray_stained_glass"
LIGHT="sea_lantern"
COPPER="waxed_cut_copper"
GREEN="waxed_oxidized_cut_copper"
BRASS="waxed_exposed_cut_copper"
COLD="polished_andesite"
IRON="iron_block"
RED="red_terracotta"
WARM="spruce_planks"
ACCENTS=("cyan_terracotta","yellow_terracotta","purple_terracotta")
TILES=("waxed_oxidized_copper","waxed_cut_copper","purpur_block")
FACES={"east":"west","west":"east","north":"south","south":"north"}

def centre(i):
    if i>=40:
        j=i-40
        return 49*(3-j//2)+(12 if j%2==0 else -12)
    if i<3:return 16-16*i
    return -49*(1+(i-3)//2)+(12 if (i-3)%2==0 else -12)

def collect(key,area):
    assert cmd and key not in PLANS
    x,z,X,Z,lo,hi=area
    rows=[]
    for row in cmd:
        if row.startswith('setblock '):
            _,a,b,c,what=row.split(' ',4)
            i,l,j=int(a)-BASE,int(b),int(c)
            I,L,J=i,l,j
        else:
            assert row.startswith('fill '),row
            _,a,b,c,d,e,g,what=row.split(' ',7)
            i,l,j=int(a)-BASE,int(b),int(c)
            I,L,J=int(d)-BASE,int(e),int(g)
        assert x<=i<=I<=X and z<=j<=J<=Z and lo<=l<=L<=hi,(key,area,row)
        assert not(l<=62 and L>=61 and j<=0<=J and any(i<=n<=I for n in (0,4,5))),('anchor',row)
        what=what.replace('[I;'+workshop.identity+']','%owner%')
        rows.append((i,l,j,I,L,J,what))
    cmd.clear()
    # Catch a later decorative fill burying a machine, the top of
    # a multiblock or a hidden conductor. Sleeving a wire is harmless.
    parts={}
    final={}
    for i,l,j,I,L,J,spec in rows:
        kind=spec.split('[',1)[0].split('{',1)[0]
        if kind.startswith('frostbases:'):
            assert (i,l,j)==(I,L,J),(key,kind,'individual feed expected')
            point=(i,l,j)
            old=parts.setdefault(point,kind)
            assert old==kind,(key,point,old,kind)
            final[point]=kind
        else:
            for a,h,b in parts:
                if i<=a<=I and l<=h<=L and j<=b<=J:final[a,h,b]=kind
    assert parts==final,(key,[(p,k,final[p]) for p,k in parts.items() if k!=final[p]])
    PLANS[key]=(area,rows)

DISTRICT_STARTS=(0,4,8,11,15,18,20,23,29,32,36,40)
ENAMEL=('yellow_terracotta','red_terracotta','light_blue_terracotta','orange_terracotta',
        'waxed_oxidized_copper','cyan_terracotta','purple_terracotta','yellow_terracotta','pink_terracotta',
        'lime_terracotta','waxed_weathered_copper','waxed_copper_block')
def district(row):return max(i for i,first in enumerate(DISTRICT_STARTS) if row>=first)

def road(i):
    z=centre(i)
    a=X-BASE
    if i>=40:
        start=(z+centre(i+1))//2+1 if i+1<40+len(TOUR) else 27
        end=(z+centre(i-1))//2 if i>40 else z+10
    else:
        start=(z+centre(i+1))//2+1 if i+1<len(ROUTE) else z-12
        end=(z+centre(i-1))//2 if i else 26
    f(a-3,60,start,a+3,60,end,'stone_bricks')
    f(a-2,60,start,a+2,60,end,'smooth_stone')
    for s in (-1,1):
        f(a+s*3,60,z-2,a+s*3,60,z+2,BRASS)
        p(a+s*3,60,z,LIGHT)
        # One half of the two-sided projecting blade. Its root on the
        # pier is reinstalled with the stand if the player changes skin.
        p(a+s*2,64,z+7,'black_concrete')
        p(a+s*2,65,z+7,'waxed_exposed_cut_copper_slab')
        for t in (z-5,z+5):p(a+s*2,60,t,TUFF)
    for t in range(start+2,end-1,4):p(a,60,t,GREEN)
    # Paired diamonds and a chevron point north on every landing.
    for h,v in ((-1,0),(1,0),(0,-1)):p(a+h,60,z+v,GREEN)
    p(a,60,z,LIGHT)
    if i in (0,40):
        if i==40:
            # The panels must survive replacing either side of the
            # first row. Keep the whole portal beyond both reset boxes.
            collect('road_40',(a-3,start,a+3,end,60,68))
            z+=3
            f(a-9,60,z+8,a+9,60,z+22,COLD)
            f(a-3,60,z+8,a+3,60,z+22,'stone_bricks')
            f(a-2,60,z+8,a+2,60,z+22,'smooth_stone')
            for d in (1,-1):
                f(a+d*9,61,z+9,a+d*9,61,z+22,TUFF)
                f(a+d*9,62,z+9,a+d*9,62,z+22,'polished_tuff_slab')
                for t in (12,18):
                    p(a+d*9,62,z+t,LIGHT)
                    p(a+d*4,60,z+t,BRASS)
                    p(a+d*4,60,z+t+1,LIGHT)
                    p(a+d*4,60,z+t+2,BRASS)
            for t in (11,15,19):
                for h,v in ((-1,0),(1,0),(0,-1)):p(a+h,60,z+t+v,GREEN)
        for x in (a-4,a+4):
            f(x,61,z+8,x,65,z+8,DARK)
            p(x,65,z+8,LIGHT)
            p(x,67,z+8,COPPER)
        f(a-4,66,z+8,a+4,66,z+8,GREEN)
        f(a-3,65,z+8,a+3,65,z+8,DARK)
        for x in (a-4,a+4):
            p(x,61,z+8,COPPER)
            p(x,63,z+8,'chiseled_tuff_bricks')
            p(x,67,z+8,'waxed_cut_copper_slab')
        # Printed orientation boards flank the entry. No opening dialogue.
        for side in (-1,1):
            l,r=sorted((a+side*5,a+side*8))
            f(l,61,z+8,r,64,z+8,'black_concrete')
            f(l,65,z+8,r,65,z+8,'waxed_oxidized_cut_copper_slab')
            f(l,60,z+8,r,60,z+10,COLD)
            f(a+side*9,61,z+8,a+side*9,64,z+8,DARK)
            p(a+side*9,65,z+8,LIGHT)
            p(a+side*9,61,z+8,COPPER)
    elif i in DISTRICT_STARTS:
        band=ENAMEL[district(i)]
        # A numbered, two-sided gantry announces the next group without
        # obscuring the paired titles or cutting into a machine bay.
        for side in (-1,1):
            x=a+side*3
            f(x,61,z+11,x,66,z+11,DARK)
            p(x,61,z+11,COPPER);p(x,64,z+11,band);p(x,65,z+11,LIGHT)
            p(a+side*2,60,z+11,band)
        f(a-2,65,z+11,a+2,66,z+11,'black_concrete')
        f(a-3,67,z+11,a+3,67,z+11,band)
        f(a-3,68,z+11,a+3,68,z+11,'snow')
        p(a,60,z+11,LIGHT)
    if i+1==len(ROUTE):
        f(a-3,60,z-11,a+3,60,z-9,GREEN)
        for x in (a-2,a+2):
            f(x,61,z-11,x,63,z-11,DARK)
            p(x,64,z-11,LIGHT)
        f(a-1,61,z-11,a+1,61,z-11,'spruce_stairs[facing=north]')
    if i==40:
        collect('road_front',(a-9,z+8,a+9,z+22,60,68))
        return
    w=9 if i==0 else 3
    collect('road_'+str(i),(a-w,start,a+w,end,60,68))

class Bay:
    """u is depth from pavement, v is distance south of the entrance.
    World directions are explicit so a multi-block machine can never
    accidentally mirror its assembly or invert a gearbox.
    """
    def __init__(self,row,right,code):
        self.row=row
        self.n=2*row+int(right)
        self.s=1 if right else -1
        self.x0=X-BASE+4*self.s
        self.z=centre(row)
        self.end=24 if right else 14
        self.w=7 if row<3 else 10
        self.key=code
        self.a='east' if right else 'west'
        self.back=FACES[self.a]
        self.name=FAMILY.get(code,code)
        self.style=(self.n//2+self.n%2)%3
        self.aim=None
        self.kind=code
        self.role='owner'
        self.cues=[]
        self.hint=''
        self.note=''
        self.kit='common'
        self.title=''
    def x(self,u):return self.x0+u*self.s
    def pos(self,u,v):return self.x(u),self.z+v
    def b(self,u,v,block,y=61):
        p(self.x(u),y,self.z+v,block)
    def fill(self,u,v,U,V,block,y=61,Y=None):
        a,b=sorted((self.x(u),self.x(U)))
        f(a,y,self.z+min(v,V),b,y if Y is None else Y,self.z+max(v,V),block)
    def pad(self,u,v,U,V,block):self.fill(u,v,U,V,block,60)
    def w1(self,u,v,y=60,skin=TUFF):
        wire(self.x(u),y,self.z+v,N,skin)
    def line(self,u,v,U,V,y=60,skin=TUFF):
        assert u==U or v==V
        for a in range(min(u,U),max(u,U)+1):
            for b in range(min(v,V),max(v,V)+1):self.w1(a,b,y,skin)
    def machine(self,u,v,k,face=None,y=61,fe=0,**data):
        kit(self.x(u),y,self.z+v,k,N,face or self.back,fe,**data)
        self.track(u,v,k,y)
    def device(self,u,v,k,face=None,y=61,ch=0,mode=0,**data):
        post(self.x(u),y,self.z+v,k,N,face or self.back,ch,mode,**data)
        self.track(u,v,k,y)
    def track(self,u,v,k,y):
        if self.aim==None and self.kind==k:self.aim=(u,y,v)
    def supply(self,u,v,goods):
        box(self.x(u),self.z+v,goods,N)
    def cell(self,u,v,amount=424000,face=None):
        self.machine(u,v,'battery',face=face,fe=amount)
    def wall(self,u,v,k,face=None,y=62,ch=0,mode=0,skin=TUFF,**data):
        face=face or self.back
        du,dv={'north':(0,1),'south':(0,-1),self.back:(1,0),self.a:(-1,0)}[face]
        self.line(u+du,v+dv,u+du,v+dv,skin=skin)
        for h in range(61,y+1):self.w1(u+du,v+dv,h,skin)
        if k in STATION:self.device(u,v,k,face,y,ch,mode,**data)
        else:self.machine(u,v,k,face,y,**data)
    def lever(self,u,v,face=None,y=62):
        face=face or self.back
        self.b(u,v,'lever[face=wall,facing='+face+']',y)
    def describe(self,instruction,detail,sounds,role='owner',kit='common',style=None,title=None):
        self.hint=instruction
        self.note=detail
        self.cues=sounds.split()
        self.role=role
        self.kit=kit
        if style!=None:self.style=style
        if title:self.name=title
    def shell(self):
        w,d=self.w,self.end
        self.pad(0,-w,d,w,COLD)
        self.pad(1,-w+1,d-1,w-1,SKIN)
        # Recessed runway lights, separate bays, insulated rear service access.
        for side in (-1,1):
            v=side*w
            self.fill(1,v,d,v,'tuff_bricks',61,62)
            self.fill(1,v,d,v,'polished_tuff_slab',63)
            for u in range(2,d,6):
                self.b(u,v,LIGHT,62)
                self.b(u,v-side,COPPER,60)
            self.b(2,v-side,LIGHT,60)
        self.fill(d,-w+1,d,w-1,'tuff_bricks',61,63)
        for v in range(-w+2,w,4):
            self.b(d,v,LIGHT,63)
            self.b(d,v,DARK,62)
        # The two faces of every portal fit on the pavement, flush with
        # the curb. The standing area is kept out of the armed section.
        for side in (-1,1):
            self.fill(0,3*side,0,6*side,DARK,61,64)
            self.fill(0,2*side,0,2*side,TUFF,61,65)
            self.b(0,2*side,LIGHT,63)
            self.b(0,2*side,COPPER,61)
            self.fill(0,7*side,0,7*side,TUFF,61,65)
            self.b(0,7*side,LIGHT,64)
            if w>7:self.fill(0,8*side,0,w*side,'tuff_bricks',61,62)
        self.fill(0,-7,0,7,'polished_blackstone',65)
        self.fill(0,-7,0,7,ENAMEL[district(self.row)],66)
        for side in (-1,1):
            self.b(0,7*side,ENAMEL[district(self.row)],63)
            self.b(0,7*side,DARK,61)
        self.fill(0,-1,0,1,'waxed_cut_copper',66)
        self.fill(0,-7,0,7,'snow',67)
        self.fill(0,-6,0,-3,'black_concrete',61,64)
        self.fill(0,3,0,6,'black_concrete',62,64)
        self.fill(0,-2,0,2,'polished_blackstone',64,65)
        self.fill(1,-2,1,2,COPPER,65)
        for v,block in enumerate(('emerald_block','waxed_cut_copper','lapis_block','red_terracotta'),3):
            self.b(0,v,block)
            self.b(0,v,'black_concrete',62)
            self.b(-1,v,'stone_button[face=wall,facing='+self.back+']')
        if self.row>=40 or self.key in ('horn','dummy'):
            self.b(0,7,'white_concrete')
            self.b(0,7,'black_concrete',62)
            self.b(-1,7,'polished_blackstone_button[face=wall,facing='+self.back+']')
        for v in (-1,1):self.b(0,v,BRASS,60)
        self.b(0,0,'chiseled_polished_blackstone',60)
        self.b(-1,7,'black_concrete',64)
        self.b(-1,7,'waxed_exposed_cut_copper_slab',65)
    def save(self):
        assert self.cues and self.hint and self.note and self.aim!=None,(self.key,self.aim)
        a,b=sorted([self.x(-1),self.x(self.end)])
        u,y,v=self.aim
        INDEX.append((self.key,self.name,self.role,self.kit,self.style+1,self.z,self.w,
            self.x0+BASE,self.s,self.x(u)+BASE,y,self.z+v,','.join(self.cues),self.hint,self.note))
        collect('s_'+self.key,(a,self.z-self.w,b,self.z+self.w,53,71))

def traps(b):
    k=b.key
    d=b.end
    b.pad(1,-1,d-1,1,'smooth_quartz')
    b.pad(1,0,d-1,0,WARM if k=='drop_floor' else COLD)
    for u in (1,3,d-2):b.b(u,0,BRASS,60)
    # Strong coloured edge and a continuous, differently coloured walk back.
    b.pad(1,-5,d-2,-4,GREEN)
    for u in range(2,d-2,4):b.b(u,-4,LIGHT,60)
    # Leave room for a full turn behind the display. The return lane
    # should never force its visitor to cross the hazard a second time.
    b.pad(1,-4,2,-1,GREEN)
    b.fill(3,-2,10,-2,GLASS,61,62)
    b.fill(3,-2,10,-2,TUFF,63)
    b.fill(3,2,10,2,GLASS,61,62)
    if k=='shove':
        # The ram pushes perpendicular to a single-file bridge. The
        # padded backstop catches a full running shove, not a shallow step.
        b.fill(4,0,12,6,TUFF,55,59)
        b.fill(5,1,11,6,TUFF,60)
        b.fill(5,1,11,5,'air',56,60)
        b.fill(5,1,11,2,'air',61,63)
        b.fill(5,6,11,6,GLASS,61,63)
        b.fill(5,1,11,5,'hay_block',55)
        b.fill(5,6,11,6,GREEN,56)
        for u in (5,8,11):b.b(u,6,LIGHT,57)
        # Escape via the bright corner, with a landing beyond the shaft.
        for u,rail,face in ((4,5,b.a),(12,11,b.back)):
            b.fill(u,1,u,3,GREEN,56)
            b.fill(u,1,u,3,DARK,57,58)
            for v in (1,3):b.b(u,v,BRASS,59)
            b.b(u,2,LIGHT,59)
            b.fill(u,4,u,5,LIGHT,56,60)
            b.fill(rail,4,rail,5,'ladder[facing='+face+']',56,60)
        for t in (5,8,11):b.b(t,0,LIGHT,58)
        b.fill(5,0,11,0,BRASS,56)
        b.pad(1,3,4,4,GREEN)
        b.pad(1,1,2,3,GREEN)
        b.pad(12,-4,12,3,GREEN)
        b.line(7,-3,7,-1,skin=COPPER)
        b.cell(7,-3)
        b.wall(7,-1,k,'south',61,skin=DARK)
        for u in (4,10):
            b.fill(u,-1,u,-1,BRASS,61,62)
            b.b(u,-1,LIGHT,63)
        b.describe("Иди прямо по узкому мосту. Толкатель ударит сбоку.",
            "Внизу поднимись по любой из двух светлых лестниц. В другой попытке повернись к плите, подними щит и присядь, не сходя с моста.",
            "TRAP_COMPRESS TRAP_RAM RAM_HIT TRAP_RETRACT","guest","guard",1)
    elif k=='drop_floor':
        b.fill(4,-2,11,4,TUFF,55,59)
        b.fill(5,0,10,3,'air',56,59)
        b.fill(5,0,10,2,'hay_block',55)
        b.fill(5,3,10,3,GREEN,55)
        # Clear the lateral exit and light the whole ladder wall.
        b.fill(6,3,9,3,'air',60,62)
        b.fill(6,4,9,4,LIGHT,56,60)
        for u in (6,7,8,9):b.fill(u,3,u,3,'ladder[facing=north]',56,60)
        b.pad(1,4,9,4,GREEN)
        # Two long leaves per circuit, three independent contacts.
        b.line(5,-1,10,-1,skin=DARK)
        b.line(7,-3,7,-1,skin=DARK)
        b.cell(7,-3)
        for u in range(5,11):
            b.device(u,0,k,b.a,60,ch=(u-5)//2,lower='"minecraft:spruce_planks"',upper='"minecraft:spruce_planks"')
        for side in (-1,1):b.fill(3,side,11,side,'glass',61,62)
        b.describe("Ступи на еловую дорожку. Три пары створок скрывают общий приямок.",
            "При падении поверни к светлой стене и поднимись по лестнице. Сверху проверь стык досок ключом. Хозяин проходит без падения.",
            "TRAP_CATCH TRAP_FLOOR TRAP_LIFT","guest","guard",0)
    elif k=='cut_gate':
        # Crossing the middle sensor trips BOTH sides before the leading
        # barrier. The first is behind the runner, the second is in front.
        b.fill(3,-4,15,4,'air',61,63)
        b.fill(5,-3,13,3,'tinted_glass',64)
        for v in (-3,3):
            b.fill(5,v,13,v,GLASS,61,63)
            b.fill(5,v,13,v,TUFF,64)
        for u in (5,13):
            b.fill(u,-3,u,3,'stone_bricks',61,63)
            b.fill(u,0,u,0,'air',61,62)
            b.line(u,-4,u,0,skin=COPPER)
            for v in (-2,2):b.b(u,v,LIGHT,62)
            b.device(u,0,k,b.back,ch=1,mode=1)
        b.line(5,-4,13,-4,skin=COPPER)
        b.cell(8,-4)
        b.wall(9,-2,'beam','south',62,ch=1,mode=1)
        b.b(9,2,'amethyst_block',62);b.b(9,2,TUFF)
        b.pad(9,-1,9,1,BRASS)
        b.fill(5,-1,5,1,BRASS,63)
        b.pad(14,-5,18,1,GREEN)
        b.describe("Войди через первую решётку и пересеки луч в середине камеры.",
            "Оба выхода запрутся. Останься внутри на 16 секунд или удерживай правую кнопку пустой рукой на прутьях. Возвращайся в обход за стеклом.",
            "TRAP_GATE_WARN TRAP_GATE TRAP_GATE_STOP GRATE_PULL GRATE_FREE TRAP_WINCH","guest","guard",2)
    elif k=='paint_jet':
        b.pad(1,0,d-1,0,'smooth_quartz')
        b.pad(11,-4,d-1,4,'white_concrete')
        b.fill(5,-2,5,-2,TUFF,61,62)
        b.line(5,-3,5,-1,skin=COPPER)
        b.cell(5,-3)
        b.wall(5,-1,k,'south',61,stock=8,colour=14)
        b.pad(11,2,13,4,'blue_concrete')
        b.b(12,3,LIGHT,59);b.b(12,3,'water',60)
        b.describe("Пройди мимо сопла и обернись на белых плитках.",
            "Проверь отпечатки на обратном пути. Ступи в голубую ванночку в конце дорожки, чтобы смыть краску с обуви. Уже оставленные следы сохранятся.",
            "TRAP_PAINT TRAP_SPLAT INK_STEP RELOAD","guest","guard",1)
    elif k in ('tines','snare'):
        b.line(7,-3,7,0,skin=COPPER)
        b.cell(7,-3)
        b.fill(4,-1,9,-1,GLASS,61,62)
        b.fill(4,1,9,1,GLASS,61,62)
        b.pad(4,0,6,0,TUFF);b.pad(8,0,10,0,TUFF)
        if k=='tines':
            b.device(7,0,k,b.a)
            b.describe("Иди по каменной дорожке. На пороге из пола выскочат зубцы.",
                "Проверь здоровье и вернись за стеклом. Повтори бегом, затем прыгни до щелчка. Задерживаться на поднятых шипах опасно.",
                "TRAP_CATCH TRAP_SPIKES TRAP_RETRACT","guest","guard")
        else:
            b.device(7,0,k,b.back,mode=2,stock=3)
            b.describe("Дойди от медной полосы до зелёной, наступив на петлю.",
                "Заметь разницу в скорости. Сравни обычный шаг и разбег с прыжком. Внутри три петли, новую поставь нитью после снятия охраны.",
                "TRIP_WARNING NOOSE_DRAW TRIP_READY RELOAD","guest","guard")

def hall(b):
    if b.key=='last_seal':
        # Each wall lamp takes its feed from the rear plate.
        b.pad(1,-5,13,5,'stone_bricks')
        b.fill(2,-4,14,-4,'bricks',61,64)
        b.fill(13,-3,13,4,'bricks',61,63)
        b.line(2,-3,13,-3,skin=COPPER)
        for u in (7,9):
            b.w1(u,-4,60,skin=COPPER)
            b.w1(u,-4,61,skin='bricks')
        b.cell(13,-3,face='south')
        b.machine(11,-3,'shredder','south')
        b.machine(9,-3,'lamp','south')
        b.device(8,-3,'last_seal','south')
        b.machine(7,-3,'lamp','south')
        b.device(5,-3,'patrol','south')
        b.device(4,-3,'horn','south')
        b.fill(4,4,13,4,'bricks',61,64)
        b.machine(6,4,'hatch','north')
        b.b(6,4,LIGHT,63)
        b.pad(4,0,8,0,'yellow_terracotta')
        b.describe("У пульта между фонарями открой план обрушения.",
            "Осмотри отмеченную кладку и найди аварийную дверь. Здесь работает осмотр. Боевой пуск с кассетой доступен в отдельной копии «Авария».",
            "EVACUATION FINAL_CALL CORE_BLAST SETTLE",kit="seal",style=2)
    else:
        # Keep the actual core and the safe WITH their live registry intact.
        b.aim=(6,61,0)
        b.pad(1,-4,10,4,'polished_diorite')
        b.pad(2,-2,7,-2,GREEN)
        b.fill(1,1,9,1,'tuff_bricks',61,64)
        b.fill(1,1,9,1,COPPER,64)
        for u in (1,3,5,7):b.b(u,1,LIGHT,63)
        b.fill(10,-5,10,5,'stone_bricks',61,63)
        b.fill(10,-2,10,2,'tinted_glass',62)
        b.fill(11,-5,17,-5,'tuff_bricks',61,62)
        b.pad(11,-4,17,4,WARM)
        for u in (11,14,17):
            b.b(u,4,'barrel')
            b.b(u,-4,'bookshelf')
            b.b(u,0,LIGHT,60)
        b.supply(8,-4,['frostbases:lock_probe','frostbases:pass',('diamond',4),('gold_nugget',12)])
        b.fill(3,1,8,1,'black_concrete',64,65)
        b.fill(3,1,8,1,'waxed_oxidized_cut_copper_slab',66)
        b.describe("Осмотри сейф хозяином. Нажми «Роль» у входа и вернись к замку с резонатором.",
                   "Выбери «Начать вскрытие» и оставайся у дверцы. Резонатор работает тихо, заряженный бур быстрее. Внутри лежат алмазы и монеты удачи. Повтор не пополняет сейф и не обнуляет лимит добычи.",
            "ACCESS_GRANTED SAFE_DIAL SAFE_UNLOCK SAFE_CLOSE ACCESS_DENIED","owner","secure",0,"Ядро и защищённый сейф")

def door(b,u,v,face=None,wood='spruce'):
    for j,half in enumerate(('lower','upper')):
        b.b(u,v,wood+'_door[facing='+(face or b.back)+',half='+half+',hinge=left]',61+j)

def alarm(b):
    k=b.key
    channel=1
    # Red route is for the visitor. The green strip on the service side
    # gives back the host's hands without extinguishing a live alarm.
    b.pad(1,-6,12,-4,GREEN)
    b.pad(2,0,12,0,RED)
    for u in (3,6,9,12):
        b.b(u,-1,BRASS,60);b.b(u,1,BRASS,60)
    b.fill(3,-7,11,-7,'tuff_bricks',61,64)
    b.line(2,-7,12,-7,skin=COPPER)
    b.cell(12,-7,face="south")
    b.w1(5,-7,61)
    b.device(5,-7,'patrol','south',62,ch=channel,mode=1 if k=='patrol' else 0,
            alarmSeconds=18 if k=='horn' else 12,zone='"Дежурный"')
    if k=='horn':
        b.fill(0,2,0,2,'black_concrete',62,63)
        b.b(0,2,'gold_block',62)
        b.b(-1,2,'oak_button[face=wall,facing='+b.back+']',62)
    if k=='call':
        b.machine(5,-6,'call','south',62)
    b.wall(8,-6,'horn','south',63,ch=channel)
    b.wall(3,-6,'dispatch','south',62,ch=channel)
    for u in (4,7,10):
        b.wall(u,-6,'lamp','south',64)
    # A buzzer on the far side is optically backed and on the same copper run.
    if k in ('beam','patrol','horn','dispatch','call'):
        for u in ([5,8] if k=='patrol' else [7]):
            b.line(u,-7,u,-3,skin=TUFF)
            b.wall(u,-2,'beam','south',62,ch=channel,mode=1,zone='"Проход '+str(u)+'"')
            b.fill(u,2,u,2,TUFF,61,63)
            b.b(u,2,'amethyst_block',62)
            b.pad(u,-1,u,1,'yellow_terracotta')
    if k=='watch':
        b.line(12,-7,12,0,skin=COPPER)
        b.wall(11,0,k,b.back,62,ch=1,mode=0,zone='"Поворот"')
        b.fill(5,2,9,2,'stone_bricks',61,63)
        b.pad(3,3,11,3,COLD)
        b.b(10,0,LIGHT,60)
    if k=='geophone':
        b.line(7,-7,7,-3)
        b.wall(7,-2,k,'south',61,ch=1,mode=2,zone='"Перекрытие"')
        b.pad(1,2,11,4,'cyan_wool')
        b.b(6,0,IRON,60)
    if k=='sequencer':
        b.pad(4,-2,10,-1,COPPER)
        b.line(7,-7,7,2,skin=COPPER)
        b.w1(7,2,61)
        b.w1(7,2,62)
        # Standard redstone signals from the sides. Facing north, so
        # input A is east, B west. A dust dot reads the front output
        # and powers the lamp below. A lamp at eye level hides the panel.
        b.device(7,1,k,'north',62,ch=1,mode=9,seconds=4)
        b.b(7,0,'redstone_lamp')
        b.b(7,0,'redstone_wire',62)
        b.b(7,1,TUFF)
        for t,mat in ((b.s,'yellow_terracotta'),(-b.s,'blue_terracotta')):
            b.b(7+t,2,mat,62)
            b.b(7+t,2,TUFF)
            b.b(7+t,1,'stone_button[face=wall,facing=north]',62)
    instructions={
        'horn':("Пересеки жёлтый порог. Слушай, как чередуются два сигнала и пауза.",
          "На зелёной полосе открой пост, чтобы изменить время. У рупора можно убрать звук. Золотая кнопка у входа включает и снимает тревогу. Синяя играет запись.",
          "WATCH_ALARM WATCH_ANSWER WATCH_CLEAR"),
        'beam':("Пройди между чёрным излучателем и аметистом. Луч проходит на уровне груди.",
          "Рупор и лампы подключены к этому лучу. Пройди сбоку за опорой. На зелёной полосе открой журнал поста и проверь, был ли ещё сигнал.",
          "SENSOR_TRIP LINE_FAULT LINE_LIVE"),
        'watch':("Иди к светлой плитке перед датчиком. Обойди перегородку при второй попытке.",
          "Чужой шаг виден в конусе перед прибором. Непрозрачная перегородка закрывает обзор. Вдали помогает осторожный шаг, вблизи он выдаёт тебя.",
          "SENSOR_TRIP CONTACT"),
        'geophone':("Прыгни у железной плиты. Затем пройди по синей шерсти.",
          "Пост реагирует на шаги и приземление. Вибрации не проходят через шерсть. Для второй попытки дождись тишины или нажми повтор.",
          "SENSOR_TRIP QUIET_TAP"),
        'patrol':("Пересеки только первый луч и остановись. Затем пройди оба порога подряд.",
          "Один датчик оставляет запись. Для сирены нужны два сигнала почти одновременно. У поста на зелёной полосе сравни записи и попробуй тихий режим.",
          "SENSOR_TRIP WATCH_ALARM DRILL_CALL"),
        'dispatch':("Встань между излучателем и аметистом. Возьми заряженный приёмник.",
          "На зелёной полосе посмотри, с какой линии пришла тревога. Отойди на несколько стендов и проверь приём ещё раз. Модули в разных залах разделены.",
          "CONTACT RADIO_LOCK LINE_LIVE"),
        'call':("Нажми кнопку под дежурным постом. Сравни короткую проверку с настоящей тревогой.",
          "Учебный вызов не включает ловушки. Для боевого сигнала смени роль на красной кнопке и пройди через жёлтый порог.",
          "DRILL_CALL CONTACT WATCH_ALARM"),
        'sequencer':("На двухцветной стойке нажми жёлтую кнопку, затем синюю. Следи за лампой.",
          "Реле ждёт второй вход четыре секунды. После погасания нажми кнопки в обратном порядке. Сигнал идёт по красной пыли к лампе под реле.",
          "CONTACT RESERVE LINE_FAULT")}
    b.describe(*instructions[k],role='owner' if k in ('call','sequencer') else 'patrol',kit='radio',style=1 if k=='horn' else None)

def woodshop(b):
    k=b.key
    # A real two-high jamb, a tactile switch on top and a cable in the lintel.
    b.pad(1,-3,12,3,WARM)
    b.fill(7,-5,7,5,WARM,61,64)
    for v in (-5,-1,1,5):b.fill(7,v,7,v,'stripped_spruce_log',61,64)
    b.fill(7,-4,7,-3,'glass',62,63)
    b.fill(7,3,7,4,'glass',62,63)
    b.fill(7,-5,7,5,'dark_oak_slab',65)
    door(b,7,0)
    b.line(7,-2,7,2,63,WARM)
    b.device(6,0,'trip',b.back,63,ch=1,mode=2 if k=='trip' else 0,zone='"Доски"')
    # The optional escapement impersonates a footstep. It replaces the bowl,
    # so it must not already be installed on a three-stroke demonstration.
    b.device(6,2,'bell',b.back,63,ch=1,mode=1 if k=='trip' else 0)
    b.fill(7,-2,7,2,'dark_oak_planks',64)
    b.b(6,-2,'dark_oak_slab[type=bottom]',64)
    b.b(6,-2,'lantern[hanging=true]',63)
    if k=='bell':b.supply(6,-2,['frostbases:escapement'])
    for v in (-3,3):b.b(6,v,'lantern',61)
    b.fill(9,-3,9,-3,'bookshelf',61,63)
    b.b(10,-2,'crafting_table')
    b.b(11,2,'barrel')
    b.fill(12,1,12,3,'bookshelf',61,63)
    b.pad(8,-1,12,1,'orange_terracotta')
    b.describe("Открой дверь. Подожди три секунды и закрой её с обратной стороны." if k=='trip' else
               "Открой дверь нарушителем. Услышишь три удара. Закрой и через три секунды открой снова.",
               "Концевик отзывается на открытие и закрытие. Здесь стоит тихий звонок. Для тройного звона пройди к №16." if k=='trip' else
               "Хозяина концевик пропустит тихо. Для ложных шагов возьми кулачок из бочки под фонарём и поставь на звонок хозяином. «Повтор» вернёт звон.",
               "QUIET_TAP" if k=='trip' else "CONTACT_BELL",role='guest')

def cameras(b):
    k=b.key
    # The monitor faces an opaque wall. A visitor uses the glass service
    # gallery or the side door to compare the live picture with the scene.
    b.pad(1,-4,6,4,'polished_diorite')
    b.fill(6,-5,6,5,'tuff_bricks',61,65)
    b.fill(6,2,6,4,GLASS,62,63)
    b.fill(7,-5,13,-5,GLASS,61,64)
    b.fill(7,5,13,5,GLASS,61,64)
    b.fill(13,-5,13,5,'stone_bricks',61,64)
    b.fill(6,-5,13,5,'smooth_stone_slab',65)
    b.fill(7,-4,12,4,'smooth_quartz',60)
    for v in (-4,0,4):b.b(10,v,LIGHT,65)
    door(b,6,-3)
    b.pad(1,-3,6,-3,GREEN)
    b.fill(13,-3,13,-1,'blue_terracotta',61,63)
    b.fill(13,1,13,3,'red_terracotta',61,63)
    # Visible depth, horizontal aiming marks and a real lever-controlled lamp.
    b.b(12,0,'target',62);b.b(12,0,TUFF)
    b.b(11,-2,'hay_block');b.b(11,-2,'carved_pumpkin[facing='+b.back+']',62)
    b.b(11,2,'barrel[facing='+b.back+']')
    b.b(11,2,'redstone_lamp',62)
    b.lever(10,2,b.back,62)
    b.line(3,0,7,0)
    b.line(6,-2,6,4)
    if b.row>=40:
        # Keep a three-block standing space at the button. The battery
        # used to occupy the exact tile indicated by the purple path.
        b.cell(3,-2,face='south')
        b.line(3,-2,3,0)
    else:
        b.cell(4,3)
        b.line(4,0,4,3)
    b.w1(4,0,61)
    b.device(4,0,'viewer',b.back,62,ch=4,zone='"Склад"')
    for v in (-2,0,2):
        for y in range(61,64):b.w1(6,v,y,skin=TUFF)
    if k in ('periscope','viewer'):
        b.device(7,0,'periscope',b.a,63,ch=4,pitch=2,zone='"Центр"')
        if k=='viewer':b.device(7,-2,'lens',b.a,62,ch=4,pitch=2,zone='"Синий стеллаж"')
    else:
        b.device(7,0,'lens',b.a,62,ch=4,pitch=2,zone='"Склад"')
    if k=='decoy_lens':
        b.b(7,2,'frostbases:decoy_lens[series='+N+',facing='+b.a+',mount=wall]',62)
        b.aim=(7,62,2)
        b.b(3,-2,'frostbases:decoy_lens[series='+N+',facing='+b.back+',mount=floor]')
    if k=='moth':
        b.device(9,1,'moth',b.back,61,mode=0,prepaid=320)
    title,extra={
      'lens':("Подойди к экрану. Найди мишень, тыкву и лампу за каменной стеной.",
              "Пройди по зелёной дорожке на склад и зажги лампу на бочке. Вернись к экрану и проверь, как изменилось изображение."),
      'periscope':("На видеопосту поверни головку от тыквы к красной секции.",
              "Увеличь изображение. За дверью склада можно проверить направление объектива и переключить рычаг на бочке."),
      'viewer':("Сядь за видеопост и переключись с общей камеры на синюю секцию.",
              "Зайди в отдельную комнату за стеной. Нажми рычаг у бочки и вернись к экрану. Это две камеры, подключённые к одной линии."),
      'decoy_lens':("Обойди напольный муляж. Затем сверь число объективов на складе с каналами на экране.",
              "Муляж у стены висит рядом с настоящей камерой. Сам он молчит и не ведёт съёмку. Кнопка звука показывает подключение к настоящему видеопосту."),
      'moth':("Сразу открой экран. Помеха у объектива держится 16 секунд.",
              "Дождись восстановления связи. Проверь маленькую катушку между камерой и бочкой. Зелёная кнопка снаружи снова запустит помеху.")}[k]
    b.describe(title,extra,'INTERFERENCE LINE_LIVE' if k=='moth' else 'CRT_ON TUNER CRT_OFF',kit='radio')

def start_pads(b):
    for side in (-1,1):
        b.b(0,side*2,'black_concrete',63)
        b.b(0,side*2,'iron_block' if side<0 else 'gold_block',62)
        b.b(-1,side*2,'oak_button[face=wall,facing='+b.back+']',62)

def range_bay(b,live=False):
    k=b.key
    kind='ratchet' if k=='ambuscade' or live else k
    b.kind=kind
    end=b.end
    u=min(end-3,{'sentry':12,'ratchet':12,'squall':11,'lancer':18,
             'torchjet':11,'railgun':21,'dummy':9,'ambuscade':14}[k])
    # Straight route, shielded return and a continuous service aisle.
    # No invisible walls, simulated hits or invulnerability in these lanes.
    b.pad(1,-2,end-2,2,'smooth_quartz')
    b.pad(1,-5,end-2,-4,GREEN)
    b.pad(1,0,u-1,0,COLD)
    for t in range(2,u,2):
        for v in (-2,2):b.b(t,v,COPPER,60)
    b.fill(2,-3,u,-3,GLASS,61,64)
    b.fill(2,3,u,3,GLASS,61,63)
    for t in (2,u//2,u):
        for v in (-3,3):
            b.fill(t,v,t,v,TUFF,61,63)
            b.b(t,v,LIGHT,64)
    b.pad(u-1,-1,u+1,1,'chiseled_tuff_bricks')
    b.line(u,0,u+2,0,skin=COPPER)
    if k=='railgun':
        # Under load this lane needs a full cabinet, not a 32 FE/t cell.
        b.machine(u+2,0,'bank',b.a,fe=1350000)
    else:b.cell(u+2,0)
    if kind=='sentry':
        b.w1(u,0,61)
        b.device(u,0,kind,b.back,62,ch=2,mode=2,stock=6)
    else:
        feed=dict(lancer=4,ratchet=3,torchjet=4).get(kind,0)
        # At ground level the working flag falls behind the hotbar
        # on the very walk that triggered it. Both stands use the
        # same powered pedestal, so target acquisition stays real.
        if k=='dummy':b.w1(u,0,61,skin=DARK)
        b.device(u,0,kind,b.back,62 if k=='dummy' else 61,ch=2,mode=0 if kind=='dummy' else 2,stock=feed,
                 **({'railFE':2340} if kind=='railgun' else {}))
    b.supply(u+1,3,[('frostbases:round',12),('fire_charge',8),('snowball',12),
                 'frostbases:tester','frostbases:tuner','frostbases:repair_kit','shield'])
    b.b(u-1,2,DARK);b.b(u-1,2,'lever[face=floor,facing=north]',62)
    b.b(u,2,'redstone_lamp')
    if k=='dummy' and not live:
        beam=3
        b.line(beam,-4,beam,-2)
        b.line(beam,-4,u,-4);b.line(u,-4,u,0)
        b.wall(beam,-2,'beam','south',62,ch=2,mode=1)
        b.fill(beam,2,beam,2,DARK,61,63);b.b(beam,2,'amethyst_block',62)
        b.pad(beam,-1,beam,1,BRASS)
    if k=='ambuscade':
        b.line(7,0,7,-4);b.line(7,-4,u,-4);b.line(u,-4,u,0)
        b.device(7,0,'snare',b.back,mode=2,stock=3)
        b.b(6,0,BRASS,60)
    if k=='railgun':
        for v in (-2,2):
            b.pad(4,v,19,v,'packed_ice')
            for t in (5,10,15):
                b.fill(t,v,t,v,'stone_bricks',61,64)
                b.b(t,v,GREEN,63);b.b(t,v,'snow_block',65)
    if k in ('ratchet','lancer','ambuscade'):
        for t in range(4,u-1,5):
            b.fill(t,1,t,2,TUFF,61,63)
            b.b(t,1,'yellow_terracotta',62)
    if k=='torchjet':
        b.pad(5,1,9,2,'water')
        b.pad(5,-2,9,-2,'blue_terracotta')
        for q in (5,9):b.b(q,2,LIGHT,59)
    if k=='squall':
        for t in (2,4,6,8):b.pad(t,-1,t,1,'red_terracotta')
    start_pads(b)
    if live:
        # Only the two target paddles load this real mob-mode mount in place
        # of the decoy. For a transverse run, masonry leaves a short sight
        # window. Neither the target nor the firing cycle is scripted to miss.
        for side in (-1,1):
            b.fill(6,side,7,side*2,'polished_deepslate',61,63)
            b.b(6,side,'yellow_terracotta',62)
        b.pad(1,0,8,0,'waxed_cut_copper')
    if k!='dummy' or live:
        x={'lancer':7,'railgun':7,'torchjet':6,'ambuscade':8,'dummy':3}.get(k,5)
        for side in (-1,1):
            v=side*3
            b.fill(x-1,v,x+1,v,'air',61,63)
            b.fill(x-1,v,x+1,v,'waxed_cut_copper',64)
            b.fill(x-1,side*6,x+1,side*6,GLASS,61,62)
            b.b(x,side*6,LIGHT,63)
            b.pad(x,side*3,x,side*5,'orange_terracotta')
        # Two lines of sight, with the original protected side walk
        # still continuous and visible behind the crossing.
        b.pad(x-2,-8,x+2,-7,GREEN)
        for i in (-2,2):b.pad(x+i,-7,x+i,-4,GREEN)
        b.b(x,0,BRASS,60)
        if k=='ambuscade':
            b.w1(x,-4,skin='orange_terracotta')
            b.w1(x+2,-4,skin=GREEN)
    info={
        'lancer':("Попробуй дойти до рычага под одиночным огнём. Второе прямое попадание может убить.",
          "Жёлтые опоры закрывают от пуль. После щелчка смести бег в сторону. На обратном пути за стеклом видны магазин и подача.",
          "AIM FIX FIRE IMPACT RELOAD"),
        'ratchet':("Проверь, как проходят две пули одной очереди. Закройся щитом после первой.",
          "Следующая очередь поднимает нагрев. Слушай сброс давления или используй столб. Подход со стороны тыла прикрыт стеклом.",
          "AIM BURST IMPACT COOL EMPTY_FEED"),
        'torchjet':("Сравни сухой коридор с лотком воды у стены. Горючее уже заряжено.",
          "После открытия клапана уйди поперёк струи и встань в воду. По прямой можно получить несколько ожогов за один выпуск.",
          "JET_VALVE JET_BURST COOL"),
        'railgun':("Иди по полосе между ледяными краями. Найди укрытие, пока катушки набирают заряд.",
          "Когда луч застыл, можно резко шагнуть в сторону. Разряд очень опасен. Запас энергии на следующий выстрел набирается от батареи.",
          "AIM RAIL_CHARGE FIX RAIL_SHOT IMPACT"),
        'sentry':("Иди навстречу снегомёту. Сравни скорость до и после попадания.",
          "Подними щит навстречу выстрелу. Можно и сменить направление, когда снежок уже в воздухе. В магазине шесть зарядов.",
          "AIM FREEZE_SHOT_1 FREEZE_SHOT_2 FREEZE_SHOT_3 FREEZE_HIT"),
        'squall':("Дойди до рычага против потока. Поперечные полосы покажут, насколько тебя снесло.",
          "Во второй попытке подними щит и присядь лицом к соплу. Импульс работает на устойчивом полу. У края ямы лучше ставить толкатель.",
          "AIM FIX GUST"),
        'dummy':("Пройди по жёлтой полосе. Макет стреляет вхолостую и поднимает флажок.",
          "Вернись к воротам. Золотая кнопка ставит боевую турель и пускает мишень. Железная даёт мишени укрытие. После забега вернётся макет.",
          "CONTACT FIRE SPRING AIM BURST IMPACT"),
        'ambuscade':("Сравни эту дорожку с обычной турелью. Перед стрелком лежит петля.",
          "Захват замедлит тебя прямо в секторе огня. Перепрыгни порог или заранее закройся щитом. Попробуй добраться до рычага за жёлтыми опорами.",
          "TRIP_WARNING NOOSE_DRAW AIM BURST IMPACT COOL")}
    b.describe(*info[k],role='guest',kit='guard',style=1 if k in ('sentry','ratchet','dummy') else None,
               title="Петля под обстрелом" if k=='ambuscade' else None)

def walkways(b):
    k=b.key
    base='shutter' if k=='remote' else 'lock' if k=='escape' else k
    wide=base=='shutter'
    wood=base in ('hatch','secret')
    shell=WARM if wood else 'stone_bricks'
    b.pad(1,-4,12,4,'spruce_planks' if wood else 'polished_andesite')
    b.fill(7,-6,7,6,shell,61,64)
    for v in (-6,6):
        b.fill(7,v,13,v,shell,61,63)
        b.fill(8,v,12,v,GLASS,62,63)
    for v in (-5,-3,3,5):
        b.fill(7,v,7,v,'stripped_spruce_log' if wood else TUFF,61,64)
    b.fill(7,-6,7,6,'dark_oak_slab' if wood else 'polished_tuff_slab',65)
    b.fill(7,-6,7,6,'stripped_spruce_log[axis=z]' if wood else GREEN,63)
    b.b(7,-4,'glass',62);b.b(7,4,'glass',62)
    # This wall leaves both sweep tracks clear. The paired shutter's
    # second cell follows the real kit's counter-clockwise footprint.
    b.machine(7,0,base,skin=0)
    b.b(6,0,'birch_planks' if wood else COPPER,60)
    if not wood:
        b.line(7,-5,7,5,skin=COPPER)
        b.cell(7,-6)
        b.w1(7,-5,61)
        b.w1(7,-5,62)
        b.line(8,-5,9,-5)
    b.fill(12,-4,12,4,'bookshelf' if wood else TUFF,61,63)
    b.fill(12,-2,12,2,GLASS,62,62)
    b.b(11,-3,'crafting_table');b.b(11,3,'barrel')
    for t in (-3,3):b.b(12,t,LIGHT,63)
    if k=='remote':
        b.line(5,-3,7,-3)
        b.wall(4,-3,k,b.back,62)
        b.b(4,-3,'yellow_terracotta',60)
    if k=='escape':
        b.w1(7,-1,61,skin=TUFF)
        b.device(7,-1,k,b.a,62,seconds=4)
        cmd[-1]=cmd[-1].replace(']{owner:',',lined=true]{wallPaid:1b,lining:"minecraft:polished_tuff",owner:')
        b.b(8,-1,RED,60)
    if k=='hatch':
        # The second entrance is still an ordinary, owned hatch. A real
        # physical witness on the upper half leaves the lower handle free.
        b.machine(7,-2,'hatch',skin=0)
        b.b(6,-2,'frostbases:mechanical_seal[facing='+b.a+',broken=false,retracted=false]'+
            '{installer:%owner%,entrance:"frostbases:gate_leaf"}',62)
        b.pad(4,-2,6,-2,'waxed_cut_copper')
        b.fill(7,-2,7,-2,'waxed_cut_copper',63)
        b.fill(7,1,7,4,'black_concrete',61,63)
        b.supply(4,4,[('frostbases:mechanical_seal',6),'frostbases:spanner'])
    if k in ('lock','secret'):
        b.supply(3,3,['frostbases:pass','frostbases:spanner','frostbases:lock_probe',
              'spruce_planks','stone_bricks','chiseled_stone_bricks','bookshelf'])
    info={
        'hatch':("Открой дверь пустой рукой. Вторая дверь в конце медной полосы опечатана.",
            "Нажми на створку под пломбой. Когда вход открыт, лента свернётся к косяку. Закрой дверь и проверь пломбу пустой рукой. Как сорвать и заменить её, показано на чёрной доске.",
            "OPEN DOOR_STOP CLOSE"),
        'lock':("Открой замок у входа. С монтажным ключом настрой доступ или запиши пропуск.",
            "Смени роль у входа и проверь доступ с выданной картой. Попробуй пройти без неё. Управление доступно владельцу.",
            "ACCESS_GRANTED ACCESS_DENIED DOOR_STOP"),
        'secret':("Открой панель над светлой доской. Найди рукоять с обратной стороны.",
            "Чтобы закрыть проход, нажми на уехавшую часть стены. Материалы в бочке подходят для смены верхней и нижней частей закрытой панели.",
            "SHELF_SLIDE DOOR_STOP LATCH"),
        'shutter':("Открой широкую створку. Пройди, остановись на пороге и попробуй закрыть.",
            "Отойди за границу прохода и повтори. Проверь внутреннее управление. Обе половины затвора работают от одной линии.",
            "SEAL OPEN SEAL_STOP CLOSE"),
        'remote':("Нажми пульт на жёлтой плитке. На его линии только один гермозатвор.",
            "Сравни дистанционное открытие и ручное управление у ворот. Чтобы убрать питание, обойди стену и отключи накопитель.",
            "CONTACT OPEN SEAL_STOP"),
        'escape':("Открой замок, пройди внутрь и потяни рычаг над красной плиткой.",
            "Отойди от порога, чтобы замок мог закрыться. Верни рычаг вручную. Даже без питания у внутренней стороны двери остаётся ручной выход.",
            "ESCAPE_TRIP LATCH DOOR_STOP")}
    b.describe(*info[k],kit='keys')

def diffuser(b):
    # The beam is upstream of the cone, and the nozzle is near the floor.
    b.pad(2,-1,12,1,'smooth_quartz')
    b.pad(3,0,11,0,'light_blue_concrete')
    for v in (-2,2):
        b.fill(3,v,11,v,GLASS,61,63)
        b.fill(3,v,11,v,TUFF,64)
    b.line(4,-3,10,-3)
    b.cell(4,-3,face='south')
    b.wall(6,-2,'beam','south',62,ch=5,mode=1)
    b.b(6,2,'amethyst_block',62);b.b(6,0,BRASS,60)
    # Service aisle behind the spray chamber. Power enters from below so
    # a player really can reach the back of the flask and its magazine.
    b.w1(8,-2,60,skin=COPPER)
    b.device(8,-2,'diffuser','south',61,ch=5,mode=2,stock=8)
    cmd[-1]=cmd[-1].replace('post:{','brew:1,packets:8,post:{')
    b.pad(2,4,12,4,SKIN)
    b.pad(1,-5,11,-4,GREEN)
    b.pad(7,-5,10,-4,COPPER)
    b.fill(7,-2,11,-2,DARK,62,64)
    for u in (7,9,11):b.b(u,-2,TUFF)
    b.b(8,-2,LIGHT,65);b.b(10,-2,LIGHT,65)
    box(b.x(10),b.z-2,[('frostbases:frost_dose',4),('frostbases:resin_dose',4),
        ('frostbases:mist_dose',4),'frostbases:respirator','frostbases:air_filter'],N,'north')
    vials=','.join('{Slot:'+str(i+9)+'b,id:"minecraft:potion",count:1,components:{"minecraft:potion_contents":{potion:"minecraft:'+name+'"}}}'
        for i,name in enumerate(('slowness','weakness','weakness')))
    assert '{Items:[' in cmd[-1]
    cmd[-1]=cmd[-1].replace('{Items:[','{Items:['+vials+',')
    b.describe("Пробеги по голубой полосе через луч. Иней замедлит тебя.",
        "Зелёная дорожка ведёт за стекло. Там ты хозяин. В бочке лежат зелья и сухие смеси. Смени состав у колбы и вернись к началу голубой полосы.",
        "PRESSURE_LOCK MIST_PRIME PLUME_FROST PLUME_RESIN PLUME_WEAK PLUME_SMOKE","patrol","air",0)

def air(b):
    k=b.key
    d=b.end
    powered=k=='blower'
    # Walk-in room. Eight packets and an installed filter, manual return
    # at the motor, usable ducting and a real outlet through a solid wall.
    m=9 if powered or k=='works' else 4
    wall=m+4
    far=wall+5
    b.pad(wall,-5,far,5,'smooth_quartz')
    b.fill(wall,-5,far,5,'light_blue_stained_glass',61,64)
    b.fill(wall+1,-4,far-1,4,'air',61,63)
    for u in (wall,far):
        for v in (-5,5):b.fill(u,v,u,v,TUFF,61,64)
    b.fill(wall,-1,wall,1,TUFF,61,62)
    b.fill(wall+1,-4,far-1,4,'smooth_stone_slab',64)
    for v in (-3,3):b.b(wall+2,v,LIGHT,64)
    door(b,wall,-3)
    b.pad(1,-3,wall,-3,GREEN)
    b.pad(wall+1,-3,wall+2,-3,BRASS)
    b.fill(far,-1,far,1,TUFF,61,62)
    b.b(far,0,'target',62)
    # Keep the independent crawlway clear at both ends.
    feed=m if k=='works' else 4 if k in ('duct','grille') else 2
    b.line(feed,0,m,0,skin=COPPER)
    if k!='works':
        b.line(feed,0,feed,5,skin=COPPER)
        b.cell(feed,5)
    if powered:
        # Same real Create/New Age coupling as the desk prototype. The
        # shaft actually reverses the pressure at the grille inside.
        b.machine(4,0,'inlet','west',extra='export:1b,tap:3,enabled:1b')
        b.b(5,0,'create_new_age:basic_motor[facing=east]{ScrollValue:64}')
        b.b(6,0,'create:gearshift[axis=x]')
        b.b(6,0,'lever[face=floor,facing=north,powered=false]',62)
        b.b(7,0,'create:shaft[axis=x]')
        b.b(8,0,'create:encased_fan[facing=east]')
        b.line(2,1,6,1,y=60,skin=COPPER)
        b.supply(5,3,['create:wrench','frostbases:tester','frostbases:air_filter',('paper',24)])
        # The backboard clears the turning shaft, gear lever and both
        # barrels. Read from the green service path on the north side.
        for u in (4,10):b.fill(u,3,u,3,COPPER,61,62)
        b.fill(4,3,10,3,DARK,63,64)
        for u in (4,10):b.b(u,3,LIGHT,65)
    # One portion fills a single half-room. A second release, not a
    # waiting order from the first one, demonstrates the change of route.
    quota=1 if k in ('damper','blower','grille','duct') else 2 if k=='smoke' else 4
    b.device(m,0,'blower',b.a,ch=3,mode=2 if k=='smoke' else 0,
        air='{mix:4,cells:384,sealed:8,filter:384,recover:1b,quota:'+str(quota)+',shaft:'+('1b' if powered else '0b')+'}')
    b.device(m+1,0,'duct',b.a)
    if k=='damper':
        # A visible riser feeds two sealed rooms. The open branch is
        # deliberately independent of the valve on the yellow branch.
        b.fill(wall+1,0,far-1,0,'glass',61,63)
        b.fill(wall,-3,wall,-3,GLASS,61,62)
        door(b,wall,-4)
        door(b,wall,4)
        b.pad(m,-4,wall,-4,GREEN)
        b.pad(m,4,wall,4,'yellow_terracotta')
        b.device(m+1,0,'duct',b.a,62)
        for side in (-1,1):
            v=side*2
            b.fill(wall,v,wall,3*side,DARK,63)
            color='yellow_terracotta' if side>0 else GREEN
            b.device(m+1,side,'duct','south' if side>0 else 'north',62)
            b.device(m+1,v,'duct',b.a,62)
            b.device(m+2,v,'damper' if side>0 else 'duct',b.a,62)
            b.device(m+3,v,'duct',b.a,62)
            b.device(wall,v,'grille',b.a,62)
            b.b(wall,v,TUFF,61)
            b.pad(wall+1,v,far-1,v,color)
            b.pad(m+1,v,m+3,v,color)
            b.fill(far,v,far,v,color,61,63)
            b.b(far,v,'target',62)
        b.b(m+2,1,'yellow_terracotta',60)
    else:
        b.device(m+2,0,'damper',b.a)
        b.device(m+3,0,'duct',b.a)
        b.device(wall,0,'grille',b.a)
        b.b(m+2,-1,'yellow_terracotta',60)
        b.pad(m,2,m+3,2,BRASS)
        if feed==m:b.w1(m,2,60,skin=BRASS)
    b.supply(m,6 if k=='damper' else 3,['frostbases:respirator','frostbases:air_filter',('frostbases:mist_dose',8),('paper',24)])
    if k=='smoke':
        # Real air-volume supply on entry, an actual wash handle outside.
        b.aim=(m,61,0)
        b.line(m,0,m,-6)
        b.line(m,-6,wall+2,-6)
        b.wall(wall+2,-5,'beam','south',62,ch=3,mode=1)
        b.b(wall+2,5,'amethyst_block',62)
        # A separate red station faces the path. The power riser and
        # sensor run behind the handle, not between it and the player.
        b.wall(m,-5,'escape',b.back,62,ch=3,mode=3,skin=RED)
        b.w1(m,-4,60,skin=RED)
        b.pad(1,-5,m-1,-5,RED)
        b.b(m+1,-5,RED,63)
        b.fill(m+1,-6,m+1,-4,DARK,64)
        b.b(m+1,-5,LIGHT,65)
    if k in ('duct','grille'):
        # Low, open, straight service run, including a real intermediate
        # valve and two traversable gratings. Main room has a separate line.
        for v in range(-4,5):
            part='grille' if abs(v)==4 else 'damper' if v==0 else 'duct'
            b.device(2,v,part,'north' if v<0 else 'south',mode=int(part=='grille'))
            if k==part:b.aim=(2,61,v)
        b.pad(1,-6,3,-5,GREEN)
        # Cutaway labels either side of the entrance leave the mouth free.
        for side in (-1,1):
            b.fill(3,side*4,3,side*6,DARK,61,62)
        b.pad(1,5,3,6,GREEN)
    if k=='works':return
    info={
        'blower':("С зелёной дорожки посмотри на табло над валом Create. Рычаг на редукторе разворачивает поток.",
          "Вал должен дуть в комнату. Нажми сбоку на край корпуса, затем «Без смеси» → «Подача» → «Применить». Для вытяжки поверни рычаг. Проверь тягу листом бумаги у решётки.",
          "AIR_REVERSE AIR_CHANGE PLUME_SMOKE FILTER_REST"),
        'smoke':("Открой дверь по зелёной дорожке. Пройди в центр и закрой дверь за собой.",
          "Датчик подаст дым через решётку. Выйди, закрой дверь и вернись к красной дорожке. Нажми на жёлтую ручку над ней. Для нового опыта верни его или нажми «Повтор».",
          "VALVE PLUME_SMOKE ESCAPE_TRIP AIR_CHANGE FILTER_REST"),
        'duct':("Присядь у открытого торца низкого короба и иди прямо. Держи присед до выхода.",
          "Вторая ветка соединяет бак и комнату. Выбери подачу на машине, затем вытяжку. Бумага у выходной решётки поможет проверить тягу.",
          "AIR_SCRAPE AIR_HISS AIR_CHANGE"),
        'damper':("Закрой заслонку на жёлтой ветке. У машины выбери «Подача».",
          "ПКМ по ручке заслонки. На краю корпуса машины выбери «Вытяжка» → «Подача» → «Применить». Открой заслонку, дай ещё порцию и сравни камеры. Теперь нажми «Вытянуть всё».",
          "AIR_FLAP AIR_STOP AIR_REVERSE"),
        'grille':("На низком коробе нажми на ручку сверху у входа. Защёлка открывает и закрывает лаз.",
          "Откидная решётка ограничивает пролезание. Поток регулирует отдельная заслонка. У комнаты есть ещё один выход, сквозь который идёт воздух.",
          "AIR_FLAP AIR_SCRAPE AIR_HISS")}
    b.describe(*info[k],role='patrol' if k=='smoke' else 'owner',kit='air',title="Дымовая камера" if k=='smoke' else None)

def hydraulic(b):
    # A finite reservoir, a solid bottom, sides made of full blocks and a
    # visible dry control deck. Nothing drains the water on a timer.
    k=b.key
    depth=7 if k=='booster' else 5
    rows=5 if k=='booster' else 3
    x=4
    top=60+rows
    b.fill(x,-4,x+depth+1,4,'light_blue_stained_glass',61,top)
    b.fill(x+1,-3,x+depth,3,'air',61,top)
    b.pad(x+1,-3,x+depth,3,'prismarine_bricks')
    for u in (x,x+depth+1):
        for v in (-4,4):
            b.fill(u,v,u,v,TUFF,61,top)
            b.b(u,v,LIGHT,top+1)
    b.line(x,-3,x,7,skin=COPPER)
    b.cell(x,7)
    b.device(x,0,'sluice',b.a,ch=3,mode=1,tank=24000,levels=rows,zone='"Чаша"')
    b.device(x,1,'cistern',b.back,ch=3,tank=222000,zone='"Запас"')
    b.device(x,2,'booster',b.back,ch=3,zone='"Нижний насос"')
    if k=='booster':
        b.device(x,3,'booster',b.back,ch=3,zone='"Верхний насос"')
        b.device(x,-1,'cistern',b.back,ch=3,tank=128000)
    if k=='sluice':
        # A limited spillway with a positive containment rim outside.
        door(b,x+3,-4,'north')
        b.pad(x+2,-7,x+4,-5,'prismarine_bricks')
        b.fill(x+1,-8,x+5,-8,TUFF,61)
        for u in (x+1,x+5):b.fill(u,-7,u,-5,TUFF,61)
        b.pad(2,-5,x,-5,GREEN)
    b.supply(3,6,['bucket','water_bucket','frostbases:spanner','frostbases:tester'])
    b.pad(2,-2,3,2,'warped_planks')
    b.b(3,0,BRASS,60)
    for row in range(rows):
        b.b(x+depth,4,BRASS if row%2==0 else COLD,61+row)
    info={
        'sluice':("С медной плитки открой задний вентиль. Заполни резервуар на три блока.",
             "Обойди чашу и открой дверь у приямка. Посмотри, сколько воды ушло. Закрой дверь и верни оставшуюся воду через задний вентиль.",
             "VALVE FLOW_START SLUICE_FILL DRAIN_START SLUICE_RETURN"),
        'cistern':("Заполни чашу через вентиль на медной плитке. Сравни остаток в затворе и соседнем баке.",
             "В затворе всего 24 ведра. Остальное даёт бак. При сливе его свободное место пригодится для возврата воды.",
             "VALVE FLOW_START DRAIN_START"),
        'booster':("Посмотри на два насоса в стене. Открой затвор и залей пять уровней по меткам.",
             "Первых трёх уровней добивается сам затвор. Два подключённых насоса дают напор ещё на два. Верни воду или останови подачу на полпути.",
             "FLOW_START SLUICE_FILL DRAIN_START SLUICE_RETURN")}
    b.describe(*info[k],kit='water')

def power(b):
    k=b.key
    d=b.end
    b.pad(2,-5,12,5,'stone_bricks')
    b.pad(2,-3,12,3,SKIN)
    # A gantry over the operator's side. Leave renewable sources clear.
    for u in (3,11):
        b.fill(u,-6,u,-6,TUFF,61,64)
        b.b(u,-6,LIGHT,64)
    b.fill(3,-6,11,-6,GREEN,65)
    b.fill(3,-6,11,-6,'spruce_slab',66)
    if k=='inlet':
        # First FE to motor, then an actual Create press two cells above a depot.
        b.machine(8,-4,'battery','north',fe=421000)
        b.w1(8,-3,61,skin=None)
        b.machine(8,-2,'distributor','south',extra='contacts:0')
        b.w1(8,-2,62,skin=None)
        b.machine(8,-2,k,'east',63,extra='export:1b,tap:3,enabled:1b')
        b.b(7,-2,'create_new_age:basic_motor[facing=west]',63)
        b.b(6,-2,'create:mechanical_press[facing=east]',63)
        b.b(6,-2,'create:depot')
        b.fill(6,-3,7,-3,'create:andesite_casing',61,63)
        b.b(7,-2,'create:andesite_casing');b.b(7,-2,'create:andesite_casing',62)
        b.supply(10,-2,[('copper_ingot',18),('iron_ingot',9),('gold_ingot',6),'create:wrench','frostbases:tester'])
        b.pad(6,-1,8,-1,BRASS)
        b.describe("Подними среднюю рукоять щитка под подстанцией. Положи медный слиток на депо.",
            "Забери пластину после удара. Опусти рукоять и проверь вал. Подстанция передаёт электричество мотору New Age, а тот вращает пресс Create.",
            "TRANSFORMER CONTACT BREAKER_CUT",kit="press",title="Подстанция FE и пресс Create")
        return
    if k in ('generator','turbo','crank','wind','solar'):
        generator=k in ('generator','turbo')
        y=63 if k=='wind' else 61
        if k=='wind':
            b.w1(6,-2,61,skin=TUFF);b.w1(6,-2,62,skin=TUFF)
            b.fill(4,-4,4,-3,'scaffolding',61,62)
        if generator:
            b.machine(6,-2,k,'south',primed=False,extra='fuel:{id:"minecraft:coal",count:12},enabled:0b')
            b.supply(3,-2,[('coal',12),'frostbases:tester','frostbases:repair_kit'])
        else:b.machine(6,-2,k,'south',y)
        b.w1(6,-3,61,skin=None)
        b.line(6,-3,11,-3,skin=COPPER)
        b.line(6,-3,6,-2,skin=COPPER)
        b.w1(8,-3,61,skin=None)
        b.w1(8,-3,62,skin=None)
        b.machine(8,-2,'meter','south',62)
        b.w1(9,-3,61,skin=None)
        b.w1(9,-3,62,skin=None)
        b.machine(9,-2,'lamp','south',62)
        b.line(11,-3,11,-2,skin=COPPER)
        b.machine(11,-2,'cell' if k in ('crank','wind','solar') else 'battery','south',fe=0 if k=='crank' else 24000)
        if k=='solar':
            b.supply(4,3,[('spruce_planks',16),'frostbases:tester'])
        b.pad(5,-1,7,-1,BRASS)
    elif k=='distributor':
        # No shared cable underneath the three switched branches.
        b.cell(7,-4,face="north")
        b.w1(7,-3,61,skin=None)
        b.machine(7,-2,k,'south',extra='contacts:7')
        for u in (5,6,8,9):b.w1(u,-2,61,skin=None)
        for u in (5,9):
            b.w1(u,-2,62,skin=None);b.machine(u,-1,'lamp','south',62)
        b.w1(7,-2,62,skin=None);b.w1(7,-2,63,skin=None)
        b.machine(7,-1,'lamp','south',63)
        b.pad(5,0,9,0,'smooth_quartz')
    elif k in ('meter','lamp','cable'):
        b.cell(4,-3,face='north')
        b.w1(4,-2,61,skin=None)
        for u in range(5,11):b.w1(u,-2,61,skin=None if k=='cable' else TUFF)
        for u in (7,9,10):
            b.w1(u,-2,62,skin=None)
            b.machine(u,-1,'meter' if u==7 else 'lamp','south',62)
        if k=='cable':
            b.aim=(6,61,-2)
            b.supply(3,3,['frostbases:tester','frostbases:spanner',('spruce_planks',6),('stone_bricks',6)])
        if k=='lamp':
            b.fill(7,-3,11,-3,DARK,61,64)
            b.fill(7,-3,11,1,'dark_oak_slab',65)
    else:
        level=dict(cell=44000,bank=1140000,battery=350000)[k]
        b.machine(6,-2,k,'south',fe=level)
        b.w1(6,-3,61,skin=None)
        for u in range(6,11):b.w1(u,-3,60,skin=COPPER)
        for u in (8,9,10):
            b.w1(u,-3,61,skin=None);b.w1(u,-3,62,skin=None)
            b.machine(u,-2,'meter' if u==8 else 'lamp','south',62)
        b.line(9,-3,9,-1,skin=COPPER)
        b.machine(9,-1,'charger','south')
        b.supply(3,-2,['frostbases:pack','frostbases:finder','frostbases:tester'])
        if k=='bank':
            # Leave both faces of the cabinet and the cable run accessible.
            for u in (5,11):b.fill(u,-5,u,-5,COPPER,61,62)
            b.fill(5,-5,11,-5,DARK,63,64)
            for u in (5,11):b.b(u,-5,LIGHT,65)
    info={
       'generator':("Нажми на рукоять, чтобы запустить двигатель. Топливо уже в топке.",
          "Открой корпус и посмотри на расход. Накопитель принимает избыток энергии. После останова свет питается от его запаса.",
          "ENGINE_START ENGINE_WORK FUEL ENGINE_STOP"),
       'turbo':("Запусти двигатель рукоятью. Открой панель и сравни отдачу с обычной машиной.",
          "На стенде есть свободное место в накопителе. При малой нагрузке нет смысла постоянно держать мощный мотор включённым.",
          "ENGINE_START ENGINE_WORK ENGINE_STOP"),
       'crank':("Удерживай правую кнопку на рукояти динамо, пока не загорится лампа.",
          "Один полный оборот занимает полторы секунды. Продолжай вращать, чтобы накопить заряд. Отпусти рукоять и посмотри, как расходуется запас.",
          "CRANK CONTACT CHARGED"),
       'wind':("Посмотри на вращение ротора и открой измеритель на этой же линии.",
          "Поднимись по лесам к основанию мачты. Ветряк чувствителен к высоте и постройкам вокруг. Энергия идёт в ячейку и на свет.",
          "ROTOR CONTACT RESERVE"),
       'solar':("Открой измеритель рядом с пластиной. Закрой верх панели доской из бочки.",
          "Сравни поступление на солнце и под крышей. Аккумулятор продолжит питать свет. Убери доску или нажми повтор.",
          "CONTACT RESERVE LINE_LIVE"),
       'battery':("Открой накопитель. Посмотри, сколько забирает свет. Отключи его подачу и верни.",
          "Сравни отдачу батареи и переносной ячейки. Зарядный зажим добавляет нагрузку, если вставить пустой инструмент.",
          "ON OFF RESERVE"),
       'bank':("Нажми на любую секцию шкафа. Посмотри на расход двух ламп.",
          "Возьми пустой аккумулятор в бочке. Вставь его в низкий зажим рядом с лампами. Сравни отдачу шкафа до и во время зарядки. Пустая рука заберёт аккумулятор.",
          "CONTACT RESERVE POWER_LOST"),
       'cell':("Открой полевую ячейку и посмотри, как она одна держит свет.",
          "Подключи к зажиму пустой прибор. При нехватке мощности погаси один из фонарей. Для повтора с полным набором вернись к зелёной кнопке.",
          "CONTACT CHARGED LOW"),
       'cable':("Пройди вдоль открытого провода. Проверь тестером соединения между ячейкой и лампами.",
          "Изолируй контакт на выбранной стороне и проследи, какая часть линии погасла. Попробуй закрыть провод досками из бочки.",
          "CONTACT LINK LINE_LIVE"),
       'meter':("Открой сетевой пульт. Выключи один фонарь и сравни показания.",
          "По шкале различай свободный запас и расход за один такт. Затем отключи подачу накопителя, проверь пульт и верни питание.",
          "CONTACT OFF LINE_LIVE"),
       'distributor':("На щитке три рукояти. Какая из них управляет верхней лампой?",
          "Проследи открытые ветви. Подача входит с тыла. Попробуй оставить только боковые фонари, затем отключи каждый отдельно.",
          "CONTACT BREAKER_CUT ON"),
       'lamp':("Погаси один прожектор в тёмном углу. Посмотри, как изменились свет и потребление.",
          "Нажми на второй плафон и сравни. На тревожной линии такой же светильник подаёт двойные вспышки при вызове рупора.",
          "ON OFF CONTACT")}
    b.describe(*info[k],kit='power')

def shop(b):
    k=b.key
    b.pad(1,-5,12,5,'spruce_planks')
    b.fill(3,-5,11,-5,'stone_bricks',61,64)
    b.fill(3,-5,11,-2,'dark_oak_slab',65)
    for u in (4,7,10):b.b(u,-5,LIGHT,63)
    if k in ('charger','fabricator'):
        b.fill(4,-5,8,-5,'black_concrete',62,64)
        for u in (3,9):b.b(u,-5,LIGHT,63)
    if k=='notices':
        b.fill(6,-2,6,2,'stripped_spruce_log',61,63)
        b.device(5,0,k,b.back,62)
        b.device(5,2,k,b.back,62)
        b.device(5,-2,k,b.back,62)
        b.supply(3,3,['paper','writable_book','ink_sac'])
        b.describe("Повесь объявление на центральной доске. Оставь рядом другую запись.",
          "Смени роль у входа и проверь, что может прочитать посетитель. Повтор очистит только учебные объявления этого стенда.",
          "PAPER_PIN PAPER_PRINT",kit="shop")
        return
    b.line(3,-2,11,-2,skin=COPPER)
    b.cell(11,-2,face='south')
    b.wall(9,-1,'lamp','south',63)
    b.b(4,-2,'crafting_table')
    # The safety cut-out is a physical, latched redstone stop. Loading
    # a chunk, switching finishes and repeating the bay leave work intact.
    if k in ('fabricator','charger'):
        b.b(5,-3,'yellow_terracotta')
        b.b(5,-2,'lever[face=wall,facing=south,powered=true]')
    if k=='fabricator':
        b.machine(6,-2,k,'south',extra='workshop:{jig:"LOGIC",bin0:{id:"frostbases:substrate",count:3},bin1:{id:"minecraft:redstone",count:3},bin2:{id:"minecraft:gold_nugget",count:3}}')
        b.supply(9,2,[('frostbases:substrate',12),('redstone',16),('gold_nugget',12),
                        ('iron_ingot',12),('frostbases:winding',8),('create:electron_tube',4)])
        b.describe("Отпусти жёлтый стопор рядом со станцией. Паяльник пройдёт по контактам платы.",
           "Три партии уже заложены. Пустой рукой нажми на нижний лоток и забери платы. На корпусе можно выбрать другую схему. Для сервопривода нужны обмотка, железо и красная пыль из бочки.",
           "SOLDER CONTACT CHARGED",kit='shop')
    if k=='charger':
        b.machine(6,-2,k,'south',extra='workshop:{bin0:{id:"frostbases:pack",count:1}}')
        b.supply(9,2,['frostbases:pack','frostbases:finder','frostbases:drill','frostbases:pack'])
        b.describe("Отпусти жёлтый стопор. Когда стрелка дойдёт до конца, сними аккумулятор пустой рукой.",
            "Вставь в зажим разряженный бур или приёмник из бочки. Пока он заряжается, следи за стрелкой. Рычаг на жёлтой стойке ставит зарядку на паузу.",
            "CHARGED LATCH CONTACT",kit='shop')
    if k=='shredder':
        b.machine(6,-2,k,'south')
        b.supply(9,2,['writable_book','writable_book',('paper',8),'ink_sac'])
        b.describe("Во второй ячейке подписанный черновик. Открой резак и подтверди уничтожение.",
            "Простая бумага и пустая книга не подходят. Уничтожение исходника не удаляет уже переданные копии. Для нового черновика нажми повтор.",
            "PAPER_CUT CONTACT LATCH",kit='shop')

def gauntlet(b):
    # A final, readable example of a shared signal. Marks, two gates and
    # warning lights use the ordinary rules rather than scripted outcomes.
    b.kind='beam'
    b.pad(2,0,20,0,'smooth_quartz')
    b.pad(2,-7,21,-4,GREEN)
    for v in (-3,3):
        b.fill(3,v,20,v,GLASS,61,63)
        b.fill(3,v,20,v,TUFF,64)
    b.line(4,-4,20,-4,skin=COPPER)
    b.cell(4,-4)
    for u in (6,14):
        b.fill(u,-3,u,3,'stone_bricks',61,64)
        b.fill(u,0,u,0,'air',61,62)
        b.line(u,-4,u,0,skin=COPPER)
        b.device(u,0,'cut_gate',b.back,ch=1,mode=1)
    b.wall(10,-2,'beam','south',62,ch=1,mode=1)
    b.b(10,2,'amethyst_block',62);b.b(10,2,TUFF)
    b.wall(11,-2,'paint_jet','south',61,ch=1,mode=1,stock=8,colour=10)
    b.wall(8,-3,'horn','south',63,ch=1)
    b.wall(12,-3,'lamp','south',63)
    b.w1(17,-4,61);b.device(17,-4,'patrol','north',62,ch=1,alarmSeconds=18)
    b.b(19,1,'target')
    b.b(20,-6,'water',60)
    b.b(20,-6,LIGHT,59)
    b.describe("Попробуй пройти от входа к мишени. Луч связан с обеими решётками и форсункой.",
        "Открой скобу пустой рукой. По пути обратно обрати внимание на следы. На зелёной дорожке можно снять тревогу и увидеть запись на посту.",
        "WATCH_ALARM TRAP_GATE TRAP_PAINT GRATE_PULL TRAP_WINCH","patrol","guard",1,"Последний рубеж")

# In every workshop a physical card stands on the same copper footprint.
# Text, key bindings and numbered parts are printed on it by StreetSigns.
def easel(b):
    b.pad(2,3,6,8,'smooth_quartz')
    b.pad(2,4,2,7,GREEN)
    b.fill(5,4,5,7,'black_concrete',61,64)
    for v in (3,8):
        b.fill(5,v,5,v,DARK,61,64)
        b.b(5,v,COPPER,61)
        b.b(5,v,LIGHT,64)
        b.b(4,v,'waxed_cut_copper_stairs[facing='+b.a+']')
    b.fill(5,3,5,8,'waxed_oxidized_cut_copper_slab',65)
    b.pad(1,1,3,1,GREEN)
    b.pad(3,1,3,4,GREEN)

def plate(b,u,v,material,fracture):
    b.b(u,v,'frostbases:'+material+'[fracture='+str(fracture)+']',62)

def school(b):
    k=b.key
    easel(b)
    b.pad(1,-1,12,0,WARM)
    b.pad(3,-7,11,-2,COLD)
    for u in (3,7,11):
        b.b(u,-1,BRASS,60)
        b.b(u,0,LIGHT,60)
    if k in ('tag','search'):
        # Real dropped items are received, items in boxes are silent.
        b.line(4,-4,9,-4,skin=COPPER)
        b.cell(4,-4,face='south')
        b.machine(5,-4,'charger','south')
        b.wall(8,-3,'lamp','south',63)
        b.aim=(5,61,-4)
        b.supply(6,-4,['spyglass','frostbases:mark','frostbases:mark','frostbases:cutters','frostbases:aerial'])
        b.b(7,-4,'crafting_table')
        # A throwing lane with a coloured backstop to make the tiny item
        # easy to find. No hopper, entity detector or scripted transmitter.
        end=b.end-2
        b.pad(5,-1,end,1,'smooth_quartz')
        b.pad(end-2,-1,end,1,GREEN)
        b.fill(end+1,-2,end+1,2,DARK,61,63)
        b.fill(end+1,-1,end+1,1,'white_concrete',61,63)
        b.b(end+1,0,'target',62)
        b.pad(2,-1,3,0,'yellow_terracotta')
        for side in (-2,2):
            b.fill(8,side,end,side,'polished_tuff_slab')
            for u in range(8,end+1,4):b.b(u,side,LIGHT,60)
        if k=='tag':
            b.describe('Поставь метку на подзорную трубу. Приёмник, труба и маячок уже в быстром доступе.',
                'Нажми ПКМ в воздух, открой «Маячки» и выбери трубу. Нажми «Закрепить». Брось трубу на зелёную площадку. С жёлтой плитки послушай её через «Связь» → «Слушать».',
                'RADIO_LOCK CONTACT TUNER',kit='tag',style=0,title='Поставить маячок')
        else:
            b.describe('Проверь лопату из экспедиции. На ней работает чужой маячок.',
                'Приёмник → «Маячки» → «Проверить всё». Прибор выберет лопату. Нажми «Снять маячок». Сигнал продолжится. Брось метку как приманку или выбери её и погаси.',
                'RADIO_LOCK QUIET_TAP CONTACT',kit='search',style=1,title='Найти слежку')
        return
    if k in ('boring','solder'):
        # One real sample per window, with a different material and an
        # ordinary reachable barrel through the bore. A drill is not a pick.
        b.line(4,-6,8,-6,skin=COPPER)
        b.cell(4,-6,face='south')
        b.wall(7,-5,'lamp','south',62)
        b.aim=(4,61,-6)
        b.supply(5,-6,['frostbases:drill',('frostbases:repair_kit',10),('frostbases:wedge',8)])
        # Cross-section racks along the north partition. Both samples have
        # real fracture, tool cost and resistance, not a decorative facade.
        drill=k=='boring'
        rack=('timber','masonry','concrete','steel','composite','armour_glass') if drill else (
            'cladding','baffle','blast_panel','steel_panel','composite_panel','armour_glass')
        b.fill(1,-9,12,-9,'polished_tuff',61)
        b.fill(1,-9,12,-9,'black_concrete',63)
        b.fill(1,-9,12,-9,'waxed_cut_copper_slab',64)
        for j,mat in enumerate(rack):
            u=1+j*2
            front=mat if not drill or j==5 else mat+'_panel'
            for at,sample,fracture in ((u,mat,0),(u+1,front,0 if drill else 2)):
                normal=sample in ('timber','masonry','concrete','steel','composite','armour_glass')
                state='fracture='+str(fracture)+('' if normal else ',facing=south')
                b.b(at,-9,'frostbases:'+sample+'['+state+']',62)
            b.b(u,-8,LIGHT,60)
            b.b(u+1,-8,'waxed_cut_copper',60)
        b.fill(9,-5,9,5,'tuff_bricks',61,63)
        b.fill(9,-5,9,5,'waxed_cut_copper_slab',64)
        for v in (-5,-2,2,5):b.b(9,v,LIGHT,63)
        for i,v in enumerate((-3,0,3)):
            mat=('timber','concrete','steel')[i]
            b.pad(7,v,8,v,('oak_planks','polished_andesite','iron_block')[i])
            b.b(9,v,'yellow_terracotta' if k=='boring' else GREEN,61)
            b.b(9,v,'waxed_cut_copper',63)
            plate(b,9,v,mat,(0,0,2)[i] if k=='boring' else (1,2,0)[i])
            box(b.x(10),b.z+v,[('copper_ingot',3),('frostbases:winding',2),('frostbases:repair_kit',2)],N,b.back,62)
        if k=='boring':
            b.describe('Стой у образца и удерживай ПКМ буром по блоку над жёлтой меткой. За ним лежит добыча.',
                'Дерево поддаётся быстро. Бетон требует больше энергии. У стали уже две трещины. Подзарядка — ПКМ буром по накопителю у бочки. За ним сравни сплошной блок и панель.',
                'DRILL SPLIT CHARGED',kit='boring',style=0,title='Бур и преграды')
        else:
            b.describe('Ремкомплектом запаяй трещины в двух секциях. Затем расколи третью клином и почини снова.',
                'В рукоятке комплекта есть паяльник. Нажми ПКМ по повреждённой секции и посмотри на шов. За бочкой сравни обшивки до и после пролома. Почини их, затем снова испытай клин и бур.',
                'SPLIT SOLDER CONTACT',kit='solder',style=2,title='Клин и ремонт')
        return
    if k=='breach':
        b.line(8,-6,8,2,skin=COPPER)
        b.fill(8,-6,8,5,'stone_bricks',61,64)
        b.fill(8,-6,8,5,'waxed_cut_copper_slab',65)
        b.fill(8,-4,8,-2,GLASS,62,63)
        b.fill(8,2,8,4,GLASS,62,63)
        b.machine(8,0,'lock')
        b.aim=(8,61,0)
        b.cell(8,-6)
        b.pad(6,0,7,0,'yellow_terracotta')
        b.pad(9,-1,14,1,GREEN)
        b.supply(4,-4,['frostbases:tuner']*5+['frostbases:pass','frostbases:spanner'])
        b.b(13,0,'gold_block');b.b(13,0,'dragon_head[rotation=4]',62)
        for v in (-1,1):b.b(8,v,LIGHT,63)
        b.describe('Возьми «Перемычку». Нажми на запертую дверь и выбери «Вставить модуль».',
            'Поворачивай отрезки, пока ток не пройдёт от входа к выходу. Один модуль даёт одну попытку. Зелёная кнопка снаружи вернёт исходный замок. В роли хозяина можно выписать пропуск.',
            'ACCESS_DENIED LINK SEAL OPEN',role='visitor',kit='breach',style=2,title='Взлом электрозамка')
        return
    if k=='wire':
        b.cell(4,-3,face='north')
        b.aim=(7,61,-2)
        b.line(4,-2,12,-2,y=61,skin=None)
        for u in (6,10,12):
            b.w1(u,-2,62,skin=None)
            b.machine(u,-1,'meter' if u==6 else 'lamp','south',62)
        b.pad(7,-3,8,-1,'yellow_terracotta')
        b.fill(7,-3,8,-3,'yellow_concrete',61,62)
        b.fill(4,-5,12,-5,DARK,61,63)
        b.fill(7,-5,8,-5,'yellow_terracotta',61,62)
        b.supply(4,-6,['frostbases:tester','frostbases:cutters',('spruce_planks',6)])
        b.describe('Коснись кабеля тестером. Разомкни кусачками стык над жёлтой полосой.',
            'Разрежь стык под стрелкой. Обе лампы погаснут. Проверь провод тестером ещё раз. Возьми кусачки и нажми между теми же коробками, чтобы соединить провод.',
            'CONTACT LINE_FAULT LINE_LIVE',kit='wire',style=1,title='Тестер и обрыв')
        return
    if k=='mobile':
        b.line(4,-3,11,-3,skin=COPPER)
        b.cell(4,-3,face='south')
        b.machine(6,-3,'charger','south')
        b.aim=(6,61,-3)
        b.supply(8,-3,['frostbases:pack','frostbases:finder','frostbases:drill'])
        b.wall(10,-2,'lamp','south',62)
        b.fill(11,-1,11,1,'tuff_bricks',61,63)
        plate(b,11,0,'masonry',0)
        b.b(11,0,'yellow_terracotta')
        b.describe('Аккумулятор уже заряжен. Нажми ПКМ в воздух, выбери пустой бур и передай ему энергию.',
            'Теперь пробури серую секцию над жёлтой плиткой. Можно так же запитать приёмник в пути. Чтобы пополнить запас, поставь сам аккумулятор в зажим у стены.',
            'LATCH CHARGED DRILL',kit='mobile',style=2,title='Энергия в пути')
        return
    assert k=='shunt'
    b.line(7,-7,7,-3,skin=COPPER)
    b.cell(7,-7,face='south')
    b.w1(7,-6,61)
    b.device(7,-6,'patrol','south',62,ch=1,alarmSeconds=8,zone='"Луч"')
    b.wall(7,-2,'beam','south',62,ch=1,mode=1)
    b.aim=(7,62,-2)
    b.fill(7,2,7,2,TUFF,61,63)
    b.b(7,2,'amethyst_block',62)
    b.wall(7,-4,'horn','south',63,ch=1)
    b.pad(7,-1,7,1,'yellow_terracotta')
    b.supply(4,-3,['frostbases:tuner']*6)
    b.describe('Остановись перед полосой. Коснись «Перемычкой» маленького выключателя под линзой.',
        'Замкни три контакта, когда игла между метками. После успеха луч отключится на 16 секунд. Перейди полосу. Когда прибор оживёт, пройди обратно и сравни. Для новой попытки нажми «Повтор».',
        'LINK CONTACT LINE_FAULT OFF',role='visitor',kit='breach',style=0,title='Обход датчика')

# The launcher puts the complete comparison line in the same walkable
# world. These are three installed machines with three actual power feeds.
def compare(b):
    k=b.key.removeprefix('compare_')
    b.pad(2,-8,12,8,'polished_diorite')
    b.pad(2,-8,4,8,WARM)
    b.pad(9,-8,11,8,TUFF)
    b.pad(3,-7,3,7,BRASS)
    for v in (-8,-3,3,8):
        b.pad(3,v,11,v,DARK)
        for u in (3,8,11):b.b(u,v,LIGHT,60)
        b.fill(12,v,12,v,DARK,61,65)
        b.b(12,v,COPPER,61)
        b.b(12,v,LIGHT,64)
        b.b(12,v,GREEN,65)
    b.fill(12,-8,12,8,'waxed_oxidized_cut_copper_slab',67)
    b.fill(12,-7,12,7,'polished_tuff',62,63)
    b.fill(12,-7,12,7,'black_concrete',64,66)
    for v in (-8,8):b.b(12,v,GREEN,66)
    for j in (-1,0,1):
        v=j*b.s*5
        b.pad(5,v-1,8,v+1,COPPER)
        b.pad(6,v-1,7,v+1,'polished_blackstone')
        b.b(4,v,GREEN,60)
        start=len(cmd)
        y=61
        if k in ('generator','crank'):
            # No external feed here. Turning the handle is what lights the lamp.
            if k=='generator':
                b.machine(6,v,k,primed=False,extra='fuel:{id:"minecraft:coal",count:16},enabled:0b')
            else:b.machine(6,v,k)
            b.line(7,v,10,v,skin=COPPER)
            b.w1(7,v,61,skin=None)
            b.machine(10,v,'battery',fe=0)
            b.wall(8,v,'lamp',b.back,63)
            b.supply(9,v+2,[('coal',8),'frostbases:tester'])
        elif k in ('fabricator','charger'):
            b.line(6,v,10,v,skin=COPPER)
            b.cell(10,v)
            load=('jig:"LOGIC",bin0:{id:"frostbases:substrate",count:4},bin1:{id:"minecraft:redstone",count:4},bin2:{id:"minecraft:gold_nugget",count:4}'
                  if k=='fabricator' else 'bin0:{id:"frostbases:pack",count:1}')
            b.machine(6,v,k,extra='workshop:{'+load+'}')
            b.b(7,v+b.s,'yellow_terracotta')
            b.b(6,v+b.s,'lever[face=wall,facing='+b.back+',powered=true]')
            b.supply(8,v+2,[('frostbases:substrate',6),('redstone',6),('gold_nugget',6)] if k=='fabricator'
                       else ['frostbases:drill','frostbases:pack','frostbases:finder'])
        elif k=='bank':
            b.machine(6,v,'bank',fe=1114000)
            b.line(7,v,11,v,skin=COPPER)
            b.w1(7,v,61,skin=None)
            b.wall(8,v,'meter',b.back,62)
            b.wall(10,v,'lamp',b.back,63)
            b.machine(10,v+1,'charger')
            b.w1(10,v+1)
            b.supply(8,v+2,['frostbases:pack','frostbases:finder'])
        elif k=='lens':
            b.line(4,v,11,v,skin=COPPER)
            b.cell(11,v)
            b.w1(4,v,61)
            b.device(4,v,'viewer',b.back,62,ch=3,zone='"Витрина"')
            for height in range(61,64):b.w1(7,v,height)
            b.device(6,v,'lens',b.back,63,ch=3,pitch=2,zone='"Вход"')
            # See the visitor approach the screen on the same live feed.
            y=63
        elif k=='shutter':
            b.line(6,v,10,v,skin=COPPER)
            b.cell(10,v+1)
            b.w1(10,v+1)
            b.fill(6,v-2,6,v+2,'tuff_bricks',61,64)
            b.fill(6,v-2,6,v+2,'waxed_cut_copper',63)
            b.fill(6,v-2,6,v+2,'black_concrete',64)
            b.fill(6,v-2,6,v+2,'waxed_oxidized_cut_copper_slab',65)
            b.machine(6,v,k)
        else:
            assert k=='dummy'
            b.line(8,v,11,v,skin=COPPER)
            b.w1(8,v,61,skin=DARK)
            b.device(8,v,k,b.back,62,ch=2,mode=0)
            b.cell(11,v)
            b.fill(8,v+1,8,v+1,TUFF,61,62)
            b.b(7,v+1,'stone_button[face=wall,facing='+b.back+']',62)
            y=62
        if j==0:b.aim=(8 if k=='dummy' else 6,y,v)
        for i in range(start,len(cmd)):
            cmd[i]=cmd[i].replace('series='+N,'series='+(N,B,I)[j%3])
    if k=='dummy':
        # The same optically triggered pulse drives the three mountings.
        b.line(8,-5,8,5,skin=COPPER)
        b.line(3,-3,8,-3,skin=COPPER)
        b.wall(3,-2,'beam','south',62,ch=2,mode=1)
        b.fill(3,2,3,2,TUFF,61,63)
        b.b(3,2,'amethyst_block',62)
        b.pad(3,-1,3,1,'yellow_terracotta')
    header,action,detail,cues={
        'generator':('Три двигателя','В топках есть уголь. Запусти маховики нижними рычагами.',
            'За каждым двигателем стоит пустой накопитель с лампой. Выключи двигатель и посмотри, как он останавливается. Можно обойти ряд с тыла.','ENGINE_START ENGINE_WORK ENGINE_STOP'),
        'crank':('Ручные приводы','Встань сбоку от рукоятки. Удерживай на ней ПКМ.',
            'В каждой ветви есть своя лампа и пустой аккумулятор. Сравни обороты маховика и остаток заряда после остановки.','CRANK ROTOR CONTACT'),
        'fabricator':('Пайка в три смены','Сними жёлтые стопоры справа от станций. Заготовки уже зажаты.',
            'В каждой машине лежат детали для четырёх партий. Посмотри на жало и плату, затем забери результат снизу пустой рукой.','SOLDER CONTACT CHARGED'),
        'charger':('Зарядные стенды','На каждом столе подключён аккумулятор. Отпусти стопор справа.',
            'Посмотри, как меняются зажимы и шкала. Забери батарею пустой рукой. Другие инструменты лежат в бочках за столами.','CHARGED LATCH CONTACT'),
        'bank':('Накопители','Пройди за стеллажи. Вставь пустую батарею из бочки в зарядный зажим.',
            'Сравни физические указатели заряда и расход на пультах сзади. Все три линии независимы.','TRANSFORMER LOAD_LOST CONTACT'),
        'lens':('Наблюдатели','Загляни в каждый из трёх мониторов. За ними стоят камеры.',
            'Все объективы направлены на вход. У каждого экрана своя линия. Смени направление объектива в настройках и вернись к монитору.','CRT_ON TUNER CRT_OFF'),
        'shutter':('Тяжёлые створки','Открой три затвора. Посмотри, как сначала отходят засовы.',
            'Пройди насквозь. Закрой затвор с обратной стороны. На каждой линии свой аккумулятор.','SEAL OPEN SEAL_STOP CLOSE'),
        'dummy':('Приветственный залп','Пересеки жёлтую полосу. Три макета получат один сигнал.',
            'Встань перед любым стволом. Для ещё одного холостого выстрела нажми серую кнопку на соседней тумбе. Дай пружине вернуться.','CONTACT FIRE LATCH')
        }[k]
    b.describe(action,detail,cues,role='visitor' if k=='dummy' else 'owner',kit='wire' if k=='bank' else 'common',style=1,title=header)

ROUTE=(
    ("shove","drop_floor"),("last_seal","core"),("paint_jet","cut_gate"),
    ("snare","tines"),("horn","beam"),("patrol","watch"),("geophone","dispatch"),
    ("trip","bell"),("lens","viewer"),("decoy_lens","periscope"),("moth","sequencer"),
    ("sentry","lancer"),("ratchet","railgun"),("squall","torchjet"),("dummy","ambuscade"),
    ("diffuser","smoke"),("duct","blower"),("damper","grille"),("escape","sluice"),
    ("cistern","booster"),("hatch","lock"),("secret","shutter"),("remote","call"),
    ("generator","turbo"),("crank","wind"),("solar","inlet"),("battery","bank"),
    ("cell","cable"),("meter","distributor"),("lamp","charger"),("fabricator","shredder"),
    ("notices","gauntlet"),("tag","search"),("boring","solder"),("breach","wire"),("mobile","shunt"),
    ("compare_generator","compare_crank"),("compare_fabricator","compare_charger"),
    ("compare_bank","compare_lens"),("compare_shutter","compare_dummy"))
ROLES={
    traps:'shove drop_floor cut_gate paint_jet tines snare',
    hall:'core last_seal',
    alarm:'horn beam patrol watch geophone dispatch sequencer call',
    woodshop:'trip bell',
    cameras:'lens viewer decoy_lens periscope moth',
    range_bay:'sentry lancer ratchet railgun squall torchjet dummy ambuscade',
    diffuser:'diffuser',air:'smoke duct blower damper grille',
    hydraulic:'sluice booster cistern',walkways:'hatch lock secret shutter remote escape',
    power:'generator turbo crank wind solar inlet battery bank cell cable meter distributor lamp',
    shop:'charger fabricator shredder notices',gauntlet:'gauntlet',
    school:'tag search boring solder breach wire mobile shunt',
    compare:' '.join('compare_'+s for s in 'generator crank fabricator charger bank lens shutter dummy'.split())}
# The approach to the original street reuses exactly the same appliances,
# visitors and power model. One laboratory at the end has a shared feeder.
TOUR=(("horn","dummy"),("shove","drop_floor"),("paint_jet","cut_gate"),
      ("fabricator","viewer"),("solder","works"),("boring","tag"))

def studio(b):
    k=b.key
    if k=='works':
        # The glass room uses the same blower, duct, door and damper as
        # the regular ventilation lesson. It has NO hidden backup source.
        b.kind='generator'
        air(b)
        b.pad(2,-7,9,-4,COLD)
        b.fill(2,-7,10,-7,'black_concrete',61,65)
        b.fill(2,-7,10,-7,'waxed_oxidized_cut_copper_slab',66)
        for u in (2,9):
            b.b(u,-7,LIGHT,63)
            b.b(u,-7,TUFF,61)
        b.line(2,-5,9,-5,skin=COPPER)
        b.line(9,-5,9,0,skin=COPPER)
        b.w1(4,-5,61,skin=None)
        b.machine(4,-4,'generator','south',primed=False,extra='fuel:{id:"minecraft:coal",count:12},enabled:0b')
        b.w1(7,-5,61)
        b.device(7,-5,'viewer','south',62,ch=3,zone='"Монтажная"')
        b.wall(2,-4,'lamp','south',63,ch=3)
        b.w1(9,-5,61)
        b.device(9,-5,'patrol','south',62,ch=3,alarmSeconds=9,zone='"Секция 3"')
        b.wall(10,-4,'horn','south',63,ch=3)
        # Rotation of the camera source and a real reflector in the lab.
        b.line(9,-5,15,-5,skin=COPPER)
        b.line(14,-5,14,2,skin=TUFF)
        b.line(15,-5,15,-6,skin=TUFF)
        b.wall(15,-4,'beam','south',62,ch=3,mode=1,zone='"Дальняя стена"')
        b.b(15,4,'amethyst_block',62)
        b.b(15,4,TUFF)
        b.pad(15,-2,15,2,'yellow_terracotta')
        for v,label in ((-2,'Дальняя стена'),(2,'Запасной вход')):
            b.w1(14,v,61);b.w1(14,v,62)
            b.device(15,v,'lens','east',63,ch=3,pitch=2,zone='"'+label+'"')
            b.w1(14,v,63)
        b.b(17,2,'carved_pumpkin[facing=west]',62)
        b.b(17,2,'hay_block')
        # Mark the operator positions without replacing the feeder under the floor.
        for u in (4,7):b.b(u,-2,'yellow_terracotta',60)
        for u in (3,6,8):b.b(u,-2,BRASS,60)
        b.describe("Запусти генератор под цифрой 1. В цехе оживут вытяжка, лампа и видеопост.",
                   "На экране смени камеру. Для тревоги выбери у входа роль нарушителя и пересеки луч за стеклом. Вернись хозяином и опусти рычаг генератора. После остановки в цехе тихо.",
                   "ENGINE_START CRT_ON TUNER RADIO_LOCK AIR_WORK WATCH_ALARM ENGINE_STOP CRT_OFF",kit='air',style=0,title="НИИ · смена в цехе")
        return
    if k=='fabricator':
        b.kind=k
        b.pad(2,-5,12,2,SKIN)
        b.fill(3,-5,11,-5,DARK,61,64)
        b.fill(4,-5,10,-5,'black_concrete',62,64)
        b.fill(3,-5,11,-5,'waxed_cut_copper_slab',65)
        for u in (3,11):b.b(u,-5,LIGHT,63)
        b.line(4,-2,11,-2,skin=COPPER)
        b.cell(11,-2,face='south')
        b.machine(6,-2,k,'south',extra='workshop:{jig:"LOGIC",bin0:{id:"frostbases:substrate",count:1},bin1:{id:"minecraft:redstone",count:1}}')
        b.b(6,-1,'yellow_terracotta',60)
        b.supply(3,-2,[('gold_nugget',8),('redstone',8),('frostbases:substrate',8)])
        b.b(3,-1,'gold_block',60)
        # Independent hand-cranked feed with a real, discharged cell.
        b.line(5,5,10,5,skin=COPPER)
        b.machine(6,5,'crank','north')
        b.machine(10,5,'cell','north',fe=0)
        b.wall(8,4,'lamp','north',62)
        b.pad(5,3,7,3,BRASS)
        b.describe("Пустой рукой нажми на выходной лоток паяльника. На плате не хватает золота.",
                   "После просьбы нажми «Подать детали». Самородок уже в пятой ячейке. Забери готовые платы из лотка. На другой стороне покрути динамо три секунды и отпусти.",
                   "CONTACT SOLDER LATCH CRANK",kit='joint',style=1,title="Последняя деталь")
        return
    if k=='viewer':
        cameras(b)
        # A distinct unpowered prank cap on the left cheek of this
        # generator. A purposefully separate pad keeps the feed live.
        b.pad(2,5,7,7,'purpur_block')
        b.fill(3,7,6,7,'black_concrete',61,64)
        b.machine(5,5,'generator','north',primed=False,extra='fuel:{id:"minecraft:coal",count:4},enabled:0b')
        b.b(5,3,'purple_terracotta',60)
        b.supply(3,5,[('paper',8)])
        # A real matching sensor permits arming the one-sheet automatic
        # tray, independent of the two prints available to the operator.
        b.line(6,-4,10,-4,skin=COPPER)
        b.line(6,-4,6,-2,skin=COPPER)
        b.wall(10,-3,'beam','south',62,ch=4,mode=1,zone='"Синий стеллаж"')
        b.b(10,3,'amethyst_block',62);b.b(10,3,TUFF)
        b.pad(10,-1,10,1,'yellow_terracotta')
        b.describe("Для ручного снимка дважды нажми «Снимок» с паузой. Запас бумаги у генератора.",
                   "Для съёмки по тревоге выбери «Синий стеллаж» и «Автокадр». У ворот стань чужим. Пересеки жёлтую полосу на складе. Вернись хозяином и нажми «Снять лист».",
                   "CRT_ON TUNER PAPER_PRINT QUIET_TAP SPRING",kit='radio',style=2,title="Копир и кнопка")
        return
    if k=='horn':
        alarm(b)
        b.describe("Пройди жёлтый порог хозяином. Вернись к воротам. Нажми красную кнопку «Роль» и пройди ещё раз.",
                   "Выйди к золотой кнопке и дай отбой. Вернись за порог как нарушитель. Подожди 12 секунд, чтобы услышать ответ. Зелёная дорожка ведёт к пульту.",
                   "WATCH_ALARM WATCH_ANSWER WATCH_CLEAR",role='crew',style=1,title="Свой и чужой")
        return
    if k=='dummy':
        range_bay(b)
        b.describe("Нажми «Очередь» у входа. Мишень побежит навстречу «Трещотке». Слушай второй выстрел.",
                   "Белой кнопкой выключи голоса и повтори. Железная кнопка отправит бегуна за укрытие. Пешехода встречает холостой макет.",
                   "AIM FIX BURST BURST_FOLLOW IMPACT",role='guest',kit='guard',style=1,title="Рубеж №29 · очередь")
        return
    if k in ('solder','boring','tag'):
        school(b)
        b.style=0
        if k=='tag':b.note="ПКМ в воздух → «Маячки» → труба → «Закрепить». Брось трубу у мишени. С жёлтой плитки послушай её через «Связь». Дальше прямо по улице до 04, там сейф и резонатор."
    else:
        traps(b)
        b.style=1

def draw():
    workshop.identity='117751758,-162029487,-999987183,88771131'
    assert not cmd
    keys=[key for pair in ROUTE for key in pair]
    assert len(keys)==len(set(keys))==80 and not set(FAMILY)-set(keys)-{'vault'}
    funcs={key:fn for fn,labels in ROLES.items() for key in labels.split()}
    assert set(keys)==set(funcs)
    for row,pair in enumerate(ROUTE):
        road(row)
        for side,key in enumerate(pair):
            b=Bay(row,side,key)
            b.shell()
            funcs[key](b)
            b.save()
    assert len(INDEX)==len(keys)
    assert len(PLANS)==len(keys)+len(ROUTE)
    # An alternative layout of the very same plot and physical mount.
    b=Bay(keys.index('dummy')//2,False,'dummy')
    b.shell()
    range_bay(b,live=True)
    assert b.aim==(9,62,0)
    collect('s_dummy_range',PLANS['s_dummy'][0])
    for row,pair in enumerate(TOUR,40):
        road(row)
        for side,key in enumerate(pair):
            b=Bay(row,side,key)
            b.shell()
            studio(b)
            b.key='mix_'+key
            b.save()
    b=Bay(40,1,'dummy')
    b.shell()
    range_bay(b,live=True)
    collect('s_mix_dummy_range',PLANS['s_mix_dummy'][0])
    assert len(INDEX)==92 and len(PLANS)==141
    assert PLANS['road_front'][0][1]>PLANS['s_mix_dummy'][0][3]
    for i in range(46):
        a,b=PLANS['road_'+str(i)][0][1::2][:2]
        for j in range(i):
            c,d=PLANS['road_'+str(j)][0][1::2][:2]
            assert a>d or c>b,(i,j,a,b,c,d)

def export():
    draw()
    board=[]
    for key,(area,lines) in PLANS.items():
        board.append(' '.join(map(str,('#'+key,*area))))
        board.extend(' '.join(map(str,row)) for row in lines)
    data='\n'.join(board)+'\n'
    assert '117751758' not in data and not re.search(r'^(?:tp|give|setblock|fill|execute) ',data,re.M)
    (ROOT/'street16-boards.txt').write_text(data,'utf8',newline='\n')
    (ROOT/'street16.tsv').write_text(''.join('\t'.join(map(str,row))+'\n' for row in INDEX),'utf8',newline='\n')
    print(len(INDEX),'bays,',len(FAMILY),'families,',len(board),'block ranges,',len(data),'chars')

if __name__=='__main__':export()
