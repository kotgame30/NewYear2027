"""Build the 0.9.8 pair from the verified 0.9.7 archives and a freshly built Groundwork."""
import hashlib
from io import BytesIO
import json
from pathlib import Path
import shutil
import sys
import tomllib
from tempfile import TemporaryDirectory
from zipfile import ZipFile, ZipInfo

VERSION = "0.9.8"
BASE = {"Server-Setup.zip":"63DFE97E942D7262522D41C83C89129FAA180859D4B19B2B44F4F332E8652F0B",
        "Guest.mrpack":"39219CB4188CDDB8BB3248CAA3BF2C69B2715C25B3C6A02946F83DA585B7E2FB"}
MANIFEST = "F360DB6F9FB6F2A2EA23836C6F95EDFF7BE368A76C326883EBAE37E1C59EAFA1"
GROUND, LYNX = "LuckyGroundwork.jar", "FrostLynx.jar"
START, SERVER = "Start-DeepWinter.ps1", "server.ps1"
INDEX = "modrinth.index.json"

def require(ok, text):
    if not ok:
        raise ValueError(text)

def sha(data):
    return hashlib.sha256(data).hexdigest().upper()

def checksum(file):
    with file.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest().upper()

def lines(hashes):
    return "".join(f"{h}  {name}\n" for name,h in hashes.items()).encode("ascii")

def encoded(data):
    return (json.dumps(data, ensure_ascii=False, indent=2)+"\n").encode()

def once(text, key, new):
    require(text.count(key)==1, "Changed baseline: "+key)
    return text.replace(key,new)

def retarget_lynx(old):
    # The 0.9.7 companion declares an exact Groundwork dependency. No class or asset edits.
    output=BytesIO()
    with ZipFile(BytesIO(old)) as source, ZipFile(output,"w") as dst:
        for info in source.infolist():
            data=source.read(info)
            if info.filename=="META-INF/neoforge.mods.toml":
                text=once(data.decode(),'version="0.9.7"','version="0.9.8"')
                data=once(text,'versionRange="[0.9.7]"','versionRange="[0.9.8]"').encode()
            dst.writestr(info,data)
    return output.getvalue()

def launcher(data, entry):
    code=data.decode("utf-8-sig").replace("\r\n","\n")
    code=once(code,"[switch]$PrepareOnly,", "[switch]$Party,\n    [switch]$PrepareOnly,")
    code=once(code,"$runtime=Join-Path $root 'runtime'",r"""$runtime=Join-Path $root 'runtime'
if($Party){
    $runtime=Join-Path $root 'runtime-party'
    if(!$PSBoundParameters.ContainsKey('Port')){$Port=59122}
}
$flag=Join-Path $runtime '.party-server'
$mark=Join-Path $runtime 'Frost1211/.lodge-only'
if(Test-Path -LiteralPath $runtime){
    foreach($check in @($runtime,"$runtime/Frost1211","$runtime/mods","$runtime/config")){
        if((Test-Path -LiteralPath $check) -and ((Get-Item -Force -LiteralPath $check).Attributes -band [IO.FileAttributes]::ReparsePoint)){
            throw 'Linked runtime paths are not supported.'
        }
    }
    if($Party){
        if(!(Test-Path -LiteralPath $flag) -or (Get-Content -LiteralPath $flag -Raw).Trim() -cne 'party'){throw 'Expected a separate party installation.'}
        if((Test-Path -LiteralPath "$runtime/Frost1211") -and (!(Test-Path -LiteralPath $mark) -or (Get-Content -LiteralPath $mark -Raw).Trim() -cne 'lodge-1')){throw 'Never reuse a campaign world for a party.'}
        if(Test-Path -LiteralPath "$runtime/blue-watch.properties"){throw 'Do not configure the tower in the party instance.'}
    }elseif((Test-Path -LiteralPath $flag) -or (Test-Path -LiteralPath $mark)){throw 'Party saves require -Party.'}
}""")
    if entry==START:
        code=once(code,"-Value 'Frost1211'","-Value 'Frost1211'\n if($Party){Set-Content -LiteralPath $flag -Encoding ASCII -Value 'party'}")
        code=once(code,'-Port $Port -PrepareOnly:', '-Port $Port -Party:$Party -PrepareOnly:')
    else:
        code=once(code,"if(!(Test-Path -LiteralPath $runtime)){",
                  "if(!(Test-Path -LiteralPath $runtime)){\n    if($Party){throw 'Use Start-DeepWinter.ps1 -Party first.'}")
        code=once(code,'-DestinationPath $runtime','-DestinationPath $runtime\n            if($Party){Set-Content -LiteralPath $mark -Encoding ASCII -Value "lodge-1"}')
        code=once(code,'& $java -Xms512m',r"""$modeArg=if($Party){'-Dfrost.lodge=true'}else{'-Dfrost.lodge=false'}
        & $java $modeArg -Xms512m""")
    return code.replace("\n","\r\n").encode("ascii")

