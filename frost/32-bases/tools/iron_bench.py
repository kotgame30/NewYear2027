"""Tabletop machines for the polar station. The tool in the charger is still
rendered by Draw.bench from its three public silhouettes. No item data enters
the model of a shredder or a soldering station.
"""
from iron_polar import emit, frame, pilot
from make_power import move


def base(m):
    # The cable and the bench end stop meet at the existing, lower rear socket.
    b=m.box
    for x in (1.43,11.32):
        for z in (1.38,11.23):
            b(x,.06,z,x+3.25,1.79,z+3.26,"p_rubber",north="p_feet")
    b(1.04,1.12,1.23,14.96,3.23,14.77,"p_iron",up="p_tread")
    b(5.62,0,6.26,10.38,1.36,11.02,"p_rubber",down="inlet")
    b(5.62,1.32,14.35,10.38,6.08,16,"p_rubber",south="inlet")
    for x in (1.51,12.88):
        for z in (1.08,14.36):
            b(x,1.51,z,x+1.61,3.03,z+.52,"p_steel",north="p_stud",south="p_stud")


def solder(m):
    base(m)
    b=m.box
    # Above a dark anti-static bed, two nickel bits share a grounded cast yoke.
    frame(m,.79,2.38,7.36,15.21,14.38,15.34,"d_mint",.93,"d_deep","d_mint")
    frame(m,.71,2.49,1.02,15.29,5.93,10.92,"d_milk",.52)
    b(3.41,5.81,1.34,12.59,6.13,7.33,"p_iron",up="p_pad")
    b(4.14,6,2.01,11.86,6.28,7.21,"p_steel",up="p_copper")
    for x in (3.77,11.7):b(x,6.16,2.05,x+.53,6.53,7.36,"p_brass")
    b(5.23,14.34,8.52,10.77,15.23,13.89,"p_ink",up="p_mesh")
    for x in (4.72,10.56):b(x,14.01,8.12,x+.72,15.94,14.21,"p_iron")
    for z in (8.08,13.54):b(5.38,14.04,z,10.61,15.97,z+.67,"p_steel")
    frame(m,.74,10.36,4.92,15.26,13.81,9.33,"d_jade",.54)
    # A bridge over the full stroke of the soldering carriage. Its lip sits
    # behind the nose, above the two guide rails and clear of the hand tool.
    frame(m,1.08,13.71,4.58,14.92,15.76,8.29,"d_milk",.52)
    b(4.05,13.86,4.46,11.95,15.67,4.91,"d_milk",north="d_station")
    b(1.64,10.96,4.51,14.36,12.88,5.31,"p_shadow")
    for y in (11.01,12.39):b(1.64,y,4.32,14.36,y+.29,4.78,"p_tin")
    for x in (1.31,13.04):
        b(x,5.28,3.75,x+1.65,13.98,5.56,"d_rim")
        for y in (6.42,12.07):
            b(x-.31,y,3.52,x+1.96,y+1.48,6.29,"d_deep",north="p_bolt")
        for y in (8.91,9.63):
            b(x-.11,y,3.63,x+1.74,y+.36,5.91,"p_ceramic")
    for x in (.46,14.86):
        b(x,5.16,8.08,x+.68,11.85,14.72,"d_jade",east="d_intake",west="d_intake")
    b(2.42,6.93,15.08,13.63,12.74,15.63,"d_deep",south="p_dust")
    b(3.42,8.97,15.53,6.58,12.11,15.85,"p_iron",south="d_ground")
    b(4.29,7.31,15.62,5.71,8.72,15.97,"p_brass",south="p_bolt")
    # Folded metal rest for a hand tip, short cable tucked into a ceramic eye.
    b(2.15,13.64,8.91,4.12,14.94,13.28,"p_steel",up="p_mat")
    for z in (9.17,11.28):
        for x in (2.18,3.58):b(x,14.56,z,x+.52,15.51,z+.93,"p_tin")
    b(2.9,14.89,8.44,3.3,15.3,12.33,"p_copper")
    b(2.67,14.68,11.97,3.61,15.61,13.91,"p_bakelite")
    b(2.99,15.01,13.77,3.32,15.32,14.91,"p_rubber")
    b(2.95,14.32,14.61,3.35,15.26,14.98,"p_rubber")
    b(2.65,14.11,14.27,3.73,14.88,15.29,"p_ceramic",up="p_grommet")
    # Actual output tray. Empty when no batch is waiting.
    b(3.76,2.47,.62,12.24,4.86,1.4,"p_ink",north="p_mat")
    b(3.97,2.24,.21,12.03,2.72,1.14,"p_steel")
    for i,x in enumerate((10.62,8,5.38)):
        b(x-.84,4.85,.56,x+.84,5.74,1.23,"p_iron")
        m.part("count"+str(2+i))
        b(x-.62,5.03,.39,x+.62,5.57,.79,"p_amber",bright=14)
        m.part("body")
    m.part("count5")
    b(4.47,2.93,.11,11.53,4.63,.88,"p_oil",north="p_bare")
    b(5.97,3.13,.03,10.03,4.42,.58,"p_ceramic",north="p_handle")
    b(10.73,3.11,.02,11.44,4.52,.62,"p_amber",bright=14)
    m.part("body")
    pilot(m,13.79,4.34,.73,.96)
    m.part("act")
    frame(m,6.12,10.07,2.6,9.88,13.67,5.31,"d_milk",.38)
    b(6.39,10.69,2.27,9.61,13.03,2.78,"p_steel",north="p_dust")
    for x in (6.61,8.5):
        b(x,8.32,3.44,x+.89,10.49,4.58,"p_pipe")
        b(x-.11,9.06,3.3,x+1.01,10.19,4.74,"p_ceramic",north="p_insulator")
        b(x+.18,7.68,3.62,x+.72,8.54,4.42,"p_tin")
        b(x+.29,7.08,3.78,x+.59,7.82,4.26,"p_brass")
    m.part("count1")
    for x in (6.82,8.71):
        b(x,6.96,3.69,x+.49,7.66,4.39,"p_amber",bright=14)
        b(x+.13,6.82,3.78,x+.36,7.28,4.26,"p_light",bright=15)
    emit(m,["act","sign_live","count2","count3"])


