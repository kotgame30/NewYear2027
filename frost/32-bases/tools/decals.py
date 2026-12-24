"""Small hand-lettered factory plates, safety signs and illustrated cabinet decals."""
from pixels import Sprite, shift, mix, grain
from materials import PALETTE, INK, IVORY, DARK

# Five by seven stencils. A row is encoded as a 5 bit mask.
TYPE = {
    'A':[14,17,17,31,17,17,17], 'B':[30,17,17,30,17,17,30], 'C':[15,16,16,16,16,16,15],
    'D':[30,17,17,17,17,17,30], 'E':[31,16,16,30,16,16,31], 'F':[31,16,16,30,16,16,16],
    'G':[15,16,16,19,17,17,15], 'H':[17,17,17,31,17,17,17], 'I':[31,4,4,4,4,4,31],
    'K':[17,18,20,24,20,18,17], 'L':[16,16,16,16,16,16,31], 'M':[17,27,21,21,17,17,17],
    'N':[17,25,21,19,17,17,17], 'O':[14,17,17,17,17,17,14], 'P':[30,17,17,30,16,16,16],
    'R':[30,17,17,30,20,18,17], 'S':[15,16,16,14,1,1,30], 'T':[31,4,4,4,4,4,4],
    'U':[17,17,17,17,17,17,14], 'V':[17,17,17,17,17,10,4], 'W':[17,17,17,21,21,21,10],
    'Y':[17,17,10,4,4,4,4], 'Z':[31,1,2,4,8,16,31], '0':[14,17,19,21,25,17,14],
    '1':[4,12,4,4,4,4,14], '2':[14,17,1,2,4,8,31], '-':[0,0,0,31,0,0,0],
    '.':[0,0,0,0,0,0,4], '!':[4,4,4,4,4,0,4], ' ':[0]*7,
    'Б':[31,16,16,30,17,17,30], 'П':[31,17,17,17,17,17,17], 'Д':[14,10,10,10,10,31,17],
    'Г':[31,16,16,16,16,16,16], 'Л':[7,9,9,9,9,9,17], 'Я':[15,17,17,15,5,9,17],
    'Ы':[17,17,17,29,19,19,29], 'Ь':[16,16,16,30,17,17,30], 'И':[17,17,19,21,25,17,17],
    'У':[17,17,17,15,1,2,28], 'Ф':[4,14,21,21,21,14,4], 'Ш':[21,21,21,21,21,21,31],
}
# Lowercase for the original lab sign. Preserve the ascenders and dotted i at 1x.
TYPE.update({
    'o':[0,0,14,17,17,17,14], 'f':[6,9,8,30,8,8,8], 'e':[0,0,14,17,31,16,14],
    'n':[0,0,22,25,17,17,17], 's':[0,0,15,16,14,1,30], 'h':[16,16,30,17,17,17,17],
    'm':[0,0,26,21,21,21,21], 'i':[4,0,12,4,4,4,14], 'r':[0,0,22,25,16,16,16],
    't':[8,8,30,8,8,9,6], 'z':[0,0,31,2,4,8,31], 'v':[0,0,17,17,17,10,4],
    'l':[12,4,4,4,4,4,14], 'c':[0,0,15,16,16,16,15],
})
for a, b in zip("АВСЕНКМОРТХ", "ABCEHKMOPTX"):
    if b in TYPE:
        TYPE[a] = TYPE[b]


def write(s, text, y, c, scale=1, x=None):
    if x is None:
        x = (s.w - (len(text)*6-1)*scale)//2
    for i, letter in enumerate(text):
        for row, mask in enumerate(TYPE[letter]):
            for col in range(5):
                if mask & (16 >> col):
                    s.rect(x+(i*6+col)*scale, y+row*scale, scale, scale, c)


def metal(w, h, color):
    s = Sprite(w, h, INK)
    s.plate(1, 1, w-2, h-2, color, 2, .75)
    for x in (3, w-4):
        for y in (3, h-4):
            s.screw(x, y)
    return s


def stickers(folder):
    for tag, c in (("denim", 0x375e86), ("turquoise", 0x18ada8)):
        p = Sprite(16, 16)
        p.plate(0, 0, 16, 16, c)
        p.png(folder / (tag+".png"))
    for i, (name, (coat, steel, rim, trim, hot, low)) in enumerate(PALETTE.items()):
        label = metal(96, 16, steel)
        write(label, ("СЕВЕР  -  01", "НЕ ТРОГАТЬ!", "ПАКОСТИ ИНК.")[i], 5, trim)
        title = metal(96, 16, steel)
        write(title, ("FROST WAR", "МИНЬОНЫ", "ИНАТОРЫ")[i], 4, trim)
        badge = metal(64, 32, coat)
        badge.mountains(12, 6, 3, IVORY)
        badge.stripes(12, 25, 39, 3, trim)
        rear = metal(96, 96, coat)
        rear.rect(6, 6, 84, 84, INK, 3)
        rear.plate(7, 7, 82, 82, steel, 3)
        rear.mountains(22, 16, 4, IVORY)
        write(rear, "FW-02", 48, IVORY, 2)
        for y in range(66, 82, 5):
            rear.rect(19, y, 58, 3, INK)
            rear.rect(21, y+3, 54, 1, rim)
        imgs = dict(label=label, title=title, badge=badge, rear=rear, display=badge, react=badge, sleep=badge)
        for key, pic in imgs.items():
            pic.png(folder / f"{name}_{key}.png")
    from portraits import references
    references(folder, write)
