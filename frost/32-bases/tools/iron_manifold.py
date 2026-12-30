"""Wet equipment, local snow sentry and the double interlock.
The drive and gauges use the public pivots already shared by each manufacturer.
"""
from iron_polar import emit, frame, loop
from iron_castings import calibrated, enamel, NIGHT
import iron_lab as lab


def tank(m):
    b=m.part("body").box
    # Draw straps around the tank without crossing its actual glass.
    for y in (2.12,12.24):
        b(.43,y,2.52,15.61,y+.76,12.88,"p_oil",east="p_steel",west="p_steel")
        for x in (.26,14.57):
            b(x,y-.22,6.41,x+1.18,y+.95,10.03,"p_steel",east="p_bolt",west="p_bolt")
    # A raised curb keeps dirt out of the top filling flange.
    m.collar(8,8,4.63,14.19,15.14,"p_iron","p_grill",7)
    for x in (4.11,10.97):
        for z in (5.84,9.24):b(x,14.94,z,x+.92,15.45,z+.92,"p_tin",up="p_bolt")
    # Left index and a low sediment cleanout with a steel handle.
    b(1.59,13.07,.69,7.17,13.64,4.54,"p_oil",down="p_iron")
    frame(m,7.93,12.99,.51,14.41,15.01,4.63,"d_navy",.36,"d_liquid")
    for x in (.54,14.11):
        b(x,3.01,2.77,x+1.35,12.29,12.86,"d_milk")
        b(x+.11,3.82,3.62,x+1.19,11.36,11.94,"d_slate")
    frame(m,1.56,2.77,.97,7.51,7.18,2.16,"p_steel",.51,"p_fins")
    b(2.07,3.38,.73,6.93,6.48,1.14,"p_sage",north="p_panel2")
    for x in (2.72,5.63):b(x,4.52,.32,x+.64,5.34,.93,"p_steel")
    b(2.79,4.58,.14,6.18,5.29,.49,"p_bakelite",north="p_handle")
    b(6.54,10.38,15.78,12.79,14.99,15.98,"d_milk",south="d_origin")
    b(1.28,10.34,15.71,5.41,14.76,15.97,"p_iron",south="s_manual")
    for x in (1.01,12.77):
        b(x,1.57,15.69,x+2.17,3.76,15.99,"p_steel",south="p_bolt")


def pump(m):
    b=m.part("body").box
    # Motor louvers on the service side. Leave the true FE contact exposed.
    b(5.43,3.12,14.86,10.57,8.26,16,"p_iron",south="inlet")
    b(5.43,0,6.43,10.57,1.11,11.57,"p_iron",down="inlet")
    b(2.37,9.05,15.74,9.44,14.64,15.99,"p_oil",south="s_frame")
    b(10.27,9.36,15.76,14.48,14.33,15.98,"p_oil",south="d_ground")
    # High bridge bolted to the two pump columns. Keep more than a tenth
    # of clearance from every point of the turning crank disc.
    frame(m,4.15,13.62,1.78,11.85,15.79,5.87,"d_mint",.31,"d_pump")
    for x in (3.66,11.24):
        b(x,13.58,2.48,x+1.1,15.64,8.73,"d_deep",north="p_slot")
    for x in (3.83,10.69):
        b(x,13.56,7.99,x+1.62,15.89,11.06,"p_oil",up="p_guard")
        b(x+.23,15.53,8.92,x+1.39,15.99,10.15,"p_steel",up="p_slot")
    for x in (3.83,10.61):
        b(x,4.79,5.84,x+1.82,6.94,8.61,"p_bakelite",north="p_bare")
    # The public renderer lifts the pump ram by exactly 1.77*sin(angle).
    # A Scotch yoke lets the crank pin slide freely across this full stroke.
    # The original brass weight at radius 3.29 would miss the slot.
    m.part("act")
    m.parts["act"][:]=[p for p in m.parts["act"] if p["from"][0]!=10.77]
    loop(m,8,8.35,4.87,.46,1.71,2.72,"d_mint",steps=15)
    b(8.11,7.87,1.28,10.24,8.83,2.19,"p_steel")
    # A rotating square pin fits even at 45 degrees inside the .68 slot.
    b(9.56,8.14,.46,9.98,8.56,1.57,"p_brass")
    b(9.31,7.89,.36,10.23,8.81,.68,"p_steel",north="p_bolt")
    m.part("ram")
    for y in (7.72,8.69):b(5.58,y,.77,10.38,y+.29,1.17,"p_cream")
    for x in (5.56,10.14):b(x,7.87,.76,x+.31,8.83,1.14,"p_steel")
    b(10.26,8.09,.81,14.36,8.61,1.16,"p_steel")
    b(13.53,7.87,.66,14.65,8.82,1.89,"p_iron",north="p_stud")


