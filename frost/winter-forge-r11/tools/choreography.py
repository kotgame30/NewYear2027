"""Animation curves for the winter workshop. All rotations below are authored in degrees.
The client interpolates the six rigid Minecraft parts and only renders the item attached to its hand.
A contact key at one half of the source clip lets Better Combat rescale the windup and recovery.
"""
from math import radians
from dataclasses import dataclass

@dataclass(frozen=True)
class Motion:
    cat:str
    reach:float
    grip:str
    strikes:tuple
    tempo:float # percentage spent winding up
    arc:float   # shoulder turn in degrees
    slope:float # vertical drop over a side stroke
    stance:float

# Direction, multiplier and hit arc. Do not reuse the R11 skill signatures for basic attacks.
arms={
 1: Motion("dagger",-.33,"",(("right",.95,93),("lift",1.01,53),("stab",1.14,0)),.48,43,43,-5),
 3: Motion("cutlass",0,"",(("right",1,108),("left",.96,110),("high",1.14,40)),.55,55,18,-2),
 4: Motion("rapier",.18,"",(("stab",1,0),("left",.9,69),("pierce",1.16,0)),.49,42,-14,8),
 6: Motion("claymore",.25,"sword",(("right",.95,135),("left",.96,134),("slam",1.24,57)),.76,67,47,10),
 8: Motion("spear",.87,"polearm",(("stab",1,0),("pierce",1.04,0)),.57,31,11,-7),
 9: Motion("mace",-.15,"",(("right",.95,103),("high",1.16,48)),.62,48,37,5),
 11:Motion("sword",-.1,"",(("right",.98,107),("lift",1.03,89),("left",1.02,108)),.49,51,27,6),
 12:Motion("dagger",-.31,"",(("stab",1,0),("right",.94,96),("left",1.03,84)),.47,47,-21,-8),
 13:Motion("sword",0,"",(("lift",.94,80),("left",1.01,126),("stab",1.13,0)),.6,58,14,0),
 14:Motion("mace",-.06,"",(("high",1.08,48),("right",.97,113),("slam",1.16,62)),.68,60,54,10),
 15:Motion("halberd",.66,"polearm",(("slam",1.09,53),("pierce",.99,0),("right",1.06,127)),.69,57,34,4),
 16:Motion("staff",.25,"staff",(("left",.93,121),("stab",1,0),("right",1.07,123)),.54,48,-34,-9),
 17:Motion("wand",-.36,"",(("lift",1,62),("pierce",1,0)),.53,39,12,-2),
 18:Motion("scythe",.5,"scythe",(("right",1,148),("left",1.06,142)),.67,72,17,5),
 19:Motion("claymore",.27,"sword",(("right",.97,124),("lift",1,116),("slam",1.19,68)),.71,60,22,-4),
 22:Motion("sword",-.1,"",(("left",.98,104),("right",1.03,112),("lift",1.02,85)),.49,53,-31,-3)
}
def pose(c,kind,j,i):
    # A relaxed guard, wind-up and anticipated turn, accelerating to a single contact pose,
    # then a short overshoot before the arms settle. Torso pitch and wrist turn lead the blade.
    attack=(0,.48,1,.64,.0,.58,1,.63,.24,0)[j]
    back=(.05,.44,1,.53,0,-.52,-.96,-.73,-.31,-.01)[j]
    reach=(0,.15,.25,.61,1,.86,.54,.32,.11,0)[j]
    advance=(0,-.06,-.18,.06,.37,.49,.58,.46,.17,0)[j]
    heavy=bool(c.grip)
    sign=-1 if kind=="left" else 1
    swivel=-sign*c.arc*back
    lean=advance*16+reach*3
    bank=sign*(-4*attack-3*back)
    hand=-49+c.stance if heavy else -34+c.stance
    side=-24 if heavy else -11
    item=-48 if heavy else -22
    itemyaw=-side
    cant=0
    two=heavy
    if kind in ('right','left','lift'):
        slope=-59 if kind=='lift' else c.slope
        hand+=(-35 if heavy else -51)*reach-back*slope*.52-attack*(16 if heavy else 23)
        side-=back*sign*(11 if heavy else 38)
        item+=-reach*12-attack*(9 if heavy else 16)-slope*.15*back
        itemyaw-=back*sign*(16 if heavy else 5)
        cant=sign*(17 if heavy else 44)*reach+back*.11*slope
        if kind=='lift':bank-=6*reach
    elif kind in ('slam','high'):
        high=kind=='slam'
        swipe=(0,.51,1,.67,.39,.066,-.07,-.04,0,0)[j]
        swivel*=.22 if high else .48
        bank=6*reach-5*attack
        lean=advance*24-8*swipe
        hand+=(-122 if high else -114)*swipe+reach*(-4 if heavy else -12)
        side+=back*(7 if heavy else -8)
        item+=33*swipe-34*reach
        itemyaw=-side-9*back
        cant=-8*attack+4*reach
    else:
        high=kind=='pierce'
        lean=23*advance+7*reach
        swivel*=.35 if heavy else .61
        bank=(-5 if high else 6)*reach
        hand+=(-45 if heavy else -56)*reach+(-3 if high else 6)*attack+(7 if high else -6)*back
        side-=back*(5 if heavy else 12)
        item+=(-90-item)*(.99*reach+attack*.39)+attack*6
        itemyaw=-side+back*8
        cant=(9 if high else -12)*reach
    body={
        'torso':(lean,swivel,bank),
        'head':(-lean*.48,-swivel*.73,-bank*.63),
        'rightArm':(hand,side,-2.5 if two else -6+back*sign*12),
        'rightItem':(item,itemyaw,cant),
        'rightLeg':(-lean*.67-7*attack,12-.63*swivel,-5.5),
        'leftLeg':(lean*.53+8*attack,-12-.64*swivel,5.5)
    }
    # For single-handed weapons the free arm belongs to the shield or other off-hand item.
    if heavy:
        # A long haft must travel with the line between the two wrists. Leading the
        # forward shoulder lets the arms extend without putting the shaft through the chest.
        rear=i==8
        a,b=idle[i]
        s=1 if rear else -1
        power=(0,.33,.62,.85,1,.97,.84,.6,.23,0)[j]
        def between(v,e,f=power):return v+(e-v)*f
        def tween(arm,end):return tuple(between(x,y) for x,y in zip(arm,end))
        pitch=-78 if i!=19 else -75
        if kind in ('stab','pierce'):
            rot=s*between(58,79,reach)
            pitch+=(-7 if kind=='pierce' else 1)+back*15
            lo,hi=(pitch-2,-22,-3),(pitch+1,23,3)
        elif kind=='slam':
            rot=-42-26*reach
            pitch-=52*swipe-29*reach
            lo,hi=(pitch-14*swipe,-24,-4),(pitch+35*swipe+4,35,3.8)
        else:
            rot=-65+sign*74*back
            pitch+=(-17 if kind=='lift' else 15)*back+(.2 if i==18 else 7)
            lo,hi=(pitch-1,-23-7*back*sign,-4),(pitch,25-7*back*sign,4)
        body['rightArm']=tween(a,lo)
        body['leftArm']=tween(b,hi)
        body['torso']=(lean,-rot*power,bank)
        body['head']=(-lean*.48,rot*power*.88,-bank*.63)
    return {p:{a:round(radians(v),5)for a,v in zip(('pitch','yaw','roll'),rot)}for p,rot in body.items()}

