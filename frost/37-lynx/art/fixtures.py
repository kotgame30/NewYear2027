"""Suspension points, shores, sleeves and gussets measured in W11 blocks."""
from insignia import *
def ties():
    def brace(name,x,y,z,width,height,heading,material='iron',r=.1,lintel=False):
        m=make('tie_'+name)
        for s in (-1,1):
            u=s*width*.5
            m.box(material,u,height*.5,0,r,height+.11,r)
            for h in (.06,height-.115):m.box('oxide',u,h,0,r+.11,.188,r+.119)
            if lintel:m.line('wood',(u,.08,0),(u*.61,min(1.11,height),0),.146)
        if lintel:
            m.box('bark',0,0,0,width+.51,.206,.268)
            for s in (-1,1):
                m.box('oxide',s*width*.5,0,0,.146,.271,.313)
                m.box('gold',s*width*.5,0,.178,.081,.079,.053)
        m.box('wood',0,height-.083,0,width+.551,.229,.274)
        place('tie_'+name,x,y,z,heading)
    brace('a4',3821.5,136.41,-120.5,3.051,7.61,90,'iron',.118,True)
    brace('b5',3998.5,151.05,-191.5,3.095,2.994,0,'iron',.115,True)
    brace('b3',3948.5,149.968,-131.5,12.12,5.08,0,'rope',.093)
    brace('b1',3915.5,150.116,-163.5,1.729,.166,90,'wood',.179,True)
    brace('b7',3927.5,128.76,-149.5,2.681,4.35,90,'iron',.077,True)
    brace('b8',3999.5,143.56,-231.5,5.84,1.49,0,'iron',.118)
    brace('d8',4105.5,78.035,-138.5,1.706,2.055,180,'bark',.131,True)
    brace('wheel',3962.5,113.56,-195.5,3.52,4.51,90,'wood',.318,True)
    brace('pump',3868.5,89.54,-199.57,2.851,3.552,0,'wood',.264,True)
    # A-frame cargo hooks wrap both suspension chains.
    for name,x,y,z,yaw,scale in [('a4',3821.5,136.41,-120.5,90,.93),('b5',3998.5,151.05,-191.5,0,.94)]:
        m=make('cross_'+name)
        for s in (-1,1):
            m.box('bark',s*1.65,0,0,.178,.179,2.17)
            for t in (-1,1):m.box('brass',s*1.65,0,t*.91,.21,.21,.162)
        place('cross_'+name,x,y,z,yaw,scale)
    # Return bends; C1 and C7 pass over the route, C4 returns to its pump.
    for name,x,y,z,h1,h2,sc in [
            ('c1',3961.5,117.14,-241.5,125,122,1),('c6',3897.5,90.01,-191.5,94,94,1),
            ('c7',3969.5,75.91,-163.5,81,80,1),('c4',3868.5,86.08,-195.5,91,91,.91)]:
        m=make('riser_'+name)
        for s,h in ((-1,h1),(1,h2)):
            upper=(h-y)/sc
            for i,base in enumerate((.48,-.48)):
                end=(4.12+i*1.02)*s
                # A continuous pipe turns up, through the ceiling to the next room.
                dist=abs(end)-3.855
                m.box('oxide',s*(3.855+dist/2),base,0,dist,.691,.703)
                m.box('oxide',end,(base+upper)*.5,0,.697,upper-base+.19,.704)
                m.box('teal',end-.115*s,(base+upper)*.5,.356,.337,upper-base+.171,.052)
                for k in [base+.521,upper-.25]:
                    m.box('iron',end,k,0,.852,.194,.864)
                    m.box('brass',end,k,.427,.741,.074,.067)
                    for a in (-1,1):m.box('edge',end+a*.268,k,.48,.083,.086,.05)
                m.box('brass',end,base,0,.791,.75,.812)
                m.box('teal',end,base,.421,.498,.479,.106)
                m.box('edge',end,base,.486,.151,.149,.055,pi/4)
        place('riser_'+name,x,y,z,-90 if name=='c4' else 90,sc)
    # D1 relay has its own structure over the deck, with four copper lugs.
    m=make('relay_roof')
    for s in (-1,1):
        m.box('bark',s*3.35,.258,-.31,.284,3.462,.298)
        m.line('oak',(s*3.35,.844,-.311),(s*2.35,1.888,-.309),.192)
        m.box('oxide',s*3.35,1.432,-.31,.404,.258,.361)
        m.box('brass',s*3.35,1.441,-.077,.129,.125,.11)
    for i in range(-4,5):
        h=2.158-.104*abs(i)
        m.box('wood',i*.892,h,0,.937,.327,2.54)
        m.box('oxide',i*.892,h,.986,.902,.153,.991)
        m.box('snow',i*.892,h+.234,.076,.941,.167,2.662)
    m.box('bark',0,1.613,.813,7.41,.335,.37)
    for s in (-1,1):
        m.box('brass',s*2.031,1.638,.817,.217,.364,.396)
        m.chain(s*2.04,1.457,.806,.468,.073)
        lantern(m,s*2.042,.562,.813,.553)
    place('relay_roof',4019.7,75.51,-163.5,90)
