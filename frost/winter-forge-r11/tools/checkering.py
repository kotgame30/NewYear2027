"""Original frostwork decoration for the three TaCZ firearms. All measures are in the display rig's local units."""
from metal import *
IRIS=0x9fe5ff
POLAR=0xd6f7ff
RUST=0xa65b30
WALNUT=0x5f322f
IRON=0x273342
FEATHER=0xd0dbdf
GILT=0xe6b564
BRASS=0xc99741

def caliber(u):
    # Scallops, ivory panels and a seven-station cylinder with independently moving rear ratchet.
    u.part('core')
    u.bar((-2.08,2.1),(-1.38,1.42),.59,2.49,WALNUT)
    u.box(-.87,3.98,1.97,1.38,2.61,0x44333a,bv=.109)
    u.box(-1.34,4.22,.71,.73,2.73,GOLD,r=24)
    u.pin(-1.39,3.07,.91,2.96,FEATHER)
    u.pin(-.42,1.76,.7,2.86,GILT)
    u.box(-2.01,2.92,.17,.89,2.47,SLATE,r=-21)
    for k in range(5):u.box(-1.42+k*.29,4.48,.134,.41,2.66,COPPER,r=-22)
    # Wood bridle, mother of pearl inlay on both grip plates.
    u.box(-.7,-1.15,1.47,3.29,2.14,0xede0b9,r=-17,bv=.141)
    for j in range(4):u.box(-1.46+j*.19,-2.36+j*.63,.25,.71,2.19,0xc0864e,r=-52)
    u.circle(-.57,-1.29,.89,.17,2.31,GOLD,n=8)
    u.gem(-.57,-1.29,.66,2.44,0xf5bd69)
    u.pin(-1.09,-2.44,.52,2.23,BRONZE)
    u.box(-1.31,-3.84,2.56,.19,2.33,GILT,r=-8)
    u.bar((.79,.98),(2.8,1.09),.18,1.38,BRASS)
    u.pin(3.21,1.62,.49,2.54,SLATE)
    u.path([(4.18,1.11),(5.4,1.49),(5.93,2.4)],.45,2.61,GILT)
    # A tall top rib with inset dark channel. Keep the iron-sight path clear.
    for sign in (-1,1):
        u.box(6.11,5.14,10.81,.28,.31,0xc17b42,.73*sign)
        u.box(6.28,5.27,8.52,.11,.21,SUN,.73*sign)
    u.box(5.83,5.21,10.72,.22,.91,0x2a3446)
    u.box(6.16,4.63,.93,.92,2.26,BRONZE,r=-11,bv=.08)
    u.tube(11.62,4.01,.44,2.21,GILT)
    u.tube(10.96,4.01,.23,1.89,COPPER)
    u.box(9.11,3.08,5.61,.3,1.97,0x53333a)
    for j in range(4):
        u.box(7.11+j*1.04,4.33,.68,.34,2.21,NIGHT,r=31)
        u.box(7.13+j*1.04,4.33,.38,.081,2.25,COPPER,r=31)
    u.pin(12.54,4.13,.61,2.78,MOON)
    u.box(12.61,4.97,1.06,.31,.97,IRON)
    u.box(12.68,5.26,.51,.51,.41,0x936639)
    u.gem(5.29,2.51,.91,2.69,SUN)
    u.box(2.22,1.02,4.48,.26,2.51,0x8c4f36)
    u.box(8.81,2.16,7.13,.33,.79,STEEL,bv=.077)
    u.box(-2.01,2.64,.42,2.19,1.96,IRON,r=17)
    u.box(-2.29,3.38,.54,1.21,2.24,0x563338,r=16)
    u.box(-2.36,3.92,.34,.28,2.24,GILT,r=17)
    u.box(-1.86,2.22,.56,.31,2.13,COPPER,r=21)
    u.restore('hammer')
    u.box(-3.17,4.66,.35,.55,1.31,IRON,r=14)
    for j in range(3):u.box(-2.38-j*.31,4.91,.146,.35,1.13,BRONZE,r=-15)
    u.restore('chamber')
    for j in range(7):
        a=j*360/7;y,z=spin(1.37,0,a)
        u.roll(2.34,3.11+y,3.12,1.28,1.23,0xaa6038,a,z)
        u.roll(2.34,3.11+y*1.41,2.71,.19,.56,0x5c2e34,a,z*1.41)
        u.roll(.02,3.11+.87*y,.165,.71,.76,0xffc77d,a,z*.87)
        u.roll(-.09,3.11+.87*y,.096,.34,.31,0x674136,a,z*.87)
    for x in [.65,4.03]:
        u.tube(x,3.11,.21,4.29,0x744138)
        u.tube(x-.05,3.11,.085,4.34,GILT)
    u.restore('awGun')
    u.path([(7.19,3.67),(7.94,4.22),(8.64,3.71),(9.42,4.21),(10.1,3.67)],.119,2.27,SUN,e=1)
    u.box(-1.72,.91,.17,.59,2.64,SUN,r=-21,e=1)
    u.part('core')

