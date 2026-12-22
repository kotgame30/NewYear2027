using FrostWar;

static void Pass(bool ok, string description)
{
    Require(ok, "FAIL "+description);
    Console.WriteLine("PASS "+description);
}
static void Rejected(Action operation,string description)
{
    try{operation();}
    catch(InvalidDataException){Pass(true,description);return;}
    throw new Exception("Was not rejected: "+description);
}
static object Asset(Payload payload)=>new {
    state="uploaded",digest="sha256:"+payload.Sha,browser_download_url=payload.Url,
    name=Path.GetFileName(payload.Url),size=payload.Bytes
};
static void Unit()
{
    var first=Package.Baseline;
    first.Validate();
    Pass(Endpoint.Parse("PLAY.EXAMPLE.ORG ").Address=="play.example.org:25565" &&
        Endpoint.Parse("[::1]:5555").Address=="[::1]:5555" && Endpoint.Parse("127.0.0.1:99").Port==99 &&
        Endpoint.Parse("пример.рф").Address.EndsWith(".xn--p1ai:25565"),"DNS, IDN, IPv4, IPv6, default and custom ports");
    foreach(string address in new[]{"","bad example.com","https://example.org","127.0.0.1:0","example.org:65536","1.2.3.400","[::1]:-1"})
        Rejected(()=>Endpoint.Parse(address),"invalid address "+address);
    Rejected(()=>new Settings{Nick="xx",Host="localhost",Consented=true}.Checked(),"nickname length");
    Rejected(()=>new Settings{Nick="кириллица",Host="localhost",Consented=true}.Checked(),"nickname characters");
    Rejected(()=>new Settings{Ram=1024}.CheckDimensions(),"memory bounds");
    Rejected(()=>new Settings{Height=1}.CheckDimensions(),"resolution bounds");
    foreach(string path in new[]{"../bad","root/../bad","bad:stream","C:/other","a\\NUL","folder./data"})
        Rejected(()=>At(AppContext.BaseDirectory,path),"file boundaries");
    foreach(string url in new[]{"http://github.com/x","https://example.org/x","https://github.com:1234/x"})
        Rejected(()=>Net.Check(new Uri(url)),"download domain / protocol");
    Net.Check(new Uri(Net.AntiqueAtlasUrl));
    Pass(Net.ModDownload(Net.AntiqueAtlasUrl),"pinned Antique Atlas download");
    Rejected(()=>Net.Check(new Uri(Net.AntiqueAtlasUrl.Replace("/155/","/156/"))),"other CurseForge download rejected");
    using(var buffer=new MemoryStream())
    {
        using(var draft=new System.IO.Compression.ZipArchive(buffer,System.IO.Compression.ZipArchiveMode.Create,true))
        {
            using(var file=draft.CreateEntry("overrides/north.csv").Open())file.Write("vetted"u8);
            using(var file=draft.CreateEntry("oversized").Open())file.Write(new byte[262_145]);
        }
        buffer.Position=0;
        using var pack=new System.IO.Compression.ZipArchive(buffer);
        Pass(Engine.ReadNorth(pack.GetEntry("overrides/north.csv"))!.SequenceEqual("vetted"u8.ToArray()),"North campaign data read");
        Rejected(()=>Engine.ReadNorth(pack.GetEntry("oversized")),"oversized North data rejected");
    }
    Rejected(()=>(first with {Guest=first.Guest with {Sha=new string('a',64)}}).Validate(),"baseline integrity");
    var one=new ServerBook([]).Edit("127.0.0.1:1",null);
    Pass(one.SequenceEqual(new ServerBook(one).Edit("127.0.0.1:1",null)),"servers.dat no duplicate on relaunch");
    var two=new ServerBook(one).Edit("127.0.0.1:2",null);
    var changed=new ServerBook(two).Edit("127.0.0.1:3","127.0.0.1:2");
    var summary=Encoding.UTF8.GetString(changed);
    Pass(changed.Length==two.Length && summary.Contains("127.0.0.1:1") && !summary.Contains("127.0.0.1:2") &&
        summary.Contains("127.0.0.1:3"),"replace only previous managed server");
    Rejected(()=>new ServerBook(one[..^1]).Edit("localhost",null),"malformed server list");
    var later=first with {
        Tag="v0.10.0", Guest=first.Guest with { Url=first.Guest.Url.Replace("0.9.8","0.10.0") },
        Manifest=first.Manifest with { Url=first.Manifest.Url.Replace("0.9.8","0.10.0") }
    };
    var update=new Upgrade(new Version(2,0,0),new(Site+"/releases/download/launcher-v2.0.0/"+LauncherFile,new string('d',64),1000));
    object Game(Package p)=>new { name=p.Title,body=p.News,tag_name=p.Tag,draft=false,prerelease=true,
        assets=new[]{Asset(p.Guest),Asset(p.Manifest)} };
    var synthetic=JsonSerializer.SerializeToElement(new object[]{
        Game(first),new {tag_name="launcher-v2.0.0",draft=false,assets=new[]{Asset(update.File)}},
        new {draft=true},new {tag_name="notes",draft=false,assets=Array.Empty<object>()},Game(later)
    });
    var catalog=Catalog.Parse(synthetic);
    Pass(catalog.Releases.Length==2 && catalog.Launcher==update && catalog.Releases[0].Tag==later.Tag,
        "prereleases selected by version, launcher separate, drafts ignored");
    var cfg=new Settings();
    var skip=cfg with {SkipGame=later.Tag,SkipLauncher=update.Number.ToString()};
    Pass(UpdatesPolicy.OfferGame(catalog,first,cfg) && UpdatesPolicy.OfferLauncher(catalog,cfg) &&
        !UpdatesPolicy.OfferGame(catalog,first,skip) && !UpdatesPolicy.OfferLauncher(catalog,skip) &&
        UpdatesPolicy.OfferGame(catalog,first,skip,true) && UpdatesPolicy.OfferLauncher(catalog,skip,true),
        "skip both updates, offer on explicit check");
    Pass(UpdatesPolicy.Choose(Catalog.Offline,later)==later && !UpdatesPolicy.OfferGame(Catalog.Offline,later,cfg),
        "API fallback cannot downgrade an installed game");
    var root=Directory.CreateTempSubdirectory("FrostChecks-").FullName;
    Atomic(At(root,"prefs"),s=>s.Write("before"u8));
    try {Atomic(At(root,"prefs"),s=>{s.Write("after"u8);throw new IOException();});}catch(IOException){}
    Pass(File.ReadAllText(At(root,"prefs"))=="before","failed replace preserves prior data");
    Rejected(()=>Engine.CheckFolder(root),"foreign files protected");
    File.Delete(At(root,"prefs"));Directory.Delete(root);
}
Unit();
if(args.Length==0)return;
string dest=Path.GetFullPath(args[0]);
string marker=At(dest,"test-only");
Require(!Directory.Exists(dest)||(File.Exists(marker)&&File.ReadAllText(marker)=="Disposable"),"Use an empty, fresh QA location.");
var e=new Engine(dest, s=>Console.WriteLine($"{s.Percent:F1} {s.Caption} {s.Detail}"), default);
using var locked=e.LockFiles();
File.WriteAllText(marker,"Disposable");
bool blocked=false;
try {using var again=e.LockFiles();} catch(IOException){blocked=true;}
Pass(blocked,"two installers cannot write to one profile");
int candidate=Array.IndexOf(args,"--candidate");
Catalog feed;
if(candidate<0)feed=await Catalog.Fetch(default);
else
{
    string source=Path.GetFullPath(args[candidate+1]);
    string manifestPath=Directory.GetFiles(source,"FrostWar-*-manifest.json").Single();
    string guestPath=Directory.GetFiles(source,"FrostWar-*-Guest.mrpack").Single();
    string tag="v"+Read<JsonElement>(manifestPath).Str("version");
    string url=Site+"/releases/download/"+tag+"/";
    var pack=new Package(tag,"Local candidate","Verified before release",
        new(url+Path.GetFileName(guestPath),HashFile(guestPath),new FileInfo(guestPath).Length),
        new(url+Path.GetFileName(manifestPath),HashFile(manifestPath),new FileInfo(manifestPath).Length));
    pack.Validate();
    string cache=At(dest,"cache/"+tag);
    Directory.CreateDirectory(cache);
    File.Copy(guestPath,At(cache,"guest.mrpack"),true);
    File.Copy(manifestPath,At(cache,"manifest.json"),true);
    feed=new Catalog([pack],null);
}
Console.WriteLine("FEED "+feed.Releases[0].Tag+" "+feed.Releases[0].Title);
await e.Install(feed.Releases[0]);
Pass(Engine.Installed(dest)?.Tag==feed.Releases[0].Tag,"clean installation and active version");
if(candidate>=0)
{
    using var guest=System.IO.Compression.ZipFile.OpenRead(At(dest,"cache/"+feed.Releases[0].Tag+"/guest.mrpack"));
    Pass(File.ReadAllBytes(At(e.Game,"north.csv")).SequenceEqual(Engine.ReadNorth(guest.GetEntry("overrides/north.csv"))!),
        "North campaign data unchanged in installed game");
    Pass(Directory.GetFiles(At(e.Game,"mods"),"*.jar").Length==19 &&
        Matches(At(e.Game,"mods/Frost-Private-Antique-Atlas-0.8.0.jar"),"4403BD65F3E2283713E749EBE7AED6E8ACF81654A69B8EADDE76FEE129EB86A4"),
        "all 19 mods installed, tested Atlas jar preserved");
}
var options=new Settings {Nick="FrostTrial", Host="127.0.0.1:58331", Consented=true, Ram=2560, Width=960, Height=540,Directory=dest}.Checked();
var launch=e.Arguments(options);
Pass(launch.Contains("--width") && launch.Contains("960") && launch.Contains("540") &&
    launch.Contains("-Xmx2560m") && launch.Contains("FrostTrial") &&
    !launch.Contains("--server") && !launch.Any(a=>a.Contains("quickPlay",StringComparison.OrdinalIgnoreCase)) &&
    !launch.Contains(options.Host),"guest name + screen size + RAM, main menu only");
