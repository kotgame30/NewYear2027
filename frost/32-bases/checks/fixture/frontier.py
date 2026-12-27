"""Isolated field lab. No chunk exports, offline player ids or access secrets from real worlds."""
import workshop
from workshop import commands, put, fill, note, series, room, gallery, kit as starter


def device(x,y,z,kind,style='standard',face='north',charge=0,extra='',skin=0,primed=True):
    info=['owner:[I;'+workshop.identity+']']
    if primed and kind in ('generator','turbo'): info+=['enabled:1b','fuel:{id:"minecraft:coal",count:6}']
    if charge: info.append('fe:'+str(charge))
    if extra: info.append(extra)
    facepart='' if kind=='cable' else ',facing='+face
    if kind in ('secret','lock','hatch','shutter'): facepart+=f',facade={skin}'
    put(x,y,z,f'frostbases:{kind}[series={style}'+facepart+']{'+','.join(info)+'}')
    dx,dz=dict(north=(-1,0),south=(1,0),west=(0,1),east=(0,-1),up=(1,0),down=(-1,0))[face]
    def part(right,height,ext=0):
        put(x+dx*right,y+height,z+dz*right,
            f'frostbases:power_foot[facing={face},assembled={str(height>0).lower()},extension={ext}]')
    if kind in ('generator','turbo','bank'): part(1,0)
    if kind in ('battery','wind','bank'): part(0,1)
    if kind=='bank': part(1,1,1)
    if kind in ('hatch','lock','shutter','secret'):
        def section(right,height,idx):
            put(x+right*dx,y+height,z+right*dz,f'frostbases:gate_leaf[facing={face},section={idx},kind={kind},open=false,facade={skin}]')
        section(0,1,2)
        if kind=='shutter':
            section(1,0,1)
            section(1,1,3)
    if kind=='wind':
        part(0,2,2)
        part(0,3,3)


def fields():
    fill(46,61,91,102,76,108,"air")
    for x,s in zip((50,68,86),series):
        fill(x-2,60,96,x+13,60,102,'polished_tuff')
        fill(x-1,60,97,x+12,60,101,'spruce_planks')
        for i,k in enumerate(('wind','solar','crank','cell','bank','turbo')):
            device(x+i*2,61,100,k,s,charge=198000 if k=='bank' else 0)
        for k in range(11): device(x+k,61,101,'cable',s)
        device(x+11,61,101,'lamp',s,'east')


def practice():
    fill(46,61,109,102,75,117,'air')
    for x,s in zip((50,68,86),series):
        fill(x-2,60,109,x+13,60,116,'polished_tuff')
        fill(x-1,60,109,x+12,60,115,'stone_bricks')
        fill(x-2,61,113,x+13,63,113,'spruce_planks')
        for u in (-2,1,4,8,11,13):
            fill(x+u,61,113,x+u,63,113,'stripped_spruce_log')
            put(x+u,64,113,'lantern')
        for u,key in ((0,'hatch'),(3,'lock'),(7,'shutter'),(10,'secret')):
            device(x+u,61,113,key,s)
        for u in range(3,13): device(x+u,60,113,'cable',s)
        device(x+2,60,113,'cell',s,charge=62000)
        device(x+12,61,113,'cable',s)
        device(x+12,62,113,'cable',s)
        device(x+12,62,112,'remote',s)
        note(x+10,63,112,['Тайный ход'],'north')
    # A powered guest lock for a lone tester. No claimed territory or live profile.
    put(96,61,116,'frostbases:lock[series=phineas,facing=north]{owner:[I;0,0,0,932],door:{code:1704}}')
    put(96,62,116,'frostbases:gate_leaf[facing=north,section=2,kind=lock,open=false]')
    device(96,60,116,'cable')
    device(97,60,116,'cell',charge=62000)
    device(67,61,120,'battery',charge=250000)
    fill(47,60,119,100,60,126,'polished_deepslate')
    for u,k in enumerate(('timber','masonry','concrete','steel','composite')):
        x=52+u*5
        for y in range(3):
            for i in range(4): put(x+i,61+y,124,'frostbases:'+k+('[fracture=2]' if y==1 and i==1 else ''))
        put(x+1,61,123,'frostbases:'+k+'_stairs[facing=south]')
        put(x+2,61,123,'frostbases:'+k+'_slab')
        put(x+3,62,123,'frostbases:'+k+'_panel[facing=north]')
    for u,k in enumerate(('armour_glass','blast_panel','baffle','cladding')):
        for y in range(3):
            for i in range(3):
                put(80+u*4+i,61+y,124,'frostbases:'+k+('' if not u else '[facing=north]'))


def build(complete=False,industrial=False):
    room()
    gallery()
    fields()
    practice()
    if complete:
        from ranges import landscape
        landscape(industrial)


def kit():
    return starter()