def sluice(m):
    b=m.part("body").box
    # Bring the pressure gauge out of the valve casting. The dial is still
    # behind the wheel and its pointer rotates about the original spindle.
    for q in m.parts["body"]:
        if q["from"][2]==3.78 and q["to"][2]==5.66:q["from"][2]=3.07
    for q in m.parts["pressure"]:
        for edge in ("from","to"):q[edge][2]=round(q[edge][2]-.71,4)
    # The upper collector and low flared discharge frame the sight glass.
    b(4.72,13.74,6.31,11.28,14.73,11.78,"p_iron",north="p_grill")
    for x in (2.98,11.12):
        b(x,12.98,7.23,x+1.94,15.28,9.54,"p_oil",up="p_panel")
        b(x+.76,13.91,7.64,x+1.16,15.54,9.16,"p_brass")
    for x in (3.39,9.46):
        b(x,1.04,2.21,x+.67,3.67,4.35,"p_oil",north="p_bolt")
    b(3.75,.71,2.16,9.83,1.32,4.57,"p_iron",up="p_tread")
    b(3.52,3.44,2.34,9.68,3.93,4.17,"p_sage")
    for i in range(5):
        x=4.34+i*1.04
        b(x,1.29,2.47,x+.28,3.58,2.87,"p_steel")
    # Shaft bearings. Front and rear wheels are both real clickable controls.
    b(3.99,13.42,3.12,8.01,14.16,6.91,"p_oil",down="p_ink")
    # Hose clamp around the collector. No fictitious pointer on this side.
    b(8.67,12.24,4.23,14.36,13.94,6.18,"d_navy",north="p_fins")
    for x in (8.88,13.29):b(x,12.03,4.09,x+.83,14.23,7.21,"d_rim",north="p_bolt")
    b(1.79,13.52,4.68,4.14,14.19,8.67,"d_milk")
    b(12.88,6.16,15.67,14.38,12.41,15.73,"p_iron")
    m.part("pressure")
    b(5.73,11.45,2.58,6.27,11.99,3.25,"p_steel")
    m.part("act")
    b(5.57,10.38,.17,6.53,11.29,.62,"d_red",north="p_handle")
    m.disc(6.05,7.65,.78,.62,1.49,"p_bolt","p_steel",steps=7)
    m.part("count2")
    b(7.43,10.84,15.87,8.57,11.92,15.99,"p_tin",south="p_bolt")


def spray(m):
    b=m.part("body").box
    # The top butterfly is the quarter-turn filling valve. A fixed engraved
    # arc stays behind it when the glass and handle move independently.
    m.disc(11.16,12.78,1.74,3.28,4.18,"s_tap","p_steel",steps=7)
    b(7.06,13.11,5.94,10.97,14.83,8.72,"p_pipe")
    frame(m,2.09,13.84,5.04,8.73,15.83,9.01,"d_slate",.33,"p_fins")
    b(2.07,13.14,6.72,3.39,14.78,9.34,"d_milk",north="p_slot")
    for x in (7.51,9.49):
        b(x,12.84,5.68,x+.64,14.98,9.21,"p_oil")
    m.disc(5.05,12.13,1.7,5.34,5.93,"s_valve","p_steel",steps=7)
    # This pressure witness follows only the spray block's public working bit.
    m.part("nii_mist")
    b(4.95,11.89,5.08,5.15,13.43,5.27,"p_red")
    b(4.75,11.83,4.96,5.35,12.43,5.51,"p_iron",north="p_stud")
    m.part("body")
    b(1.18,6.98,5.86,2.47,12.77,9.86,"p_pipe",west="p_bare")
    for y in (7.16,11.7):b(1.01,y,5.37,2.67,y+.72,10.47,"p_sage",west="p_bolt")
    for i in range(4):
        b(3.63+i*.91,3.97,3.98,4.08+i*.91,5.63,7.91,"p_steel")
    b(3.17,3.94,3.74,7.69,5.27,4.36,"d_slate",north="d_nozzle")
    m.part("act")
    loop(m,5.05,8.2,2.41,.4,3.39,4.48,"d_navy",steps=9)
    m.disc(5.05,8.2,1.34,1.73,2.36,"p_mesh","p_tin",steps=7)
    for x in (3.92,5.74):b(x,7.89,1.51,x+.44,8.51,2.36,"p_steel",north="p_slot")
    m.part("tap")
    b(11.86,12.59,1.31,13.41,12.98,1.87,"p_red")


