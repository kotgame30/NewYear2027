"""Workshop-specific decay and the last notes left by the craftspeople."""
notes=[
 ['Клещи у горна.','Уголь под снегом.','Вернусь, когда','утихнет ветер.'],
 ['Три капли','на ночь.','На четвёртой','снятся волки.'],
 ['Цель на гребне.','Бери чуть ниже.','Ветер с рассвета','тянет к реке.'],
 ['Утром следов','было три.','К дому вернулся','один.'],
 ['Лису не тронь.','Она первой','слышит треск','подо льдом.'],
 ['Латунь береги.','Последний ящик','унесли в метель.','Осечка на пятой.'],
 ['Синее стекло','не отогревать.','Образцы внизу.','Держать во льду.'],
 ['На перевале','снова заносы.','Подков хватит','на одну упряжь.'],
 ['Полынь сушить','у самой крыши.','Если потемнеет,','сожги всю вязку.'],
 ['Угли не вороши.','Под золой лежит','обруч от старого','колокола.'],
 ['Силок был пуст.','Кто-то аккуратно','развязал узел','и оставил мох.'],
 ['Затвор заедает.','Не дави сильней.','Пружину ищи','под верстаком.']]
def age(h):
    from hearth import state,stairs,slab,log,leaves,trap,snow,candle,rect,line
    p=h.p;t=h.t;v=h.v;d=h.d;w=h.w
    # Weathered shop marks occupy a single supported face beside the entrance.
    # An open workshop never requires breaking a block to get inside.
    a=-1 if t=='forge'and v!=1 else 1
    if t=='hunt':a=-1 if v==2 else 1
    if t=='herbs':a=1 if v!=1 else -1
    if t=='rifle':a=-1
    if t=='forge':
        x=5*a
        p(x,3,5,state('red_wall_banner',facing='south'))
        p(x,2,5,'air')
    elif t=='herbs':
        x=a*4
        p(x,3,5,state('purple_wall_banner',facing='south'))
        p(x,2,5,'air')
    elif t=='hunt':
        p(-4,3,4,state('green_wall_banner',facing='south'))
        p(-4,2,4,'air')
    else:
        p(-5,3,5,state('cyan_wall_banner',facing='south'))
        p(-5,2,5,'air')
    # The same sign is not repeated in different houses.
    if t=='herbs':
        p(-1,3,-4,'spruce_planks')
        p(-1,3,-3,state('birch_wall_sign',facing='south'))
    elif t=='hunt':
        p(0,2,-3,'spruce_planks')
        p(0,2,-2,state('birch_wall_sign',facing='south'))
        p(-1,2,-2,'lantern')
    else:
        p(0,3,-4,'spruce_planks')
        p(0,3,-3,state('birch_wall_sign',facing='south'))
    if v==0:
        # Windows burst outwards. A shutter is still clinging to one nail.
        s=-1 if t in ('forge','rifle')else 1
        p(s*2,2,d,'air')
        if t=='forge':
            p(-3,3,d,'cobweb')
            p(-4,3,d,'air')
            p(2,7,d,'air')
            p(-1,4,6,slab('waxed_weathered_cut_copper',True))
            p(0,4,6,'air')
        if t=='herbs':
            p(2,3,d,'cobweb')
            p(3,3,d+1,trap('spruce','south'))
            p(-2,3,5,'hanging_roots')
            p(-2,4,5,leaves('azalea'))
            p(-3,4,5,leaves('spruce'))
        if t=='rifle':
            p(-3,3,d+1,'air')
            p(-3,2,d,'cobweb')
            p(-4,2,d,'air')
            p(3,2,d,'air')
            p(-4,4,5,'air');p(-3,4,5,slab('waxed_weathered_cut_copper',True))
        if t=='hunt':
            p(3,2,3,'cobweb')
            p(3,2,4,trap('spruce','south'))
            p(-3,3,4,'air')
            p(2,1,4,'mossy_cobblestone')
        if h.at(-w+1,1,-d+2)=='air':p(-w+1,1,-d+2,snow(2))
    if v==1:
        # The wind sheared away the forward corner and drove snow inside.
        for j in (2,3):
            p(j,2,d,'air');p(j,3,d,'air' if t!='hunt'else log('spruce','x'))
            p(j,2,d+1,snow(4) if j==2 else 'air')
        p(3,2,d,'cobweb')
        p(2,1,d,'mossy_cobblestone');p(2,2,d,snow(3))
        p(3,1,d+1,slab('mossy_cobblestone'))
        p(2,1,d-1,'snow_block');p(2,2,d-1,snow(2))
        if t=='forge':
            for j in range(2,5):
                p(j,4,6,'air')
                p(j,5,5,'air')
            p(3,3,6,'air');p(3,3,5,'cobweb')
            p(4,3,6,'air');p(4,2,6,'air')
            p(4,2,5,snow(3));p(4,1,5,'tuff_bricks')
            p(2,3,5,'iron_bars')
        if t=='rifle':
            for x in (2,3,4):
                p(x,4,5,'air')
            p(3,4,4,'air');p(4,4,4,'stripped_spruce_log')
            p(4,3,5,'cobweb')
            p(4,3,4,trap('dark_oak','south'))
            p(2,3,4,'iron_bars')
        if t=='herbs':
            p(2,4,5,'air')
            p(3,4,5,'air')
            p(2,3,4,'light_blue_stained_glass')
            p(3,3,4,'cobweb')
            p(2,5,5,'air')
        if t in ('herbs','hunt'):
            # Slab-lined root cellar, carved only in solid stone or dirt.
            for x,z in rect(-2,2,-2,2):
                rim=max(abs(x),abs(z))==2
                p(x,-4,z,h.pick(['cobblestone','tuff','gravel','stone_bricks']))
                for y in range(-3,0):
                    p(x,y,z,h.pick(['tuff','mossy_cobblestone','stone_bricks','cracked_stone_bricks'])if rim else'air')
            p(-1,1,1,'air')
            p(-1,0,1,trap('spruce','north',False,True))
            for y in range(-3,0):p(-1,y,1,state('ladder',facing='north'))
            p(1,-3,1,'blue_ice' if t=='herbs'else 'hay_block')
            p(1,-2,1,'soul_lantern'if t=='herbs'else'lantern')
            p(-1,-1,-1,'cobweb')
            p(-1,-3,-1,'packed_ice'if t=='herbs'else 'spruce_planks')
            h.cache(1,-3,-1,'west')
    if v==2:
        # One missing section of roof. Slumped boards and the remains of a trestle lie underneath.
        if t=='forge':
            for x in (-4,-3,-2):
                p(x,4,5,'air');p(x,5,5,'air')
                p(x,4,6,'air')
            p(-4,3,6,'air');p(-4,2,6,'air')
            p(-3,3,6,'air');p(-3,3,5,'cobweb')
            p(-4,2,4,'air');p(-3,2,4,'air')
            p(-3,2,5,trap('spruce','south'))
            p(-4,3,4,log('dark_oak','x'))
            p(3,11,4,'air');p(3,10,4,'air')
            p(4,9,4,'air');p(3,9,4,'cobblestone')
        elif t=='herbs':
            for x in (-3,-2):
                p(x,3,4,'air')
                p(x,4,5,leaves('azalea'))
            p(-2,3,5,leaves('flowering_azalea'))
            p(-3,3,5,'hanging_roots')
            p(-3,2,4,leaves('azalea'));p(-2,2,4,'air')
            p(-2,2,5,'flower_pot')
            p(4,2,4,'mossy_cobblestone')
            for k in (3,4):p(-5,2,k,leaves())
        elif t=='hunt':
            p(2,6,4,'air');p(2,5,4,'air')
            p(1,6,4,'air')
            p(2,2,3,'cobweb')
            p(3,2,3,'air');p(3,2,4,trap('dark_oak','south'))
            p(3,3,4,'air')
            for z in (1,2):
                p(3,5,z,'air');p(3,6,z,'air');p(3,4,z,'air')
        else:
            p(0,5,7,'air');p(0,4,7,'air');p(0,3,7,'air')
            p(1,4,6,'air');p(0,4,6,'lantern')
            p(-4,3,5,'air');p(-3,2,4,'cobweb');p(-4,2,4,'air')
            p(-4,3,4,log('spruce','x'))
            p(3,2,4,trap('dark_oak','south'))
            p(4,2,4,'air')
            p(2,3,5,'cobweb')
    if t=='rifle':
        for x in line(-5,5):
            if h.at(x,5,5)=='snow':p(x,5,5,'air')
    # Avoid a cubic ridge across the threshold on the higher side of a slope.
    for x,z in rect(-2,2,d+2,7):
        if h.H[x,z]>0 and h.at(x,1,z)=='ground':
            h.ground(x,z,0,'coarse_dirt')
            if x:p(x,1,z,snow(2))