def animate(c,kind,name,i):
    keytimes=(1,5,9,11,12,13,16,19,22,24)
    moves=[]
    for j,k in enumerate(keytimes):
        ease=('LINEAR' if 3<=j<=4 else 'EASEINQUAD' if j==2 else 'EASEOUTSINE' if j==5 else 'EASEINOUTSINE')
        moves.append(dict(tick=k,easing=ease,turn=0,**pose(c,kind,j,i)))
    return dict(name=name,author='Winter Forge • R11',emote=dict(isLoop=False,returnTick=0,
        beginTick=2,endTick=24,stopTick=29,degrees=False,moves=moves))

# Each neutral stance has a low wrist and a high wrist, with clear room between the
# shaft, the chin and the chest. Angles are in the body frame so crouch and look still work.
idle={
    6:((-84,-24,-4),(-49,48,5)),
    8:((-43,-43,-4),(-72,38,5)),
    15:((-80,-26,-5),(-43,44,3)),
    16:((-75,-18,-4),(-41,43,3)),
    18:((-76,-24,-5),(-41,45,6)),
    19:((-73,-30,-3),(-48,37,4))
}
def stance(i,name):
    moves=[]
    for f,height in ((1,0),(19,1),(39,-1),(57,0)):
        raw={'rightArm':idle[i][0],'leftArm':idle[i][1],'rightItem':(-38,17,0)}
        pose={part:{axis:round(radians(v+(height if axis=='pitch' else 0)),5)for axis,v in zip(('pitch','yaw','roll'),rot)}
              for part,rot in raw.items()}
        moves.append(dict(tick=f,easing='EASEINOUTSINE',turn=0,**pose))
    return dict(name=name,author='Winter Forge',emote=dict(isLoop=True,returnTick=1,
        beginTick=1,endTick=56,stopTick=58,degrees=False,moves=moves))

def choreograph(i,key,assets,dump):
    c=arms[i]
    attr=dict(range_bonus=c.reach,two_handed=bool(c.grip),category=c.cat,attacks=[])
    if i in idle:
        stance_key='rest_'+key
        attr['pose']='frosteye:'+stance_key
        assets['assets/frosteye/player_animations/'+stance_key+'.json']=dump(stance(i,stance_key))
    for j,(kind,mul,span) in enumerate(c.strikes):
        name='forge_'+key+'_'+kind
        hook='assets/frosteye/player_animations/'+name+'.json'
        assert hook not in assets
        assets[hook]=dump(animate(c,kind,name,i))
        vert=kind in ('high','slam')
        s={'cutlass':'sword_slash','claymore':'claymore_slam' if vert else 'claymore_swing',
           'dagger':'dagger_slash','sword':'sword_slash','rapier':'rapier_stab' if not span else 'rapier_slash',
           'mace':'mace_slam' if vert else 'mace_slash','spear':'spear_stab','halberd':'spear_stab' if not span else 'glaive_slash_slow',
           'wand':'wand_swing','scythe':'scythe_slash','staff':'staff_slam' if vert else 'staff_slash'}[c.cat]
        attr['attacks'].append(dict(hitbox='FORWARD_BOX' if not span else 'VERTICAL_PLANE' if vert else 'HORIZONTAL_PLANE',
            damage_multiplier=mul,angle=span,upswing=round(c.tempo+(.042 if vert else -.024 if j==1 else 0),3),
            animation='frosteye:'+name,swing_sound=dict(id='bettercombat:'+s,pitch=round(1.165-.29*c.tempo-.07*vert+.03*j,2))))
    assets['data/frosteye/weapon_attributes/'+key+'.json']=dump(dict(attributes=attr))
