"""Mechanical assemblies. Articulated submodels share one closed item transform."""
from copy import deepcopy
from math import sqrt


def group():
    parts = []

    def part(a, b, material, light=0, **sides):
        assert all(0 <= i < j <= 16 for i, j in zip(a, b))
        faces = {}
        for key in ("north", "south", "east", "west", "up", "down"):
            v = sides.get(key, material)
            if v is None:
                continue
            if isinstance(v, int):
                x, y = 4*(v%4), 4*(v//4)
                face = {"texture": "#coat", "uv": [x, y, x+4, y+4]}
            else:
                face = {"texture": "#"+v, "uv": [0, 0, 16, 16]}
            faces[key] = face
        data = {"from": a, "to": b, "faces": faces}
        if light:
            data["shade"] = False
            data["neoforge_data"] = {"block_light": light, "ambient_occlusion": False}
        parts.append(data)


    def disc(x, y, r, z, back, face, side=6, light=0, strips=9):
        # One uninterrupted image across a stepped cylinder. No square decal over the rim.
        for j in range(strips):
            w = round(sqrt(1-((j+.5)*2/strips-1)**2), 2)
            lo, hi = round(y-r+j*2*r/strips, 4), round(y-r+(j+1)*2*r/strips, 4)
            part([round(x-r*w, 4), lo, z], [round(x+r*w, 4), hi, back], side, light, north=face,
                 south=None, up=side if j >= strips//2 else None, down=side if j <= strips//2 else None)
            uv = parts[-1]["faces"]["north"]["uv"]
            u, v, a, b = uv[0], uv[1], uv[2]-uv[0], uv[3]-uv[1]
            uv[:] = [round(k, 4) for k in (u+a*(1-w)/2, v+b*(1-(j+1)/strips), u+a*(1+w)/2, v+b*(1-j/strips))]
    return parts, part, disc


def base(name):
    parts, part, disc = group()
    # Steel cradle, cold plate, FE sockets on both sides, shielded feeder and recessed label.
    part([.36, .2, .62], [15.64, 1.9, 15.65], 5, north=8, down=7)
    part([1.35, 1.9, 2.05], [14.65, 15.49, 14.72], 4, north=9, south=2, east=0, west=0)
    part([.55, 14.48, 1.55], [15.45, 16, 15.49], 7, north=5)
    for x in (.03, 12.96):
        part([x, 0, .16], [x+3.01, 2.75, 15.93], 5, north=10, south=10)
        part([x+.4, 2.75, 1.24], [x+2.61, 14.48, 3.12], 5, north=6)
        part([x+.4, 2.75, 13.62], [x+2.61, 14.48, 15.2], 7)
        for y in (3, 10.94):
            part([x+.09, y, .67], [x+2.92, y+2.84, 3.26], 5, north=6 if y==3 else 10)
    for x in (.24, 14.25):
        part([x, 5, 5.2], [x+1.51, 11, 11.2], 7, east=15, west=15)
    part([3.04, 2.57, 1.1], [12.96, 8.31, 2.05], 7, north=9, south=None)
    part([3.04, 8.48, .94], [12.96, 14.22, 2.05], 4, north="badge", south=None)
    for x in (4, 7, 10):
        part([x, 3.05, .67], [x+2, 7.75, 1.1], 5, north=7)
        part([x+.44, 3.7, .45], [x+1.56, 7.11, .67], 13, north=12)
    return parts


def head(name):
    parts, part, disc = group()
    # Sealed equipment body. Skids, deep door, armoured cheeks and independent corner castings.
    top = 12.25
    part([.65, 1.15, 2.5], [15.35, top, 14.75], 4, north=3, east=0, west=0, south=2, up=1, down=7)
    part([.25, .35, 1.5], [15.75, 1.49, 15.5], 5, north=8, down=7)
    part([2.1, 1.58, 1.7], [13.9, top-.32, 2.5], 7, north=3, south=None)
    for x in (0, 13.75):
        part([x, 0, 1], [x+2.25, 2.25, 15.85], 5, north=10, down=7)
        part([x+.32, 2.25, 1.3], [x+1.93, top-.6, 3.5], 5,
             north=5)
        part([x+.3, 2.25, 13.6], [x+1.95, top-.6, 15.4], 7)
        part([x+.08, top-.6, 1.05], [x+2.17, top+.95, 15.75], 5, north=10)
        part([x+.29, 2.25, 5], [x+1.96, 3.25, 12.5], 5)
    # Lower panel / upper cowl and handles.
    part([2.3, 1, 1.03], [13.7, 2.48, 2.4], 7, north=5)
    part([2, top-.18, 2.08], [14, top+.65, 15.17], 4, up=1)
    part([2.25, top-.45, 1.04], [13.75, top+.68, 2.08], 5)
    # Recessed analyser. Its housing is octagonal in silhouette and stands proud of the fascia.
    for x in (.24, 13.68):
        for y in (3.1, 8.6):
            part([x, y, .72], [x+2.08, y+2.3, 2.6], 6, north=6)
        part([x+.27, 5.9, 1.08], [x+1.81, 7.65, 1.35], "lamp", 13)
    part([2.86, 2.83, 1.23], [13.14, 11.72, 1.7], 7, north=5, south=None)
    part([3.48, 3.12, .92], [12.52, 11.47, 1.23], 6, north=7, south=None)
    disc(8, 7.3, 4.02, .35, .92, "dial", 7, 10)
    for x in (4.25, 7, 9.75):
        part([x, 1.29, .76], [x+1.9, 2.06, 1.03], "lamp", 15)
    part([3, 12.3, 2.35], [13, 14.25, 8.2], 7, north=5)
    part([3.56, 12.06, 1.03], [12.44, 14.02, 2.35], 7)
    part([4.28, 12.5, .88], [11.72, 13.49, 1.03], "lamp", 15)
    for x in (3.2, 11.1):
        part([x, 13.26, 1.9], [x+1.7, 14.6, 8.22], 5, north=6)
    part([5.8, 12.9, 10], [10.2, 14.1, 13.7], 5, north=9)
    part([8.3, 14.1, 11], [9.2, 16, 12], 6)
    part([6.5, 14.1, 10.6], [7.7, 15.17, 12.65], "lamp", 13)
    control, arm, _ = group()
    for x in (4.17, 11.13):
        arm([x, 7.01, .18], [x+.7, 7.59, .33], 6, north=12)
    return parts, control


def safe(name):
    frame, part, disc = group()
    # Dark, empty mechanical recess. The grilles do not disclose whether the vault holds loot.
    part([.37, .5, 14.35], [15.63, 15.55, 15.82], 5, north=9, south="rear")
    for y in (3, 7.7, 11.6):
        part([2.1, y, 13.76], [13.9, y+.57, 14.35], 6, north=8)
    for x in (4.13, 10.68):
        part([x, 12.77, 13.64], [x+1.21, 13.48, 14.35], 7, north="lamp", light=12)
    part([0, 0, 1.31], [16, 1.6, 15.83], 7, north=8, down=5)
    part([0, 14.08, 1.19], [16, 15.68, 15.97], 4, up=1, north=5)
    for x in (.06, 13.98):
        part([x, 1.6, 1.44], [x+1.96, 14.08, 15.98], 4, north=5, east=0, west=0)
        for y in (.15, 13.42):
            part([x-.06, y, .82], [x+2.02, y+2.39, 16], 5, north=10, south=10)
        for y in (3.2, 10.4):
            part([x+.18, y, 1], [x+1.89, y+2.2, 2.41], 6, north=10)
            part([x+.75, y-.25, .69], [x+1.34, y+2.48, 1], 7, north=6)
        part([x+.26, 6.38, .88], [x+1.71, 9.42, 1.44], 7)
        part([x+.62, 6.72, .74], [x+1.35, 9.08, .88], "lamp", 14)
    part([3.3, 14.44, .95], [12.7, 15.52, 1.19], 7, north="title")
    part([3.5, 1.36, .84], [12.5, 1.73, 1.31], "lamp", 13)
    leaves = []
    for x in (2.22, 8.015):
        leaf, door, _ = group()
        door([x, 1.81, 2.77], [x+5.765, 13.86, 4.02], 7, north=5, south=9)
        door([x+.14, 2.12, 2.45], [x+5.61, 13.61, 2.77], 4, south=None)
        for y in (2.57, 11.27):
            door([x+.51, y, 2.06], [x+5.23, y+1.72, 2.45], 5, north=8 if y < 3 else 14)
        for y in (5.66, 8.14):
            door([x+.49, y, 2.08], [x+5.275, y+1.32, 2.45], 7, north=6)
        leaves.append(leaf)
    ring, mount, bezel = group()
    bezel(8, 7.3, 2.98, 1.44, 2.05, "dial", 5, strips=11)
    wheel, grip, button = group()
    for x, y, w, h in ((5.8, 7.06, 4.4, .48), (7.76, 5.1, .48, 4.4)):
        grip([x, y, .81], [x+w, y+h, 1.4], 6)
    for x, y in ((5.8, 7.3), (10.2, 7.3), (8, 5.1), (8, 9.5)):
        grip([x-.25, y-.25, .21], [x+.25, y+.25, .81], 7, north=12)
    button(8, 7.3, .84, .36, .81, 10, 6, strips=5)
    return frame, leaves[1], leaves[0], ring, wheel


def components(name):
    if name == "standard":
        bottom = base(name)
        top, control = head(name)
        frame, left, right, ring, wheel = safe(name)
    else:
        from laboratory import banana_base, banana_head, inator_base, inator_head, cabinet
        banana = name == "despicable"
        bottom = banana_base() if banana else inator_base()
        top, control = banana_head() if banana else inator_head()
        frame, left, right, ring, wheel = cabinet(banana)
    return dict(base=bottom, head=top, control=control, case=frame, left=left, right=right, ring=ring, wheel=wheel)


def closed(groups, kind):
    # Rebuild the large closed geometry for normal Minecraft hand/GUI/ground transforms.
    result = []
    for name, items in groups.items():
        upper = name in ("head", "control")
        if (kind == "core") != (upper or name == "base"):
            continue
        for piece in deepcopy(items):
            for key in ("from", "to"):
                x, y, z = piece[key]
                if kind == "core":
                    y += 8 if upper else -8
                else:
                    x, y = round(x*2-8, 5), round(y*2-8, 5)
                piece[key] = [x, y, z]
            result.append(piece)
    return result
