"""New front street of the private one-shot Yard. The fixture never runs
in the distributed mod. One physical wiring layout per fresh save."""
import json
import workshop
import night_range
import ranges
from ranges import N, B, I


def plan(h):
    import ice_gallery
    ice_gallery.plan(h)
    # Keep anchor geometry, original contacts and the two old doors.
    for at,series in {(-3,61,17):B, (-1,61,17):I, (-6,61,14):B, (-4,62,14):I,
                      (0,63,19):B, (5,61,12):B}.items():
        name,face=h.shell[at]
        assert name.endswith("_standard"),(at,name)
        h.shell[at]=(name.removesuffix("standard")+series,face)


def wall_wire(h,x,y,z,s=N,skin="polished_tuff"):
    ranges.cable(h.X+x,y,z,s)
    h.liner(skin)


def station(h,x,y,z,kind,side='north',s=N,line=0,mode=0,**data):
    night_range.station(x+h.X,y,z,kind,s,side,line=line,mode=mode,**data)
    if kind=="duct":
        h.cmd[-1]=h.cmd[-1].replace(",facing="+side+"]","]")
    if kind in ("grille","damper"):
        opened=(kind=="damper") != bool(mode)
        h.cmd[-1]=h.cmd[-1].replace("]{owner:",",open="+str(opened).lower()+"]{owner:")


def door(h,x,z,side="south",hinge="left",wood="spruce",y=61):
    for i,half in enumerate(("lower","upper")):
        h.put(x,y+i,z,wood+"_door[facing="+side+",half="+half+",hinge="+hinge+"]")


def bench_box(h,x,y,z,goods,side='north',style=N):
    """Ordinary items of a single finish. Never copy serials, permits or charge."""
    rows=[]
    for i,good in enumerate(goods):
        name,total=good if type(good)==tuple else (good,1)
        if name[0]=="@":
            name="frostbases:"+name[1:]
            comp=',components:{"minecraft:block_state":{series:"'+style+'"},"minecraft:custom_model_data":'+str((N,B,I).index(style)+1)+'}'
            if name in ('frostbases:cell','frostbases:battery'):
                comp=comp[:-1]+',"minecraft:custom_data":{remaining_fe:'+str(40000 if name.endswith('cell') else 80000)+'}}'
        else:
            comp=''
            if ':' not in name:name="minecraft:"+name
        # The true item stack size limits non-stackables.
        rows.append('{Slot:'+str(i)+'b,id:"'+name+'",count:'+str(total)+comp+'}')
    assert len(rows)<=27
    h.put(x,y,z,'barrel[facing='+side+']{Items:['+','.join(rows)+']}')


def notice(h,x,y,z,head,lines=(),side="north",tone="white"):
    # The vanilla signs keep one line for the player's action.
    text=[head,*lines]
    assert len(text)<=4 and all(len(q)<=17 for q in text),text
    h.sign(x,y,z,text,side,tone)


def yard(h,variant=False):
    import ice_gallery
    ice_gallery.install(h)
    street(h)
    forge(h,variant)
    kiosk(h)
    hill(h)
    # Independent production showcases are placed at the end of the lane.
    labs(h)
    winter(h)
    stall(h)
    training(h)
    fronts(h)
    crossing(h)
    import trap_aisle
    trap_aisle.add(h)
    assert all(v.split()[0] in ('setblock','fill','summon') for v in h.cmd)
    assert len(h.cmd)<8000,len(h.cmd)


def enamel(h,x,y,z,words,colour,scale,serial):
    """Fixed lettering against a physical lintel. No hitbox or repeating commands."""
    copy=json.dumps(dict(text=words,color=colour,bold=True),ensure_ascii=False,separators=(',',':'))
    h.cmd.append(f"summon minecraft:text_display {h.X+x} {y} {z-.03125} "+
        "{UUID:[I;874205,397611,-250187,"+str(19100+serial)+"],"+
        "Rotation:[180f,0f],billboard:fixed,alignment:center,background:0,line_width:200,"+
        "brightness:{sky:14,block:14},width:5.0f,height:1.75f,"+
        "transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],"+
        "right_rotation:[0f,0f,0f,1f],scale:["+str(scale)+"f,2.4f,1f]},"+
        "text:'"+copy+"'}")


