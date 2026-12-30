from .mesh import *
import importlib,os
def generate(kinds):
    out={}
    for k in [*kinds,'arrow','round','sword']:
        part=importlib.import_module('.'+k,__name__).make()
        assert len(part.by)>20 if k in kinds else len(part.root.faces)>0
        assert part.key==k
        mesh,texture=part.bake()
        out['rig/'+k+'.bin']=mesh
        out['textures/entity/'+k+'.png']=texture
    # Solid texel for the vertex-coloured, soft-edged ribbons.
    stream=io.BytesIO()
    Image.new('RGBA',(4,4),(255,255,255,255)).save(stream,'PNG')
    out['textures/entity/light.png']=stream.getvalue()
    return out
