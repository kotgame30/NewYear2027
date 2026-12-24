"""Series-specific closed assemblies and their moving groups. Shared dimensions and hinge pivots."""
from geometry import group


def banana_base():
    parts, box, disc = group()
    # Rounded denim case, overall brackets, two offset boots & insulated feeder.
    box([1.14, 1.8, 2.22], [14.86, 15.56, 14.34], "denim", north=7, south=2, east=9, west=9)
    for x in (1.22, 9.43):
        box([x, 0, 1], [x+5.35, 2.12, 14.77], 7, north=5)
        box([x+.25, .35, .31], [x+5.1, 1.78, 1], 5, north=8)
    box([1.62, 2.77, 1.38], [14.38, 13.31, 2.22], "denim")
    box([1.93, 12.32, 2.18], [14.07, 16, 14.21], 4)
    box([2.66, 13.3, 1.45], [13.34, 16, 2.18], 4)
    box([3.54, 4.55, .91], [12.46, 13.22, 1.38], "denim", north="badge", south=None)
    box([3.72, 2.57, .85], [12.28, 4.21, 1.38], 7, north="title")
    for x in (0, 13.5):
        box([x+.14,4.5,5], [x+2.3,13.74,11],4,east=15,west=15)
        box([x,3,3.6], [x+2.5,6.75,7.5],7,north=10)
        for finger in (0,.8,1.6):
            box([x+.1+finger,2.71,3.34], [x+.77+finger,4.34,4.61],5)
        box([x+.6,7.77,1.6], [x+2.29,15.56,3.46],"denim")
    for i in range(3):
        for x in (1.28+i*.72,12.22-i*.72):
            box([x,14.41-i*.98,.84], [x+2.2,15.9-i*.98,1.59],"denim",north=10 if i==2 else "denim")
    return parts


def banana_head():
    parts, box, disc = group()
    # Capsule and goggle band. The eye reacts even at zero FE and never tracks a player.
    box([1.56,0,2.15], [14.44,11.5,14.32],4)
    box([2.28,.01,1.66], [13.72,11.42,2.15],4)
    for i in range(3):
        box([2.05+i,11.5+i*.84,2.5+i*.58], [13.95-i,12.34+i*.84,13.98-i*.58],4)
    box([1.16,6.44,1.23], [14.84,9.42,14.74],7,south=5)
    disc(8,7.94,4.4,.24,1.23,"reaction",6,10,11)
    box([5.05,1.06,1.37],[10.95,3.08,1.66],4,north="mouth")
    for x in (2.56,11.99):
        box([x,.53,1.32],[x+1.45,1.33,1.68],"lamp",13)
    # Hoop, pads, adjusters and sound transducers form one sprung subassembly.
    control, part, _ = group()
    for x in (.08,13.77):
        part([x,4.27,3.28],[x+2.15,11.37,12.34],7,north=5,west=10,east=10)
        part([x+.19,4.98,2.63],[x+1.96,10.61,3.28],5,north=9)
    for i in range(4):
        for x in (.82+i*.83,14.02-i*.83):
            part([x,10.4+i*1.2,6.74],[x+1.16,12.13+i*1.2,9.49],7,north=5)
    part([4.29,14.99,6.71],[11.71,15.75,9.52],7,up=8)
    return parts, control


def inator_base():
    parts, box, disc=group()
    # Offset laboratory tower, a real cut-in balcony, two condensers, glazed inspection window.
    box([.14,0,.66],[15.86,1.72,15.58],7,north=5,up=4)
    box([1.12,1.72,1.39],[14.88,3.2,14.38],4,north=12)
    box([1.7,3.2,4.66],[14.31,16,14.2],4,west=0,east=2,south=9)
    box([3.07,3.2,1.75],[12.93,12.48,4.66],7)
    box([3.51,3.58,1.28],[12.49,12.15,1.75],6,9,north="badge")
    box([2.65,12.48,1.28],[13.35,13.05,4.9],12)
    box([2.9,13.05,3.22],[13.05,16,4.66],7,north=9)
    for x in (2.79,7.47,12.15):
        box([x,12.94,1.45],[x+.95,15.83,2.42],6)
    box([2.79,14.4,1.12],[13.1,14.89,1.47],12)
    for x in (.14,13.65):
        box([x,4,5.7],[x+2.21,10.56,11.89],7,east=15,west=15)
        box([x+.49,4,2.26],[x+1.85,12.31,5.17],"turquoise",10,north="tube")
        for y in (3.38,11.73):
            box([x,y,1.95],[x+2.21,y+1.38,5.38],6)
    return parts


def inator_head():
    parts, box, disc=group()
    box([.92,0,2.4],[15.08,10.65,15.29],4,west=0,east=2,south=9)
    box([1.37,1.15,1.66],[14.63,9.97,2.4],12)
    disc(8,7.3,4.08,.4,1.66,"dial",6,10,11)
    for x in (.17,13.45):
        box([x,1.7,1.85],[x+2.38,4.73,5.1],7,north=10)
        box([x+.47,4.73,2.32],[x+1.91,9.94,4.73],"lamp",14,north="tube")
        box([x,9.94,1.86],[x+2.38,11.11,5.1],6)
    # Purple fan roof and green lab sign.
    for j in range(5):
        box([1.44+j*.82,10.65+j*.9,3.74+j*.5],[14.56-j*.82,11.55+j*.9,13.77-j*.5],4,north=6 if j%2 else 4)
    box([.51,11.38,.93],[15.49,13.54,4.59],7,11,north="title")
    for x in (2.5,11.72):
        box([x+.34,12.64,8.1],[x+1.45,15.98,9.68],"lamp",14)
        for y in (13.35,14.4,15.45):
            box([x,y,7.8],[x+1.78,y+.44,9.98],7)
    box([4.27,.73,1.1],[11.73,2.49,2.41],7,north=8)
    control, arm, _ = group()
    arm([7.78,6.83,.19],[8.22,10.33,.39],7,north="red")
    arm([7.42,6.72,.12],[8.58,7.88,.19],5,north=10)
    return parts,control