def fronts(h):
    """Recognisable streetside landmarks on the same functioning buildings."""
    f,p=h.fill,h.put
    # Copper works. Protect the door swing, front strikers, seal and crates.
    # A continuous cross-beam stands proud of the weathered copper infill.
    f(-7,64,1,-4,64,1,"polished_blackstone")
    f(-7,65,1,-4,65,1,"waxed_cut_copper_stairs[facing=south]")
    for x in (-7,-4):
        p(x,65,1,"waxed_chiseled_copper")
        p(x,66,1,"snow[layers=2]")
    enamel(h,-5,64.155,1,"ЦЕХ  13","#ffdb83",2.75,0)
    # A little step and side mullions put the door plane behind the stonework.
    p(-6,60,1,"polished_blackstone")
    p(-6,60,0,"stripped_spruce_log[axis=x]")
    p(-7,61,1,"polished_blackstone_bricks")
    p(-7,62,1,"chiseled_tuff_bricks")
    p(-7,63,1,"waxed_chiseled_copper")
    p(-5,63,1,"waxed_chiseled_copper")
    for x in (-12,-8,-3):
        p(x,65,1,'chiseled_tuff_bricks')
    for x in (-11,-9):
        p(x,64,1,'waxed_oxidized_cut_copper_stairs[facing=south,half=top]')
    # The trade post reads from the road, not just beneath the awning.
    f(3,64,0,7,64,0,'stripped_spruce_log[axis=x]')
    f(4,64,0,6,64,0,'stripped_dark_oak_log[axis=x]')
    f(3,65,0,7,65,0,'snow[layers=1]')
    # The two fixed samples on the lintel are labels, out of the way
    # of the three working surfaces. Counter inventory remains physical.
    for x,icon in ((3,"paper"),(7,"snowball")):
        ax=h.X+x
        h.cmd.append(f'summon minecraft:glow_item_frame {ax+.5} 64.5 -0.03125 '+
            '{Pos:['+str(ax+.5)+'d,64.5d,-0.03125d],TileX:'+str(ax)+',TileY:64,TileZ:-1,Fixed:1b,'+
            'Facing:2b,Item:{id:"minecraft:'+icon+'",count:1}}')
        p(x,63,0,'dark_oak_fence')
    enamel(h,5.5,64.165,0,"ЛАВКА","#ffe8b1",2.64,1)
    for x in (4,5,6):
        p(x,65,1,"red_wool" if x!=5 else "white_wool")
        p(x,66,1,"snow[layers=2]")
    p(5,66,1,"yellow_stained_glass")
    p(5,66,2,"ochre_froglight")
    # Snow ridge above the approach. Keep the delivery buttons accessible.
    p(6,63,1,'lantern[hanging=true]')
    p(4,63,1,'lantern[hanging=true]')
    # Intermittent chimney ledges with a cold iron cap against the sky.
    for x in (-11,-9):
        p(x,67,6,'polished_deepslate')
        p(x,68,6,'bricks')
    p(-11,69,6,'polished_blackstone_bricks')
    p(-9,69,6,'waxed_exposed_cut_copper')


def crossing(h):
    # A level waiting place beside the workshops and a hand rail to keep
    # the edge readable in drifting snow. Avoid any new support at a door.
    p,f=h.put,h.fill
    f(-20,60,-4,-10,60,-3,'spruce_planks')
    f(-20,61,-4,-18,61,-4,'spruce_stairs[facing=south]')
    f(-20,61,-3,-18,61,-3,'spruce_planks')
    f(-20,62,-3,-18,62,-3,'spruce_stairs[facing=south]')
    f(-20,61,-2,-18,62,-1,'stripped_spruce_log')
    f(-20,63,-2,-18,63,-1,'spruce_slab[type=bottom]')
    f(-20,63,0,-18,63,0,'spruce_fence')
    f(-20,61,0,-18,62,0,'stripped_spruce_log')
    for x in (-21,-17):
        f(x,61,-2,x,63,-2,'stripped_spruce_log')
        p(x,64,-2,'lantern')
    for z in range(-13,-3):
        p(-13,60,z,'stripped_spruce_log[axis=z]')
        if z != -8:p(-13,61,z,"snow[layers="+str(1+z%2)+"]")
    for z in (-12,-6):
        p(-10,60,z,'ochre_froglight')
        p(-10,61,z,'spruce_trapdoor[half=bottom]')
    notice(h,-17,62,-3,"К цехам ↓",["Грю слева","Купол справа"],"north","yellow")


def street(h):
    f,p=h.fill,h.put
    # Keep the original route across the yellow beam. From the start, the
    # east kiosk is on the left and the copper press on the right.
    f(-12,61,-4,7,72,8,'air')
    f(-12,60,-4,6,60,8,'snow_block')
    f(-1,60,-7,0,60,8,'polished_tuff')
    for x in (-5,3):
        for z in (-5,7):
            if x==-5 and z==7:continue
            f(x,61,z,x,62,z,'stripped_spruce_log')
            p(x,63,z,'lantern')
    for x in range(-10,6):
        f(x,60,-2,x,60,-1,'coarse_dirt')
        if not x%3:f(x,60,-2,x,60,-1,'spruce_log[axis=z]')
    for z in range(-4,9):
        for x in (-2,1):p(x,60,z,'gravel')
        if z%2==0:f(-1,60,z,0,60,z,'tuff_bricks')
    f(-7,60,-3,-5,60,2,'stripped_dark_oak_log[axis=x]')
    f(3,60,-1,6,60,2,'spruce_planks')
    # The token and a shield are enough for the first route. More equipment
    # is stored on the dry side of the door, in reach without taking fire.
    f(-5,61,1,-5,62,1,'waxed_weathered_cut_copper')
    notice(h,-5,62,0,"Войди и выйди.",["Закрой дверь.","Теперь чужим","8 · Жетон · ПКМ"],tone="yellow")
    bench_box(h,-5,61,1,['shield','shield','frostbases:mechanical_seal',
               'frostbases:spanner','frostbases:tuner',('frostbases:round',10),('bread',5)])
    f(-3,61,1,-3,63,1,'polished_blackstone_bricks')
    p(-3,64,1,'lantern')
    notice(h,-3,62,0,"БОЕВОЙ ЦЕХ",["За порогом","работает пост","Щит справа →"],tone="orange")
    # Snowpack is broken around the two heavily-used stops.
    for x,z,d in ((-9,-3,2),(-8,0,1),(-7,1,1),(-3,-3,2),(-2,1,1),(-2,6,2),
                  (2,-3,3),(4,-4,2),(2,0,1),(3,2,2),(7,-4,2),(2,4,1),(2,7,3)):
        p(x,61,z,"snow[layers="+str(d)+"]")
    # Move the observation lamps clear of the street.
    p(1,60,1,'polished_tuff')


