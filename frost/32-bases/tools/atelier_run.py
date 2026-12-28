"""Rebuild the Studio models from the RC5 archive. Optional family list after the path."""
import atelier17 as A
import atelier_guard as guard
import atelier_volt as volt
import atelier_costume as wardrobe
import atelier_armour as armour
import atelier_shop as shop
import atelier_cells as cells
import atelier_line as line
import atelier_optics as eyes
import atelier_chimes as calls
import atelier_bore as bore
import atelier_ambush as ambush
import atelier_control as desk
import atelier_latch as latch
import atelier_chest as chest
from sys import argv

BOOK={}
def workshop(names,fn):
    for name in names.split():
        assert name not in BOOK
        BOOK[name]=fn

workshop('dummy',guard.blank)
workshop('generator turbo',volt.engine)
workshop('fabricator',shop.solder)
workshop('shredder',shop.pulp)
workshop('charger',shop.dock)
workshop('cell battery bank',cells.storage)
workshop('cable',line.lead)
workshop('meter',line.instrument)
workshop('lamp',line.lamp)
workshop('inlet',line.feed)
workshop('distributor',line.breaker)
workshop('crank',line.handwheel)
workshop('solar wind',line.weather)

workshop('lens periscope',eyes.head)

workshop('viewer patrol',eyes.display)

workshop('beam',eyes.beam)
workshop('watch',eyes.watch)
workshop('geophone',eyes.geophone)

workshop('trip',eyes.contact)
workshop('moth',eyes.moth)

workshop('bell',calls.bell)
workshop('call',calls.call)
workshop('horn',calls.horn)

workshop('dispatch',calls.radio)
workshop('sequencer',calls.sequence)

workshop('sentry',bore.snow)

workshop('lancer',bore.single)
workshop('ratchet',bore.double)
workshop('squall',bore.wind_tunnel)
workshop('railgun',bore.rail)
workshop('torchjet',bore.torch)

workshop('snare',ambush.noose)

workshop('drop_floor',ambush.floor)
workshop('tines',ambush.teeth)

workshop('shove',ambush.shove)

workshop('paint_jet',ambush.paint)
workshop('cut_gate',ambush.gate)

workshop('notices',desk.notices)
workshop('escape',desk.escape)

workshop('diffuser',desk.diffuser)
workshop('last_seal',desk.seal)

workshop('hatch lock shutter',latch.door)

workshop('remote',latch.remote)
workshop('secret',latch.secret)

workshop('vault',chest.vault)
workshop('core',chest.core)

def run(source,names=()):
    A.init(source)
    if not names or 'textures' in names:A.maps()
    if not names or 'crew' in names:wardrobe.workwear()
    if not names or 'plates' in names:armour.run()
    for name in names or BOOK:
        if name in ('textures','crew','plates'):continue
        for style in range(3):
            m=A.Rig(name,style)
            BOOK[name](m)
            m.emit()
    print(len(A.MODIFIED),'files',A.REPORT)

if __name__=='__main__':run(argv[1],argv[2:])
