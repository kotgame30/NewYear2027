"""Repackage the pinned v0.9.9 guest and clean world with the v0.9.10 first-party modules."""
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import shutil
import sys
import tomllib
from zipfile import ZipFile, ZipInfo

VERSION = "0.9.10"
OLD = "FrostWar-0.9.9-Magpie-"
NEW = "FrostWar-0.9.10-Magpie-"
PINS = {
    OLD+"Guest.mrpack": "BD7A3DFCA85560FF374B60ED3C41D1F8979AE313817C611DEDDE1222C7371FF1",
    OLD+"Server-Setup.zip": "C7270A67F4A3093E2006A9168CA9B7FF6A0CC1E91E9066DD5ED01D00A25B8556",
    "FrostWar-0.9.9-manifest.json": "8D0C9981EE2BC44FAAB47CD7C381FEE310FF8D7D1FE7C318B8A2CE5476060CAF",
}
MODS = {"LastStitch.jar":"stitch","EntrActe.jar":"entracte","FrostTheatre.jar":"frosttheatre"}

def require(ok, text):
    if not ok:
        raise ValueError(text)

def digest(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest().upper()

def sha(data):
    return hashlib.sha256(data).hexdigest().upper()

def js(data):
    return (json.dumps(data, ensure_ascii=False, indent=2)+"\n").encode()

def once(s, a, b):
    require(s.count(a)==1, "Changed baseline script: "+a)
    return s.replace(a,b)

def script(data, server):
    s=data.decode("ascii").replace("\r\n","\n")
    s=once(s,"$runtime=Join-Path $root 'runtime'",
      "$runtime=Join-Path $root 'runtime'\nif($Magpie){$runtime=Join-Path $root 'runtime-theatre'}")
    if server:
        s=once(s,"    if(!(Select-String '^level-name=Frost1211$' server.properties -Quiet))",
          """    if($Magpie){
        foreach($key in 'online-mode','enforce-secure-profile'){
            $matches=@(Get-Content -LiteralPath 'server.properties' | Where-Object {$_ -match ('^\\s*'+$key+'\\s*[=:]')})
            if($matches.Count -ne 1 -or $matches[0] -cne "$key=true"){throw "Theatre requires $key=true"}
        }
    }
    if(!(Select-String '^level-name=Frost1211$' server.properties -Quiet))""")
        s=once(s,"        & $java $modeArg $magpieArg -Xms512m",
          """        $snowArg=if($Magpie){'-Dfrost.snowTheatre=true'}else{'-Dfrost.snowTheatre=false'}
        & $java $modeArg $magpieArg $snowArg -Xms512m""")
    return s.replace("\n","\r\n").encode("ascii")

def rewrite(source, output, changes):
    with ZipFile(source) as a, ZipFile(output,"x") as b:
        names=a.namelist()
        require(len(set(names))==len(names) and changes.keys()<=set(names),"Unexpected ZIP entries")
        for name in sorted(names):
            p=PurePosixPath(name)
            require(not p.is_absolute() and ".." not in p.parts and "\\" not in name,"Unsafe ZIP path")
            z=ZipInfo(name,(2000,1,1,0,0,0))
            z.create_system=0
            if name in changes:
                b.writestr(z,changes[name])
            else:
                with a.open(name) as x,b.open(z,"w") as y:
                    shutil.copyfileobj(x,y,1024*1024)

def main(base, jars, output):
    for name,pin in PINS.items():
        require(digest(base/name)==pin,"Wrong baseline: "+name)
    manifest=json.loads((base/"FrostWar-0.9.9-manifest.json").read_bytes())
    blobs={name:(jars/name).read_bytes() for name in MODS}
    for name,mod_id in MODS.items():
        with ZipFile(io.BytesIO(blobs[name])) as z:
            mod,=tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode("utf-8-sig"))["mods"]
            require(mod["modId"]==mod_id and mod["version"]==VERSION and z.testzip() is None,"Wrong built mod")
    manifest.update(version=VERSION,base="v0.9.9",artifacts=[])
    for item in manifest["firstPartyMods"]:
        if item["file"] in blobs:
            item["sha256"]=sha(blobs[item["file"]])
    output.mkdir(parents=True,exist_ok=True)
    require(not any(output.iterdir()),"Output must be empty")
    guest=output/(NEW+"Guest.mrpack")
    server=output/(NEW+"Server-Setup.zip")
    with ZipFile(base/(OLD+"Guest.mrpack")) as z:
        index=json.loads(z.read("modrinth.index.json"))
    index.update(versionId=VERSION,name="FROST WAR: Snow Theatre",summary="Five floors, four mobs and the two-phase Magpie.")
    rewrite(base/(OLD+"Guest.mrpack"),guest,{"modrinth.index.json":js(index),**{"overrides/mods/"+n:b for n,b in blobs.items()}})
    with ZipFile(base/(OLD+"Server-Setup.zip")) as z:
        original=z.read("README.md").decode("utf-8-sig")
        # Strip the tag-specific 0.9.9 instructions, retaining the underlying setup documentation.
        base_note=original.split("\n# ",2)[-1]
        changes={name:script(z.read(name),name=="server.ps1") for name in ("server.ps1","Start-DeepWinter.ps1")}
        require(sha(z.read("Frost1211.zip"))==manifest["world"]["archiveSha256"],"Base map hash changed")
        with ZipFile(io.BytesIO(z.read("Frost1211.zip"))) as world:
            bad={"playerdata","advancements","stats","session.lock","usercache.json","ops.json","frost_snow_play.dat"}
            require(all(p.parts[0]=="Frost1211" and not bad.intersection(p.parts) and ".." not in p.parts
                       for p in map(PurePosixPath,world.namelist())),"Base map contains progress or unsafe data")
    changes.update(blobs)
    changes["README.md"]=(Path(__file__).with_name("PLAY.md").read_text("utf-8")+"\n\n# "+base_note).encode()
    changes["SHA256SUMS.txt"]="".join(f'{o["sha256"]}  {o["file"]}\n' for o in manifest["firstPartyMods"]).encode("ascii")
    rewrite(base/(OLD+"Server-Setup.zip"),server,changes)
    for p in (guest,server):
        manifest["artifacts"].append(dict(file=p.name,bytes=p.stat().st_size,sha256=digest(p)))
    outjson=output/f"FrostWar-{VERSION}-manifest.json"
    outjson.write_bytes(js(manifest))
    with ZipFile(guest) as g, ZipFile(server) as s:
        for mod in manifest["firstPartyMods"]:
            n=mod["file"]
            require(sha(g.read("overrides/mods/"+n))==mod["sha256"]==sha(s.read(n)),"Client/server mod mismatch: "+n)
        require(sha(s.read("Frost1211.zip"))==manifest["world"]["archiveSha256"],"Packaged map changed")
    sums="".join(f"{digest(p)}  {p.name}\n" for p in (guest,server,outjson))
    (output/"SHA256SUMS.txt").write_text(sums,encoding="ascii",newline="\n")
    print(sums,end="")

if __name__=="__main__":
    require(len(sys.argv)==4,"python pack.py <release-0.9.9> <built-jars> <empty-output>")
    main(*map(Path,sys.argv[1:]))
