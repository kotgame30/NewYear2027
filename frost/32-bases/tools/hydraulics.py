"""Hydraulic headgate: common geometry, physical wheel, level glass and pipe telltale."""
import json
from night_shop import P, Form, bake

def form(m):
    crew=m.series=="despicable"
    lab=m.series=="phineas"
    b=m.box
    d=m.disc
    # Anchor feet and a through manifold. The bottom and rear sockets are real FE contacts.
    for x in (1.13,11.44):
        b(x,0,3.8,x+3.43,1.81,15.28,"rubber",north="tread")
    b(1.37,.91,4.27,14.61,3.1,15.62,"steel",north="stitch" if crew else "vents")
    b(5.5,0,6.27,10.5,1.01,11.27,"steel",down="inlet")
    b(5.56,2.52,14.68,10.44,7.4,16,"shadow",south="inlet")
    b(5.71,12.9,6.71,10.29,16,11.29,"copper",up="both")
    b(5.1,14.53,6.1,10.9,15.38,11.9,"steel",north="hazard" if lab else "rib")
    if lab:
        # Crooked retort, asymmetric pressure bell and an unreasonable pressure gauge.
        m.chamfer(1.46,2.91,7.47,12.33,13.43,15.22,"shell",.95,"coil")
        b(11.62,3.05,9.43,14.28,13.22,12.15,"copper")
        for y in (4.39,7.2,10.01,12.7):
            b(11.21,y,9.01,14.71,y+.72,12.59,"lilac",north="rib")
        d(11.81,12.33,2.92,4.82,10.14,"dial","copper")
        b(11.62,11.97,4.51,12.1,14.65,4.89,"hot",angle=45)
        m.plaque(1.58,11.71,6.92,3.66,2.76,"warning")
    elif crew:
        # Diver's faceplate, porthole, striped snorkel and fins.
        m.chamfer(1.61,2.8,6.21,14.67,13.82,15.48,"shell",1.82,"yellow")
        b(2.06,10.06,6,14.21,12.3,15.59,"rubber")
        d(9.91,11.51,3.11,4.24,6.66,"goggle","pale")
        b(1.47,9.4,10.72,2.97,15.56,12.35,"accent",north="hazard")
        b(1.36,14.59,8.52,3.13,15.79,11.29,"edge",north="outlet")
        for x in (2,11.01):b(x,.15,2.27,x+2.99,.89,4.44,"yellow",up="stitch")
    else:
        m.chamfer(1.17,2.78,5.51,14.81,13.86,15.35,"shell",.63,"hatch")
        b(1.36,11.98,4.78,14.65,13.57,6.47,"edge",north="stripe")
        b(11.81,3.86,4.24,14.92,12.21,13.19,"steel",east="vents")
        d(10,11.72,1.91,3.78,5.66,"dial","rubber")
        for x in (1.32,13.7):b(x,12.92,6.84,x+.84,14.53,14.64,"rubber",up="rib")
    d(9.95,7.65,4.1,3.63,9.28,"drumcap","steel")
    d(9.95,7.65,3.08,3.37,3.91,"mesh","rubber")
    b(8.93,6.63,1.26,10.97,8.67,3.73,"copper")
    # Low, conspicuous outlet marking the first cell of the survey.
    b(6.32,1.02,2.88,12.37,3.86,5.54,"copper",north="rib")
    b(6.61,1.47,2.67,12.06,3.37,3.07,"shadow",north="vents")
    # Sight glass, independent scale, illuminated upper intake.
    b(1.95,2.92,4.79,5.52,11.51,8.06,"rubber",north="glass")
    for x in (1.69,5.28):b(x,2.48,3.58,x+.47,11.89,6.18,"edge")
    for y in (2.31,11.16):b(1.56,y,3.41,5.93,y+.78,7.74,"copper")
    for i in range(7):
        y=3.63+i*1.1
        b(4.41 if i%2==0 else 4.93,y,3.53,5.41,y+.19,3.86,"pale")
    m.part("count1")
    b(2.19,3,4.04,5.23,11.07,5.14,"cyan")
    b(2.35,10.65,3.96,5.06,11.12,4.55,"pale")
    m.part("tap")
    b(6.01,14.69,5.98,9.99,15.27,6.17,"cyan",bright=13)
    m.part("body")
    m.status(12.81,2.08,4.05,1.25,1.21)
    # Front-view coordinates also drive picking and the in-game focus outline.
    m.part("act")
    x=9.95
    y=7.65
    rim="yellow" if crew else "copper" if lab else "hot"
    for j,a in enumerate((0,45,-45)):
        if j==0:
            b(x-3.29,y-.31,1.43,x+3.29,y+.31,1.98,"edge" if crew else "steel")
            b(x-.31,y-3.29,1.41,x+.31,y+3.29,2.01,"edge" if crew else "steel")
        for sign in (-1,1):
            if a==0:
                k=y+sign*3.1
                b(x-1.42,k-.41,1.16,x+1.42,k+.41,2.23,rim)
                k=x+sign*3.1
                b(k-.41,y-1.42,1.18,k+.41,y+1.42,2.25,rim)
            else:
                k=x+sign*3.1
                b(k-.41,y-1.49,1.2+j*.02,k+.41,y+1.49,2.22-j*.02,rim,angle=a,pivot=(x,y,1.6))
    d(x,y,1.04,.84,1.74,"bevel","edge",5)
    b(x-.34,y+2.71,.51,x+.34,y+3.42,1.29,"lilac" if lab else "pale")
    if lab:d(x-3.08,y,.67,.34,1.31,"gem","lilac",5)
    if crew:
        for xx in (x-2.55,x+1.46):
            b(xx,y-.54,1.14,xx+1.09,y+.54,2.19,"accent",north="stitch")
    m.part("body")