def forge(h,alt):
    f,p=h.fill,h.put
    # Floor at 60. A warm, glazed press room is visible from outside.
    # Opposite glazing and a deep corner let a raider break sight.
    f(-12,57,2,-3,60,9,'polished_deepslate')
    f(-12,61,2,-3,72,8,'air')
    f(-12,61,9,-8,72,9,'air')
    f(-11,60,3,-4,60,8,'smooth_stone')
    for x in (-12,-8,-3):
        f(x,61,2,x,65,9,'polished_tuff')
        for z in (2,9):
            f(x,61,z,x,65,z,'polished_blackstone_bricks')
            p(x,65,z,'chiseled_copper')
    for z in (2,9):
        f(-11,61,z,-9,64,z,'waxed_weathered_cut_copper')
        # Leave the signed columns and lintel of the bunker at z=9 intact.
        for start,end in (((-7,-4),) if z==2 else ((-7,-7),(-5,-4))):
            f(start,61,z,end,64,z,'waxed_cut_copper')
        f(-11,62,z,-9,64,z,'light_gray_stained_glass')
        for start,end in (((-11,-4),) if z==2 else ((-11,-7),(-5,-4))):
            f(start,64,z,end,65,z,'waxed_exposed_cut_copper')
        for start,end in (((-12,-3),) if z==2 else ((-12,-7),(-5,-3))):
            f(start,65,z,end,65,z,'polished_blackstone_bricks')
    for z in (4,5,7):
        f(-12,62,z,-12,63,z,'light_gray_stained_glass')
        f(-3,62,z,-3,63,z,'orange_stained_glass')
    for x in (-11,-10,-9,-7,-5,-4):
        p(x,65,2,'waxed_weathered_cut_copper')
    f(-12,66,2,-3,66,8,'deepslate_tiles')
    f(-12,66,9,-8,66,9,'deepslate_tiles')
    p(-7,66,9,'deepslate_tiles')
    f(-11,66,3,-4,66,8,'waxed_cut_copper')
    for z in (4,5,7):
        f(-10,66,z,-9,66,z,'glass')
        f(-6,66,z,-4,66,z,'yellow_stained_glass')
    for z in range(2,10):
        for x in (-12,-8,-3):
            p(x,67,z,'deepslate_tile_slab')
    f(-12,65,1,-3,65,1,'waxed_oxidized_cut_copper_stairs[facing=south]')
    for x in (-12,-8,-3):
        p(x,65,1,'deepslate_tiles')
        p(x,64,1,'lantern[hanging=true]')
    f(-11,61,1,-9,61,1,'waxed_oxidized_cut_copper_stairs[facing=south]')
    f(-7,64,1,-4,64,1,'waxed_cut_copper_slab[type=top]')
    for x in (-7,-5):
        f(x,61,2,x,63,2,'waxed_weathered_copper')
    for x,z in ((-4,4),(-4,8),(-11,4),(-11,8)):
        p(x,65,z,'ochre_froglight')
    # Chimney flues, vents and ladder on the service side.
    for x,z in ((-11,6),(-9,6)):
        f(x,66,z,x,69,z,'mud_bricks')
        p(x,69,z,'waxed_cut_copper')
    p(-11,70,6,'campfire[lit=true]')
    p(-9,70,6,'lightning_rod[facing=up]')
    f(-2,61,8,-2,66,8,'ladder[facing=east]')
    f(-8,61,4,-8,62,4,'air')
    f(-8,62,5,-8,63,5,'gray_stained_glass')
    p(-8,61,5,'polished_blackstone_bricks')
    f(-8,61,7,-8,62,7,'air')
    # Terminal and bell share just a passive lintel. No FE on the trip line.
    f(-6,61,2,-6,62,2,'air')
    door(h,-6,2,"south","right")
    for x in range(-6,-3):
        wall_wire(h,x,63,2,N,"waxed_cut_copper")
    station(h,-6,63,3,"trip","south",N,0,zone='"Калитка"')
    station(h,-4,63,1,"bell","north",N,0,zone='"Калитка"')
    p(-6,62,1,'frostbases:mechanical_seal[facing=south,broken=false]{installer:[I;'+workshop.identity+'],entrance:"minecraft:spruce_door"}')
    # A separate, accessible false cam. Follow the wire from the front.
    wall_wire(h,-4,62,2,I,"polished_tuff")
    station(h,-4,62,3,"bell","south",I,0,zone='"Раздевалка"',striker='1b')
    # First cover, route to the manual door, service gap and a magazine box.
    f(-5,61,4,-5,62,4,'waxed_cut_copper')
    p(-5,63,4,'lantern')
    f(-7,61,5,-7,62,5,'tuff_bricks')
    p(-7,63,5,'chiseled_tuff_bricks')
    f(-3,61,6,-3,62,6,'air')
    door(h,-3,6,'west','left','dark_oak')
    f(-10,61,9,-10,62,9,'air')
    door(h,-10,9,'north','right','dark_oak')
    # A real load, a guarded clutch and a front reading strip.
    f(-9,61,4,-9,62,4,"air")
    door(h,-9,4,"south","left","oak")
    p(-9,63,4,"waxed_weathered_cut_copper")
    station(h,-9,63,5,"trip","south",N,4,3,zone='"Кожух"')
    p(-10,61,6,"create:depot")
    p(-10,63,6,"create:mechanical_press[facing=east]")
    p(-9,63,6,"create:clutch[axis=x]")
    p(-8,63,6,"create_new_age:basic_motor[facing=west]")
    h.kit(-7,63,6,"inlet",I,"east",extra="export:1b,tap:3,enabled:1b")
    for y in range(59,63):wall_wire(h,-7,y,6,I,"polished_tuff")
    for x in range(-11,-7):ranges.cable(x+h.X,59,6,I)
    wall_wire(h,-11,60,6,I,"smooth_stone")
    bench_box(h,-10,61,3,[('copper_ingot',18),('iron_ingot',9),('gold_ingot',4),'frostbases:tester','create:wrench'],'south')
    notice(h,-9,63,3,"Кожух",["Открой дверь","Пресс встанет"],tone='yellow')
    p(-10,62,6,'air')
    # Keep a standing lane beside the depot, directly under the clutch.
    p(-9,61,7,'air')
    p(-9,62,7,'air')
    p(-8,61,5,'crafting_table')
    bench_box(h,-11,61,8,['frostbases:air_filter','frostbases:respirator',('frostbases:mist_dose',6),('frostbases:resin_dose',4),'frostbases:tuner','frostbases:repair_kit'],'north')
    p(-12,62,8,"waxed_cut_copper")
    notice(h,-11,62,8,"Реверс",["Рычаг сверху","Смотри на","ленты"],"east")
    # Visible working air network and a low, physical maintenance crawl.
    air_room(h,alt)
    gunline(h,alt)

