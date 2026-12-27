"""An optional operator's box. Rise from the lower bridge and follow the rock,
without opening a path to any higher act. All coordinates in easting, Y, northing."""
STAIRS=(1,-1,-3,-5,-7,-9,-11)
LOOP=12
def floor(d):return 5+sum(d<=v for v in STAIRS)
def deck():
    cells={(x,d) for x in (35,36) for d in range(5,-18,-1)}
    cells.update((x,d) for x in range(35,42) for d in range(-19,-16))
    for j in range(17):
        for i in (-1,0,1):
            for k in (-1,0,1):cells.add((41+j+i,-18-j+k))
    cells.update((x,d) for x in range(56,70) for d in range(-37,-31))
    cells.update((x,d) for x in range(59,68) for d in (-30,-31))
    cells.update((x,-29) for x in range(61,66))
    return cells
def rails():
    surface=deck()
    return {(x+i,d+j) for x,d in surface for i in (-1,0,1) for j in (-1,0,1) if d+j<=5}-surface
def climb():
    # The edge of the landing is shared with the bridge. Reach the middle seat,
    # turn back along the wall and come back to exactly the same deck board.
    way=[(35,floor(d),d) for d in range(6,-19,-1)]
    way.extend((x,LOOP,-18) for x in range(36,42))
    for j in range(16):
        way.extend([(42+j,LOOP,-18-j),(42+j,LOOP,-19-j)])
    way.extend((x,LOOP,-34) for x in range(58,64))
    way.extend((63,LOOP,d) for d in range(-33,-29))
    assert all(floor(d)==y and (x,d) in deck() for x,y,d in way[1:])
    assert all(abs(a-x)+abs(c-d)==1 and abs(b-y)<=1 for (a,b,c),(x,y,d) in zip(way,way[1:]))
    return way
def walk():
    way=climb()
    return way+way[-2::-1]+[(35,5,7)]
def perimeter():
    skin=rails()
    for x,d in sorted(deck()):
        for dx,dd in ((1,0),(-1,0),(0,1),(0,-1)):
            if (x+dx,d+dd) in skin:yield x,floor(d),d,dx,dd
