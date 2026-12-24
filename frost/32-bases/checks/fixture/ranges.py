"""Hand-built winter range. Locally generated test world only, no campaign chunks."""
import json
import workshop
from workshop import commands, note, series, standing_lantern
from frontier import device

N,B,I=series


def put(x,y,z,block):
    if ':' not in block.split('[')[0]: block='minecraft:'+block
    commands.append(f'setblock {x} {y} {z} '+block)


def fill(x,y,z,X,Y,Z,block):
    if ':' not in block.split('[')[0]: block='minecraft:'+block
    commands.append(f'fill {x} {y} {z} {X} {Y} {Z} '+block)


def shelter(x,y,z,style,vault=False):
    kind='vault' if vault else 'core'
    put(x,y,z,f'frostbases:{kind}[series={style},facing=north,assembled=true]'+'{installer:[I;'+workshop.identity+']}')
    put(x,y+1,z,'frostbases:frame[facing=north,piece='+('upper' if vault else 'head')+']')
    if vault:
        put(x-1,y,z,'frostbases:frame[facing=north,piece=side]')
        put(x-1,y+1,z,'frostbases:frame[facing=north,piece=corner]')


def cable(x,y,z,s=N):
    device(x,y,z,'cable',s)


def side(x,y,z,s=N,charge=0):
    device(x,y,z,'cell',s,charge=charge)


def road(x,z,X,Z):
    fill(x,60,z,X,60,Z,'gravel')
    if Z-z>X-x: fill(x+1,60,z,X-1,60,Z,'coarse_dirt')
    else: fill(x,60,z+1,X,60,Z-1,'coarse_dirt')


def lamp_post(x,z):
    put(x,61,z,'polished_tuff')
    fill(x,62,z,x,63,z,'spruce_fence')
    put(x,64,z,'lantern')