def charger(m):
    base(m)
    b=m.box
    frame(m,.85,2.31,1.14,15.15,5.96,14.88,"d_milk",.62)
    b(.53,5.54,1.4,15.47,6.01,14.46,"d_jade")
    b(3.47,5.71,3.52,12.53,6.19,11.37,"p_iron",up="p_mat")
    for x in (4.39,9.82):
        b(x,6.02,6.36,x+1.79,6.68,8.35,"p_brass",up="p_rib")
    frame(m,1.27,5.38,10.64,14.73,11.27,14.63,"d_deep",.78)
    for x in (1.81,10.66):
        b(x,9.59,10.06,x+3.53,10.36,14.28,"d_jade")
        b(x+.31,10.23,11.21,x+3.22,11.61,13.94,"d_milk",up="p_bolt")
    for x in (2.03,10.88):
        b(x,6.42,10.17,x+3.09,9.73,13.43,"p_copper",north="p_coil")
    b(6.06,6.44,10.39,9.94,10.22,11.19,"p_iron",north=("s_charge",(.09,.058,.91,.699)))
    b(2.17,6.31,14.27,13.83,9.83,15.18,"d_deep",south="d_intake")
    b(5.63,3.02,.92,9.93,4.99,1.61,"d_jade",north="d_charge")
    pilot(m,4.13,4.09,.76,.98)
    m.disc(12,4,1.84,.87,1.84,"s_load","p_iron",steps=9)
    m.part("act")
    b(11.89,3.79,.65,12.11,5.44,.85,"p_red")
    b(11.74,3.73,.56,12.26,4.27,.99,"p_iron",north="p_bolt")
    # Both clamps ride the original tool-driven slide. One sleeve has an older
    # layer under the blue tape, still visible near the lower ferrule.
    for i,x in enumerate((13.81,2.19)):
        d=-1 if not i else 1
        m.part("body")
        b(x-1.08,5.81,4.11,x+1.08,6.42,9.97,"p_steel",up="p_tread")
        b(x-.52,6.04,9.55,x+.52,9.09,10.74,"p_rubber")
        b(x-.77,8.07,9.64,x+.77,9.51,11.09,"p_ceramic",north="p_insulator")
        # Return spring on the outer face of the contact.
        u=x-1.42*d
        b(u-.28,5.86,5.42,u+.28,8.88,6.43,"p_iron")
        for turn in range(5):
            y=6.17+turn*.47
            b(u-.43,y,5.27,u+.43,y+.23,6.64,"p_tin",angle=22.5)
        b(min(u,x)-.22,8.54,5.41,max(u,x)+.24,9.08,6.37,"p_steel")
        m.part("count"+str(i+1))
        b(x-.74,5.73,4.84,x+.74,8.18,9.56,"p_oil",north="p_bolt")
        b(x-1.23,7.09,4.53,x+1.23,8.66,9.43,"p_brass")
        xx=x+d*1.38
        b(xx-.31,6.91,4.88,xx+.31,9.14,8.91,"p_tin",east="p_jaws",west="p_jaws")
        b(x-.89,7.01,3.89,x+.89,9.43,5.07,"p_iron",north="p_stud")
        b(x-.57,8.07,4.43,x+.57,9.87,9.14,"p_bakelite")
        b(x-.68,8.79,4.96,x+.68,10.27,8.38,"p_tape")
        if i:
            b(x-.84,9.04,5.14,x+.84,10.52,8.71,"p_tape")
            b(x-.96,8.83,7.69,x+.96,10.63,8.29,"p_tape")
        for z in (4.61,8.38):
            b(x-.81,8.48,z,x+.81,10.03,z+.42,"p_steel")
    emit(m,["act","count1","count2","sign_live"])