def whiteout(u):
    # Recessed receiver and a heavy braced fore-end. Shoulder pad, sling points, muzzle shroud.
    blue=0x284365
    black=0x151f2f
    storm=0x6cb6dd
    u.part('core')
    u.bar((-13.41,-1.98),(-14.21,4.79),.61,3.54,black)
    for k in range(4):u.box(-13.61-.15*k,-.8+1.52*k,.56,.52,3.66,STEEL,r=-7)
    u.pin(-12.86,-1.01,.71,3.68,MOON)
    u.pin(-13.42,3.81,.71,3.68,MOON)
    u.box(-8.63,3.29,6.14,1.08,2.88,0x263344,bv=.119)
    u.box(-8.74,4.64,6.72,.27,2.95,0x31425f,bv=.042)
    u.circle(-8.81,.23,.69,.21,1.54,STEEL,n=8)
    u.box(-3.1,3.44,1.07,3.69,3.11,0x32465b,r=-7,bv=.086)
    u.box(-2.31,2.87,.37,4.14,3.41,MOON)
    u.box(-1.32,2.17,1.31,2.49,3.76,0x142032,r=14,bv=.11)
    u.bar((-1.37,2.41),(-.28,1.82),.46,4.09,0x42618b)
    u.pin(-1.32,2.63,.69,4.12,MOON)
    u.box(1.31,2.2,2.3,.52,4.03,0x22334b,bv=.081)
    for k in range(3):u.box(.47+k*.77,2.21,.41,.19,4.12,storm)
    u.box(4.79,4.84,8.48,.61,3.8,0x233d50,bv=.091)
    u.box(6.76,4.72,5.47,.15,3.96,MOON)
    u.box(3.42,3.77,3.45,.54,4.07,black,bv=.091)
    u.pin(4.31,2.87,.69,4,0xa0e3ff)
    for j in range(4):
        u.box(9.71+j*.59,4.67,.33,1.17,3.71,0x2d3e61,r=19,bv=.066)
        u.box(9.71+j*.59,4.69,.13,.91,3.79,MOON,r=19)
    u.bar((10.61,1.57),(13.59,2.96),.31,3.88,STEEL)
    # Ribbed grip and knuckle stop in front of the drum.
    u.box(15.88,1.37,9.43,1.41,3.51,black,bv=.24)
    u.box(15.28,.47,6.11,1.33,2.7,SLATE,bv=.24)
    u.bar((14.94,.96),(14.16,-2.14),1.72,1.87,black)
    u.box(14.03,-2.15,2.27,.62,2.14,0x3e5a71,r=-15,bv=.089)
    for k in range(4):
        u.box(14.39+k*.16,-1.67+.55*k,1.94,.19,2.02,0x46688a,r=-14)
    u.pin(13.13,1.01,.71,3.61,ICE)
    u.pin(19.26,1.29,.71,3.64,MOON)
    u.tube(22.64,2.05,4.27,1.24,0x2c354e)
    u.tube(24.28,2.05,.72,1.51,STEEL)
    u.tube(24.61,3.98,.52,2.78,MOON)
    u.tube(23.86,3.98,.53,2.54,0x355177)
    u.tube(21.83,3.98,.41,2.74,ICE)
    for j in range(3):u.box(25.71+j*.47,4.17,.23,1.31,3.32,black,r=-17)
    for j in range(5):u.box(13.38+1.64*j,5.57,.82,.22,3.37,0x201e36)
    u.box(-1.47,6.66,1.18,.37,2.14,black,bv=.078)
    u.box(20.45,6.11,1.05,1.27,1.91,SLATE,bv=.11)
    for side in (-1,1):
        u.box(-1.47,6.86,.97,.66,.29,0x334771,side*.88)
        u.box(20.56,6.58,.81,1.03,.22,IRON,side*.88)
        # Match the rail relief on top rather than covering the optic.
        u.box(6.84,6.15,14.4,.31,.23,0x3a5368,side*1.53)
    u.restore('bolt')
    u.box(3.43,3.73,1.13,.91,5.57,0x28354a,bv=.14)
    u.box(3.36,3.72,.63,.17,5.68,IRIS,e=1)
    u.restore('magazine')
    u.circle(6.73,-3.3,3.64,.34,5.18,0x1e2b45,n=16)
    u.circle(6.73,-3.3,1.41,.27,5.43,0x233551,n=12)
    for k in range(12):
        a=k*30;x,y=spin(0,3.96,a)
        u.box(6.73+x,-3.3+y,.63,.73,5.22,0x2c4563,r=a)
        u.box(6.73+x,-3.3+y,.34,.34,5.34,MOON,r=a+45)
        x,y=spin(0,2.84,a+15)
        u.box(6.73+x,-3.3+y,.19,.53,5.31,0xbce7f1,r=a+15)
    u.restore('awDrum')
    for j in range(6):
        x,y=spin(0,4.39,j*60+30)
        u.box(6.73+x,-3.3+y,.84,.13,5.43,IRIS,r=j*60+30,e=1)
    u.restore('awGun')
    u.path([(1.92,5.27),(7.22,5.27),(8.36,5.65),(10.9,5.65)],.149,3.79,storm,e=1)
    u.part('core')