def air_room(h,alt):
    f,p=h.fill,h.put
    # The fan and a gearshift really face the blower. All tubes are
    # finished here before the place receives its first network tick.
    p(-13,61,8,'barrel[facing=west]') # original free build supplies
    h.kit(-13,62,5,'cell',B,'west',40000)
    p(-13,62,8,'waxed_cut_copper')
    wall_wire(h,-13,63,8,B,'waxed_cut_copper')
    h.kit(-13,64,8,'inlet',B,'west',extra='export:1b,tap:3,enabled:1b')
    h.kit(-13,61,7,'battery',B,'west',422000)
    wall_wire(h,-13,61,6,B)
    wall_wire(h,-13,62,6,B)
    wall_wire(h,-13,63,6,B)
    wall_wire(h,-13,63,7,B)
    p(-12,64,8,'create_new_age:basic_motor[facing=east]{ScrollValue:64}')
    p(-11,64,8,'create:gearshift[axis=x,powered='+('true' if alt else 'false')+']')
    p(-11,63,8,'lever[face=ceiling,facing=north,powered='+('true' if alt else 'false')+']')
    p(-10,64,8,'create:encased_fan[facing=east]')
    station(h,-9,64,8,"blower","east",B,3,0,air='{mix:4,cells:384,sealed:8,filter:384,recover:1b,quota:4,shaft:1b}',zone='"Проходная"')
    # One clear run turns north above the armed side, the other dives to
    # the low hatches in front of the press. The copper door is a bypass.
    def duct(x,y,z):
        station(h,x,y,z,"duct","north",B)
    for x in (-8,-6,-5):duct(x,64,8)
    station(h,-7,64,8,'damper','east',I)
    station(h,-5,64,7,'grille','north',B)
    p(-5,65,6,'sea_lantern')
    for z in range(3,8):duct(-8,64,z)
    for x in (-9,-10,-11):duct(x,64,3)
    for y in range(61,64):duct(-11,y,3)
    duct(-11,61,4)
    station(h,-11,61,5,'grille','south',B)
    # Transfer the battery to the inlet side so the exit has standing room.
    p(-11,62,6,'air')
    p(-11,61,6,'air')
    p(-11,60,6,'smooth_stone')
    # A backed battery on the side wall preserves full current for the clutch.
    h.kit(-12,61,5,'battery',I,'east',430000)
    wall_wire(h,-12,60,5,I)
    wall_wire(h,-12,59,5,I)
    wall_wire(h,-11,59,5,I)
    wall_wire(h,-8,60,6,I,"smooth_stone")
    p(-8,61,6,"air")
    h.kit(-8,61,6,"cell",I,"west",44000)
    # Alternate service exit faces the alley, closed by a normal damper.
    if alt:
        p(-11,61,2,'waxed_weathered_cut_copper')
        station(h,-12,61,4,'grille','west',B)
        f(-13,61,4,-13,62,4,'air')
    else:
        station(h,-11,61,2,'grille','north',B)
        p(-11,61,1,'air')
    station(h,-8,64,7,'damper','north',B)
    # Keep one outlet entirely within the press room.
    duct(-9,64,3)
    station(h,-10,64,4,'grille','south',B)
    p(-10,65,5,'ochre_froglight')
    # A roof breathing hole looks over a snow-covered ice ledge.
    duct(-5,65,8)
    duct(-5,66,8)
    duct(-5,67,8)
    station(h,-5,67,7,'grille','north',N)
    p(-5,65,6,'packed_ice')
    p(-5,66,6,'snow_block')
    p(-5,67,6,'air')
    p(-6,65,6,'sea_lantern')
    f(-10,63,9,-9,63,9,'waxed_cut_copper')
    notice(h,-9,62,8,"Вентилятор",["Управление","над головой"],"north")
    # Keep the original aerial installation accessible from the road.


