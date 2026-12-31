"""Local coordinates (0,0,0) at a player's feet on the compass. South is +z."""
from math import sin,cos,pi
def place(d):
 p=d.prop
 # Frosted copperwork framing the inlaid compass, with four small winds.
 p('O.d03_rose_floor',0,.046,0,0,2.1)
 def circle(cx,y,z,r,steps,width,color,vertical=False):
  def at(t):
   a=2*pi*t/steps
   return (cx+r*cos(a),y+r*sin(a),z) if vertical else (cx+r*cos(a),y,z+r*sin(a))
  for i in range(steps):d.stick(at(i),at(i+1),width,color)
 for r in (5.97,6.21):circle(0,.044,0,r,64,.036,0xe3af54)
 for s in [-1,1]:
  p('D.dl_watchshield',s*9,.039,0,90*s,.7)
  p('D.dl_firecup',s*9,.042,15,0,.64)
 # A halo built into the old stone dais. No obstruction on the four stairs.
 for sx in (-1,1):
  for sz in (-1,1):
   p('W.HearthCandles',sx*3.65,2.04,-15+sz*3.6,20*sx,1.05)
   p('O.d03_hellebore0',sx*5.6,1.98,-15+sz*2.35,25*sx,.88)
   p('W.GlassPine',sx*6.8,.01,-15+sz*5.9,10*sx,.84)
   p('W.BirchPacks',sx*6.05,.05,-15+sz*6.9,-28*sx,.8)
 # Five scalloped strings following the tree rather than flat planes in front.
 for row,(y,r,lobes) in enumerate([(6.27,8.0,8),(9.35,7.0,7),(12.40,5.91,6),(15.50,4.56,5),(17.47,3.23,4)]):
  def at(i):
   a=2*pi*i/lobes+.23*row
   return (sin(a)*r,y,-15+cos(a)*r)
  for i in range(lobes):
   d.chain(at(i),at(i+1),1.02 if row<3 else .66,10 if row<3 else 7,row+i)
   x,h,z=at(i)
   d.stick((x*.7,h+.32,-15+(z+15)*.7),(x,h,z),.033,0x73502d)
   if row<3 and i%2==0:
    d.stick((x,h,z),(x,h-.24,z),.045,0xffbf53)
    p('T.00_05',x,h-1.11,z,-(360*i/lobes+.23*row*180/pi),.77)
   else:p('W.WinterKnot',x,h,z,-(360*i/lobes+.23*row*180/pi),.53 if row<3 else .37)
 for j in range(8):
  a=j*pi/4
  tip=2.55 if j%2==0 else 2.03
  for s in (-1,1):
   d.stick((.61*cos(a),21.5+.61*sin(a),-15+s*.55),(tip*cos(a),21.5+tip*sin(a),-15+s*.55),.072,0xffc044,True)
 p('O.d03_sunfan',0,21.5,-13.435,0,.54,True)
 # Bright brass bow loops and narrow woven trim around the parcel stacks.
 for x,z,w,h,b,red in [(-3,3,3,2,3,True),(2,4,3,1,3,False),(-1,5,3,1,1,True),(4,1,3,2,3,True),(-4,-1,3,1,3,False),(3,-3,3,1,3,False),(-1,-4,3,2,3,True)]:
  z-=15
  col=0xffce65 if red else 0xc42232
  for s in (-1,1):
   for j in range(10):
    def bow(k):
     a=k*pi/5
     return (x+s*(.31+.31*cos(a)),2+h+.19+.135*cos(a)+.16*sin(a),z+.12*s*sin(a))
    d.stick(bow(j),bow(j+1),.065,col,red)
   for e in (-.43,.43):
    d.stick((x+e,2,z+s*(b/2+.025)),(x+e,2+h,z+s*(b/2+.025)),.037,col)
    d.stick((x+s*(w/2+.025),2,z+e),(x+s*(w/2+.025),2+h,z+e),.037,col)
   d.stick((x-w/2,h+1.79,z+s*(b/2+.025)),(x+w/2,h+1.79,z+s*(b/2+.025)),.036,col)

 # Parcel pile, the courier's sledge and the theatre's travelling trunk.
 p('W.Sled',-4.9,.01,-7.65,17,1.34)
 p('W.BirchCoffer',-5.3,.55,-7.59,14,.62)
 p('T.01_06',-3.15,.04,-6.15,27,1.05)
 p('W.BirchPacks',-4.16,.025,-6.32,12,.87)
 p('D.dl_sled',5.04,.10,-7.5,-29,.75)
 p('W.StaffLamp',6.63,.02,-6.55,0,.89)
 # The theatre on the west, orangery on the east.
 for x in [-17,16]:
  left=x<0
  p('O.d03_frost_bracket',x,5.26,3.62,0,1.43)
  if left:
   p('T.05_02',x,3.04,3.94,0,.94)
   p('T.03_05',x,1.26,2.85,0,1.03)
   p('T.01_03',x+1.79,2.40,3.87,0,.75)
   p('T.04_01',x-2.65,.018,5.23,-19,1.03)
   p('T.01_06',x-.76,.02,5.17,6,1.19)
   p('T.03_02',x,4.3,-7.68,180,1.2)
  else:
   p('O.d03_bay_rose',x,4.43,3.72,0,.98)
   p('O.d03_sunfan',x,5.40,4.03,0,.54)
   p('O.cart',x+2.67,.02,4.96,-15,1.13)
   p('O.flowers',x-1.6,.01,4.75,10,1)
   p('O.d03_orangery_box',x+2.5,1.4,2.48,0,.77)
   p('O.d03_great_rose',x,4.12,-7.71,180,.82)
  for s in (-1,1):
   p('W.IceFringe',x+s*2.82,4.11,3.59,0,.95)
   p('O.d03_winter_vine',x+s*3,4.05,3.75,0,.82)
   p('W.HearthCandles',x+s*2.11,.03,4.15,0,.78)
   p('T.00_05',x+s*1.72,3.03,3.91,0,.68)
   d.chain((x,6.84,3.66),(x+s*3.59,4.28,3.64),.25,9)
  eave=x+(3.66 if left else -4.67)
  for z in (-6,-4,-2,0,2):
   p('W.IceFringe',eave,4 if left else 3,z,(-90 if left else 90),(.98,.59,.79))
  for z in (-7.36,-2):
   d.chain((eave,4.56 if left else 3.9,z),(eave,4.56 if left else 3.9,z+5.4),.54,10)
  p('W.Sled' if not left else 'W.SleepingFurs',x+(5.69 if not left else -5.54),.02,-3.55,90,.88)
  for z in (-4.2,.26):
   p('W.HearthCandles',-15.23 if left else 13.42,1.01 if left else .03,z,0,.68)
 # The big mechanical dial gets a brass bezel, ticks, and heraldry.
 for side in range(4):
  def pos(x,y,z):
   for j in range(side):x,z=z,-x
   return x-19,y,z-20
  for r in (3.51,3.76):
   for j in range(48):
    def bezel(i):
     a=i*pi/24
     return pos(r*cos(a),12.5+r*sin(a),4.56)
    d.stick(bezel(j),bezel(j+1),.064,0xd99538)
  for j in range(12):
   a=pi*j/6
   d.stick(pos(3.41*cos(a),12.5+3.41*sin(a),4.66),pos(2.98*cos(a),12.5+2.98*sin(a),4.66),.085,0x552d1a)
  p('D.dl_lynx',*pos(0,6.7,4.57),-90*side,.86)
  p('O.d03_frost_bracket',*pos(0,16.9,5.58),-90*side,1.95)
  for s in [-1,1]:
   p('N.banner_full',*pos(s*4.76,14.95,5.66),180-90*side,(.92,2.22,1))
   p('W.IceFringe',*pos(3.3*s,22.26,5.46),-90*side,1.72)
   d.chain(pos(s*4.74,17.4,5.59),pos(0,17.41,5.59),.42,11)
 # Four decorated portal frames, sled routes and sconces.
 for x in (-9,9):
  for z in (-31,21):
   sign=1 if z<0 else -1
   rot=0 if sign==1 else 180
   p('O.d03_lintel',x,5.54,z+sign*.68,rot,(1.1,.86,.98))
   p('W.ChimeHarp',x,5.48,z-sign*.61,rot+180,.85)
   for s in (-1,1):
    p('O.d03_winter_vine',x+s*3.5,5.57,z+sign*.7,rot,1.02)
    p('N.keep_lamp_on',x+s*5.5,.015,z+sign*2,0,1.07)
   d.chain((x-3.6,5.27,z+sign*.79),(x+3.6,5.27,z+sign*.79),.84,16)
   # The open trapdoor consumes 1.5 blocks in front of the centre beam.
   for face,turn in ((sign,rot),(-sign,180+rot)):
    p('O.d03_sunfan',x,5.48,z+face*1.605,turn,.49,True)
    for dx in (-.48,.48):
     d.stick((x+dx,5.47,z+face*.48),(x+dx,5.47,z+face*1.59),.044,0xb7773c)
 # Winter gardens in the recesses. Keep the centre axis and approaches free.
 for s in (-1,1):
  p('N.keep_standard',s*9.24,.036,8.48,s*16,.80)
  p('O.winter_bed',s*12.01,.02,8.91,-s*12,1.16)
  p('O.bench',s*14.93,.01,8.45,180,.98)
  p('W.GlassPine',s*16.91,.02,8.74,s*25,1.28)
  p('D.dl_pointer',s*6.5,.014,14.06,-s*20,1.12)
  p('W.WinterKnot',s*5,4.77,13.61,0,1.05)
  for z in (-17.5,-11,11.24):
   p('N.post_lamp_lit',s*11.2,.016,z,0,1.3)
  for i in range(4):p('O.frost_tuft',s*(11+i*2.4),.04,7.54,s*14,.78)
 p('O.d03_catcher',18,.026,-14,0,1.12)
 p('O.d03_repose',15.74,.01,-19,16,1.06)
 p('O.bench',15.03,.01,-23,14,1.18)
 p('W.MoonSapling',18.52,.012,-26,14,1.07)
 for s in (-1,1):
  p('W.Waystone',s*3.61,.03,-26,10*s,1.07)
  p('O.d03_snowdrop',s*2.46,.01,-25.65,-s*22,.91)
  p('W.BirchPacks',s*3.14,.01,-25.1,26*s,.83)
