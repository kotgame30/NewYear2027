"""An alternative way into the SAME strongroom. One-time yard geometry.
All signalling, protection, filling, pairing and motion are done by the mod.
The gallery roof and the existing evacuation ladder remain independent.
"""
from ranges import N,B,I
from street13 import door, notice, bench_box, wall_wire, enamel


def add(h):
    p,f=h.put,h.fill
    brick,stone,trim='deepslate_bricks','polished_tuff','polished_deepslate'
    green,orange='waxed_oxidized_cut_copper','waxed_cut_copper'
    oak,plank='stripped_spruce_log','spruce_planks'
    # Sheltered intake, a little works hoist built against the snowy bank.
    # x=13 is the through line. Do not clear the neighbouring cottage at z=25.
    f(9,61,26,17,68,31,'air')
    f(10,60,26,16,60,31,trim)
    f(11,60,27,15,60,30,plank)
    for x in (10,16):
        for z in (26,31):
            f(x,61,z,x,64,z,oak)
            p(x,61,z,'polished_tuff')
            p(x,64,z,orange)
        f(x,61,27,x,61,30,brick)
        f(x,62,27,x,63,30,'iron_bars')
        f(x,64,27,x,64,30,'spruce_log[axis=z]')
    f(11,61,31,15,63,31,brick)
    f(11,62,31,15,63,31,green)
    f(11,61,26,15,64,26,stone)
    f(10,65,26,16,65,31,'spruce_planks')
    for x in (9,17):
        f(x,64,26,x,64,31,'spruce_stairs[facing='+('east' if x==9 else 'west')+']')
    f(10,66,26,16,66,31,'snow')
    for x in (10,12,14,16):p(x,65,31,orange)
    f(11,64,31,15,64,31,'spruce_log[axis=x]')
    f(11,61,31,12,63,31,'air')
    for x in (11,15):p(x,64,29,'lantern[hanging=true]')
    f(14,61,29,14,62,30,'spruce_fence')
    f(12,61,29,12,61,30,'spruce_fence')
    f(15,61,27,15,62,28,plank)
    p(13,63,26,green)
    notice(h,13,63,27,'СПУСК  № 2',('Под склоном','тёмный ход','к сейфу'),'south','yellow')
    notice(h,13,62,27,'ИДЁШЬ ВПЕРВЫЕ?',('Поменяй роль','жетоном. Слушай','каждый щелчок.'),'south')
    bench_box(h,15,61,29,['frostbases:cutters','frostbases:spanner','frostbases:tester',('red_dye',8),('@cable',8),'@cell','@shove','@paint_jet','@cut_gate',('@drop_floor',2),'@tines'],'west')
    p(15,62,29,'lantern')
    p(11,61,27,'barrel[facing=south]')
    p(11,62,27,'spruce_slab')
    # Shaft and landing. A light is recessed every third step.
    f(8,49,8,18,56,30,brick)
    f(12,51,28,14,54,29,'air')
    f(13,51,29,13,60,29,'air')
    f(13,51,30,13,60,30,'polished_tuff')
    f(13,51,29,13,60,29,'ladder[facing=north]')
    for y in (54,57,60):p(14,y,29,'sea_lantern')
    f(11,50,27,15,50,29,stone)
    p(13,50,29,orange)
    for x in (12,14):f(x,51,27,x,54,27,oak)
    p(13,53,27,'stripped_spruce_log[axis=x]')
    p(13,54,27,'sea_lantern')
    p(13,54,28,'waxed_exposed_cut_copper')
    p(13,53,28,'lantern[hanging=true]')
    for x in (12,14):
        p(x,51,27,trim)
        p(x,53,27,'waxed_chiseled_copper')
        p(x,54,28,'stripped_spruce_log[axis=x]')
    door(h,13,27,side='south',y=51)
    p(11,52,29,orange)
    notice(h,12,52,29,'ПРОХОДНАЯ',('← К двери','К лестнице →'),'east','yellow')
    # A narrow transverse spray and a recessed foot wash in the side aisle.
    f(11,50,9,16,50,26,stone)
    f(13,51,9,13,54,26,'air')
    f(13,51,23,15,54,26,'air')
    f(12,51,23,12,53,26,green)
    f(13,50,18,13,50,26,plank)
    for z in (23,26):
        f(12,51,z,12,54,z,oak)
        f(15,51,z,15,53,z,oak)
        f(12,54,z,15,54,z,'spruce_log[axis=x]')
    p(14,53,26,'lantern[hanging=true]')
    p(14,51,25,'spruce_stairs[facing=east]')
    p(15,51,25,'chiseled_tuff_bricks')
    f(15,52,25,15,53,25,'waxed_oxidized_cut_copper')
    p(15,52,26,'stripped_spruce_log')
    p(14,55,24,'sea_lantern')
    p(15,49,24,'sea_lantern')
    p(14,50,24,'waxed_oxidized_cut_copper')
    p(15,53,24,'waxed_oxidized_copper_grate')
    p(15,54,24,'sea_lantern')
    p(15,50,24,'water')
    notice(h,15,52,24,'УМЫВАЛЬНИК',('Встань в воду.','Краска с обуви','смоется.'),'north','light_blue')
    p(12,52,25,'waxed_chiseled_copper')
    p(12,53,25,'waxed_weathered_copper_grate')
    p(11,53,25,'sea_lantern')
    # First two panels open into a real cellar. No invisible teleporter,
    # no claims beyond the home and no fuel under the drop.
    f(12,49,19,14,55,22,brick)
    f(13,51,19,13,54,22,'air')
    f(13,50,19,13,50,22,plank)
    for x in (12,14):
        f(x,51,19,x,51,22,oak)
        f(x,52,19,x,53,22,'tuff_bricks')
        f(x,54,19,x,54,22,'spruce_log[axis=z]')
    f(13,55,19,13,55,22,orange)
    p(13,55,21,'sea_lantern')
    f(12,46,19,15,49,23,stone)
    f(13,47,20,14,49,22,'air')
    f(13,46,20,14,46,22,'spruce_planks')
    for z in (20,22):
        p(12,48,z,'sea_lantern')
        p(12,49,z,orange)
    p(14,47,22,'spruce_stairs[facing=south]')
    p(14,48,22,'air')
    notice(h,14,48,21,'ВВЕРХ',('Придержи пол','рукой или лезь','по скобам →'),'west','yellow')
    p(14,50,20,'air')
    f(14,51,20,14,53,20,'air')
    f(14,47,19,14,52,19,green)
    f(14,47,20,14,50,20,'ladder[facing=south]')
    p(14,54,20,'sea_lantern')
    # One clear stripe along the escape ladder, readable from below.
    for y in (47,49,51,53):
        p(15,y,20,'waxed_cut_copper')
    p(15,48,20,'ochre_froglight')
    p(15,50,20,'waxed_chiseled_copper')
    # Bridge, bars, blades. The ram has a one-block-wide landing.
    for z in (10,13,17,18):
        for x in (12,14):
            f(x,51,z,x,54,z,trim)
            p(x,52,z,'chiseled_deepslate')
            p(x,53,z,orange)
        p(13,54,z,oak+'[axis=x]')
    f(13,50,13,13,50,17,'dark_oak_planks')
    for z in (11,15,19):p(13,55,z,'sea_lantern')
    p(13,53,18,'waxed_weathered_copper_grate')
    p(13,54,18,'sea_lantern')
    for z in (14,16):
        f(12,51,z,12,53,z,'waxed_exposed_cut_copper')
        p(12,52,z,'waxed_exposed_copper_grate')
        p(11,52,z,'sea_lantern')
    f(12,52,15,12,54,15,'polished_blackstone_bricks')
    f(14,49,14,15,53,16,'air')
    f(14,48,14,15,48,16,green)
    f(15,49,14,15,50,14,trim)
    f(14,54,14,15,54,16,'iron_bars')
    p(14,55,15,'sea_lantern')
    p(15,49,16,'polished_tuff_stairs[facing=east]')
    p(16,49,16,stone)
    p(16,50,16,'polished_tuff_stairs[facing=east]')
    # Alternative route. One exposed coupling at the source, enough
    # materials to repair it afterwards. Rejoin before the final bend.
    f(16,51,11,16,53,24,'air')
    f(14,51,11,15,53,12,'air')
    for z in (12,14,18,20,24):
        p(16,54,z,'sea_lantern')
        for x in (15,17):p(x,53,z,green)
    for z in (13,17,19,23):
        p(16,50,z,'waxed_oxidized_cut_copper')
        p(17,52,z,'chiseled_deepslate')
    p(13,50,12,'yellow_concrete')
    p(14,50,11,'waxed_cut_copper')
    p(12,51,11,orange)
    p(12,52,11,'chiseled_deepslate')
    f(9,51,9,13,54,10,'air')
    f(9,50,9,13,50,10,'polished_andesite')
    f(9,55,9,13,55,10,trim)
    p(11,55,10,'sea_lantern')
    p(9,51,9,'barrel[facing=south]')
    p(9,52,9,'lantern')
    p(10,51,9,'spruce_stairs[facing=north]')
    notice(h,12,52,9,'ХРАНИЛИЩЕ',('Лестница слева','Вверху люк'),'south','yellow')
    # Five stairs meet the old gallery ABOVE its ceiling. The upper lid
    # opens by a real handle in front of the already existing safe.
    for i in range(5):
        z=11+i
        top=51+i
        # A player spans two treads. Leave headroom over the previous
        # half step as well, including on the way back down.
        f(9,top,z,9,top+4,z,'air')
        p(9,top,z,'polished_tuff_stairs[facing=south]')
        p(10,top+1,z,orange if i%2 else 'sea_lantern')
        p(8,top+1,z,green)
        p(8,top+2,z,'waxed_weathered_copper_grate')
        p(7,top+2,z,'ochre_froglight' if not i%2 else trim)
        p(10,top+2,z,'spruce_log[axis=z]')
        p(9,top+4,z,'tuff_brick_slab[type=top]')
    # The upper landing is two blocks wide. Leave the existing cable at
    # (6,59,14) in its original ceiling, including its buried connection.
    f(6,55,14,8,55,15,trim)
    f(6,56,14,8,58,15,'air')
    for x in (6,7,8):
        p(x,56,13,green)
        p(x,57,13,'waxed_chiseled_copper' if x!=7 else 'ochre_froglight')
        p(x,58,13,trim)
    # The ladder and open wooden lid face the same way. Climbing forward
    # steps into free space in front of the safe, away from the rear barrel.
    f(6,56,16,6,59,16,'polished_deepslate')
    f(6,56,15,6,59,15,'ladder[facing=north]')
    p(6,60,15,'spruce_trapdoor[half=top,facing=north,open=false]')
    p(8,59,15,'sea_lantern')
    for x in (7,8):
        p(x,56,16,green)
        p(x,57,16,oak)
        p(x,58,16,brick)
    for y in range(56,60):
        p(5,y,15,orange if y%2==0 else 'waxed_chiseled_copper')
    p(6,58,16,'ochre_froglight')
    p(6,57,16,trim)
    p(7,58,15,'lantern[hanging=true]')
    p(7,59,15,'waxed_cut_copper')
    # Sealed cable under the walkway, one exposed coupling by the battery.
    def wire(x,y,z,skin=stone):
        wall_wire(h,x,y,z,N,skin)
    h.kit(17,51,21,'battery',N,'west',407000)
    # The service joint must expose TWO bare arms. Insulating the
    # adjacent hidden cable as an intruder would be correctly refused.
    f(15,51,22,16,53,23,'air')
    for z in (22,23):
        h.cable(17,51,z)
        p(17,52,z,'yellow_terracotta' if z==22 else trim)
        p(18,51,z,'waxed_chiseled_copper')
        p(15,54,z,green)
        p(16,54,z,'ochre_froglight')
        p(16,53,z,'waxed_exposed_copper_grate')
        p(14,52,z,green)
    p(17,50,22,trim)
    p(15,51,21,oak)
    p(15,53,21,orange)
    bench_box(h,15,52,21,['frostbases:cutters','frostbases:tester'],'south')
    notice(h,16,52,22,'РУБЕЖ № 2',('Два кабеля.','Разомкни стык','кусачками ↓'),'west','yellow')
    notice(h,16,52,23,'ИНСТРУМЕНТ',('Кусачки в бочке','слева. Держи','ПКМ на стыке.'),'west')
    for x in range(11,18):wire(x,50,23,plank if x==13 else stone)
    for z in range(11,26):
        if z!=23:wire(11,50,z)
    for z in (21,22):wire(12,50,z,oak)
    for z in (18,11):
        wire(12,50,z)
        wire(13,50,z,plank if z==18 else stone)
    for z in (25,15):wire(11,51,z,trim)
    for x,y,z in ((12,51,25),(13,50,22),(13,50,21),(13,51,18),(13,52,18),(12,51,15),(13,51,11)):
        p(x,y,z,'air')
    # Shelf visible from the bend at the back of the existing gun shop.
    p(10,61,31,'waxed_oxidized_cut_copper')
    p(10,62,30,'waxed_oxidized_cut_copper')
    notice(h,11,62,30,'ВТОРОЙ СПУСК',('К старому сейфу','через проходную'),'east','yellow')
    p(12,63,31,'spruce_log[axis=x]')
    notice(h,12,63,32,'ПРОХОДНАЯ',('К сейфу','через подвал'),'south','yellow')