def gunline(h,alt):
    f,p=h.fill,h.put
    x=-4 if alt else -6
    # Real wire, insert from the back and arm on a loaded network later.
    # This bank is independent from the press and from the motor to the fan.
    for i in range(-6,-3):wall_wire(h,i,60,7,B,"smooth_stone")
    if alt:
        wall_wire(h,-4,60,6,N)
        wall_wire(h,-4,60,5,N)
        wall_wire(h,-4,60,4,N)
        h.kit(-4,61,4,'battery',I,'south',411000)
    else:
        wall_wire(h,-3,60,7,B,"smooth_stone")
        h.kit(-3,61,7,'battery',B,'west',411000)
    for i in (-6,-4):
        if i==x:continue
        station(h,i,61,7,'dummy','north',I,0)
    # A real decoy can be sprung by walking into the announced area.
    # The heavy post is armed through the actual owner panel in survival.
    station(h,x,61,7,'lancer','north',B,2)
    if alt:
        p(-5,61,4,'air')
        p(-5,62,4,'air')
        p(-5,63,4,'air')
        f(-7,61,3,-7,62,3,'cut_copper')
        p(-7,63,3,'lantern')
    wall_wire(h,-4,60,3,N)
    # The rear safety bay is clear on both layouts.
    for i in (x,x-1):
        for y in range(61,63):p(i,y,8,"air")
    bench_box(h,-7,61,8,[('frostbases:round',16),'frostbases:repair_kit','frostbases:tester',
         'frostbases:tuner',('paper',4),'frostbases:air_filter'],side='up')
    p(-7,62,8,'lantern')
    # Concealed back path from the press room. No guaranteed free shot.
    f(-8,61,7,-8,62,7,'air')
    p(-8,63,7,'oxidized_cut_copper')


def kiosk(h):
    # A small trader's hatch from the bookshop. A working wall, low lamps,
    # one public board and a pick-up box away from the heavy gun line.
    f,p=h.fill,h.put
    f(3,60,2,7,60,6,"spruce_planks")
    for y in range(61,65):h.rim(3,y,2,7,6,'spruce_planks')
    f(4,62,2,6,63,2,'air')
    f(3,62,3,3,63,4,'light_gray_stained_glass')
    for x in (3,7):
        for z in (2,6):
            f(x,61,z,x,65,z,'stripped_spruce_log')
    for i in range(3):
        for x,side in ((2+i,"east"),(8-i,"west")):
            f(x,64+i,1,x,64+i,7,"dark_oak_stairs[facing="+side+"]")
            if i:f(x,63+i,2,x,63+i,6,"dark_oak_planks")
        f(3+i,64+i,2,7-i,64+i,6,"spruce_planks")
    f(5,67,1,5,67,7,'stripped_dark_oak_log[axis=z]')
    f(5,68,1,5,68,7,'snow')
    f(4,65,2,6,65,2,'stripped_spruce_log[axis=x]')
    p(5,66,2,'yellow_stained_glass')
    p(5,65,3,'ochre_froglight')
    p(6,66,5,'bricks')
    f(6,67,5,6,68,5,'bricks')
    p(6,69,5,'campfire[lit=true]')
    f(4,64,1,6,64,1,'dark_oak_slab[type=top]')
    p(6,63,1,'lantern[hanging=true]')
    p(4,63,1,'lantern[hanging=true]')
    f(4,61,1,6,61,1,'spruce_stairs[facing=south,half=top]')
    p(6,62,2,'potted_fern')
    p(4,62,2,'lantern')
    p(5,64,1,'stripped_spruce_log[axis=x]')
    f(7,61,4,7,62,4,'air')
    door(h,7,4,"west","left")
    p(6,61,5,'cartography_table')
    p(6,62,5,'potted_fern')
    f(5,61,7,5,62,8,'air')
    bench_box(h,4,61,5,['frostbases:repair_kit','frostbases:mark','spyglass','frostbases:finder',('gold_ingot',3)],'up')
    p(3,61,5,'bookshelf')
    p(4,62,6,'bookshelf')
    p(4,63,6,'bookshelf')
    p(4,61,4,'spruce_stairs[facing=east]')
    for i in (6,7):wall_wire(h,i,63,4,N,"spruce_planks")
    station(h,8,63,4,'trip','east',N,1)
    wall_wire(h,6,63,3,N,'spruce_planks')
    station(h,5,63,3,'bell','west',N,1)


