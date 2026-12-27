"""Cut stones in the original five blue courts. No triggers or waypoints."""
from forge import *

# Tiny opus sectile panels, read from the approach to each open court.
# The generous dark margins keep the accents visible between the boots.
seals={
    'watchshield':(3856.5,130,-120.5,0,[
        '  +++++++++++  ',
        ' ++bbbbbbbbb++ ',
        '++bbbbbwbbbbb++',
        '+bbbwbbwbbwbbb+',
        '+bbbbwwwwwbbbb+',
        '+bwbbbbwbbbbbw+',
        '+bbwwbbwbbwwbb+',
        ' +bbbwwwwwbbb+ ',
        ' +bbbwbbbbwbb+ ',
        '  +bwbbwbbwb+  ',
        '   +bbbwbbb+   ',
        '    +bbbbb+    ',
        '     ++b++     ',
        '       +       ',
    ]),
    'firecup':(3883.5,144,-159.5,90,[
        '       +       ',
        '     ++o  +    ',
        '    +ooo  +    ',
        '   +oooo++o    ',
        '   ooo*oooo+   ',
        '   +o***ooo+   ',
        '    +***oo+    ',
        '               ',
        ' wwwwwwwwwwwww ',
        '  sbbwwwwwbbs  ',
        '   sssssssss   ',
        '      +s+      ',
        '      +s+      ',
        '    wwwwwww    ',
    ]),
    'quiver':(3948.5,144,-191.5,0,[
        '+++++     +++++',
        '++++       ++++',
        '+++         +++',
        '++ w       w ++',
        '+   w     w   +',
        '     w   w     ',
        '      w w      ',
        '       w       ',
        '      w w      ',
        '     w   w     ',
        '   bw     wb   ',
        '  bb       bb  ',
        ' bbwb     bwbb ',
        ' bbb       bbb ',
        ' bb         bb ',
    ]),
    'ridge':(4085.5,86,-195.5,90,[
        '          ++   ',
        '         ++++  ',
        '          ++   ',
        '     w         ',
        '    www        ',
        '   wwwws   w   ',
        '  wwwswss www  ',
        ' wwbssbsswwbws ',
        'wbbbsbbssswbbss',
        'bbbbbbbbssbbbbs',
        '               ',
        '  +++++++++++  ',
        '      +++      ',
    ]),
    'plumb':(4136.5,83,-186.5,0,[
        '    +++++++    ',
        '  ++   w   ++  ',
        ' +  w  w  w  + ',
        ' +   w w w   + ',
        '+     www     +',
        '+wwwww+++wwwww+',
        '+     www     +',
        ' +   w w w   + ',
        ' +  w  w  w  + ',
        '  ++   w   ++  ',
        '    +++++++    ',
        '       s       ',
        '      +++      ',
        '     +++++     ',
        '    +++++++    ',
    ]),
}

def marks():
    stone={'+':'brass','w':'rime','s':'steel','b':'bluehi','o':'rust','*':'paper'}
    for key,(x,y,z,turn,rows) in seals.items():
        m=make(key)
        for j,row in enumerate(rows):
            assert len(row)==15,(key,j,len(row))
            # Join adjacent tesserae of the same colour into one stone.
            u=0
            while u<len(row):
                v=u+1
                while v<len(row) and row[v]==row[u]:v+=1
                if row[u]!=' ':
                    m.box(stone[row[u]],(u+v-15)*.102,.006,(j-(len(rows)-1)*.5)*.204,(v-u)*.204-.006,.011,.197)
                u=v
        for sign in (-1,1):
            for t in (-1,1):
                m.box('oxide',sign*1.585,.006,t*1.585,.244,.011,.244,pi/4,1)
                m.box('paper',sign*1.585,.012,t*1.585,.131,.006,.131,pi/4,1)
        place(key,x,y+.018,z,turn)
