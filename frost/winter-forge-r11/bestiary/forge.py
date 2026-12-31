"""Build FrostBestiary from Java sources, procedural models and licensed sound effects."""
import argparse, concurrent.futures, io, json, math, os, struct, subprocess, sys, tempfile, zipfile
from pathlib import Path

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here.parent / "tools"))
from build import dump, package, sha, js

jar = "FrostBestiary-1.0.0.jar"
prefix = "assets/frostbestiary/"
names_by_model = js(here / "names.json")
assert len(names_by_model) == 14


def compile_sources(cp_file, dest):
    cp = cp_file.read_text("utf-8-sig").strip().splitlines()
    cp = os.pathsep.join(x.strip().replace("\\", "/") for x in cp if x.strip())
    files = sorted((here / "src").rglob("*.java"))
    args = dest.parent / "compile.args"
    args.write_text('-encoding UTF-8 -proc:none --release 21 -g:source,lines\n'
                    f'-cp "{cp}"\n-d "{dest.as_posix()}"\n'
                    + "\n".join(f'"{p.as_posix()}"' for p in files), encoding="utf-8")
    subprocess.run(["javac", "-J-Dfile.encoding=UTF-8", "@" + str(args)], check=True)
    classes = {p.relative_to(dest).as_posix():p.read_bytes() for p in dest.rglob("*.class")}
    assert classes and all(k.startswith("fw/beast/") for k in classes)
    return classes


def generate_models(cache):
    # The sculptors use local module names. Isolate their imports and output directories.
    def generate(key):
        script = here / "models" / key / "build.py"
        subprocess.run([sys.executable, "-B", str(script), str(cache / key)], check=True)

    with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
        list(pool.map(generate, names_by_model))


def assetpack(cache):
    from PIL import Image
    resources = here / "resources"
    out = {k: (resources / k).read_bytes() for k in (
        "META-INF/neoforge.mods.toml", prefix + "sounds.json", prefix + "SOUNDS.txt"
    )}
    for sound in (resources / prefix / "sounds").rglob("*.ogg"):
        out[sound.relative_to(resources).as_posix()] = sound.read_bytes()
    assert len([k for k in out if k.endswith(".ogg")]) == 98
    for event in json.loads(out[prefix + "sounds.json"]).values():
        for sound in event["sounds"]:
            assert prefix + "sounds/" + sound.split(":")[1] + ".ogg" in out
    # Match the trailing blank line of the R13.2 descriptor.
    out["META-INF/neoforge.mods.toml"] += b"\r\n"
    out["pack.mcmeta"] = dump({"pack":{"description":"Frost War · Бестиарий","pack_format":34}})
    names={'item.frostbestiary.ember':'Тёплый огарок','item.frostbestiary.ember.hint':'Использовать · ночное зрение на 2 минуты'}
    for k, (base, title) in names_by_model.items():
        root = cache / k
        names['entity.'+('frostbestiary.' if k=='candle' else 'minecraft.')+base]=title
        rig=(root/'rig'/f'{k}.bin').read_bytes()
        atlas=(root/f'textures/entity/{k}.png').read_bytes()
        frames=js(root/f'animations/{k}.json')
        magic,count,size=struct.unpack('>4sHH',rig[:8])
        assert magic==b'FWM1' and Image.open(io.BytesIO(atlas)).size==(size,size)
        buf=io.BytesIO()
        bones=list(next(iter(frames.values()))['frames'][0])
        assert count==len(bones)
        buf.write(struct.pack('>4sH',b'FBC1',count))
        def name(s):
            b=s.encode('ascii');buf.write(struct.pack('>H',len(b))+b)
        for b in bones:name(b)
        buf.write(struct.pack('>H',len(frames)))
        for key,t in frames.items():
            name(key)
            n=len(t['frames'])
            buf.write(struct.pack('>f?H',t['fps'],t['loop'],n))
            if t['loop']:assert t['frames'][0]==t['frames'][-1],(k,key)
            row=struct.Struct('>'+str(count*9)+'f')
            for fr in t['frames']:
                u=[x for b in bones for x in fr[b]]
                assert len(fr)==count and all(math.isfinite(x)for x in u)
                buf.write(row.pack(*u))
        out[prefix+'tracks/'+k+'.bin']=buf.getvalue()
        out[prefix+'rig/'+k+'.bin']=rig
        out[prefix+'textures/entity/'+k+'.png']=atlas
    out[prefix+'lang/ru_ru.json']=dump(names)
    out[prefix+'lang/en_us.json']=dump({'entity.frostbestiary.candle':'Wandering Candle','item.frostbestiary.ember':'Warm Candle Stub','item.frostbestiary.ember.hint':'Use for two minutes of night vision'})
    out['data/frostbestiary/loot_table/entities/candle.json']=dump({'type':'minecraft:entity','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'frostbestiary:ember'}]}]})
    out[prefix+'models/item/ember.json']=dump({'parent':'minecraft:item/generated','textures':{'layer0':'frostbestiary:item/ember'}})
    grid=['.......b........','......brb.......','.....brrrb......','.....brwrb......','......bwb.......','.......k........','....kkkkkkk.....','...kwwwwyyyk....','...kywyygygk....','...kgwyggggk....','...kgggggggk....','..kgkkkkkkkgk...','.kbltttttttlbk..','.kkbltttttlbkk..','...kkkkkkkkk....','................']
    pal=dict(b='9e4831',r='ff9f31',w='ffffe5',k='23192b',y='ffe698',g='dca35b',l='6de4cd',t='226985')
    im=Image.new('RGBA',(16,16))
    for j,row in enumerate(grid):
        for i,c in enumerate(row):
            if c!='.':im.putpixel((i,j),(*bytes.fromhex(pal[c]),255))
    data=io.BytesIO();im.save(data,format='PNG');out[prefix+'textures/item/ember.png']=data.getvalue()
    return out


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--classpath-file", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    target = args.out / jar
    with tempfile.TemporaryDirectory() as td:
        tmp = Path(td)
        files = compile_sources(args.classpath_file, tmp / "classes")
        generate_models(tmp)
        files.update(assetpack(tmp))
        assert not any(k.startswith("data/minecraft/") for k in files)
        package(target, files)
    with zipfile.ZipFile(target) as z:
        assert z.testzip() is None and all(z.read(k) == v for k,v in files.items())
    print(target.name, sha(target))


if __name__ == "__main__":
    main()