def cabinet(banana):
    frame, body, bezel=group()
    coat = 4
    trim = "denim" if banana else 12
    body([.95,.82,14.09],[15.05,15.05,15.52],7,south=4,north=9)
    if banana:
        body([2.13,1.73,15.52],[13.87,11.98,15.81],5,south="rear",north=None)
    else:
        body([2.03,1.72,15.52],[13.97,13.36,15.76],5,south="rear",north=None)
    for y in (2.7,5.9,9.1):
        body([2.23,y,13.66],[13.77,y+.56,14.09],6,north=8)
    for x in (.1,14.04):
        body([x,1.19,2.18],[x+1.86,14.32,15.69],coat,west=0,east=0)
        body([x+.12,.4,1.05],[x+1.78,14.26,3.89],7)
        for y in (2.45,9.32):
            body([x,y,.73],[x+1.86,y+2.4,2.23],trim,north=10)
            body([x+.61,y-.48,.53],[x+1.18,y+2.88,.73],6)
        body([x+.43,5.5,1],[x+1.43,8.77,1.65],"lamp",13,north="lamp" if banana else "tube")
        for y in (5.1,8.58):
            body([x+.28,y,.77],[x+1.59,y+.51,1.89],6)
    body([.39,.04,1.22],[15.61,1.7,15.83],trim,north=8)
    if banana:
        body([.17,10.61,2.43],[15.83,13.94,15.6],4)
        body([.78,13.94,2.79],[15.22,15.17,15.19],4)
        body([1.77,15.17,3.76],[14.23,15.95,14.25],4,up=1)
        body([.04,12.05,1.6],[15.96,13.77,15.84],7)
        body([2.25,.38,.79],[13.75,1.6,1.22],5,north="title")
        # Eyelids and chrome rings are fixed to the housing so the doors can open independently.
        for x in (5.36,10.64):
            bezel(x,12.96,2.64,.21,1.6,"reaction",6,11)
        for x in (.63,13.35):
            body([x,.01,.69],[x+2.02,1.67,4.01],7,north=5)
            body([x+.48,1.67,.73],[x+1.67,2.35,2.36],"lamp",14)
    else:
        body([.2,13.39,1.55],[15.8,14.81,15.78],4)
        body([.87,14.81,3.41],[15.13,15.64,15.3],6,up=1)
        body([1.13,13.52,.92],[14.87,15.19,3.42],7,11,north="title")
        for x in (1.11,12.6):
            body([x,14.43,6.1],[x+2.29,15.97,11.16],7,up=10)
        for x in (2.92,10.33):
            body([x,.58,.75],[x+2.75,1.41,1.22],7,north="lamp",light=14)
        body([3.88,8.84,15.76],[11.31,10.52,15.98],7,north=None,south="title")
    doors = []
    for left, x in ((False,2.22),(True,8.015)):
        leaf, box, disc=group()
        height = 10.48 if banana else 13.2
        box([x,1.81,2.71],[x+5.765,height,4.03],7,north=coat,south=9)
        if banana:
            box([x+.18,2,2.37],[x+5.61,8.44,2.71],trim,north="denim")
            box([x+.35,2.35,2.08],[x+5.39,4.17,2.37],7,north=8)
            dx = x+3.7 if left else x+.35
            box([dx,6,2.17],[dx+1.72,10.32,2.71],trim,north=10)
            # Paired gloved latching knobs and a stitched seam.
            for j in range(3):
                box([dx+.52*j,5.56,1.64],[dx+.47+.52*j,6.77,2.2],7)
        else:
            box([x+.15,2.12,2.39],[x+5.63,height-.2,2.71],6,north=12)
            dx = x+1.41 if left else x+.4
            box([dx,8.96,2.12],[dx+3.95,12.78,2.39],7,9,north="display" if left else "label")
            box([x+.31,2.48,2.09],[x+5.42,3.99,2.39],4,north=8)
            for j in range(3):
                sx = x+4.62 if left else x+.3
                box([sx,4.82+j*1.22,1.89],[sx+.87,5.69+j*1.22,2.39],4,north=10)
        doors.append(leaf)
    ring, mount, disc=group()
    wheel, grip, cap=group()
    if banana:
        disc(8,7.3,2.84,1.38,2.02,"dial",4,0,11)
        cap(8,7.3,1.68,.75,1.37,"badge",5,0,7)
        for x,y,w,h in ((5.52,7,1.53,.6),(8.95,7,1.53,.6),(7.69,4.78,.62,1.36),(7.69,8.46,.62,1.36)):
            grip([x,y,.37],[x+w,y+h,1.2],4)
    else:
        disc(8,7.3,2.91,1.44,2.03,"dial",4,0,11)
        cap(8,7.3,1.15,.78,1.44,10,7,0,7)
        grip([7.6,5.15,.32],[8.4,7.66,.78],7,north=6)
        grip([6.98,4.79,.05],[9.02,5.64,.66],4,north="red")
    return frame,doors[1],doors[0],ring,wheel