def pack(source, output, changes):
    with ZipFile(output,"x") as dst:
        names=source.namelist()
        require(len(names)==len(set(names)) and changes.keys()<=set(names),"Unexpected inventory")
        for filename in sorted(names):
            meta=ZipInfo(filename,(2000,1,1,0,0,0))
            meta.create_system=0
            if filename in changes:
                dst.writestr(meta,changes[filename])
            else:
                with source.open(filename) as src,dst.open(meta,"w") as target:
                    shutil.copyfileobj(src,target,1024*1024)

def main(base, jars, output):
    description=base/"FrostWar-0.9.7-manifest.json"
    require(checksum(description)==MANIFEST,"Wrong baseline manifest")
    manifest=json.loads(description.read_bytes())
    original={key:base/f"FrostWar-0.9.7-BlueWatch-{key}" for key in BASE}
    for key,path in original.items():
        require(checksum(path)==BASE[key],"Wrong baseline "+key)
    ground=(jars/GROUND).read_bytes()
    with ZipFile(BytesIO(ground)) as jar:
        require(tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8-sig"))["mods"][0]["version"]==VERSION,"Wrong Groundwork")
        require(jar.getinfo("groundwork/LodgeParty.class").file_size>0,"No party")
    with ZipFile(original["Server-Setup.zip"]) as server:
        lynx=retarget_lynx(server.read(LYNX))
    mods={GROUND:ground,LYNX:lynx}
    pins={}
    for mod in manifest["firstPartyMods"]:
        name=mod["file"]
        if name in mods:
            mod["sha256"]=sha(mods[name])
        pins[name]=mod["sha256"]
    manifest.update(version=VERSION,base="v0.9.7",artifacts=[])
    output.mkdir(parents=True,exist_ok=True)
    require(not any(output.iterdir()),"Choose an empty output directory")
    with TemporaryDirectory(dir=output) as temp:
        sums={}
        for kind,old in original.items():
            dest=Path(temp)/f"FrostWar-{VERSION}-Lodge-{kind}"
            with ZipFile(old) as z:
                if kind=="Guest.mrpack":
                    index=json.loads(z.read(INDEX))
                    index.update(versionId=VERSION,name="FROST WAR · Зимняя резиденция",
                                 summary="Кампания и отдельная вечеринка с ледовым забегом.")
                    changes={INDEX:encoded(index),**{"overrides/mods/"+k:v for k,v in mods.items()}}
                else:
                    changes={**mods,"SHA256SUMS.txt":lines(pins),
                             "README.md":Path(__file__).with_name("PLAY.md").read_text(encoding="utf8").replace("\r\n","\n").encode(),
                             **{n:launcher(z.read(n),n) for n in (START,SERVER)}}
                pack(z,dest,changes)
            sums[dest.name]=checksum(dest)
            manifest["artifacts"].append(dict(file=dest.name,bytes=dest.stat().st_size,sha256=sums[dest.name]))
        info=Path(temp)/f"FrostWar-{VERSION}-manifest.json"
        info.write_bytes(encoded(manifest))
        sums[info.name]=checksum(info)
        (Path(temp)/"SHA256SUMS.txt").write_bytes(lines(sums))
        for file in list(Path(temp).iterdir()):
            file.rename(output/file.name)
    print(lines(sums).decode(),end="")

if __name__=="__main__":
    if len(sys.argv)!=4:
        raise SystemExit("python pack.py <release-0.9.7> <jars> <empty-output>")
    main(*map(Path,sys.argv[1:]))