def sentry(m):
    b=m.part("body").box
    # A bolted U-shaped shoe carries the two trunnions.
    b(2.41,2.27,5.69,13.59,3.37,10.79,"p_oil",up="p_pad")
    for x in (1.32,12.82):
        b(x,3.42,4.85,x+1.86,6.94,8.29,"d_slate",north="p_guard")
        b(x+.21,6.13,4.73,x+1.69,7.61,6.19,"p_steel",north="p_bolt")
    b(6.07,1.24,5.51,9.93,3.36,6.34,"p_iron")
    m.part("act")
    loop(m,8,7.29,2.31,.53,1.59,3.13,"d_glaze",steps=9)
    m.disc(8,7.29,1.77,1.32,2.26,"s_guard","p_ink",steps=9)
    b(5.02,10.07,4.32,10.98,11.59,6.44,"p_iron",north="p_grill")
    m.disc(8,10.83,.93,3.81,4.84,"s_eye","p_steel",steps=7)
    b(6.46,11.64,3.59,9.52,12.22,5.22,"d_glaze",down="p_ink")


def seal(m):
    # The cartridge slot is genuinely empty without count1. Two separate
    # fingers either side leave its yellow latch visible in the seated pose.
    b=m.part("body").box
    b(4.28,2.49,1.14,11.72,4.87,2.54,"p_steel",north="p_grill")
    b(4.65,2.67,.96,11.35,4.57,1.17,"p_rubber")
    m.part("count1")
    b(4.8,2.76,.49,11.2,4.48,1.28,"p_brass",north="hazard")
    for x in (4.72,10.38):b(x,2.63,.32,x+.9,4.66,1.21,"p_cream",north="p_tread")
    b(6.74,2.9,.13,9.26,4.29,.54,"p_iron",north="p_lock")
    m.part("body")
    lab.console(m)
    m.collar(8,8,2.14,4.52,4.97,"p_iron","p_cold",7)
    # Serious red register with provision for a locking pin. Opening the
    # guard reveals the lever below the five real countdown lamps.
    for x in (1.13,12.41):
        b(x,8.07,2.09,x+2.46,11.92,3.97,"d_oxide",north="p_fins")
        b(x+.17,8.52,1.81,x+2.29,10.63,2.33,"d_oxide",north="p_bolt")
        b(x-.32,3.53,1.47,x+2.78,5.54,2.31,"d_oxide",north="p_guard")
        b(x+.52,5.33,1.36,x+1.94,8.46,2.66,"d_red")
        b(x+.47,11.07,1.47,x+1.99,12.31,2.31,"d_red")
    b(1.17,13.42,9.93,14.83,14.94,13.81,"p_oil",up="p_dust")
    b(5.22,6.13,13.47,10.78,11.58,14.12,"p_steel",south="s_hazard")
    frame(m,3.63,11.97,12.61,12.37,14.52,14.57,"d_oxide",.47,rear="d_danger")
    b(5.5,2.42,13.75,10.5,5.34,16,"p_iron",south="inlet")
    b(5.5,0,5.47,10.5,.57,10.53,"p_iron",down="inlet")
    m.part("breaker")
    b(6.47,9.14,.73,9.53,10.69,1.39,"p_red",north="p_handle")
    m.part("safety")
    b(6.77,8.78,.11,9.23,11.21,.36,"p_iron",north="s_hazard")


def install(Press):
    for k in ("booster","cistern","sluice","diffuser","sentry","last_seal"):
        m=Press("standard",k)
        calibrated(m)
        if k=="last_seal":
            seal(m)
            kit=["breaker","safety"]
        else:
            kit=(lab.sentry if k=="sentry" else lab.hydraulic)(m)
            kit=[key for key in kit if key not in ("body","act")]
            if k=="diffuser":kit+=["tap","nii_mist"]
            if k=="sluice":kit.append("count2")
            {"cistern":tank,"booster":pump,"sluice":sluice,"diffuser":spray,"sentry":sentry}[k](m)
        enamel(m)
        emit(m,["act","sign_live",*kit],extra=NIGHT)
