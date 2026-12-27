"""Independent light sources, measured from the unmodified W11 lantern meshes.
Aperture width and height are in local metres before placing the model.
"""
from forge import *
from rigstudy import Reader,V

def old_lamps():
    b=Reader((V/'north/resources/assets/fwnorth/north.bin').read_bytes())
    assert b.i()==0x4e544831
    for _ in range(b.i()):
        model=b.s()
        count=b.i()
        for i in range(count):
            bone=b.s();q=b.array(b.i(),24)
            faces=q[q[:,3]!=0,4:].reshape(-1,4,5)[:,:,:3]
            if model=='keep_lamp_on':
                # The three combat lamps have a taller lens and a separate unlit variant.
                assert len(faces)==336
                pieces=[faces.reshape(-1,3)]
            elif len(faces) and not len(faces)%78:
                # The reusable W11 lamp has 13 emissive cuboids. Do not light
                # a dial, campfire, yellow sign, reflection, or extinguished lamp.
                pieces=faces.reshape(-1,312,3)
            else:continue
            for pts in pieces:
                lo,hi=pts.min(0),pts.max(0)
                w,h,d=hi-lo
                assert .15<w<1.1 and .18<h<1.5 and .13<d<1.1
                yield (model,bone,*((lo+hi)*.5),w,h,d,'watch' if model=='keep_lamp_on' else 'warm')
        b.seek(count*48,1)
        for _ in range(b.i()):
            b.s();b.seek(b.i()*count*48,1)
        b.seek(24,1)
    assert not b.read()

def emit(bank):
    rows=list(old_lamps())
    for m in bank.values():
        for src in m.wicks:
            assert src[0] in m.parts and m.parts[src[0]][0]
            rows.append((m.name,*src[:-1],src[4],src[-1]))
    assert len(rows)==len(set(rows)) and len(rows)>=65
    (OUT/'wicks.csv').write_bytes((''.join(
        ','.join([model,part,*(f'{float(number):.6f}'for number in coords),tone])+'\n'
        for model,part,*coords,tone in rows)).encode('ascii'))
    # Three lobes of the point-spread function. RGB screen blending preserves
    # the dark rim and the warm colour of highlights. No post-processing of
    # the scene, no framebuffer copy and no change to any original texture.
    grid=(np.arange(192)+.5-96)/96
    u,v=np.meshgrid(grid,grid)
    d2=(u*u+v*v)*4.41
    def lobe(width,rgb):
        return np.exp(-d2[:,:,None]/width**2)*np.array(rgb,dtype=float)
    # The upper row is the haze in front of the metalwork. The lower
    # row sits on the glass faces, so a corner post never becomes a bulb.
    haze=lobe(.383,[44,28,13])+lobe(.753,[48,28,11])+lobe(1.36,[24,11,4])
    core=lobe(.36,[117,114,110])+lobe(.87,[115,95,64])+lobe(1.34,[57,38,25])
    cutoff=np.clip((4.41-d2[:,:,None])/1.44,0,1)
    rgb=np.concatenate([haze*cutoff,core*cutoff],axis=0)
    pixels=np.empty((384,192,4),dtype=np.uint8)
    pixels[:,:,:3]=np.clip(np.rint(rgb),0,255)
    pixels[:,:,3]=255
    assert not pixels[0,:,:3].any() and not pixels[:,-1,:3].any()
    # Same falloff with blue and green dominant for the cold signal flame.
    cold=pixels[:,:,[2,1,0,3]].copy()
    cold[:,:,1]=np.rint(cold[:,:,1]*.45+cold[:,:,2]*.55).astype(np.uint8)
    path=OUT/'textures/amber.png'
    Image.fromarray(np.concatenate((pixels,cold),axis=1)).save(path)
    path.with_suffix('.png.mcmeta').write_bytes(b'{"texture":{"blur":true,"clamp":true}}')
    print('Lenses',len(rows),'model sources measured')