def shred(m):
    base(m)
    b=m.box
    frame(m,1.19,2.41,2.1,14.81,10.03,13.91,"d_slate",.72)
    frame(m,3.32,3.11,1.71,12.68,8.39,2.84,"d_navy",.58)
    b(4.03,3.9,1.53,11.97,7.73,2.11,"p_ink",north="s_glass")
    b(4.04,7.71,1.03,11.96,8.07,1.94,"p_steel")
    b(3.47,3.01,.92,12.53,4.27,1.98,"d_navy")
    b(5.61,3.08,.57,10.39,3.94,1.32,"p_tin")
    for x in (4.11,11.33):b(x,4.13,1.16,x+.56,7.74,1.74,"p_steel")
    for x in (1.18,13.12):
        b(x,2.62,1.98,x+1.69,9.62,13.77,"d_slate",west="d_cooling",east="d_cooling")
    frame(m,.52,8.84,1.33,15.48,12.29,14.67,"d_navy",.57)
    b(1.87,9.29,1.17,11.11,11.94,2.14,"d_navy",north="d_paper")
    b(4.07,6.34,13.14,11.93,9.69,14.42,"p_iron",south="p_grill")
    b(2.23,12.15,4.33,13.77,12.43,11.67,"p_shadow")
    # Guard the two rollers while leaving a real slot between their teeth.
    for x in (1.07,13.02):
        frame(m,x,11.73,4.33,x+1.91,14.44,11.93,"d_milk",.38,"p_bolt")
    for z in (3.19,10.77):
        b(2.34,12.18,z,13.66,13.83,z+1.04,"d_milk",up="d_barrier")
    b(2.42,12.01,1.93,13.58,12.49,3.71,"d_milk")
    b(2.61,12.13,11.29,13.39,13.07,13.97,"d_slate")
    pilot(m,12.98,10.72,.7,.98)
    m.part("act")
    # One shell reused on both parallel X shafts, driven in opposite directions.
    b(2.81,12.99,5.69,13.19,13.71,6.41,"p_steel")
    for i in range(8):
        x=3.12+i*1.27
        b(x,12.43,5.38,x+.83,14.27,6.72,"p_tin",north="p_jaws",up="p_rib")
        b(x,12.76,5.08,x+.83,13.94,7.02,"p_oil",angle=45,axis="x")
    m.part("nii_sheet")
    # A blank, unmarked folio. No writing or paper content ever gets sent.
    b(4.13,13.01,7.87,11.87,15.91,8.03,"p_white")
    b(4.53,13.04,8,11.34,15.73,8.18,"p_light")
    m.part("nii_shreds")
    for i in range(7):
        x=5.03+i*.91
        h=1.27+.29*(i*3%4)
        b(x,7.61-h,1.29,x+.61,7.74,1.47,"p_white" if i%2 else "p_cream")
    emit(m,["act","sign_live","nii_shreds"],preview=move(m.parts["act"],dz=3.9))


def install(Press):
    for k,f in (("fabricator",solder),("charger",charger),("shredder",shred)):
        f(Press("standard",k))