def generate():
    for series in P.SERIES:
        m=Form(series,"sluice")
        form(m)
        bake(m)
    P.states("sluice")
    P.RECIPES["sluice"]=(["CPC","GWG","IRI"],1)
    P.recipe("sluice")
    P.write(P.ART/"blockstates/basin.json",{"variants":{"":{"model":"minecraft:block/air"}}})
    P.write(P.DATA.parent/"minecraft/tags/fluid/water.json",{"replace":False,"values":["frostbases:headwater"]})
    for i,language in enumerate(("ru_ru","en_us")):
        path=P.ART/"lang"/(language+".json")
        data=json.loads(path.read_text(encoding="utf-8"))
        names=(("Водяной затвор","Водолазный затвор","Затопинатор"),("Flood valve","Diving valve","Flood-inator"))[i]
        data["block.frostbases.sluice"]=names[0]
        for series,name in zip(P.SERIES,names):data["block.frostbases.sluice."+series]=name
        data["block.frostbases.basin"]=data["fluid.frostbases.headwater"]=("Вода под напором","Pressurised water")[i]
        data["power.frostbases.port.sluice"]=("Контакты · сзади и снизу. Вода сверху","Rear or bottom power. Water from above.")[i]
        data["power.frostbases.use.sluice"]=("Медь · осмотр. Ведро · бак. Вентиль · вода.","Copper for survey. Bucket for water. Turn the wheel.")[i]
        for key,text in {
            "bucket_in":("Налить воду","Fill tank"),"bucket_out":("Набрать ведро","Take water"),
            "basin":("Проверить комнату","Survey room"),"spill":("Срезать тягу и осушить","Cut release cable"),
            "tank":("Бак и режим","Tank and trigger"),"return_water":("Вернуть воду","Drain room"),
            "flood":("Открыть затвор","Flood room")}.items():
            data["power.frostbases.aim."+key]="%s  ·  "+text[i]
        P.write(path,data)

if __name__=="__main__":generate()