def stores():
    # 02/6. Open-fronted herb rack with ceramic storage, flour sacks and loaves.
    # This is fixed decor. There is no clickable chest mesh or inventory inside.
    m=make('pantry')
    for i in range(-5,6):
        m.box('bark' if i%3 else 'wood',i*.416,0,-.335,.407,1.937,.107)
    for h in (-.964,0,.96):
        m.box('oak',0,h,0,4.813,.135,.875)
        for s in (-1,1):m.box('oxide',s*2.18,h,0,.161,.164,.901)
    for s in (-1,1):
        m.box('wood',s*2.221,0,.072,.126,1.99,.811)
        m.chain(s*1.89,1.724,0,.73)
        m.box('oak',s*2.477,.873,0,.567,.125,.222)
        m.chain(s*2.658,.866,0,.395)
        lantern(m,s*2.662,-.013,0,.734)
    for i in range(5):
        x=-1.882+i*.437
        h=[.5,.577,.43,.65,.52][i]
        m.box(['rust','oxide','navy','valve','glass'][i],x,.077+h/2,.081,.378,h,.422)
        m.box('paper',x,.234,.301,.277,.175,.038)
        m.box('brass',x,.124+h,.081,.316,.102,.382)
        m.box('rope',x,.204+h,.091,.224,.065,.247)
    for x in (.619,1.57):
        m.box('canvas',x,.38,.081,.814,.583,.55)
        m.box('wool',x,.633,.07,.718,.208,.523)
        m.box('leather',x,.778,.08,.314,.11,.286)
        m.box('paper',x,.882,.08,.485,.127,.437)
        m.box('umber',x,.351,.378,.285,.246,.044,pi/4)
    for j in range(2):
        for i in range(3-j):
            x=-1.753+.734*i+.367*j
            m.box('oak',x,-.69+.302*j,.048,.657,.325,.543)
            m.box('rope',x,-.578+.302*j,.046,.528,.208,.479)
            for q in (-1,0,1):m.box('paper',x+.134*q,-.483+.302*j,.068,.066,.059,.289,.28,1)
    for i in range(4):
        x=.457+i*.443
        m.box('leather',x,-.588,.027,.41,.602,.536)
        m.box('umber',x,-.548,.306,.384,.534,.043)
        m.box('brass',x,-.621,.33,.396,.075,.062)
        m.box('edge',x,-.389,.337,.184,.146,.058)
    # The upper row now bears directly on the existing pantry instead of
    # dangling over the entrance. Iron headers run to the roof trusses.
    place('pantry',3949.65,148.01,-107.485,180,.92)
    m=make('pantry_stay')
    for s in (-1,1):
        m.box('iron',s*1.737,3.257,0,.082,6.51,.086)
        m.box('oxide',s*1.737,.124,0,.212,.231,.222)
        m.line('bark',(s*1.737,.198,0),(s*1.09,.953,0),.117)
    m.box('wood',0,.044,0,4.59,.138,.25)
    place('pantry_stay',3949.65,149.56,-107.485,180)
    place('pantry',3927.5,127.6,-149.5,90,.71)
def buildFixtures():
    ties();stores()
