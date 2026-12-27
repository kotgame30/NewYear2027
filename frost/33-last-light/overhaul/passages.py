"""Tie the winter garden, works and tree together through the two lower corridors."""
from facets import *
from architecture import bracket, lantern
from atelier import motif

def hanging(k):
    # The long gallery already has three 6 m frames with an uninterrupted beam at Y75.
    # A shallow truss carries the chimes, with a pair of steel rods off each existing frame.
    for j,length in enumerate((20,26)):
        m=k.new('stringer'+str(j))
        for s in (-1,1):
            o=Z*1.52*s-X*(length/2)
            for i in range(length//2):
                v=o+X*i*2
                m.rod('jade',v,v+2*X,.172,.24)
                m.rod('brass',v-Y*.14,v+2*X-Y*.14,.065)
                m.rod('ink',v+Y*.646,v+Y*.646+X*2,.124)
                m.rod('cu',v,v+X+Y*.646,.069)
                m.rod('cu',v+X+Y*.646,v+X*2,.069)
                if i%2==0:m.box('brass',v+X+Y*.631,(.133,.176,.175))
            for i in (0,length):
                b=o+X*i
                m.box('iron',b,(.47,.352,.36))
                m.rod('jade',b,b+Y*1.27,.181)
                m.rod('brass',b-Y*.35,b+Y*1.09,.072)
        center=2216.5 if j==0 else 2239.5
        k.add('stringer'+str(j),center,74.18,-2788.5)
    m=k.new('pendulum_yoke')
    m.rod('iron',-X*1.64,X*1.64,.177)
    m.rod('brass',-X*1.64-Y*.089,X*1.64-Y*.089,.045)
    m.box('jade',Y*-.051,(.63,.32,.29))
    m.gem('glaze',Y*.16,.178,.374,Y,4)
    for s in (-1,1):
        m.rod('jade',X*s*1.56,X*s*1.18+Y*.63,.119)
        m.rod('brass',X*s*.29,X*s*1.18+Y*.63,.076)
    for i,x in enumerate((2211.5,2221.5,2232.5,2239.5,2246.5)):
        k.add('pendulum_yoke',x,74.18,-2788.5,90)
        scale=.81 if i in (0,1,3) else 1.01
        k.add('arcade_chime',x,74.18-2.15*scale,-2788.5,90,scale,repeat=True)
    # Keystone on each of the actual heavy timbers. The inner arches are lit at the joints.
    m=k.new('viaduct')
    for s in (-1,1):
        p=vec(s*2.514,4.173,0)
        bracket(m,p,-X*s,2.521,3.825,.206)
        for h in (1.51,3.856,4.38,6.43):
            m.box('jade',vec(3*s,h,0),(1.134,.163,1.128))
            m.box('brass',vec(3*s,h+.116,0),(1.17,.046,1.147))
        m.box('cu',vec(2.475*s,3.23,0),(.066,1.193,.455))
        m.box('glaze',vec(2.424*s,3.23,0),(.043,.889,.163))
        for t in (-1,1):
            m.rod('jade',vec(2.45*s,2,t*.325),vec(2.45*s,4.104,t*.325),.067)
    m.box('jade',Y*8.01,(5.04,.179,.324))
    for x in (2206.5,2226.5,2252.5):k.add('viaduct',x,65,-2788.5,90)
    # Shorter acoustic row at the right-angle turn. Hang from the visible stone soffit.
    for z in (-2797.5,-2813.5):
        k.add('arcade_chime',2201.5,71.38,z,0,.78,repeat=True)
        k.add('pendulum_yoke',2201.5,72.99,z,0,.94)

def bays(k):
    m=k.new('ice_glass')
    # Each lantern at y=67 is set between two real ice blocks. Keep its light visible.
    for s in (-1,1):
        for v in (.54,1.53):
            p=vec(v*s,0,0)
            m.rod('jade',p,p+Y*3,.091)
            m.rod('brass',p+Z*.056,p+Z*.056+Y*3,.045)
        m.rod('brass',vec(.545*s,1.47,0),vec(1.48*s,2.52,0),.064)
        m.rod('brass',vec(.545*s,1.47,0),vec(1.48*s,.413,0),.064)
        m.gem('ice',vec(1.01*s,1.5,.04),.115,.664,Y,4)
    for h in (.06,2.94):
        m.box('iron',Y*h,(3.165,.168,.143))
        m.box('brass',Y*h+Z*.065,(3.265,.051,.056))
    m.ring('brass',Y*1.5+Z*.084,Z,.547,.051,.074,8)
    for x,yaw in ((2199.052,270),(2203.948,90)):
        for z in (-2821.5,-2813.5,-2805.5,-2797.5):
            k.add('ice_glass',x,66,z,yaw)
    m=k.new('low_arch')
    for s in (-1,1):
        bracket(m,vec(s*2.523,3.165,0),-s*X,2.6,3.36,.213)
        for h in (1.95,3.031,5.808):
            m.box('iron',vec(s*2.996,h,0),(1.14,.167,1.12))
            m.box('brass',vec(s*2.996,h+.08,0),(1.156,.062,1.145))
        m.box('jade',vec(2.449*s,1.05,0),(.12,1.72,.711))
        m.box('brass',vec(2.38*s,1.05,0),(.061,1.48,.093))
    m.box('jade',Y*6.53,(5.13,.185,.347))
    for z in (-2825.5,-2817.5,-2809.5,-2801.5,-2793.5):
        k.add('low_arch',2201.5,65,z)
    # The two original overlooks retain their character. The far one is a snow garden,
    # the near one a narrow break with a bench and warm lamps beyond the stone piers.
    m=k.new('bay_rose')
    for s in (-1,1):
        bracket(m,vec(s*2.51,.02,0),-X*s,2.554,2.39,.159)
        m.rod('jade',vec(2.4*s,0,0),vec(2.87*s,2.43,0),.133)
    motif(m,Y*1.91+Z*.11,.751,'garnet')
    m.rod('jade',vec(-2.78,2.5,0),vec(2.78,2.5,0),.185)
    for x in (2215.5,2242.5):
        k.add('bay_rose',x,69.49,-2786.052,180)
        for s in (-1,1):
            k.add('winter_vine',x+2.106*s,72.59,-2786.036,180,.93)
    for x in (2212.5,2218.5,2239.5,2245.5):
        k.add('hellebore0',x,66,-2780.56,0,.8)

def build(k):
    hanging(k);bays(k)