def hill(h):
    # A fieldstone spine grows behind the public stone vestibule. The
    # untouched service stairs lie on its west side. Keep roof panels free.
    f,p=h.fill,h.put
    for z in range(10,21):
        for x in (-10,-9,8):
            if x==8 and z<=14:continue
            y=63+min(4,(z-9)//2)+((x*13+z*7)%3)
            if x==-9 and z>=16:continue
            f(x,61,z,x,y,z,"tuff" if z%3 else "andesite")
            p(x,y+1,z,"snow_block")
        f(-8,61,z,-8,65,z,"air")
        if z<18:f(-8,60,z,-8,60,z,'polished_andesite')
    for z in (11,16):
        p(-9,62,z,"ochre_froglight")
    notice(h,-9,62,9,"Нижний зал",["Служебный ход","вдоль стены"],"north")
    f(-8,61,9,-8,63,9,'air')
    # Cut through the ridge. A normal door should never open into solid rock.
    f(-10,61,10,-8,62,10,"air")
    f(-10,60,10,-8,60,10,"polished_andesite")
    p(-9,63,10,"ochre_froglight")
    p(-10,63,10,"polished_tuff")
    p(-10,61,11,"waxed_cut_copper")
    p(-10,62,11,"chiseled_tuff_bricks")
    notice(h,-10,62,10,"ГАЛЕРЕЯ",["К ступеням ←","Держись света"],"north","yellow")
    p(-2,61,8,'tuff_brick_stairs[facing=south]')
    # A finite second line. Shoot straight from the back and it covers
    # the main arch. Move behind the masonry to reach its service hatch.
    wall_wire(h,1,60,7,N,'tuff_bricks')
    wall_wire(h,1,60,6,N,'tuff_bricks')
    h.kit(2,60,6,'cell',N,'east',58000)
    station(h,1,61,7,'ratchet','north',N,5)
    p(-1,61,5,'chiseled_tuff_bricks')
    p(-1,62,5,'tuff_bricks')
    p(-1,63,5,'waxed_cut_copper_slab')
    p(-1,61,6,'tuff_brick_stairs[facing=north]')
    notice(h,-1,62,4,'ЗАСТАВА',['Укройся здесь','Ищи второй','вход'],'north','orange')
    for x in (-2,0,1):p(x,60,4,"yellow_terracotta")
    f(2,61,8,2,63,8,'air')
    notice(h,1,63,8,"ГЕРМОЗАЛ",["Прямо к шлюзу","Обход слева"],"north","yellow")

def training(h):
    # The three short-lane supplies face an empty floor, one contact from
    # the material bays on the other side. Their roof sits outside the lot.
    h.fill(-8,60,37,3,60,48,"polished_andesite")
    h.fill(-8,61,37,3,68,48,"air")
    for x in range(-8,4,3):
        h.fill(x,60,37,x,60,48,"smooth_stone")
    for z in range(37,49,3):
        h.fill(-8,60,z,3,60,z,"smooth_stone")
    for x in (-8,3):
        for z in (37,48):
            h.fill(x,61,z,x,62,z,"spruce_log")
            h.put(x,63,z,"lantern")
    h.fill(4,60,40,9,60,42,"spruce_planks")
    for x in (-6,0):
        h.fill(x,61,37,x,64,37,'spruce_log')
        h.put(x,63,38,'spruce_fence')
    h.fill(-6,64,37,0,64,38,'dark_oak_planks')
    h.fill(-6,65,37,0,65,38,'snow')
    for x in (-4,-2):
        h.put(x,63,38,'lantern[hanging=true]')
        h.put(x,61,37,'crafting_table')
        h.put(x,62,37,'spruce_planks')
    x=-5
    for i,series in enumerate((N,B,I)):
        q=x+i*2
        h.put(q,62,37,'spruce_planks')
        if i==0:
            stock=['@bell','@trip',('@cable',16),'spruce_door',('spruce_planks',16),'frostbases:escapement',
                   ('frostbases:mechanical_seal',4),'frostbases:spanner','frostbases:tester','frostbases:cutters']
        elif i==1:
            stock=['@lancer','@ratchet','@squall','@dummy','@battery','@crank','@solar','@sequencer',('@cable',24),
                   ('frostbases:round',26),'frostbases:spanner','frostbases:tester','shield','shield','frostbases:repair_kit']
        else:
            stock=['@blower','@damper',('@grille',5),('@duct',24),'@battery','@escape','@inlet','@crank',('@cable',16),
                   ('frostbases:mist_dose',8),'frostbases:respirator','frostbases:air_filter','frostbases:tester','frostbases:spanner',
                   'create:encased_fan','create:gearshift','create_new_age:basic_motor',('lever',3)]
        bench_box(h,q,61,37,stock,"south",series)
        notice(h,q,62,38,("Звонок","Пост","Воздух")[i], (("Дверь","и концевик"),("Доступ","с тыла"),("Собери","два выхода"))[i],"south","yellow")


def labs(h):
    h.fill(-12,60,-13,-10,60,-4,"spruce_planks")
    h.fill(-12,61,-13,-10,70,-4,"air")
    h.fill(-12,60,-4,-1,60,-3,"gravel")
    h.fill(-13,61,-8,-13,62,-8,"waxed_cut_copper")
    h.put(-13,63,-8,"lantern")
    notice(h,-12,62,-8,"Машинный ряд",["↑ Две мастерские"],"east","yellow")
    import atelier13
    atelier13.install(h)


def winter(h):
    """A roof and winter skyline can be read from either way into town."""
    f,p=h.fill,h.put
    # The watch stand is high enough to see the bunker over the street.
    # A gentle two-step descent puts the player at the two front doors.
    for x in (-5,-4,3):
        f(x,61,-5,x,64,-5,'air')
    for x in (-4,3):
        for z in (-8,-6):
            p(x,61,z,"tuff_bricks")
            if z == -6:
                p(x,62,z,"waxed_cut_copper")
                p(x,63,z,"lantern")
                f(x,64,z,x,65,z,"air")
            else:
                p(x,62,z,"polished_tuff")
                p(x,63,z,"waxed_cut_copper")
                p(x,64,z,"spruce_fence")
                p(x,65,z,"lantern")
    p(3,62,-4,'air')
    f(-5,63,-7,-3,67,-5,'minecraft:air replace minecraft:spruce_leaves')
    notice(h,3,62,-5,"↑ Обзорная",["","Мастерская →","← Заказы"],"south","yellow")
    # Keep one clear continuous way in from either side. Deep snow on
    # the verge, a low handrail and worn stepping stones mark the sides.
    for x in (-6,4):
        for z in (-4,-3):
            p(x,61,z,'snow[layers='+str(3+(x+z)%4)+']')
    for x in range(-10,6):
        if x in (-5,-6,-2,-1,0,1,3,4,5):continue
        p(x,60,-2,'polished_tuff' if x%2 else 'spruce_planks')
    for x,z in ((-9,-1),(-7,1),(-5,0),(-3,-1),(2,-2),(3,0),(6,0)):
        p(x,60,z,'coarse_dirt' if x%2 else 'tuff_bricks')
    # Give the glazed press wall a tall clerestory and a toothed canopy.
    for x in range(-11,-8):
        p(x,63,2,'glass')
        p(x,62,2,'glass')
        p(x,61,1,'waxed_weathered_cut_copper_stairs[facing=south]')
        p(x,65,1,'waxed_oxidized_cut_copper')
        p(x,66,1,'snow[layers='+str((x+1)%3+1)+']')
    # Exterior grille needs physical standing and crawling room.
    p(-11,61,1,'air')
    for x in (-11,-9):
        p(x,64,2,'ochre_froglight')
    for x in (-7,-5):
        p(x,64,2,'waxed_oxidized_cut_copper')
        p(x,65,2,'chiseled_copper')
    for x in (-12,-8,-3):
        p(x,66,1,'snow')
    for z in (2,3,4,5,7,9):
        for x in (-7,-4,-11):
            if (x,z) not in ((-4,9),(-7,9)):
                p(x,67,z,'snow[layers='+str(1+((x*13+z)%3))+']')
    for x in (-12,-8,-3):
        p(x,66,2,'deepslate_bricks')
    # Low light over the crossing catches the slightly lower grille.
    for x in (-7,-4):
        p(x,64,3,'waxed_oxidized_copper')
    p(-7,64,4,'ochre_froglight')
    p(-4,64,6,'ochre_froglight')
    # The public order board has an iron rim. The timber awning
    # shelters the counter without concealing the little guard tower.
    for x in range(3,8):
        p(x,64,1,'waxed_weathered_cut_copper')
        p(x,65,1,'snow')
        if x!=5:
            p(x,64,0,'dark_oak_stairs[facing=south,half=top]')
    for x in (3,7):
        p(x,63,1,'dark_oak_slab[type=top]')
    for x in (3,4,6,7):
        p(x,65,2,'spruce_log[axis=x]')
    p(4,62,2,'potted_red_tulip')
    # Books, samples and an honest door alongside the rear counter.
    p(4,64,4,'ochre_froglight')
    p(5,63,6,'bookshelf')
    p(6,63,6,'spruce_planks')
    p(4,62,4,'air')
    # Strata behind the yard. Keep the distant hill behind the 3 paths,
    # away from all operator-built blocks including the two solar panels.
    for x in range(-19,7):
        for z in range(32,38):
            hgt=max(0,19-abs(x+9)*2-abs(z-35)*3,17-abs(x-1)*2-abs(z-34)*3)
            if hgt<1 or x>=3 or z>=37 or (x,z) in ((-6,32),(-8,37)):continue
            rocky=7+(x*19+z*13)%4
            if hgt>1:f(x,61,z,x,59+hgt,z,'tuff' if (x+z)%4 else 'andesite')
            if hgt>rocky:f(x,60+rocky,z,x,60+hgt,z,'stone' if x%3 else 'packed_ice')
            p(x,60+hgt,z,'snow_block')
            p(x,61+hgt,z,'snow[layers='+str(1+(x+z)%4)+']')
    # Vertical flanks round the front of the bunker. No set dressing goes
    # on the sacrificial shell. All above-ground columns are self-supported.
    for x,z,peak in ((-12,11,70),(-11,12,72),(-12,14,73),
                          (-10,13,73),(-11,16,76),(-10,17,73),
                          (-9,13,71),(-9,14,72),(-10,15,73),
                          (8,16,72),(8,17,71),(8,18,71),(8,19,70)):
        f(x,61,z,x,peak-2,z,'tuff' if x%2 else 'andesite')
        p(x,peak-1,z,'snow_block')
        p(x,peak,z,'snow[layers=2]')
    # Backdrop visible from the public square, no crossed use of the
    # emergency stairs, road down the left or the armed entrance.
    for x,z,y in ((-11,16,76),(-12,11,70),(-10,13,73),(8,18,71),(-7,35,75),(1,34,77)):
        f(x,y,z,x,y+5,z,'spruce_log')
        for d,r in ((2,2),(4,1),(6,0)):
            for dx in range(-r,r+1):
                for dz in range(-r,r+1):
                    if d<6 and dx==dz==0 or abs(dx)+abs(dz)>r:continue
                    p(x+dx,y+d,z+dz,'spruce_leaves[persistent=true]')
                    if abs(dx)+abs(dz)==r:p(x+dx,y+d+1,z+dz,'snow')
    # A low directional keel for the two shutoff paths.
    for z in (4,7):
        p(-2,60,z,'waxed_weathered_cut_copper')
        if z!=7:p(1,60,z,'waxed_weathered_cut_copper')


def stall(h):
    p=h.put
    # Plain, bounded board entries. One teaching commission with a short
    # local deadline. No invented wallet, second owner's name or chat.
    author='[I;'+workshop.identity+']'
    due=6700
    # Three example classifieds, never three "my" notes masquerading
    # as a single player's one editable note. No example grants a right.
    slips=[(2,'3 снежка для стража слева. Разовый приём.',due),
           (3,'Отдам топор за слиток железа. Обмен у стойки.',108000),
           (2,'Куплю снимок ворот. У книжника есть бумага.',108000)]
    cards='['+','.join('{author:[I;138,520,-612,'+str(6200+i)+'],kind:'+str(kind)+',by:"",body:"'+text+
                       '",expires:'+str(deadline)+'L}' for i,(kind,text,deadline) in enumerate(slips))+']'
    station(h,3,62,1,'notices','north',N,notices=cards)
    # The yard's owner plays both sides. A one-use assignment lives only
    # in this fixture's normal saved device and needs the actual delivery.
    # After expiry the owner can still feed and service the same machine.
    h.kit(7,62,1,"sentry",N,'north',extra='post:{on:0b,mode:0,stock:0,zone:"Прилавок",permit:'+author+
          ',permitName:"Курьер",delivery:"SNOWBALLS",until:'+str(due)+'L}')
    wall_wire(h,7,61,1,N,'stripped_spruce_log')
    wall_wire(h,7,60,1,N,'spruce_planks')
    h.kit(8,60,1,'cell',N,'east',30000)
    p(6,61,1,'barrel[facing=north]{Items:[{Slot:0b,id:"minecraft:snowball",count:3},{Slot:1b,id:"minecraft:iron_ingot",count:1}]}')
    p(3,61,1,'stripped_spruce_log')
    p(4,61,1,'stripped_spruce_log')
    notice(h,3,61,0,"↑ ДОСКА",["Заказы","и обмен"],tone='yellow')
    notice(h,4,61,0,"← ТОПОР",["Бочка в центре","Цена за штуку","1 слиток железа"])
    notice(h,7,61,0,"СТРАЖ ↑",["Дай 3 снежка","Бочка справа →"],tone='light_blue')
    # The registered keeper is the person running the private yard. The
    # entrance faces the stall. The pull has to be rotated by the owner.
    h.kit(5,61,6,'secret',N,skin=5,
          extra='door:{lower:"minecraft:spruce_planks",upper:"minecraft:bookshelf",pull:[I;210513,194364,-55323,132688],angle:1,picture:"minecraft:red_tulip"}')
    h.cmd.append('summon minecraft:glow_item_frame 148.5 62.5 5.96875 {Pos:[148.5d,62.5d,5.96875d],TileX:148,TileY:62,TileZ:5,Facing:2b,Item:{id:"minecraft:red_tulip",count:1},ItemRotation:0b,UUID:[I;210513,194364,-55323,132688]}')
    p(6,62,6,"bookshelf")
    p(4,61,6,"spruce_planks")
    # Local deliveries arrive by rail. A moving cart and a sealed chest
    # are distinct places to put a marker. A wall button powers the starter.
    p(2,61,7,'polished_tuff')
    for x in range(3,8):
        p(x,60,7,'waxed_cut_copper')
        p(x,61,7,'rail[shape=east_west]' if x not in (3,7) else 'powered_rail[shape=east_west]')
    p(8,61,7,'polished_tuff')
    for x in (2,8):
        p(x,62,7,'stone_button[face=floor,facing=north]')
        p(x,60,7,'waxed_cut_copper')
    # Keep both handgrips physically clickable and the cart clear
    # of the back doorway at its two resting positions.
    h.cmd.append('summon minecraft:minecart 147.5 61.0625 7.5 {}')
    notice(h,3,62,7,'Посылка',["Кнопки по краям","Метка едет","на вагонетке"],'south')
    # A seal, a lamp and a little wrong-sided bell tell an owner which
    # entrance was used, even after the trap spring has gone quiet.
    p(8,62,4,'frostbases:mechanical_seal[facing=west,broken=false]{installer:'+author+',entrance:"minecraft:spruce_door"}')
    station(h,5,63,4,'bell','west',N,1,zone='"У прилавка"',striker='1b')
    p(6,63,6,'spruce_planks')
    p(3,62,5,"bookshelf")
    p(3,63,5,"spruce_log[axis=x]")
    # Trading materials are normal stacks. Slot 9 gets one physically
    # marked axe during the walk, leaving the bookshop its spyglass.
    bench_box(h,5,61,1,['paper','writable_book','frostbases:mark','frostbases:finder','frostbases:spanner',
                      ('iron_ingot',2),'frostbases:board','frostbases:pass',('bread',6)],'north')
    # Keep a way through the back without a cart parked in the doorway.
    p(5,62,8,'air')
    p(5,61,8,'air')
    p(5,60,8,'coarse_dirt')
    p(4,60,8,'coarse_dirt')
    p(3,60,8,'coarse_dirt')


def welcome(h):
    x,y,z,yaw,pitch=143.91,64,-8.6,1,9
    rows=h.welcome()
    rows[1:4]=['gamemode survival @s','spawnpoint @s 143 64 -9 1',f'tp @s {x} {y} {z} {yaw} {pitch}']
    rows.append("item replace entity @s inventory.10 with minecraft:shield")
    rows.append("item replace entity @s inventory.11 with frostbases:round 8")
    rows.append("item replace entity @s inventory.12 with frostbases:respirator")
    rows.append("item replace entity @s inventory.13 with frostbases:air_filter")
    return rows