def polar(u):
    # Dark lacquer, silver birch, brass point work. The line over the comb continues into the northern sky.
    navy=0x202847
    sl=0x8798b6
    cobalt=0x3e5080
    dusk=0x2d3b63
    lilac=0x929cc0
    brass=0xd59f53
    glacial=0xbce7ff
    u.part('core')
    u.bar((-15.27,3.54),(-14.35,-3.22),.64,2.93,0x151e36)
    for k in range(5):u.box(-15.53+.16*k,2.68-k*1.29,.35,.76,3.07,0x30374b,r=-7)
    u.box(-13.91,.37,.28,5.47,2.79,brass,r=-7)
    u.pin(-14.56,2.62,.57,3.09,sl)
    u.pin(-13.9,-2.14,.6,3.08,sl)
    u.box(-10.52,3.74,7.44,.36,2.72,0x435786,bv=.07)
    u.box(-10.66,3.39,7.64,.24,2.81,0xa7badb,bv=.09)
    u.bar((-13.36,-1.89),(-6.34,-.03),.36,2.62,0x8297b2)
    u.box(-6.03,1.76,.46,3.19,2.79,navy,r=-9)
    u.circle(-11.92,-2.06,.54,.19,.72,STEEL,n=8)
    u.bar((-12.07,-1.03),(-12.07,-1.68),.38,.67,INK)
    # The five existing enamel dots sit on a little star map between two steel end stops.
    for x,y in [(-11.68,1.27),(-7.71,2.41)]:
        u.box(x,y,.76,.76,2.76,navy,r=45)
        u.box(x,y,.46,.46,2.81,glacial,r=45,e=1)
        u.box(x,y,.21,1.31,2.85,FEATHER)
        u.box(x,y,1.04,.21,2.87,FEATHER)
    u.pin(-5.43,1.78,.74,2.65,FEATHER)
    u.bar((-5.1,1.92),(-1.51,.97),.45,2.39,0x657595)
    for j in range(5):
        u.box(-4.42+.59*j,1.29-j*.18,.36,2.37,2.38,dusk,r=-22)
        u.box(-4.27+.59*j,1.25-j*.18,.084,2.18,2.411,sl,r=-22)
    u.box(-1.41,.4,.38,2.49,2.44,brass,r=-23)
    u.bar((.21,-.37),(.98,-1.46),.33,1.11,navy)
    u.bar((.94,-1.47),(2.62,-1.41),.24,1.01,brass)
    u.pin(2.94,.39,.61,2.81,STEEL)
    # Receiver with a true pair of saddles for the TaCZ optic and an inset ring around the bolt.
    u.tube(-.42,3.17,.77,2.43,dusk)
    u.tube(-.84,3.17,.23,2.16,sl)
    u.tube(-1.26,3.17,.73,1.48,navy)
    u.tube(-1.58,3.17,.16,1.24,brass)
    u.box(-1.72,3.15,.22,.52,.52,0x232839,e=0)
    u.box(4.31,4.27,10.36,.41,1.86,0x243351,bv=.131)
    u.box(4.72,4.48,9.12,.23,1.37,sl)
    for x in [2.28,8.13]:
        u.box(x,4.61,1.86,.47,1.96,navy,bv=.072)
        u.box(x,4.85,1.34,.4,1.18,dusk,bv=.07)
        u.box(x,4.99,.9,.16,.89,brass)
        u.pin(x,4.54,.388,2.02,FEATHER)
    u.box(6.39,3.31,6.32,1.42,2.11,0x3d476e)
    u.box(5.96,3.23,5.23,.86,2.27,INK,bv=.134)
    u.box(5.51,3.38,4.62,.34,2.34,0x5c708e,bv=.075)
    u.pin(9.21,3.22,.71,2.38,brass)
    u.bar((3.91,.51),(6.8,.51),.21,2.63,sl)
    u.pin(6.56,1.61,.64,2.67,brass)
    u.circle(7.92,1.43,1,.144,2.71,brass,n=8)
    u.bar((9.11,1.43),(10.36,1.91),.22,2.61,lilac)
    # Wrapped fore-end and the paired folding runners either side of the barrel.
    u.box(14.98,.49,9.03,.96,2.33,navy,bv=.17)
    for j in range(6):
        u.box(11.57+j*1.31,1.08,.29,1.27,2.59,navy,r=-39)
        u.box(11.17+j*1.31,1.17,.18,1.42,2.64,lilac,r=-39)
    u.pin(18.86,1.67,.66,2.81,GOLD)
    for sign in (-1,1):
        u.box(18.98,.82,1.64,.98,.69,navy,1.09*sign,bv=.14)
        u.box(22.21,1.11,6.94,.42,.49,0x2e405b,1.11*sign,r=5,bv=.086)
        u.box(25.47,1.41,.91,.66,.68,0x111f38,1.11*sign,r=5,bv=.06)
        u.box(23.01,1.36,3.71,.095,.34,lilac,1.11*sign,r=5)
        u.box(18.76,.85,.66,.66,.19,sl,1.49*sign,r=45)
    u.tube(21.49,3.22,.43,1.82,lilac)
    u.tube(25.43,3.22,.29,1.92,navy)
    u.tube(28.98,3.22,.3,2.01,sl)
    for j in range(3):
        angle=j*60
        u.roll(23.69,3.22,7.83,1.49,.21,0x43597b,angle)
    u.tube(30.04,3.22,.32,2.49,navy)
    u.tube(35.14,3.22,.27,2.54,brass)
    for j in range(5):
        u.box(30.43+j*1.04,3.24,.29,.88,2.52,0x101827,r=-21)
        u.box(30.59+j*1.04,3.31,.119,.89,2.59,sl,r=-21)
    u.box(25.99,4.27,.91,.87,.96,navy,bv=.12)
    u.restore('magazine')
    u.box(5.19,-1.86,3.88,.18,2.47,sl,r=4)
    u.box(5.26,-2.43,3.79,.31,2.11,navy,r=4)
    for x in [3.71,6.54]:u.pin(x,-1.43,.41,2.46,sl)
    u.restore('bolt')
    u.box(1.48,3.17,.76,1.04,3.56,0x657db5,bv=.133)
    u.box(1.06,1.43,1.21,.93,1.36,0x4c3a43,2.68,r=21,bv=.13)
    for j in range(3):u.box(.62+.31*j,1.14+.121*j,.116,.84,1.46,brass,2.68,r=21)
    u.box(1.08,1.58,.59,.59,.23,glacial,3.43,r=45,e=1)
    u.restore('awGun')
    u.path([(11.21,2),(12.69,2.56),(14.16,1.97),(15.07,2.54),(16.21,2.13)],.142,2.73,glacial,e=1)
    for x,y in [(-9.18,1.22),(-12.61,.32),(-7.03,2.06),(12.69,2.56),(15.07,2.54)]:
        u.box(x,y,.33,.33,2.87,POLAR,r=45,e=1)
    u.box(33.81,3.99,2.26,.084,2.09,glacial,e=1)
    # The manual has its own independent silhouette. In the actual game TaCZ attaches the functional optic.
    u.restore('preview')
    for x in [-2.84,-1.74,2.24,5.09,8.22,9.8]:
        u.tube(x,6.61,.25,2.87 if x>7 else 2.41 if x<0 else 1.93,0x425172)
    u.tube(-3.64,6.61,.45,2.48,0x263244)
    u.tube(-3.91,6.61,.12,1.68,0x315379)
    u.box(3.28,8.26,1.68,.29,2.05,STEEL,bv=.08)
    u.pin(3.3,7.13,1.65,3.09,0x37517b)
    u.part('core')
