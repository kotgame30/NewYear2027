"""Run last, after the block, power and legacy accessory passes.
    python -B tools/field_kit.py
Only the portable catalog and its first-person meshes are emitted. No recipes or IDs.
"""
from pathlib import Path
from copy import deepcopy
from field_stock import Kit
from field_ink import paint
import field_bench as bench
import field_radio as radio
import field_parts as parts

ASSETS=Path(__file__).resolve().parents[1]/"resources/assets/frostbases"
TOOLS={
    "drill":bench.drill, "repair_kit":bench.repair, "lock_probe":bench.probe,
    "spanner":bench.spanner, "cutters":bench.cutters, "wedge":bench.wedge,
    "tester":radio.tester, "finder":radio.finder, "pack":radio.pack,
    "aerial":radio.aerial, "mark":radio.mark, "tuner":radio.tuner,
    "substrate":parts.substrate, "board":parts.board, "winding":parts.winding,
    "servo":parts.servo, "optic":parts.optic, "radio":parts.radio,
    "driver":parts.driver, "cassette":parts.cassette, "round":parts.round_cell,
    "escapement":parts.escapement, "air_filter":parts.filter_insert,
    "mechanical_seal":parts.mechanical_seal,
    "impression":parts.paper, "builders_chalk":parts.chalk,
    **dict.fromkeys(("resin_dose","mist_dose","frost_dose"),parts.charge),
    **dict.fromkeys(("pass","pass_standard","pass_despicable","pass_phineas"),parts.pass_card),
    **dict.fromkeys(("yard_host","yard_raider"),parts.badge),
    **dict.fromkeys(("respirator","respirator_low","respirator_good"),parts.mask),
}


def variant(dest,m,model,key,predicate):
    m.overrides.append(dict(predicate=predicate,model="frostbases:item/field/"+key))
    model.dynamic=False
    model.overrides=[]
    model.bake(dest,key)


def gauge(m,step,array):
    """Whole static poses outside first person. No client-only direction, scan results,
    alarm status or hidden tags are exposed. A real antenna changes the silhouette."""
    v=deepcopy(m)
    if v.key=="finder" and array:
        v.live.add("whip")
        v.live.remove("array")
    if v.key=="pack":
        # Five equal 45 degree increments are legal JSON poses by switching the
        # major axis of the hand. The in-hand index itself is continuously variable.
        del v.pieces["needle"]
        if step==1:
            p=(4.47,6.85,13,6.96,7.09,13.18)
        elif step in (2,3):
            p=(6.59,6.72,13,6.83,9.21,13.18)
        else:
            p=(6.46,6.85,13,8.95,7.09,13.18)
        v.box(*p,"red","needle",angle=22.5 if step%2==0 else -22.5,pivot=(6.71,6.97,13.08))
    lamp="charge" if v.key=="finder" else "lamp"
    axis,distance={"drill":(0,.67),"finder":(1,1),"pack":(1,1.12)}[v.key]
    for i in range(step):
        tile=deepcopy(v.pieces[lamp][0])
        for endpoint in ("from","to"):
            tile[endpoint][axis]=round(tile[endpoint][axis]+distance*i,4)
        v.pieces["body"].append(tile)
    return v


def public_poses(dest,m):
    if m.key=="air_filter":
        worn=Kit(m.key)
        parts.filter_insert(worn,True)
        variant(dest,m,worn,"filter_worn",{"frostbases:spent":1})
    elif m.key in ("drill","pack","finder"):
        full=6 if m.key=="drill" else 5
        for array in ([False,True] if m.key=="finder" else [False]):
            for step in range(0 if array else 1,full+1):
                pred={"frostbases:cell":step/full}
                if array:pred["frostbases:aerial"]=1
                key=m.key+("_yagi_" if array else "_cell_")+str(step)
                variant(dest,m,gauge(m,step,array),key,pred)


def build(dest=ASSETS):
    paint(dest)
    for key,shape in TOOLS.items():
        m=Kit(key)
        shape(m)
        public_poses(dest,m)
        m.bake(dest)


if __name__=="__main__":build()
