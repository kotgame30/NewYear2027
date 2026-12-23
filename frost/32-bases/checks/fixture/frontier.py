"""Isolated field lab. No chunk exports, offline player ids or access secrets from real worlds."""
from workshop import commands, put, fill, note, series, identity, room, gallery, kit as starter


def device(x,y,z,kind,style='standard',face='north',charge=0,extra=''):
    info=['owner:[I;'+identity+']']
    if kind in ('generator','turbo'): info+=['enabled:1b','fuel:{id:"minecraft:coal",count:6}']
    if charge: info.append('fe:'+str(charge))
    if extra: info.append(extra)
    facepart='' if kind=='cable' else ',facing='+face
    put(x,y,z,f'frostbases:{kind}[series={style}'+facepart+']{'+','.join(info)+'}')
    dx,dz=dict(north=(-1,0),south=(1,0),west=(0,1),east=(0,-1),up=(1,0),down=(-1,0))[face]
    def part(right,height,ext=0):
        put(x+dx*right,y+height,z+dz*right,
            f'frostbases:power_foot[facing={face},assembled={str(height>0).lower()},extension={ext}]')
    if kind in ('generator','turbo','bank'): part(1,0)
    if kind in ('battery','wind','bank'): part(0,1)
    if kind=='bank': part(1,1,1)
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


def build():
    room()
    gallery()
    fields()


def kit():
    return starter()
