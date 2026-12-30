"""Twelve authored cabins. Coordinates within the surveyed 15 by 15 cell, +Z faces the entrance."""
from sites import *
import random
from itertools import product
def line(a,b):return range(a,b+1)
def rect(a,b,c,d):return product(line(a,b),line(c,d))
def state(block,**p):return block,tuple((k,str(v).lower())for k,v in sorted(p.items()))
def stairs(material,direction,top=False):return state(('deepslate_tile' if material=='deepslate_tiles' else material)+'_stairs',facing=direction,half='top' if top else 'bottom')
def slab(material,top=False):return state(material+'_slab',type='top' if top else 'bottom')
def log(kind='spruce',axis='y'):return state(kind+'_log',axis=axis)
def trap(mat,face,op=True,top=False):return state(mat+'_trapdoor',facing=face,open=op,half='top' if top else 'bottom')
def snow(k=1):return state('snow',layers=k)
def candle(color,qty=2,lit=True):return state(color+'_candle',candles=qty,lit=lit)
def leaves(tree='spruce'):return state(tree+'_leaves',persistent=True,distance=1)
hang=state('lantern',hanging=True)
cold=state('soul_lantern',hanging=True)
iron=state('iron_bars',west=True,east=True)
stone=['stone_bricks','tuff_bricks','cobblestone','andesite','cracked_stone_bricks','mossy_stone_bricks','stone_bricks']
dark=['deepslate_bricks','cracked_deepslate_bricks','polished_deepslate','cobbled_deepslate']
products={
 'forge':['charcoal','flint','iron_nugget','brick','coal'],
 'herbs':['glass_bottle','red_mushroom','dried_kelp','spider_eye','wheat_seeds'],
 'hunt':['feather','arrow','leather','bone','string'],
 'rifle':['copper_ingot','iron_nugget','flint','paper','redstone']}