def pine(x,z,h):
    # Sparse underside, alternating boughs and a pointed crown, away from the footpaths.
    import random
    r=random.Random(x*4093+z)
    for j in range(3,h+2):
        rad=min(3,max(0,(h+2-j)//3)+(j%2))
        if j==h+1: rad=0
        y=61+j
        for dx in range(-rad,rad+1):
            reach=rad-max(0,abs(dx)-1)
            if rad==1 and dx: reach=0
            fill(x+dx,y,z-reach,x+dx,y,z+reach,'spruce_leaves[persistent=true]')
            if rad>=2 and r.randrange(3)==0:
                put(x+dx,y+1,z+reach,'snow[layers=2]')
    fill(x,61,z,x,60+h,z,'spruce_log')
    put(x,63+h,z,'snow[layers=3]')


def cabin():
    # A raised timber lodge. Bench, southern generator and an isolated reserve at the back.
    road(24,136,28,150)
    for x,z,h in [(11,150,9),(16,159,12),(12,166,10),(19,171,8),(23,175,12),(33,173,10),
            (39,168,12),(36,158,9),(45,153,13),(39,147,8),(10,143,12),(14,145,7)]:
        pine(x,z,h)
    fill(20,60,154,32,61,164,'frostbases:masonry')
    fill(20,61,154,32,66,164,'frostbases:timber')
    fill(21,62,155,31,66,163,'air')
    fill(21,61,155,31,61,163,'spruce_planks')
    fill(19,61,151,33,61,153,'spruce_planks')
    fill(19,60,151,33,60,153,'stone_bricks')
    fill(24,61,150,28,61,150,'frostbases:masonry_stairs[facing=south]')
    for x in (20,24,28,32):
        for z in (151,154,164):
            fill(x,61,z,x,66,z,'stripped_spruce_log')
            put(x,61,z,'polished_tuff')
            put(x,62,z,'polished_deepslate')
        for z in (157,161):
            if x in (20,32): fill(x,63,z,x,64,z+1,'frostbases:armour_glass')
    for x in (21,29):
        fill(x,63,154,x+2,64,154,'frostbases:armour_glass')
        fill(x,62,153,x+2,62,153,'spruce_trapdoor[half=top]')
        fill(x,62,151,x+2,62,151,'spruce_fence')
    fill(19,66,151,33,66,151,'dark_oak_log[axis=x]')
    fill(20,66,154,32,66,154,'dark_oak_log[axis=x]')
    for x in (23,29): put(x,65,151,'lantern[hanging=true]')
    device(26,62,154,'hatch',N)
    note(26,64,153,['01','ЗИМОВЬЕ','ручной засов'],'north')
    for i in range(7):
        y=67+i
        if i<6: fill(20+i,y,151,32-i,y,164,'spruce_planks')
        for x,f in ((19+i,'east'),(33-i,'west')):
            fill(x,y,150,x,y,165,f'dark_oak_stairs[facing={f}]')
            fill(x,y,150,x,y,150,f'spruce_stairs[facing={f}]')
            if i<6: fill(x,y+1,151,x,y+1,164,'snow[layers=2]')
    fill(26,73,150,26,73,165,'stripped_dark_oak_log[axis=z]')
    fill(26,74,151,26,74,164,'snow[layers=3]')
    for y in range(67,73):
        put(26,y,151,'dark_oak_log')
    fill(22,67,151,30,67,151,'dark_oak_log[axis=x]')
    for x in (24,27):
        fill(x,68,151,x+1,69,151,'orange_stained_glass')
        fill(x,68,152,x+1,69,152,'shroomlight')
    fill(30,62,161,30,72,161,'cobblestone')
    put(30,73,161,'campfire[lit=true]')
    put(30,62,160,'smoker[facing=north]')
    put(30,63,160,'blast_furnace[facing=north]')
    for x in (20,32):
        for z in (151,154,164): put(x,65,z-1,'spruce_stairs[half=top,facing=south]')
    for x,z in [(16,149),(18,149),(19,150),(35,151),(36,151),(37,151)]:
        put(x,61,z,'spruce_log[axis=z]')
    for x,z in [(22,148),(30,148),(33,145),(18,153),(34,164)]: lamp_post(x,z)
    for z in (156,160):
        fill(21,66,z,31,66,z,'dark_oak_log[axis=x]')
        put(26,65,z,'lantern[hanging=true]')
    fill(25,62,155,27,62,160,'red_carpet')
    fill(26,62,155,26,62,160,'brown_carpet')
    put(21,62,155,'crafting_table')
    put(22,62,155,'barrel[facing=south]')
    put(21,62,156,'cartography_table')
    put(21,62,159,'spruce_stairs[facing=west]')
    put(22,62,159,'spruce_fence'); put(22,63,159,'spruce_pressure_plate')
    put(31,62,159,'barrel[facing=west]')
    shelter(29,62,162,N)
    shelter(23,62,162,N,True)
    device(27,62,162,'generator',N)
    side(25,62,162,N,12000)
    device(24,62,162,'crank',N)
    for x in range(24,30): cable(x,62,163)
    cable(25,63,163)
    device(25,63,162,'lamp',N)
    fill(21,65,162,31,65,163,'spruce_slab[type=top]')
    put(31,62,155,'chest[facing=west]')
    put(31,62,156,'barrel[facing=west]')


def hidden():
    """A low exposure pass in the ruins of a frozen mill. The roof plant has no surface lead."""
    from math import sqrt,sin
    for x,z,h in [(51,146,11),(54,157,8),(57,171,13),(65,179,9),(89,182,12),(98,168,10),
                    (96,151,9),(92,145,11),(89,144,8),(58,150,9),(64,147,7),(103,151,9),
                    (78,185,10),(103,176,12),(60,179,9)]:
        pine(x,z,h)
    # Slice a snow-capped bluff. Leave room inside for an insulated, fully walkable vault.
    for j in range(12):
        y=61+j
        for dz in range(-14+j//2,16-j//2):
            k=(dz-.5)/(15.4-j*.51)
            if abs(k)>=1: continue
            r=int((18-j*.61)*sqrt(1-k*k)+1.2*sin(1.7*dz-.3*j))
            if r<1: continue
            offset=int(1.2*sin(dz*.73)+j*.16)
            out=78+offset
            fill(out-r,y,164+dz,out+r,y,164+dz,'stone' if j<9 else 'andesite')
            if j<11: fill(out-r,y+1,164+dz,out+r,y+1,164+dz,'snow_block')
    fill(70,73,158,88,73,171,'snow_block')
    # Split the summit and grow spruce spires on both banks of the couloir.
    for x,z,h in ((70,162,9),(88,158,6),(72,170,7),(83,171,8),(72,159,6)):
        for dy in range(2,h+2):
            r=min(2,(h+2-dy)//2+dy%2)
            fill(x-r,74+dy,z-r,x+r,74+dy,z+r,'spruce_leaves[persistent=true]')
        fill(x,73,z,x,73+h,z,'spruce_log')
        put(x,75+h,z,'snow_block')
    # Ice, loose rock, buttresses, ruins. Off-axis doorway, no sign on the leaf.
    for j in range(11):
        r=min(5,2+j,12-j)
        fill(68-r,60,141+j,68+r,60,141+j,'packed_ice')
        if r>2: fill(69-r,60,141+j,67+r,60,141+j,'ice')
    for x,z,h in ((60,144,2),(64,141,1),(73,142,1),(82,149,2),(87,147,2),(93,148,3),(101,162,1),(62,154,3)):
        fill(x,61,z,x+1,60+h,z+1,'andesite')
        put(x,61+h,z,'snow_block')
    fill(71,61,148,84,66,154,'air')
    fill(72,60,155,83,65,155,'stone_bricks')
    for x in (72,76,81,83):
        fill(x,61,154,x,65,154,'stone_bricks')
        fill(x,61,153,x,62,153,'mossy_stone_bricks')
        put(x,63,153,'stone_brick_stairs[facing=south]')
        put(x,66,154,'snow_block')
    for x,y in ((73,62),(74,64),(75,61),(77,63),(79,64),(80,62),(82,63),(82,61)):
        put(x,y,155,('cracked_' if x%2 else 'mossy_')+'stone_bricks')
    for x in (74,79,82):
        put(x,64,154,'chiseled_stone_bricks')
        put(x,63,154,'stone_brick_stairs[half=top,facing=south]')
    fill(72,65,154,83,65,154,'stone_brick_slab[type=top]')
    fill(72,66,154,83,66,154,'snow[layers=3]')
    for x in (72,83):
        put(x,63,153,'soul_lantern')
    for x in (74,81):
        put(x,61,151,'cobblestone_wall')
        put(x,62,151,'snow[layers=1]')
    fill(71,60,158,85,66,171,'frostbases:masonry')
    fill(72,61,159,84,65,170,'air')
    fill(72,60,159,84,60,170,'polished_deepslate')
    fill(74,60,160,82,60,168,'dark_oak_planks')
    fill(77,61,156,79,63,158,'deepslate_bricks')
    fill(78,61,156,78,62,158,'air')
    device(78,61,155,'secret',I,skin=1)
    put(78,63,157,'ochre_froglight')
    for x in (72,84):
        for z in (159,163,167,170):
            fill(x,61,z,x,65,z,'stripped_dark_oak_log')
            put(x,63,z,'oxidized_chiseled_copper')
        for z in (161,165,169):
            put(x,64,z,'soul_lantern[hanging=true]')
        fill(x,65,159,x,65,170,'dark_oak_log[axis=z]')
    for z in (160,164,168):
        fill(72,65,z,84,65,z,'dark_oak_log[axis=x]')
        for x in (75,81):
            put(x,64,z,'lantern[hanging=true]')
    for z in (160,161,162,164,165,166):
        fill(72,61,z,72,63,z,'bookshelf')
    put(73,61,161,'enchanting_table')
    put(73,61,162,'barrel[facing=east]')
    put(73,62,162,'potted_fern')
    for x in (83,84):
        put(x,61,160,'cartography_table')
        put(x,61,161,'smithing_table')
        put(x,61,162,'crafting_table')
    for x in (72,84):
        fill(x,61,168,x,63,169,'frostbases:baffle[facing='+('east' if x==72 else 'west')+']')
    for z in range(159,168):
        for x,c in ((77,'purple'),(78,'cyan'),(79,'purple')): put(x,61,z,c+'_carpet')
    # Integrated Inator plant. No fuel engines, even behind the cladding.
    shelter(82,61,168,I)
    shelter(75,61,168,I,True)
    device(77,61,168,'battery',I,charge=55000)
    device(79,61,168,'crank',I)
    for x in range(77,82): cable(x,61,169,I)
    for y in range(62,73): cable(80,y,169,I)
    cable(78,62,169,I)
    device(78,62,168,'meter',I)
    device(80,62,168,'lamp',I)
    cable(81,62,169,I)
    device(81,62,168,'lamp',I)
    for z in range(165,169): cable(80,72,z,I)
    for x in range(77,83): cable(x,72,164,I)
    for x in (77,79,81): cable(x,73,164,I)
    for x in (77,79,81): device(x,74,164,'solar',I)
    # The isolated wind rotor sits away from the hidden entrance.
    for y in range(61,74):
        if y!=70: put(92,y,169,'polished_tuff')
    for y in range(70,75): cable(92,y,169,I)
    for x in (91,93):
        fill(x,62,169,x,72,169,'polished_tuff')
        put(x,73,169,'polished_tuff_slab')
        fill(x,63,168,x,71,168,'stripped_spruce_log')
    for x in range(81,92): cable(x,70,169,I)
    device(92,75,169,'wind',I)
    for x in (90,94):
        put(x,72,169,'polished_tuff')
        put(x,73,169,'lantern')


def bunker():
    """Armoured perimeter, switchable airlock and an independent manual escape."""
    road(138,135,143,150)
    for x,z,h in ((115,144,10),(119,154,9),(114,166,12),(121,177,6),(123,161,9),
                  (154,140,11),(162,148,13),(156,164,9),(153,178,11),(135,179,12),
                  (146,180,8),(125,174,11),(166,159,11),(160,169,12)):
        pine(x,z,h)
    # Foundation, an unbroken structural shell and two different inner security zones.
    fill(129,59,150,152,60,172,'frostbases:concrete')
    fill(130,61,151,151,66,171,'frostbases:concrete')
    fill(131,61,152,150,65,170,'air')
    fill(131,60,152,150,60,170,'polished_tuff')
    fill(130,61,151,151,62,151,'frostbases:steel')
    fill(131,61,162,150,65,162,'frostbases:composite')
    fill(137,61,162,137,65,170,'frostbases:steel')
    fill(144,61,162,144,65,170,'frostbases:steel')
    fill(138,61,166,143,65,166,'frostbases:steel')
    fill(138,61,171,143,65,171,'frostbases:composite')
    fill(137,66,162,144,66,171,'frostbases:steel')
    for x in (132,146):
        fill(x,62,151,x+3,63,151,'frostbases:armour_glass')
        fill(x,61,150,x+3,61,150,'frostbases:steel_stairs[facing=south]')
        fill(x,64,150,x+3,64,150,'frostbases:steel_stairs[facing=south,half=top]')
    for x in (130,136,144,150):
        fill(x,61,149,x+1,65,150,'frostbases:steel')
        fill(x,61,148,x+1,62,148,'frostbases:concrete')
        fill(x,63,148,x+1,63,148,'frostbases:concrete_stairs[facing=south]')
        fill(x,64,148,x+1,64,148,'yellow_concrete')
        fill(x,65,148,x+1,65,148,'polished_deepslate_slab')
        fill(x,66,149,x+1,66,151,'frostbases:steel_slab')
        for z in (149,150):
            put(x,65,z,'deepslate_tiles')
    fill(128,65,150,153,65,150,'deepslate_tiles')
    fill(128,66,150,153,66,150,'polished_deepslate_slab')
    fill(138,64,148,143,65,151,'frostbases:composite')
    fill(139,64,148,142,64,148,'yellow_concrete')
    fill(140,64,148,141,64,148,'black_concrete')
    fill(140,63,150,141,63,150,'ochre_froglight')
    for x in (138,143):
        fill(x,61,150,x,63,150,'frostbases:steel')
        fill(x,62,149,x,63,149,'copper_bulb[lit=true]')
        put(x,64,147,'lantern[hanging=true]')
    for x in (139,142):
        fill(x,61,151,x,63,151,'yellow_concrete')
        put(x,62,151,'black_concrete')
    note(141,65,147,['03','РУБЕЖ','тамбур • сейф'],'north')
    # Concrete blast fins, inspection trench and entrance apron.
    for x in (122,126,130,134,146,150,154,158):
        fill(x,61,143,x+2,61,143,'frostbases:concrete')
        fill(x,62,143,x+2,62,143,'frostbases:blast_panel[facing=north]')
        put(x+1,61,142,'frostbases:steel_stairs[facing=south]')
        put(x+1,62,142,'lantern')
    for x in (139,142):
        fill(x,60,143,x,60,161,'yellow_concrete')
        for z in range(143,161,3): put(x,60,z,'black_concrete')
    fill(140,60,142,141,60,170,'polished_deepslate')
    for z in range(154,171,4):
        for x,east in ((129,False),(152,True)):
            fill(x,61,z,x,65,z+1,'frostbases:steel')
            fill(x,64,z,x,64,z+1,'yellow_concrete')
            put(x,66,z,'polished_deepslate_slab')
            fill(x+(-1 if not east else 1),61,z,x+(-1 if not east else 1),62,z+1,'frostbases:concrete')
    for x in (130,151):
        for z in (152,160,169):
            fill(x,62,z,x,63,z+1,'frostbases:armour_glass')
    # Roof structure. An observation slit, cooling banks, a mast and a service stair.
    fill(134,67,154,147,70,162,'deepslate_bricks')
    fill(135,67,155,146,69,161,'air')
    fill(135,68,154,146,69,154,'frostbases:armour_glass')
    for x in (134,138,143,147):
        fill(x,67,153,x,69,154,'frostbases:steel')
        put(x,69,153,'yellow_concrete')
    fill(133,70,153,148,70,163,'polished_deepslate_slab[type=top]')
    fill(134,71,155,147,71,162,'snow[layers=2]')
    fill(136,67,158,145,67,158,'dark_oak_slab[type=top]')
    for x in (136,141,145):
        put(x,69,157,'lantern[hanging=true]')
        put(x,69,161,'lantern[hanging=true]')
        put(x,68,157,'cartography_table')
    for y in range(61,69):
        put(147,y,160,'frostbases:steel')
        put(146,y,160,'ladder[facing=west]')
    for x in (132,149):
        for z in (155,159,163):
            fill(x-1,67,z,x+1,67,z+1,'iron_block')
            fill(x-1,68,z,x+1,68,z+1,'iron_trapdoor')
        fill(x,67,166,x,72,166,'polished_deepslate')
        fill(x,71,166,x,71,166,'yellow_concrete')
        put(x,73,166,'campfire[lit=true]')
    for y in range(67,79):
        put(146,y,168,'iron_bars' if y>70 else 'polished_deepslate_wall')
    for y in (72,75):
        fill(144,y,168,148,y,168,'iron_bars')
        put(144,y+1,168,'end_rod')
        put(148,y+1,168,'end_rod')
    put(146,79,168,'redstone_torch')
    for x in (133,148):
        for z in (154,159,164,169):
            fill(x-1,65,z,x+1,65,z,'ochre_froglight')
            fill(x-1,64,z,x+1,64,z,'iron_trapdoor[half=top]')
    for z in (153,156,160,164,168):
        fill(140,65,z,141,65,z,'ochre_froglight')
    for z in (154,159):
        fill(131,65,z,150,65,z,'polished_deepslate')
    # Three wired leaves on one separable branch. All deliberate test breakers are reachable.
    device(141,61,151,'shutter',B,extra='door:{label:0}')
    device(141,61,162,'lock',B,extra='door:{label:3}')
    device(141,61,166,'shutter',N,extra='door:{label:2}')
    device(146,61,171,'hatch',N,'south',extra='door:{label:4}')
    for z in range(151,167): cable(141,59,z,B)
    for z in (151,162,166): cable(141,60,z,B)
    device(134,61,157,'bank',B,charge=384000)
    device(136,61,157,'turbo',B)
    device(138,61,157,'distributor',B)
    for x in range(134,139): cable(x,61,158,B)
    for x in range(139,141): cable(x,59,157,B)
    cable(139,60,157,B)
    cable(139,61,157,B)
    cable(138,62,157,B)
    device(138,62,156,'meter',B)
    cable(136,62,158,B)
    device(136,62,157,'lamp',B)
    for x in range(142,148): cable(x,59,157,B)
    cable(147,60,157,B)
    for y in (61,62): cable(147,y,157,B)
    device(147,62,156,'remote',B)
    device(147,61,156,'lamp',B)
    for x in (146,148):
        fill(x,61,157,x,64,157,'frostbases:steel')
        put(x,62,156,'yellow_concrete')
    put(147,63,157,'frostbases:composite')
    note(147,63,156,['ДВЕРИ · 03','один щиток','два рубежа'],'north')
    fill(132,61,161,135,61,161,'barrel[facing=north]')
    fill(132,62,161,135,63,161,'frostbases:baffle[facing=north]')
    for x in (132,148):
        put(x,61,153,'crafting_table')
        put(x+1,61,153,'blast_furnace[facing=south]')
        put(x+2,61,153,'anvil')
    for x,z in ((145,161),(149,161),(150,161),(132,155)):
        put(x,61,z,'barrel[facing=north]')
    for x in (133,148):
        fill(x,61,162,x+1,63,162,'frostbases:armour_glass')
        fill(x,61,164,x+1,62,168,'bookshelf')
    # A legitimate fallback route, narrower and slower to find than the main hall.
    device(135,61,162,'hatch',B)
    device(146,61,162,'hatch',B)
    put(137,61,164,'air'); put(137,62,164,'air')
    device(137,61,164,'hatch',N,'west')
    shelter(139,61,165,B)
    shelter(142,61,169,B,True)
    fill(138,61,169,139,62,169,'frostbases:composite')
    for x in (138,143):
        put(x,64,168,'soul_lantern[hanging=true]')
    # An emergency manual door leads outdoors, without linking exterior wiring to the vault.
    fill(145,60,172,147,60,174,'stone_bricks')
    for x in (145,147): standing_lantern(x,61,173)


def joinery():
    # The display wall faces back toward the crank stands. The original, intentionally
    # bright Minion door and five quieter casings all use the same lock and the same FE.
    fill(111,60,74,143,60,78,'spruce_planks')
    fill(112,61,79,142,64,79,'deepslate_bricks')
    fill(112,64,79,142,64,79,'dark_oak_log[axis=x]')
    fill(112,65,78,142,65,80,'dark_oak_slab[type=bottom]')
    for u,x in enumerate((116,120,124,128,132,136)):
        face='south'
        fill(x-2,61,79,x-2,64,79,'stripped_spruce_log')
        put(x-2,63,80,'soul_wall_torch[facing=south]')
        fill(x-1,61,79,x+1,63,79,('spruce_planks','dark_oak_planks','polished_deepslate',
            'dark_prismarine','waxed_oxidized_cut_copper','smooth_quartz')[u])
        device(x,61,79,'lock',B,face=face,skin=u)
        # A cell's top is insulated. A short L-shaped lead rises into the sill instead.
        cable(x,60,79,B)
        side(x,60,78,B,45000)
        note(x,63,80,["ОДИН ЗАМОК",('Серия','Кедр','Графит','Латунь','Патина','Эмаль')[u],'ПКМ кистью'],'south')
        put(x,65,79,'lantern')
    fill(138,61,79,138,64,79,'stripped_spruce_log')
    # A two-course library wall. One moving panel in the centre has no exterior trim.
    fill(142,60,76,164,60,99,'polished_tuff')
    fill(143,60,77,163,60,98,'dark_oak_planks')
    fill(145,61,87,161,65,87,'dark_oak_planks')
    fill(145,61,87,145,65,97,'stripped_dark_oak_log')
    fill(161,61,87,161,65,97,'stripped_dark_oak_log')
    fill(145,61,97,161,65,97,'dark_oak_planks')
    fill(146,61,88,160,65,96,'air')
    fill(144,66,86,162,66,98,'dark_oak_planks')
    fill(144,67,86,162,67,98,'snow')
    for x in (146,150,156,160):
        fill(x,61,87,x,65,87,'polished_blackstone_bricks')
        fill(x,61,88,x,64,88,'spruce_log')
        put(x,65,86,'dark_oak_fence')
        put(x,64,86,'lantern[hanging=true]')
        put(x,65,90,'lantern[hanging=true]')
    for x in (147,152,157):
        fill(x,61,87,x+2,61,87,'dark_oak_planks')
        fill(x,62,87,x+2,63,87,'bookshelf')
    fill(151,61,87,155,61,87,'dark_oak_planks')
    fill(151,62,87,155,63,87,'bookshelf')
    fill(146,64,87,160,64,87,'dark_oak_log[axis=x]')
    put(153,65,86,'dark_oak_fence')
    put(153,64,86,'lantern[hanging=true]')
    device(153,61,87,'secret',I,skin=5,extra='door:{lower:"minecraft:dark_oak_planks",upper:"minecraft:bookshelf"}')
    fill(152,61,88,154,61,96,'red_carpet')
    fill(146,61,96,160,63,96,'bookshelf')
    for x in (148,158):
        fill(x,61,93,x,61,95,'spruce_planks')
        put(x,62,94,'lantern')
        put(x,61,91,'spruce_stairs[facing=north]')
    fill(152,61,96,154,63,96,'polished_deepslate')
    put(153,62,96,'shroomlight')
    put(153,61,94,'lectern[facing=north]')
    fill(147,61,81,159,61,82,'red_carpet')
    # A second entrance. The sword on a vanilla glow frame turns, revealing the inventor's
    # private workshop. No command block, polling circuit, special item or public key.
    device(158,61,87,'secret',N,skin=5,extra='door:{lower:"minecraft:dark_oak_planks",upper:"minecraft:bookshelf",pull:[I;645872811,1772400643,-1771484988,844610170],angle:5,picture:"minecraft:golden_sword"}')
    commands.append('summon minecraft:glow_item_frame 156.5 62.5 86.96875 {Pos:[156.5d,62.5d,86.96875d],TileX:156,TileY:62,TileZ:86,Facing:2b,Item:{id:"minecraft:golden_sword",count:1},ItemRotation:4b,UUID:[I;645872811,1772400643,-1771484988,844610170]}')
    fill(156,61,88,156,65,96,'dark_oak_planks')
    fill(157,61,88,160,65,96,'air')
    fill(157,60,88,160,60,96,'polished_blackstone')
    fill(157,65,88,160,65,96,'dark_prismarine')
    for z in (89,94):
        for x in (157,160):
            fill(x,61,z,x,64,z,'waxed_oxidized_cut_copper')
            put(x,63,z,'waxed_copper_bulb[lit=true]')
        fill(157,64,z,160,64,z,'waxed_cut_copper')
    fill(157,61,90,157,61,93,'dark_oak_planks')
    fill(160,61,90,160,61,93,'dark_oak_planks')
    put(157,62,90,'brewing_stand')
    put(157,62,91,'flower_pot')
    put(157,62,92,'purple_candle[candles=3,lit=true]')
    put(160,62,92,'potted_warped_fungus')
    put(160,62,91,'amethyst_cluster')
    fill(158,61,88,158,61,93,'purple_carpet')
    fill(157,61,95,160,64,96,'deepslate_tiles')
    fill(158,61,94,159,61,94,'waxed_cut_copper')
    device(158,62,94,'crank',I)
    put(159,61,94,'waxed_exposed_cut_copper')
    cable(159,62,94,I)
    device(159,63,94,'lamp',I,face='up')
    for x in (157,160):
        put(x,62,95,'chiseled_copper')
        put(x,63,95,'pearlescent_froglight')
    note(158,61,93,["ЛАБОРАТОРИЯ","Покрути","Круторукинатор"],'north')
    note(159,61,93,["ИНСТРУКЦИЯ","Не трогай","красную!"],'north')
    put(160,61,90,'barrel[facing=west]{Items:[{Slot:0b,id:"minecraft:feather",count:3},{Slot:1b,id:"minecraft:glow_item_frame",count:3},{Slot:2b,id:"minecraft:golden_sword",count:1}]}')
    # A genuine installation recess, including a lower and upper material sample on both sides.
    fill(146,61,79,150,61,79,'bricks')
    fill(146,62,79,150,62,79,'polished_andesite')
    fill(146,63,79,150,63,79,'oak_planks')
    fill(148,61,79,148,62,79,'air')
    note(148,63,80,["ВСТАВЬ ПРОХОД","В проём","Сравни ряды"],'south')
    put(157,61,80,'barrel[facing=south]{Items:[{Slot:0b,id:"frostbases:secret",count:1},{Slot:1b,id:"minecraft:brush",count:1},{Slot:2b,id:"minecraft:bricks",count:16},{Slot:3b,id:"minecraft:bookshelf",count:16},{Slot:4b,id:"minecraft:feather",count:8},{Slot:5b,id:"minecraft:item_frame",count:4},{Slot:6b,id:"minecraft:arrow",count:4}]}')
    note(157,61,81,['МАСКИРОВКА','В бочке блоки','и кисть'],'south')


def mechanics():
    # Standalone machines: a lamp on the right, with the dynamo as the ONLY possible source.
    fill(111,60,78,143,60,97,'polished_tuff')
    fill(112,60,79,142,60,96,'spruce_planks')
    for x in range(112,144,6):
        for z in (79,96):
            fill(x,61,z,x,64,z,'stripped_spruce_log')
            put(x,65,z,'lantern')
    for i,style in enumerate(series):
        x=118+4*i
        fill(x-1,61,92,x+1,61,93,'deepslate_bricks')
        fill(x-1,61,92,x+1,61,92,'waxed_cut_copper')
        device(x,62,92,'crank',style)
        cable(x+1,62,92,style)
        device(x+1,63,92,'lamp',style,face='up')
        note(x,61,91,["ДИНАМО","Удерживай","ПКМ пустой","рукой"],'north')
    fill(129,61,93,136,64,93,'dark_oak_planks')
    for x in (129,136): fill(x,61,93,x,65,93,'polished_tuff')
    fill(129,65,93,136,65,93,'waxed_cut_copper')
    for i,style in enumerate(series):
        x=130+i*2
        device(x,62,92,'call',style)
        put(x+1,62,93,'chiseled_tuff')
        put(x,64,93,'waxed_copper_bulb[lit=true]')
        note(x,63,92,[('ТРЕВОГА','НЕ ТРОГАЙ','ТРЕВОГИНАТОР')[i],('Репетиция','Ни за что!','Дубль № 2')[i]],'north')
    for x in range(116,137):
        put(x,60,87,'waxed_cut_copper')
    for x in (115,128,138):lamp_post(x,93)
    road(125,98,129,117)


def starter_bay():
    # Three identical cold starts. Each lamp draws ONLY from its own engine.
    # The east-facing layout also exercises the side orientation of both engine halves.
    fill(107,60,81,114,60,97,"polished_tuff")
    fill(108,60,82,113,60,96,"spruce_planks")
    fill(109,61,81,109,65,97,"deepslate_bricks")
    fill(108,66,81,112,66,97,"dark_oak_planks")
    fill(108,67,81,112,67,97,"snow")
    fill(112,65,81,112,65,97,"stripped_dark_oak_log[axis=z]")
    for z in (81,86,91,96):
        fill(109,61,z,109,65,z,"stripped_spruce_log")
        fill(109,65,z,112,65,z,"spruce_log[axis=x]")
        put(111,64,z,"lantern[hanging=true]")
    for z in (81,96):
        fill(112,61,z,112,64,z,"spruce_log")
    for z,style,trim in ((89,N,"waxed_cut_copper"),(94,B,"blue_terracotta"),(84,I,"dark_prismarine")):
        fill(110,61,z-2,110,61,z+1,trim)
        fill(109,64,z-2,109,64,z+1,trim)
        put(109,63,z-2,"chiseled_tuff_bricks")
        fill(109,63,z-1,109,63,z,"stripped_dark_oak_log[axis=z]")
        for k in (z,z-1): put(110,64,k,"dark_oak_stairs[half=top,facing=west]")
        for k in (z-2,z+1): put(110,64,k,"chiseled_copper")
        put(109,63,z+1,"polished_tuff")
        put(109,62,z,"ochre_froglight")
        put(110,62,z,f'frostbases:generator[series={style},facing=east]'+'{owner:[I;'+workshop.identity+'],enabled:0b}')
        put(110,62,z-1,'frostbases:power_foot[facing=east,assembled=false,extension=0]')
        cable(110,62,z+1,style)
        device(110,63,z+1,'lamp',style,face='up')
        put(110,62,z-2,'barrel[facing=east]{Items:[{Slot:0b,id:"minecraft:coal",count:16}]}')
        note(111,61,z,['1   ТОПКА','Уголь в руке','ПКМ по печи'],'east')
        note(111,61,z-1,['2   ПУСК','Нажми рычаг','Проверь свет'],'east')
        note(111,61,z-2,['ОСМОТР','Пустой рукой','по корпусу'],'east')
        for k in range(z-2,z+2): put(113,60,k,trim)


def recovery_bay():
    # A reversible maintenance job. The generator is empty, the left breaker and an
    # actual sleeve break the run. Only the player's work restores the shutter.
    road(125,99,147,102)
    fill(131,60,103,150,60,115,"polished_tuff")
    fill(130,61,107,141,64,107,"deepslate_bricks")
    fill(130,61,106,141,61,106,"waxed_cut_copper")
    for x in (130,138,141):
        fill(x,61,107,x,65,107,"spruce_log")
    fill(129,66,103,141,66,108,"dark_oak_planks")
    for x in (132,137,140):put(x,65,105,"lantern[hanging=true]")
    fill(129,67,103,141,67,108,"snow")
    fill(130,65,106,141,65,106,"stripped_spruce_log[axis=x]")
    for x in (130,141): fill(x,61,103,x,65,103,"stripped_spruce_log")
    for x in (130,141): fill(x,65,103,x,65,107,"spruce_log[axis=z]")
    put(131,62,106,'barrel[facing=north]{Items:[{Slot:0b,id:"minecraft:coal",count:16},{Slot:1b,id:"minecraft:copper_ingot",count:1},{Slot:2b,id:"minecraft:shears",count:1}]}')
    note(131,61,105,['ИНСТРУМЕНТ','В бочке уголь,','медь, ножницы'],'north')
    put(133,62,106,'frostbases:generator[series=standard,facing=north]{owner:[I;'+workshop.identity+'],enabled:0b}')
    put(132,62,106,'frostbases:power_foot[facing=north,assembled=false,extension=0]')
    cable(134,62,106)
    device(135,62,106,'distributor',N,extra='contacts:6')
    device(135,63,106,'lamp',N,face='up')
    for x in (136,137,138,139,140,141):
        device(x,62,106,'cable',N,extra='sleeves:32' if x==137 else '')
    device(140,63,106,'lamp',N,face='up')
    for y in (61,60):cable(141,y,106)
    fill(142,61,106,149,65,114,"stone_bricks")
    fill(143,61,107,148,64,113,"air")
    fill(142,66,106,149,66,114,"spruce_planks")
    fill(142,67,106,149,67,114,"snow")
    for x in (142,143,146,149):
        fill(x,61,106,x,65,106,"polished_blackstone_bricks")
        put(x,64,105,"soul_wall_torch[facing=north]")
    for x in range(142,146): cable(x,60,106)
    fill(143,60,107,148,60,113,"dark_oak_planks")
    fill(144,60,107,145,60,112,"waxed_cut_copper")
    device(145,61,106,'shutter',B)
    for x in (143,147,148):
        for z in (109,111,113):
            put(x,61,z,"barrel[facing=up]")
            if z!=109: put(x,62,z,"hay_block[axis=x]")
    for x in (143,148):put(x,64,110,'lantern[hanging=true]')
    put(145,62,113,"barrel[facing=north]")
    put(145,61,113,"barrel[facing=north]")
    put(145,63,113,"lantern")
    fill(146,61,110,146,62,110,"gold_block")
    put(147,62,109,"melon")
    put(147,63,111,"pumpkin")
    note(144,63,105,['ДЕПО','Две лампы','Затем ворота'],'north')
    note(133,61,105,['1    ЗАПУСК','Уголь в топку','Нажми рычаг'],'north')
    note(135,61,105,['2    ЩИТ','Три рычага','Проверь свет'],'north')
    note(138,61,105,['3    ПРОВОД','ПКМ медью','Найди обрыв'],'north')
    note(140,61,105,['4    РЕМОНТ','Ножницы','по муфте'],'north')
    put(131,64,107,'ochre_froglight')
    put(135,64,107,'ochre_froglight')
    put(139,64,107,'ochre_froglight')


def press_room():
    # Normal Creative placement via datapack, no kinetic NBT or infinite power. The folded
    # inlet faces west: its rear is against the back of a real New Age motor.
    fill(18,60,98,33,60,113,'polished_tuff')
    fill(19,60,99,32,60,112,'deepslate_bricks')
    for x in (20,31):
        for z in (101,109):
            fill(x,61,z,x,65,z,'stripped_spruce_log')
            put(x,65,z,'waxed_cut_copper')
            put(x,64,z+1,'wall_torch[facing=south]')
    fill(19,66,100,32,66,110,'dark_oak_slab[type=top]')
    fill(19,67,100,32,67,110,'snow')
    for x in range(20,32):
        if x in (20,31): fill(x,65,101,x,65,109,'spruce_log[axis=z]')
        put(x,65,101,'spruce_log[axis=x]')
        put(x,65,109,'spruce_log[axis=x]')
    for x in (22,25,29):put(x,65,104,'lantern[hanging=true]')
    fill(20,61,109,31,64,109,'dark_oak_planks')
    fill(22,63,109,29,64,109,'glass_pane')
    for x in (21,25,30):fill(x,61,109,x,64,109,'polished_tuff')
    fill(22,61,106,26,61,106,'polished_deepslate')
    fill(23,61,105,24,61,105,'waxed_cut_copper')
    put(22,62,106,'barrel[facing=north]{Items:[{Slot:0b,id:"create:wrench",count:1},{Slot:1b,id:"minecraft:iron_ingot",count:32},{Slot:2b,id:"minecraft:copper_ingot",count:32}]}')
    device(23,62,106,'battery',I,charge=75000)
    device(24,62,105,'crank',I)
    cable(24,62,106,I)
    cable(25,62,106,I)
    device(25,63,106,'inlet',I,'west',extra='export:1b,tap:1')
    put(26,62,106,'waxed_cut_copper')
    put(26,63,106,'create_new_age:basic_motor[facing=east]')
    # The visible maintenance hatch acts through the contact and vanilla redstone.
    # No kinetic NBT is written and the circuit works without an FE consumer.
    import night_range
    put(27,63,106,'create:clutch[axis=x,powered=false]')
    put(27,64,107,'waxed_cut_copper')
    put(26,64,106,'polished_tuff')
    put(28,64,106,'redstone_lamp')
    night_range.station(27,64,106,'trip',I,'north',mode=3,zone='"Кожух пресса"')
    put(27,64,105,'spruce_trapdoor[half=bottom,facing=north,open=false]')
    note(26,64,105,['← КОЖУХ','Открыт — стоп','Закрыт — пуск'],'north','white')
    put(28,63,106,'create:mechanical_press[facing=east]')
    put(28,61,106,'create:depot')
    put(29,62,109,'ochre_froglight')
    note(29,62,108,['ПРЕСС','Слиток на стол','Забери пластину'],'north')
    note(22,61,105,['ИНСТРУМЕНТ','В бочке ключ','и заготовки'],'north')
    note(24,61,104,['РУЧНОЙ РЕЗЕРВ','Отключи батарею','и крути'],'north')
    note(26,62,105,['ПРИВОД','FE → вращение','→ пресс'],'north')
    road(31,106,40,108)
    road(38,109,40,111)


def dynamos():
    # Build only on the dedicated integration copy with the two optional mods installed.
    fill(34,60,112,46,60,123,'deepslate_bricks')
    fill(36,60,114,45,60,121,'polished_tuff')
    for z in (112,122):
        for x in (35,45): lamp_post(x,z)
    for x in (39,40,42,43,44):
        fill(x,61,118,x,62,118,'deepslate_bricks')
        put(x,62,118,'polished_tuff')
    # A running stream provides actual mechanical work. Cut the clutch with the lever.
    fill(34,61,115,39,61,121,'stone_bricks')
    for x in (34,39): fill(x,62,115,x,62,121,'deepslate_bricks')
    for z in (115,121): fill(34,62,z,39,62,z,'polished_tuff')
    fill(35,62,116,38,62,116,'water')
    fill(35,63,118,38,63,118,'create:water_wheel[facing=east]')
    put(39,63,118,'create:shaft[axis=x]')
    put(40,63,117,'polished_andesite')
    put(40,62,117,'polished_andesite')
    put(40,61,117,'polished_andesite')
    put(40,63,116,'lever[face=wall,facing=north]')
    note(40,62,116,['МУФТА','Нажми рычаг','Проверь свет'],'north')
    for dy in range(-2,3):
        for dz in range(-2,3):
            if max(abs(dy),abs(dz))==2 and abs(dy)+abs(dz)<4:
                put(41,63+dy,118+dz,'create_new_age:layered_magnet')
    # Only the back of the stationary inlet touches the New Age brush assembly.
    # Bottom bus to the lamp and reserve. The return loop feeds a meter directly over the clutch.
    device(43,63,118,'inlet',face='east')
    for x in (43,44,45): cable(x,62,118)
    for y in (63,64): cable(45,y,118)
    for z in (119,120,121): cable(45,64,z)
    for x in (40,41,42,43,44): cable(x,64,121)
    for z in (119,120): cable(40,64,z)
    device(40,64,118,'meter')
    put(45,61,118,'polished_tuff')
    fill(46,61,118,46,63,118,'polished_tuff')
    device(46,64,118,'battery')
    device(45,64,117,'lamp',face='north')
    for x in (40,45):
        fill(x,61,121,x,63,121,'stripped_spruce_log')
        put(x,63,121,'waxed_cut_copper')
    fill(42,61,115,46,61,116,'polished_tuff')
    fill(42,61,114,46,61,114,'polished_tuff_stairs[facing=south]')
    put(42,62,118,'polished_tuff')
    note(42,62,117,['ВВОД FE','Лимит на шкале','Низ — отсечка'],'north')
    note(46,63,117,['РЕЗЕРВ','Проверь заряд','при остановке'],'north')
    put(42,63,118,'create_new_age:carbon_brushes[facing=east]')
    put(41,63,118,'create_new_age:generator_coil[axis=x]')
    put(40,63,118,'create:clutch[axis=x,powered=false]')


def landscape(industrial=False):
    road(26,133,141,137)
    road(74,126,78,143)
    road(38,123,40,134)
    for x in (33,48,59,85,96,109,124,134):
        lamp_post(x,132)
        lamp_post(x,138)
    for x,z,h in ((8,137,9),(15,129,12),(23,122,8),(30,118,9),(45,126,8),(60,130,6),(91,129,7),
                  (101,128,10),(109,120,13),(108,138,8),(116,130,13),(121,123,12),(149,130,10),
                  (155,134,11),(25,184,9),(50,164,12),(67,188,12),(102,185,10)):
        pine(x,z,h)
    # A little mock strongroom behind the separate guest lock. Its prize is just test stock.
    fill(94,61,116,98,63,120,'frostbases:concrete')
    fill(95,61,117,97,62,119,'air')
    fill(95,60,117,97,60,119,'polished_deepslate')
    put(96,61,116,'frostbases:lock[series=phineas,facing=north]{owner:[I;0,0,0,932],door:{code:1704}}')
    put(96,62,116,'frostbases:gate_leaf[facing=north,section=2,kind=lock,open=false]')
    put(96,63,118,'ochre_froglight')
    for x in (94,98):
        fill(x,61,116,x,63,116,'frostbases:steel')
        put(x,64,116,'lantern')
    note(96,63,115,['ЧУЖОЙ ЗАМОК','модуль или код'],'north')
    put(96,61,119,'barrel[facing=north]{Items:[{Slot:0b,id:"minecraft:gold_ingot",count:3},{Slot:1b,id:"frostbases:tuner",count:1}]}')
    cabin()
    hidden()
    bunker()
    mechanics()
    starter_bay()
    joinery()
    recovery_bay()
    import night_range
    night_range.outpost()
    if industrial:
        dynamos()
        press_room()
        night_range.honeyworks()



def fieldpack(industrial=False):
    """These travel links and pre-filled batteries exist only in this prepared save."""
    from workshop import instructions
    from pathlib import Path
    root=Path(__file__).resolve().parents[2]
    written=json.loads((root/'resources/data/frostbases/recipe/mechanics_journal.json').read_bytes())['result']['components']['minecraft:written_book_content']
    fieldbook='minecraft:written_book[minecraft:written_book_content='+json.dumps(written,ensure_ascii=False)+']'
    def title(s): return {"text":s+"\n\n","bold":True,"color":"dark_red"}
    def link(label,action):
        return {"text":label+"\n","color":"dark_blue","underlined":True,
                "clickEvent":{"action":"run_command","value":"/"+action}}
    pages=[
        ["",title("ПОЛИГОН"),"Выберите место\n\n",
         link("01  Зимовье","tp @s 26.5 61 143.5 0 -7"),
         link("02  Старый шлюз","tp @s 78.5 61 146.5 0 -4"),
         link("03  Бункер","tp @s 141 61 140 0 -6"),
         link("04  Чужой замок","tp @s 96.5 61 114.49 0 8"),
         link("05  Пробить стену","tp @s 66 61 119 0 3"),
         link("06  Мастерская","tp @s 71.75 61 62.65 2 0"),
         link("07  Привод Create","tp @s 42.5 61 113.5 18 -6") if industrial else link("07  Энергетика","tp @s 71 61 95 0 0"),
         link("08  Пора крутить","tp @s 121.5 61 88 0 2"),
         "\nЕщё места  →"],
        ["",title("ДВОР МЕХАНИКА"),
         link("Пусковой стенд","tp @s 126.5 61 44.1 0 2"),
         link("Ремонт депо","tp @s 134 61 101.5 0 1"),
         link("Рукоять","tp @s 118.5 61 89 0 4"),
         link("Три кнопки","tp @s 132.4 61 88 0 0"),
         link("Шесть отделок","tp @s 125.5 61 84 180 4"),
         link("Тайный зал","tp @s 153.5 61 82.4 0 5"),
         "\nДинамо — держите ПКМ.\nШлюз — потяните за кольцо изнутри."],
        ["",title("ВЫЗОВ В ДЕПО"),
         link("К воротам","tp @s 134 61 101.5 0 1"),
         "Пустая топка. Два разрыва. Зажгите обе лампы. Всё есть в бочке.\n\nПКМ медью по линии. Красные искры — обрыв, голубые — ток."],
        ["",title("ТАЙНЫЙ ЗАЛ"),
         "ПКМ по книжной полке в центре. Закройте по самой сдвинутой полке.\n\nВозьмите блоки из бочки. ПКМ по низу двери меняет оба ряда. ПКМ по верху — только верх."],
        ["",title("ТАЙНИК"),
         link("К золотому мечу","tp @s 157.33 61 84.28 0 0"),
         "Поверните меч к левым полкам. Зайдите внутрь.\n\nСвоя связь — пером по закрытому ходу и сразу пером по предмету в рамке. Снять связь можно в замке."],
        ["",title("СВОЙ РИТМ"),
         "Shift и ПКМ по проходу. Выберите стук. Снаружи нажмите по верху ↑ и низу ↓ в нужном порядке.\n\nЭто работает для своих и гостей с доступом. Изнутри хватит одного нажатия."],
        ["",title("ИНАТОРЫ"),
         link("К рукояти","tp @s 126.5 61 89.7 0 0"),
         "Нажмите маленькую красную кнопку на корпусе.\n\nИли покрутите рукоять.\n\n",
         link("Стенды трёх серий","tp @s 73 61 95 0 0"),
         link("Ворота и пульт","tp @s 73 61 108 0 0")],
        ["",title("МАШИННЫЙ ЗАЛ"),
         "ПКМ углём по топке. Пуск и стоп — рычагом. Осмотр — по корпусу.\n\nНа щите три ветки. Ввод FE слева меняет ток, справа включает линию."],
        ["",title("АВТОМАТ МУФТЫ"),
         "Подключите измеритель к сети рядом с муфтой. Нажмите под шкалой.\n\nПри 75% он выдаст красный сигнал. При 25% отпустит вал.\n\nРычаг стопора работает отдельно."],
        ["",title("01   ЗИМОВЬЕ"),
         "Уберите книгу. ПКМ по засову. Внутри найдите ядро и сейф.\n\nВыберите ОДНУ базу. ПКМ по ядру для регистрации, затем по сейфу.\n\nЭнергия для замка здесь не нужна."],
        ["",title("02   РУИНЫ"),
         "Ход в кладке.\nПКМ между опор.\n\nЗдесь нет топки. Сравните заряд днём и ночью.\n\n",
         link("К панелям","tp @s 80.5 74 161.5 0 18"),
         link("Ночь","time set midnight"),link("День","time set 3200")],
        ["",title("03   РУБЕЖ"),
         "Пульт слева от входа. Справа щит. Отключите на щите левую ветку ворот.\n\nДля выхода встаньте вплотную изнутри и нажмите ПКМ. Включите линию снова."],
        ["",title("04   СИГНАЛ"),
         "Возьмите модуль из второго слота. ПКМ по чужому замку. Вставьте модуль. Поворачивайте секции для прохода сигнала.\n\nПодсказка для кода на последней странице."],
        ["",title("05   РАЗЛОМ"),
         "Удерживайте ПКМ буром на стене. Отведите взгляд, чтобы прервать.\n\nПКМ клином оставит трещину. Shift и ПКМ железным слитком для ремонта.\n\nЗаряд бур берёт у батареи по ПКМ."],
        ["",title("СВОИ ЗАМКИ"),
         "Shift и ПКМ пустой рукой по двери для настроек. Возьмите чистый пропуск и выпустите его там же.\n\nКарта откроет одну дверь. При потере отзовите серию. Сейф остаётся закрыт."],
        ["",title("ПРАКТИКА"),
         "Код учебной двери\n1704\n\nВ инвентаре есть руководство по сети. Рецепты видны в EMI.\n\n",
         link("Выживание","gamemode survival @s"), link("Строительство","gamemode creative @s"),
         link("К турбинам","tp @s 71 61 95 0 0"),link("К дверям","tp @s 72 61 107 0 0")]
    ]
    if industrial:
        pages[1].insert(6,link("Пресс Create","tp @s 26.1 61 101.9 0 -3"))
        pages.insert(6,["",title("МЕДОВЫЙ НАСОС"),link("К рукояти","tp @s 104.1 61 48.08 5 -11"),
             "Мёд из бочки — в слив. Shift + ПКМ на колбе. Откройте вход.\n\nДержите ПКМ на рукояти. В колбе хватит места на три мерки."])
        pages.insert(6,["",title("ПРОКАТНЫЙ ЦЕХ"),link("К прессу","tp @s 26.1 61 101.9 0 -3"),
             "Откройте люк над валом. Концевик остановит муфту. Закройте люк.\n\nПКМ слитком по столу. Снимите пластину. Медь на вводе меняет поток."])
    import night_range
    pages=night_range.guide(title,link)+pages
    content=','.join("'"+json.dumps(s,ensure_ascii=False).replace('\\','\\\\')+"'" for s in pages)
    book='minecraft:written_book[minecraft:written_book_content={title:"Путеводитель по базам",author:"Frost War",pages:['+content+']}]'
    result=['tag @s add frostbases_playground','gamemode creative @s','tp @s 126.47 61 44.1 0 2',
            'spawnpoint @s 126 61 44 0']
    for slot,item in enumerate((None,'frostbases:tuner','frostbases:drill[minecraft:custom_data={charge:6000,capacity:6000}]',
            'frostbases:wedge 8','minecraft:iron_ingot 18','minecraft:coal 32','frostbases:pass','minecraft:iron_pickaxe',book)):
        if item: result.append(f'item replace entity @s hotbar.{slot} with '+item)
    for slot,item in enumerate((instructions(),'minecraft:shears','minecraft:diamond_pickaxe',fieldbook,
            'frostbases:finder[minecraft:custom_data={fe:1600}]','minecraft:brush','minecraft:copper_ingot 8','frostbases:inlet','frostbases:call')):
        result.append(f'item replace entity @s inventory.{slot} with '+item)
    for i,kind in enumerate(('cable','cell','generator','lamp','crank','wind','solar','distributor','meter')):
        style=series[(i//3)%3]
        item=f'frostbases:{kind}[minecraft:block_state={{series:"{style}"}},minecraft:custom_model_data={series.index(style)+1}]'
        result.append(f'item replace entity @s inventory.{9+i} with '+item+(' 64' if kind=='cable' else ''))
    result+=['tellraw @s {"text":"Идите к посту • 1  Рука     9  Путеводитель","color":"gold"}']
    return result
