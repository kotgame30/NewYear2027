"""Run one release regression on an explicitly marked disposable, offline loopback setup."""
from pathlib import Path
import sys, subprocess as sub, shutil, argparse, re, socket, hashlib, json
from zipfile import ZipFile

here=Path(__file__).resolve().parent
frost=here.parents[1]

def require(ok, message):
    if not ok: raise ValueError(message)

def patch(path,old,new):
    s=path.read_text(encoding="utf8")
    require(s.count(old)==1,"Changed fixture: "+old[:60])
    path.write_text(s.replace(old,new),encoding="utf8")

def main(a):
    party=a.case=="party"
    six=a.case=="six"
    folder=a.setup.absolute()
    d=folder/("runtime-party" if party else "runtime")
    world=d/"Frost1211"
    for path in [folder,d,world,d/"mods",d/"profiles",d/"probe",d/"server.properties",
                 world/"lucky-integrated.properties",world/"frost-trust.properties"]:
        require(path.resolve()==path,"No redirected paths in QA")
    require((d/"test-fixture").read_text().strip()=="disposable-098","Disposable fixture only")
    props={}
    for line in (d/"server.properties").read_text("latin1").splitlines():
        if not line or line.startswith("#"):continue
        k,eq,v=line.partition("=")
        require(eq and k not in props and re.fullmatch(r"[\w.-]+",k) and not v.endswith("\\"),"property syntax")
        props[k]=v
    for k,v in {"server-ip":"127.0.0.1","online-mode":"false","level-name":"Frost1211",
                "enable-query":"false","enable-rcon":"false"}.items():
        require(props.get(k)==v,"Expected isolated local QA: "+k)
    with socket.socket() as s:s.bind(("127.0.0.1",int(props["server-port"])))
    require((world/".lodge-only").exists()==party and (d/".party-server").exists()==party,"Wrong installation")
    require(not (d/"blue-watch.properties").exists(),"Unmodified QA map only")
    require(not (d/"probe").exists() and not (d/"profiles").exists(),"Use clean probe folders")
    manifest=json.loads((a.pair/"FrostWar-0.9.8-manifest.json").read_bytes())
    for item in manifest["artifacts"]:
        with (a.pair/item["file"]).open("rb") as f:
            require(hashlib.file_digest(f,"sha256").hexdigest().upper()==item["sha256"],"Archive mismatch")
    with ZipFile(a.pair/"FrostWar-0.9.8-Lodge-Server-Setup.zip") as setup:
        for name in ["Start-DeepWinter.ps1","server.ps1","mods.lock.json","SHA256SUMS.txt"]:
            require(setup.read(name)==(folder/name).read_bytes(),"Modified installer "+name)
    with ZipFile(a.pair/"FrostWar-0.9.8-Lodge-Guest.mrpack") as guest:
        for item in manifest["firstPartyMods"]:
            data=guest.read("overrides/mods/"+item["file"])
            require(data==(d/"mods"/item["file"]).read_bytes(),"Client/server mismatch")
            print("PAIR",item["file"],hashlib.sha256(data).hexdigest(),flush=True)
        for mod in manifest["serverModLock"]:
            require(hashlib.sha512((d/"mods"/mod["file"]).read_bytes()).hexdigest()==mod["sha512"],"External dependency")
    require(len(list((d/"mods").glob("*.jar")))==10,"Unexpected mods")
    for marker in ["deep-winter-fixture","beaver-fixture"]:(d/marker).touch()
    check=world/"lucky-integrated.properties"
    if not six:
        for k,old,new in [("event.warning-seconds",25,5),("event.limit-seconds",120,55),
                          ("winter.minimum-players",3,2)]:
            if k+"="+str(new)+"\n" not in check.read_text():
                patch(check,k+"="+str(old),k+"="+str(new))
    probe=d/"probe"
    for name in ["groundwork","probe"]:
        shutil.copytree(frost/"13-frost-1211"/name,d/name)
    mode="six" if six else "privacy"
    count=6 if six else 3 if party else 2
    # Separate identities keep the three two-player scenarios independent on one QA save.
    offset={"access":2,"recovery":4}.get(a.case,0)
    for i in range(1+offset,1+offset+count):
        mods=d/"profiles"/("LuckyLocal"+str(i))/"mods"
        shutil.copytree(d/"mods",mods)
    shutil.copyfile(d/"mods/LuckyGroundwork.jar",d/"LuckyGroundwork.jar")
    script=probe/"test.cjs"
    if offset:patch(script,"'LuckyLocal'+(i+1)","'LuckyLocal'+(i+1+"+str(offset)+")")
    if party:patch(script,"['1','2'].includes(n)","['1','2','3'].includes(n)")
    if six:
        target=probe/"six.cjs"
        shutil.copyfile(frost/"22-trust/probe/six.cjs",target)
        patch(script,"require('./six.cjs')({names","require('./six.cjs')({launch,names")
        patch(target,"async({names","async({launch,names")
        key="    await press(last,156,183);\n    await all(seats,async(who,i)=>{"
        patch(target,key,(here/"sealed.inc.js").read_text()+"\n"+key)
    else:
        scenario=frost/"25-privacy/privacy.cjs" if a.case=="privacy" else here/(a.case+".cjs")
        shutil.copyfile(scenario,probe/"privacy.cjs")
        patch(script,"require('./privacy.cjs')({names,profiles,guestInput,command,tp,logout,clientLines,find,lines})",
                "require('./privacy.cjs')({names,profiles,guestInput,command,tp,logout,clientLines,find,lines,inv,data,stop,start,launch,give,health,world,pos,sleep})")
        patch(script,"if(winter && !(mode==='trust'", "if(winter && !"+str(party).lower()+" && from===0 && !(mode==='trust'")
    # All starts, including restarts, go through the packaged entry point.
    text=script.read_text(encoding="utf8")
    cmd=[str(a.shell),"-NoProfile","-File","./Start-DeepWinter.ps1","-JavaExe",str(a.jdk/"bin/java.exe")]
    if party:cmd.append("-Party")
    launch="    boot=spawn("+json.dumps(cmd[0])+","+json.dumps(cmd[1:])+",{cwd:path.dirname(root),windowsHide:true});\n"
    text=text[:text.index("    const jvm=mode===")]+launch+text[text.index("    read(boot,lines);"):]
    script.write_text(text,encoding="utf8")
    # Require existing client assets. Never fetch into a user's launcher.
    client=probe/"client.cjs"
    text=client.read_text(encoding="utf8")
    text=text[:text.index("async function download")]+"""
async function download(_,file,sha){
    const data=await fs.readFile(file);
    if(sha && hashes(data)!==sha)throw Error('Local assets mismatch');
}
"""+text[text.index("function permitted"):]
    text=text.replace("simulationDistance:4","simulationDistance:5")
    client.write_text(text,encoding="utf8")
    sub.run([a.shell,"-NoProfile","-File",probe/"build-client.ps1","-JdkDirectory",a.jdk,
             "-ClientDirectory",a.client,"-LibrariesDirectory",d/"libraries",
             "-Output",d/"lucky-client-probe.jar"],check=True,cwd=d)
    sub.run(["node",script,d,a.jdk/"bin/java.exe",a.client,str(count),mode],check=True,cwd=d)

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("case",choices=["privacy","six","party","campaign","access","recovery"])
    for k in ["pair","setup","jdk","client","shell"]:p.add_argument("--"+k,type=Path,required=True)
    main(p.parse_args())