if(args.Contains("--repair"))
{
    Require(!File.Exists(At(dest,"session.json")),"Use an unplayed, disposable installation.");
    var demo=At(e.Game,"options.txt");
    var save=At(e.Game,"saves/check.txt");
    Require(!File.Exists(save)&&!File.Exists(demo),"Use a fresh QA install.");
    Atomic(demo,s=>s.Write("lang:ru_ru"u8));Atomic(save,s=>s.Write("keep"u8));
    string mod=Directory.GetFiles(At(e.Game,"mods")).First(), original=HashFile(mod);
    string resource=Directory.GetFiles(At(dest,"assets/objects"),"*",SearchOption.AllDirectories).First();
    string resourceSha=HashFile(resource);
    File.WriteAllText(mod,"QA");File.Delete(resource);
    File.WriteAllText(At(e.Game,"mods/user-note.txt"),"custom");
    string[] derived=Read<string[]>(At(dest,"platform/"+Mc+"-"+Neo+"/neo.json"));
    File.WriteAllText(At(dest,"platform/"+Mc+"-"+Neo+"/versions/neoforge-"+Neo+"/neoforge-"+Neo+".json"),"{}");
    var timer=Stopwatch.StartNew();
    await e.Install(feed.Releases[0]);
    Console.WriteLine("REPAIR "+timer.Elapsed);
    Pass(Matches(mod,original) && Matches(resource,resourceSha) &&
        derived.SequenceEqual(Read<string[]>(At(dest,"platform/"+Mc+"-"+Neo+"/neo.json"))),
        "recover missing asset, modified mod and NeoForge");
    Pass(File.ReadAllText(demo)=="lang:ru_ru" && File.ReadAllText(save)=="keep" &&
        Directory.GetFiles(At(dest,"history"),"user-note.txt",SearchOption.AllDirectories).Length==1,
        "preferences, saves and side files preserved");
    var backupCount=Directory.GetDirectories(At(dest,"history")).Length;
    timer.Restart();await e.Install(feed.Releases[0]);
    Console.WriteLine("WARM "+timer.Elapsed);
    Pass(Directory.GetDirectories(At(dest,"history")).Length==backupCount,"no backup churn on unchanged launch");
}
if(args.Contains("--play"))
{
    using var p=e.Play(options);
    Console.WriteLine("Started QA game "+p.Id);
}