class Hut:
    def __init__(self,id):
        self.site=s=sites[id]
        self.id=id
        X,Y,Z,r,self.t,self.v,self.title=s
        self.w,self.d=dims[self.t]
        self.R=random.Random(13751+id*197)
        self.pick=self.R.choice
        self.map={}
        self.caches={}
        grid=terrain(getchunk(work/'original/Demo_World',s))[-1]
        self.H={(x,z):int(grid[b+7][a+7])-Y for x,z in rect(-7,7,-7,7)for a,b in [turn(x,z,r)]}
        self.beam,self.wall,self.roof,self.accent,self.glass={
            'forge':('dark_oak',['bricks','granite','mud_bricks','packed_mud','bricks'],'deepslate_tiles','red','orange'),
            'herbs':('spruce',['calcite','white_terracotta','stripped_birch_log','smooth_sandstone','bone_block'],'dark_prismarine','purple','magenta'),
            'hunt':('spruce',['stripped_spruce_log','stripped_oak_log','spruce_planks'],'dark_oak','green','yellow'),
            'rifle':('dark_oak',['stripped_spruce_log','spruce_planks','stripped_dark_oak_log','brown_terracotta'],'polished_deepslate','cyan','light_blue')
        }[self.t]
        self.build()
    def p(self,x,y,z,b):
        assert abs(x)<=7 and abs(z)<=7 and -4<=y<=17,(self.title,x,y,z,b)
        assert (x,y,z)not in self.caches or b=='chest'
        self.map[x,y,z]=state(b)if type(b)==str else b
    def at(self,x,y,z):
        return self.map.get((x,y,z),('ground' if self.H[x,z]>=y else 'air',()))[0]
    def pole(self,x,z,a,b,block):
        for y in line(a,b):self.p(x,y,z,block)
    def fill(self,x1,x2,z1,z2,y,b):
        for x,z in rect(x1,x2,z1,z2):self.p(x,y,z,self.pick(b) if type(b)==list else b)
    def cache(self,x,y,z,face):
        spot=(x,y,z)
        self.p(x,y,z,state('chest',facing=face,type='single'))
        self.p(x,y+1,z,'air')
        pool=products[self.t]
        self.caches[spot]=[(4+self.v,pool[(self.id+len(self.caches))%5],1),(19-self.v,pool[(self.id+2+len(self.caches))%5],2)]
    def ground(self,x,z,h,b):
        base=self.H[x,z]
        for y in line(min(h,base),h-1):self.p(x,y,z,self.pick(stone))
        self.p(x,h,z,b)
        for y in line(h+1,max(base+2,h+1)):self.p(x,y,z,'air')
    def platform(self):
        w,d=self.w,self.d
        for x,z in rect(-w,w,-d,d):
            rim=abs(x)==w or abs(z)==d
            self.ground(x,z,0,self.pick(stone if rim else ['spruce_planks','spruce_planks','stripped_spruce_log','dark_oak_planks']))
            if rim or self.H[x,z]<0:self.p(x,-1,z,self.pick(stone))
        for x,z in rect(-w-1,w+1,-d-1,d+1):
            if abs(x)<=w and abs(z)<=d:continue
            if self.H[x,z]>0:
                self.ground(x,z,0,self.pick(['coarse_dirt','gravel','grass_block']))
                self.p(x,1,z,snow(self.R.randint(1,4)))
        for x,z in rect(-2,2,d+1,7):
            h=0 if z<=d+1 else max(-1,min(0,self.H[x,z]))
            if z==7:h=self.H[x,z]
            if abs(x)==2 and z>d+1 and self.R.random()<.54:continue
            b=self.pick(['gravel','coarse_dirt','cobblestone','andesite','dirt_path'])
            if z==d+1:b=log('spruce','x')if abs(x)==2 else 'spruce_planks'
            self.ground(x,z,h,b)
            if abs(x)>0 and self.R.random()<.45 and b!='dirt_path':self.p(x,h+1,z,snow())
    def walls(self):
        p=self.p;w=self.w;d=self.d;height=3 if self.t=='hunt'else 4
        for x,z in rect(-w,w,-d,d):
            if abs(x)<w and abs(z)<d:continue
            front=abs(z)==d
            post=abs(x)==w and (front or z==0)or front and abs(x)==1
            for y in line(1,height):
                b=self.pick(self.wall)
                if self.t=='hunt':
                    b=log(self.pick(['stripped_spruce','spruce','stripped_spruce']),'x' if front else 'z')
                if y==1:b=self.pick(stone)
                if y==height:b=log(self.beam,'x' if front else 'z')
                if post:b=log(self.beam)if y!=1 else 'polished_andesite'
                p(x,y,z,b)
        # Recessed windows with raised boxes, timber shutters and missing panes.
        for side in (-1,1):
            for x in line(2,w-1):
                for y in line(2,height-1):
                    b=self.glass+'_stained_glass' if y==3 else 'glass'
                    if side==(1 if self.v!=1 else -1)and x==w-1 and y==2:b='air'
                    p(side*x,y,d,b)
                p(side*x,1,d+1,stairs('spruce','north',True))
            p(side*w,2,d+1,trap(self.beam,'south'))
            p(side*(w-1),2,d+1,self.pick([snow(2),leaves(),'potted_dead_bush']))
            for sign in (-1,1):
                for z in range(1,d-1):
                    for y in line(2,height-1):
                        b='glass'if y==2 else self.glass+'_stained_glass'
                        if sign==1 and side==1 and z==1:b='air'
                        p(w*side,y,z*sign,b)
                    p(side*(w+1),1,z*sign,stairs('spruce','west' if side>0 else 'east',True))
                if self.t!='hunt':p(side*(w+1),2,sign*(d-1),trap('spruce','east' if side>0 else 'west'))
            p(side*(w-2),2,-d,'glass')
        p(0,1,d,'air');p(0,2,d,'air');p(0,3,d,log(self.beam,'x'))
        # One hinge left on the jamb. The doorway itself stays permanently open.
        p(-1,2,d+1,trap('spruce','south'))
        for x in (-1,1):
            p(x,3,d+1,stairs('dark_oak','north',True))
        p(0,3,d+1,slab('spruce',True))
        for side in (-1,1):
            if self.t!='hunt':
                p(side*w,3,d+1,stairs(self.beam,'north',True))
                p(side*(w+1),3,d,stairs(self.beam,'west'if side==1 else'east',True))
    def ridge(self,mat,cap,rise,eave,along=False):
        # Exposed rafters under a snowy gable. The two gable ends are solid only behind the eaves.
        w,d=(self.d,self.w)if along else (self.w,self.d)
        axis='x'if along else'z'
        def place(i,y,k,b):self.p(k,y,i,b) if along else self.p(i,y,k,b)
        for i,k in rect(-w-1,w+1,-d-1,d+1):
            step=w+1-abs(i);r=rise[step];y=eave+r
            face=('north' if i>0 else 'south') if along else ('west' if i>0 else 'east')
            edge=abs(k)==d+1
            trim=edge or not step or not i
            timber=cap if trim else mat
            if abs(k)==d:
                for h in range(eave,y):
                    b=self.pick(self.wall)
                    if i==0 or h==eave:b=log(self.beam,'y'if i==0 else('z'if along else'x'))
                    if abs(i)==1 and h==eave+1:b=self.glass+'_stained_glass'
                    place(i,h,k,b)
            last=eave+(rise[step-1]if step else r-1)
            if step and not edge and y>last:
                place(i,y-1,k,log(self.beam,axis) if y>last+1 else stairs(self.beam,face,True))
                if y>last+1:place(i,y-2,k,stairs(self.beam,face,True))
            if edge and y>last and step:place(i,y-1,k,stairs(cap,face,True))
            scar=((self.v==0 and i in (-2,-3)and k in (0,-1))or
                (self.v==1 and i in (2,3)and k in (d-1,d-2))or
                (self.v==2 and i in (-1,-2)and k in (-2,-1,0)))
            if scar:
                place(i,y,k,slab(self.beam)if (k+i)%3==0 else 'air')
                place(i,y-1,k,'air' if k%2 else 'cobweb' if abs(i)==2 else 'air')
                continue
            if i==0:
                place(i,y,k,log(self.beam,axis))
                place(i,y+1,k,snow(self.R.randint(2,5)))
            elif edge or (self.R.random()<.25 and y!=last):
                place(i,y,k,stairs(timber,face))
            else:
                block=timber if timber in ('dark_prismarine','deepslate_tiles','deepslate_bricks','polished_deepslate') else ('deepslate_bricks' if timber=='deepslate_brick'else timber+'_planks')
                place(i,y,k,block)
                place(i,y+1,k,snow(self.R.randint(2,6)if not trim else self.R.randint(1,3)))
    def flue(self,x,z,h,metal=False):
        p=self.p
        for y in line(3,h):
            b=self.pick(stone) if not metal else self.pick(['polished_tuff','polished_basalt','deepslate_bricks'])
            if y==h-2:b='waxed_exposed_copper'if metal else 'bricks'
            p(x,y,z,b)
        p(x,h+1,z,'cobblestone_wall' if not metal else 'lightning_rod')
        p(x,h+2,z,slab('stone_brick') if not metal else 'air')
        if not metal:
            for i,k in [(1,0),(-1,0),(0,1),(0,-1)]:p(x+i,h,z+k,slab('stone_brick',True))
    def inside(self):
        w,d=self.w,self.d;p=self.p
        for z in line(-d+1,d-1):
            for x in (-1,0):
                if self.R.random()<.7:p(x,1,z,self.pick([self.accent+'_carpet',self.accent+'_carpet','gray_carpet']))
        for i in range(1,4):p(w-i,1,d-1,snow(4-i))
        p(1,1,d-2,snow(2))
        p(-w+1,3,-d+1,'cobweb')
        p(w-1,3,d-1,'cobweb')
        # A braced truss, a lamp and a little bench beside the door.
        for x in range(-w+1,w):p(x,4,0,log(self.beam,'x'))
        p(0,3,0,hang)
        p(-w+1,1,d-1,stairs('spruce','south'))
        p(-w+2,1,d-1,'crafting_table')
        p(-w+2,2,d-1,candle('white',2,False))
        p(w-1,1,d-1,'spruce_planks')
        p(w-1,2,d-1,'potted_dead_bush')
        p(-w+1,2,0,'bookshelf')
        p(-w+1,1,0,'spruce_planks')
        # A partly buried stash shifts between the rear wall, the bench and the window.
        if self.v==0:self.cache(-w+1,1,1,'east')
        if self.v==1:self.cache(w-1,1,1,'west')
        if self.v==2:self.cache(-w+1,1,-1,'east')
    def forge(self):
        p=self.p
        self.ridge('deepslate_tiles','deepslate_brick',[0,0,1,1,2,3],4,True)
        # Large external smelter, stone cheeks, clinker and soot. No spreading fire.
        side=-1 if self.v==1 else 1
        a=side*3
        for x in line(a-1,a+1):
            self.pole(x,4,0,4,'bricks'if x!=a else 'polished_blackstone')
            self.ground(x,5,0,self.pick(dark))
            p(x,1,5,'cracked_deepslate_bricks')
            p(x,2,5,iron if x==a else 'polished_blackstone_bricks')
            p(x,3,5,stairs('deepslate_brick','north',True))
            if x!=a:
                self.pole(x,4,5,6,'bricks')
                p(x,7,4,stairs('stone_brick','east' if x<a else 'west'))
        p(a,2,4,'shroomlight');p(a,1,4,'magma_block')
        self.flue(a,4,9)
        p(a,7,4,'bricks');p(a,9,4,'cracked_stone_bricks')
        p(a,1,3,state('blast_furnace',facing='north'))
        p(a,2,3,state('furnace',facing='north'))
        for x in (-1,0,1):
            p(a+x,3,3,stairs('polished_blackstone_brick','south',True))
        # Two-bay blacksmith's apron under a patched copper hood.
        for x in line(-5,5):
            if x*side>1:continue
            for z in [5,6]:
                if x*side==-5 and self.v==2:continue
                p(x,4,z,stairs('waxed_exposed_cut_copper','north') if z==6 else 'waxed_weathered_cut_copper')
                if z==5 and x%3!=0:p(x,5,z,snow(2))
        for x in (side,-4*side):
            self.ground(x,6,0,'tuff_bricks')
            p(x,1,6,'stone_brick_wall')
            self.pole(x,6,2,3,log('dark_oak'))
        p(-3*side,3,6,hang)
        p(-2*side,3,5,'chain')
        for x in (-2*side,-3*side):
            self.ground(x,6,0,'polished_tuff')
        p(-2*side,1,6,state('chipped_anvil',facing='east'))
        p(-3*side,1,6,state('water_cauldron',level=2))
        p(-2*side,1,5,'smithing_table')
        p(-2*side,2,5,'heavy_weighted_pressure_plate')
        for x in line(-4,4):
            p(x,1,-3,self.pick(['bricks','polished_andesite','smithing_table']))
        p(0,2,-3,state('furnace',facing='south'))
        p(1,2,-3,'lantern')
        p(2,2,-3,state('grindstone',face='floor',facing='west'))
        p(-2,2,-3,'flower_pot')
        self.cache(4 if self.v!=1 else -4,1,-3,'south')
        p(-2,1,-1,log('stripped_spruce'))
        p(-2,2,-1,state('damaged_anvil',facing='east'))
        p(2,1,-1,'cauldron')
        p(-4,3,-2,'chain');p(-4,4,-2,log('dark_oak','z'))
        for x in (-5,5):
            p(x,4,0,'waxed_exposed_copper')
            p(x,5,0,'orange_stained_glass')
            p(x,6,0,'chiseled_tuff_bricks')
        if self.v==0:
            self.ground(-6,4,0,'cobblestone')
            p(-6,1,4,'coal_block');p(-6,2,4,snow(2))
        if self.v==1:
            for z in range(-2,1):
                self.ground(6,z,0,'andesite')
                p(6,1,z,'cut_copper' if z else 'grindstone')
                if z:p(6,2,z,snow(3))
        if self.v==2:
            p(-4,1,-2,'stonecutter');p(-4,2,-3,'potted_fern')
            self.pole(-2,1,3,5,'chain')
    def herbs(self):
        p=self.p
        self.ridge('dark_prismarine','spruce',[0,1,2,2,3,3],4)
        # Skylight and green oxidised finials above a half-timber apothecary.
        a=(-1 if self.v==1 else 1)*2
        for x,z in rect(a-1,a+1,-3,-1):
            h=4+[0,1,2,2,3,3][5-abs(x)]
            p(x,h,z,'cyan_stained_glass' if x==a or z==-2 else 'waxed_oxidized_cut_copper')
            p(x,h+1,z,'air')
        for x,z in rect(-1,1,-1,1):
            p(x,7,z,'waxed_weathered_cut_copper')
            p(x,8,z,'light_blue_stained_glass' if abs(x)+abs(z)==1 else log('dark_oak'))
            if x or z:p(x,9,z,slab('dark_prismarine'))
        p(0,8,0,'sea_lantern')
        p(0,9,0,'waxed_oxidized_cut_copper')
        p(0,10,0,'lightning_rod')
        p(0,5,4,'sea_lantern');p(0,5,5,'amethyst_block')
        p(0,6,5,state('large_amethyst_bud',facing='up'))
        for x in [-3,-2,2,3]:
            p(x,2,4,self.pick(['purple_stained_glass','pink_stained_glass','magenta_stained_glass']))
            p(x,3,4,'glass')
            p(x,2,5,self.pick(['potted_azure_bluet','potted_dead_bush','flowering_azalea_leaves','potted_cornflower']))
            if self.at(x,2,5)=='flowering_azalea_leaves':p(x,2,5,leaves('flowering_azalea'))
        p(3,3,4,'air')
        p(0,4,5,log('dark_oak','x'))
        p(0,3,5,hang)
        for x in (-1,1):
            p(x,4,5,log('dark_oak','x'))
            p(x,4,6,slab('dark_prismarine'))
            p(x,3,6,'dark_oak_fence')
            self.ground(x,6,0,'mossy_stone_bricks')
            p(x,2,6,'dark_oak_fence')
            p(x,1,6,'mossy_cobblestone_wall')
        p(0,4,6,slab('dark_prismarine'))
        p(0,4,7,slab('dark_prismarine'))
        p(-1,2,5,'air')
        p(0,3,5,hang)
        # Open shelves, star charts, two potting benches, herbs drying at different heights.
        self.fill(-3,3,-3,-3,1,['bookshelf','dark_oak_planks'])
        for x in (-3,-2,2,3):p(x,3,-3,'bookshelf')
        for x,b in enumerate(['potted_brown_mushroom','brewing_stand','potted_crimson_fungus','soul_lantern','amethyst_cluster','brewing_stand','potted_fern']):p(x-3,2,-3,b)
        p(0,3,-3,'cobweb'if self.v==0 else 'tinted_glass')
        p(1,1,-1,state('water_cauldron',level=self.v+1))
        p(2,1,-1,'cartography_table');p(2,2,-1,candle('purple',3))
        for x in (-2,2):
            p(x,3,0,'hanging_roots')
            p(x,4,-2,log('spruce','z'))
        p(2,3,-2,'spore_blossom')
        p(-2,1,-2,'moss_block');p(-2,2,-2,'flowering_azalea')
        if self.v==0:
            self.cache(3,1,-2,'west')
            p(-3,1,3,'moss_block');p(-3,2,3,'potted_red_mushroom')
        if self.v==1:
            self.flue(-3,-2,8)
            p(-3,1,-2,'bricks');p(-3,2,-2,state('smoker',facing='east'))
            p(-2,1,-1,'blue_ice');p(-2,2,-1,'air')
        if self.v==2:
            self.cache(3,1,2,'west')
            p(3,3,2,leaves('azalea'))
        for z in range(-2,3):
            x=-5 if self.v!=1 else 5
            self.ground(x,z,0,'mossy_cobblestone')
            p(x,1,z,'rooted_dirt')
            p(x,2,z,self.pick(['dead_bush','fern',leaves('azalea'),snow(3),'flowering_azalea']))
            p(x+(-1 if x<0 else 1),1,z,trap('spruce','west' if x<0 else 'east'))
    def hunt(self):
        p=self.p
        self.ridge('dark_oak','spruce',[0,1,2,3,4,5],3)
        # Antlers hand-cut from bone, V-shaped eaves and a drying rack.
        for x in (-1,1):
            p(x,5,4,state('bone_block',axis='x'))
            p(x*2,5,4,state('bone_block',axis='x'))
            p(x*2,6,4,'birch_fence')
            p(x,6,4,'birch_fence')
            p(x,7,4,stairs('spruce','west'if x>0 else'east'))
            p(x,8,4,stairs('spruce','east' if x>0 else 'west'))
            p(x*4,4,4,log('spruce','z'))
        p(0,5,4,'chiseled_sandstone');p(0,4,4,'oak_fence');p(0,3,4,hang)
        p(0,6,3,'glowstone');p(0,6,4,'orange_stained_glass')
        p(0,7,4,log('spruce','z'))
        for x in (-4,4):
            for z in (-4,4):
                p(x,2,z,log('spruce','z'))
                p(x,3,z,log('dark_oak','z'))
        self.flue(-2 if self.v!=2 else 2,-2,8)
        f=-2 if self.v!=2 else 2
        self.pole(f,-2,1,2,'cobblestone')
        p(f,1,-2,state('smoker',facing='south'))
        p(0,1,-2,'fletching_table');p(0,2,-2,'lantern')
        p(1,1,-2,'loom');p(1,2,-2,'flower_pot')
        p(-1,1,-2,log('stripped_spruce'))
        p(-1,2,-2,candle('brown',3,False))
        p(0,3,-3,'target')
        # Low sleeping loft above the back wall.
        self.fill(-2,2,-2,-1,4,slab('spruce',True))
        p(f,4,-2,'andesite')
        p(-1,5,-2,'white_carpet');p(0,5,-2,'white_carpet')
        for x,z in [(-1,-1),(0,-1),(1,-1),(0,0),(1,0)]:p(x,1,z,'white_carpet')
        p(3,1,-2,'hay_block');p(3,2,-2,'brown_carpet')
        if self.v!=1:self.cache(3,1,-1,'west')
        for z in [-2,-1,0,1,2]:
            self.ground(-5,z,0,'cobblestone')
            p(-5,1,z,log('spruce','z'))
            if z<1:p(-5,2,z,log('spruce','z'))
            p(-5,3 if z<1 else 2,z,snow(self.R.randint(1,4)))
        u=4 if self.v!=2 else -4
        self.ground(u,6,0,'coarse_dirt')
        p(u,1,6,'dark_oak_fence')
        p(u,2,6,'target' if self.v!=1 else log('spruce'))
        p(u,3,6,snow(2))
        for x in (-3,3):
            p(x,3,4,stairs('spruce','north',True))
        if self.v==0:
            for x in (2,3):
                self.ground(x,5,0,'gravel')
                p(x,1,5,stairs('spruce','north'))
        elif self.v==1:
            self.ground(-3,5,0,'cobblestone')
            p(-3,1,5,'cauldron')
            p(2,1,-1,'snow_block');p(2,2,-1,snow(2))
        else:
            p(0,5,0,'chain')
            p(0,6,0,'chain');p(0,7,0,log('spruce','z'))
    def rifle(self):
        p=self.p
        # Low factory roofs carry a stepped glass clerestory and a copper loading hoist.
        self.ridge('polished_deepslate','dark_oak',[0,0,1,1,2,2],4,True)
        for x,z in rect(-3,3,-2,1):
            b='waxed_exposed_cut_copper' if abs(x)==3 else 'light_gray_stained_glass'
            self.pole(x,z,5,6,'air')
            p(x,7,z,b if z in (1,-2) or abs(x)==3 else 'air')
            p(x,8,z,'waxed_exposed_cut_copper'if z>=0 else 'waxed_weathered_cut_copper')
            p(x,9,z,snow(2 if z>=0 else 4))
        for x in range(-3,4):
            p(x,6,1,log('dark_oak','x'));p(x,6,-2,log('dark_oak','x'))
        p(0,7,0,'lantern');p(0,6,0,log('spruce','z'))
        for x in line(-5,5):
            p(x,4,4,self.pick(['waxed_exposed_copper','waxed_weathered_copper','waxed_exposed_copper']))
            p(x,4,5,stairs('waxed_exposed_cut_copper','north'))
        for x in (-3,3):
            p(x,2,4,iron);p(x,3,4,iron)
            p(x,1,5,log('dark_oak','x'))
        p(-2,3,4,'air')
        # Shutter jammed halfway, pulley and the circular brass barrel end.
        for x in line(-4,-2):
            p(x,3,5,trap('iron','south'))
        for x in (-1,1):
            self.ground(x,5,0,'polished_tuff')
            self.pole(x,5,1,4,log('stripped_dark_oak'))
            p(x,4,6,stairs('dark_oak','north',True))
            p(x,5,5,stairs('dark_oak','west' if x>0 else 'east'))
        p(0,5,4,'polished_basalt');p(0,5,5,'chiseled_copper')
        p(0,5,6,log('dark_oak','z'));p(0,5,7,'chiseled_copper')
        p(0,4,7,'chain');p(0,3,7,hang)
        p(0,6,5,snow(3));p(0,6,6,snow(2))
        u=4 if self.v!=1 else -4
        self.flue(u,-2,9,True)
        self.pole(u,-2,1,2,'bricks')
        p(u,1,-2,state('blast_furnace',facing='west' if u>0 else 'east'))
        p(u,7,-2,'waxed_exposed_copper')
        if self.v==0:
            self.flue(u,-1,7,True)
            self.pole(u,-1,1,2,'tuff_bricks')
        for x in line(-4,4):
            p(x,1,-3,'smithing_table' if x%3==0 else 'dark_oak_planks')
            p(x,3,-3,trap('spruce','north',False,True))
        p(-3,2,-3,'stonecutter');p(-1,2,-3,'lantern')
        p(0,2,-3,state('grindstone',face='floor',facing='west'))
        p(2,2,-3,'light_weighted_pressure_plate')
        p(3,2,-3,'flower_pot')
        for x in (-2,-1,0,1,2):
            p(x,4,-3,self.pick(['bookshelf',log('spruce','x')]))
        p(-2,1,-1,'cartography_table');p(-2,2,-1,'heavy_weighted_pressure_plate')
        p(2,1,0,log('stripped_dark_oak'));p(2,2,0,state('anvil',facing='east'))
        p(-4,3,1,'cobweb')
        self.cache(-u,1,-2,'east' if u>0 else 'west')
        for x in [3,4]:
            self.ground(x,6,0,'gravel')
            p(x,1,6,'waxed_exposed_cut_copper' if self.v!=2 else log('stripped_spruce','z'))
        p(3,2,6,snow(2));p(4,2,6,'target' if self.v==0 else 'lantern')
        if self.v==1:
            p(-4,3,5,'air');p(-3,3,5,'cobweb')
            p(-2,1,5,'snow_block')
        if self.v==2:
            for x in range(1,4):
                p(x,7,1,'air')
                p(x,8,1,slab('waxed_exposed_cut_copper'))
                p(x,9,1,'air')
    def spruce(self,x,z,size):
        # Wind-bent snow-dusted boughs, deliberately using persistent leaves.
        p=self.p;h=self.H[x,z]
        self.ground(x,z,h,'podzol')
        self.pole(x,z,h+1,h+size-1,log())
        for dy in line(2,size):
            rad=2 if dy in (2,4) and size>=7 else 1
            if dy==size:rad=0
            for u,v in rect(-rad,rad,-rad,rad):
                if abs(u)+abs(v)>rad+(dy==2) or (not u and not v and dy<size):continue
                xx=x+u;zz=z+v;y=h+dy
                if max(abs(xx),abs(zz))>7 or (abs(xx)<=self.w and abs(zz)<=self.d+1):continue
                if self.at(xx,y,zz) not in ('air','snow') or (u or v)and dy%2 and self.R.random()<.6:continue
                p(xx,y,zz,leaves())
        for xx,zz in rect(max(x-2,-7),min(x+2,7),max(z-2,-7),min(z+2,7)):
            for y in range(h+size,h+1,-1):
                if self.at(xx,y,zz)=='spruce_leaves':
                    if self.at(xx,y+1,zz)=='air':p(xx,y+1,zz,snow(2))
                    break
    def outside(self):
        w,d=self.w,self.d;p=self.p
        # A broken fence, roadside hitching post, fallen masonry and a single guide lamp.
        side=1 if (self.v==1 or self.t=='forge'and self.v==0) else -1
        z=6 if self.t!='hunt'else 5
        for i in range(3):
            x=side*(4+i);kind='spruce_fence'
            if self.at(x,1,z) not in ('air','snow','ground') or self.at(x,2,z)not in ('air','snow','ground'):continue
            self.ground(x,z,0,self.pick(stone))
            if i==2:
                p(x,1,z,'cobblestone_wall')
                if self.v!=2:
                    p(x,2,z,kind);p(x,3,z,'lantern')
                else:p(x,2,z,slab('stone_brick'))
            elif i==0:
                p(x,1,z,state(kind,east=True) if side==1 else state(kind,west=True))
            else:p(x,1,z,state(kind,east=True,west=True))
        for x,z in rect(-7,7,-7,7):
            if (abs(x)<=w+1 and abs(z)<=d+1)or abs(x)<3 and z>0:continue
            if self.R.random()>.43:continue
            h=self.H[x,z]
            if any(self.at(x,k,z)not in ('air','snow','ground')for k in range(h,h+4)):continue
            self.ground(x,z,h,self.pick(['grass_block','grass_block','coarse_dirt']))
            b=self.pick([snow(3),snow(4),snow(5),snow(2),'dead_bush',slab('mossy_cobblestone'),leaves()])
            p(x,h+1,z,b)
            if b==leaves():p(x,h+2,z,snow())
        self.spruce(side*6,-6,7+self.id%3)
        self.spruce(-side*6,-5,5+(self.id+1)%3)
        if self.v==2 or self.t=='hunt':self.spruce(-side*6,2,5)
    def build(self):
        self.platform();self.walls();self.inside()
        getattr(self,self.t)()
        self.outside()
        from wear import age
        age(self)
        for x,y,z in self.caches:
            assert self.at(x,y,z)=='chest' and self.at(x,y+1,z)=='air'
        assert len(self.caches)in (1,2)
        assert all(self.at(0,y,k)=='air'for y in (1,2)for k in (self.d,self.d+1))
        assert not any(b[0]=='chest' and q not in self.caches for q,b in self.map.items())
if __name__=='__main__':
    for i in range(12):
        h=Hut(i)
        print(h.title,len(h.map),len(h.caches))
