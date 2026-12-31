"""Pigments for the white bear's winter coat, snow crust and broken irons."""
import io
from pathlib import Path
import sys

import numpy as np
from PIL import Image

if not (Path(__file__).parent / 'art' / 'mesh.py').is_file():
    sys.path.insert(0, str(Path(__file__).resolve().parents[3] / 'wanderers'))
from art.mesh import Rig


def _pack(faces):
    # One square of fur is just under one model unit. The pitted iron needs
    # a finer grid so even the narrow sides of the links show the corrosion.
    for f in faces:
        a, b, c, d = np.asarray(f.ps)
        rate = {'metal': 2.2, 'stone': 1.48, 'snow': 1.23}.get(f.mat.mode, 1.08)
        f.w = max(1, round(rate * max(np.linalg.norm(a-b), np.linalg.norm(d-c))))
        f.h = max(1, round(rate * max(np.linalg.norm(a-d), np.linalg.norm(b-c))))
    order = sorted(faces, key=lambda f: -f.h)
    for dim in (512, 1024, 2048, 4096):
        x = y = row = 0
        for f in order:
            if x+f.w+2 > dim:
                x, y, row = 0, y+row, 0
            f.uv = (x+1, y+1)
            x += f.w+2
            row = max(row, f.h+2)
        if y+row <= dim and all(f.w+2 <= dim for f in faces):
            return dim
    raise ValueError('Bear texture exceeds maximum atlas dimensions')


class Bear(Rig):
    def atlas(self, faces):
        dim = _pack(faces)
        tex = np.zeros((dim, dim, 3), dtype='uint8')
        rng = np.random.default_rng(70727)
        w, h = np.array([(f.w, f.h) for f in faces], dtype='i4').T
        x, y = np.array([f.uv for f in faces], dtype='i4').T
        start = np.cumsum(w*h)-w*h
        index = np.repeat(np.arange(len(faces)), w*h)
        v, u = np.divmod(np.arange(len(index))-start[index], w[index])

        # Two sizes of rectangular colour patches bind the separate guard hairs
        # together. All faces of the same size still get independent patterns.
        def patch(dx, dy):
            px, py = (w+dx-1)//dx, (h+dy-1)//dy
            offsets = np.cumsum(px*py)-px*py
            values = rng.uniform(-1, 1, (px*py).sum())
            return values[offsets[index]+u//dx+px[index]*(v//dy)]

        pixel, block, tuft = patch(1, 1), patch(2, 2), patch(2, 3)
        face = rng.uniform(-1, 1, len(faces))[index]
        pigment = np.array([f.mat.rgb for f in faces], dtype=float)
        mode = np.array([f.mat.mode for f in faces])
        m = mode[index]
        fur = ((mode == 'cloth') & (pigment >= (140, 120, 112)).all(axis=1))[index]
        rgb = pigment[index]
        gain = 1+.067*pixel+.034*block+.025*face
        upward = np.array([f.normal[1] for f in faces])[index]

        # Ivory tips and muted lavender clumps, especially beneath the ruff.
        # Leave room for the moving sunset light in the viewer.
        warmth = .50*patch(1, 1)+.72*patch(2, 2)+.18*tuft
        rgb[fur] += warmth[fur, None]*[7.5, 2, -10.5]
        gain[fur] = (1.016+.056*pixel+.035*block+.016*face
                     +.017*tuft+.054*np.minimum(0, upward))[fur]
        snow = m == 'snow'
        rgb[snow] = rgb[snow]*.81 + np.array([213, 215, 254])*.19
        gain[snow] = (1+.045*pixel+.027*block+.015*face)[snow]
        gain[m == 'light'] = 1

        # Scuffed blue iron under patches of brown oxide. Exposed outside
        # edges retain a narrow band of brighter orange.
        metal = m == 'metal'
        edge = ((u == 0) | (v == 0) | (u == w[index]-1) | (v == h[index]-1))
        large = (w[index] >= 3) & (h[index] >= 3)
        rust = (.54*block+.31*tuft+.29*pixel+.12*face+.22*(edge & large))
        oxide = np.clip((rust[metal, None]-.16)*2.65, 0, 1)
        rgb[metal] += [-13, -2, 21] + oxide*[69, 13, -30]
        gain[metal] = (1+.16*pixel+.11*tuft+.09*face+.18*(edge & large))[metal]
        gain *= np.array([f.light for f in faces])[index]
        tex[y[index]+v, x[index]+u] = np.clip(rgb*gain[:, None], 1, 255).astype('uint8')

        # Copy edge texels into a one-pixel gutter on all four sides.
        for left, top, width, height in zip(x.tolist(), y.tolist(), w.tolist(), h.tolist()):
            area = tex[top-1:top+height+1, left-1:left+width+1]
            area[:, 0], area[:, -1] = area[:, 1], area[:, -2]
            area[0], area[-1] = area[1], area[-2]
        stream = io.BytesIO()
        Image.fromarray(tex).save(stream, format='PNG')
        return stream.getvalue(), dim
