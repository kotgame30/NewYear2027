"""Read FrostTheatre's FWS1 decorations at rest. Axes are +Y up, +Z front."""
from io import BytesIO
from struct import unpack, calcsize
from zipfile import ZipFile
import numpy as np


_FACES = ((3,2,0,1),(6,7,5,4),(2,6,4,0),(7,3,1,5),(0,4,5,1),(6,2,3,7))
_NORMAL = ((0,0,-1),(0,0,1),(-1,0,0),(1,0,0),(0,-1,0),(0,1,0))
_ATLAS = 'frosttheatre:decor/atlas.png'


def _faces(boxes):
    # SnowRenderer.pack's outward winding, UV inset and lamp tiles.
    for face, indices in enumerate(_FACES):
        for box in boxes:
            tile, mask = box[-2:]
            if not (mask & (1 << face)):
                continue
            width = 2 if face in (2, 3) else 0
            height = 2 if face >= 4 else 1
            du = max(1.05, min(15.3, (box[width+3] - box[width])*16))
            dv = max(1.05, min(15.3, (box[height+3] - box[height])*16))
            row = [*_NORMAL[face], int(tile in (16, 17))]
            for corner in (0, 3, 2, 1):
                bits = indices[corner]
                u = ((tile & 7)*16 + .35 + (du if corner in (1, 2) else 0))/128
                v = ((tile >> 3)*16 + .35 + (dv if corner >= 2 else 0))/64
                row.extend((box[3 if bits & 1 else 0], box[4 if bits & 2 else 1],
                            box[5 if bits & 4 else 2], u, v))
            yield row


def read(jar_path):
    """Return {full_model_id: (texture, float32 quads [N,24])} in model space."""
    with ZipFile(jar_path) as jar:
        jar.getinfo('assets/frosttheatre/decor/atlas.png')
        f = BytesIO(jar.read('assets/frosttheatre/decor/stage.rig'))
    def fields(fmt):
        return unpack('>' + fmt, f.read(calcsize('>' + fmt)))
    def count():
        return fields('H')[0]
    def name():
        return f.read(count()).decode('utf-8')
    if f.read(4) != b'FWS1':
        raise ValueError('Unexpected theatre rig format')
    models = {}
    for _ in range(count()):
        key = name()
        fields('fff')  # Mesh extents
        bones = count()
        rows = []
        for _ in range(bones):
            name()
            # SnowRig.rest is identity for every bone.
            rows.extend(_faces([fields('ffffffBB') for _ in range(count())]))
        for _ in range(count()):
            name()
            _, _, intervals = fields('f?H')
            f.seek((intervals + 1)*bones*12*4, 1)
        if key in models or not rows:
            raise ValueError('Invalid theatre prop: ' + key)
        models[key] = (_ATLAS, np.asarray(rows, dtype=np.float32))
    if f.tell() != len(f.getbuffer()):
        raise ValueError('Truncated or extended theatre rig')
    return models
