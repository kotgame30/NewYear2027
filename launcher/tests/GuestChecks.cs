using FrostWar;
using System.IO.Compression;
using System.Text.Json.Nodes;

internal static class GuestChecks
{
    static void Check(bool ok,string detail) => Require(ok,"FAIL "+detail);
    static void Refused(Action op)
    {
        try { op(); }
        catch(InvalidDataException){return;}
        throw new Exception("Invalid archive was accepted");
    }

    internal static void Unit()
    {
        static void Sample(string path,bool flat,bool mismatch=false)
        {
            using var buffer=new MemoryStream();
            using var zip=new ZipArchive(buffer,ZipArchiveMode.Update,true);
            void Put(string name,string value)
            {
                var e=zip.CreateEntry(name);
                using var output=e.Open();
                output.Write(Encoding.UTF8.GetBytes(value));
            }
            Put("modrinth.index.json","{}");
            Put("overrides/mods/Demo.jar","content");
            if(path!="")Put(path,"data");
            zip.Dispose();
            buffer.Position=0;
            using var read=new ZipArchive(buffer,ZipArchiveMode.Read);
            var index=JsonSerializer.SerializeToElement(new {files=Array.Empty<object>()});
            var jar=new {file="Demo.jar",sha256=Convert.ToHexString(SHA256.HashData("content"u8)),bytes=mismatch?3:7};
            var manifest=flat?JsonSerializer.SerializeToElement(new {mods=new[]{jar}}):
                JsonSerializer.SerializeToElement(new {firstPartyMods=new[]{jar},serverModLock=Array.Empty<object>()});
            var plan=GuestPlan.ReadPlan(manifest,index,read,AppContext.BaseDirectory);
            Check(plan.Mods.Count==1 && plan.Downloads.Count==0,"legacy or flat manifest");
        }
        Sample("",false);
        Sample("overrides/options.txt",true);
        Refused(()=>Sample("",true,true));
        foreach(string unknown in new[]{"overrides/mods/FrostSeasonServer.jar","overrides/config/cmd.ps1",
                "overrides/../options.txt","overrides/saves/world/level.dat","overrides/mods/demo.jar",
                "overrides/.hidden", "overrides/resourcepacks/../fake.zip","server-overrides/mods/X.jar"})
            Refused(()=>Sample(unknown,true));
        Check(GuestPlan.Source("https://edge.forgecdn.net/files/100/201/Pack%20Name-1.jar"),"file URL");
        foreach(string source in new[]{"https://edge.forgecdn.net/home", "http://cdn.modrinth.com/data/a",
                "https://cdn.modrinth.com.attacker.invalid/data/a","https://edge.forgecdn.net/files/4/2/evil.exe",
                "https://example.net/files/100/201/a.jar"})
            Check(!GuestPlan.Source(source),"source restriction");
        Console.WriteLine("PASS Guest formats, paths, duplicates and origins");
    }

    // Only the content stage, never touches the account, live profile, assets, Java or a server.
    internal static async Task Local(string manifestFile,string guest,string source,string dest)
    {
        var doc=Read<JsonElement>(manifestFile);
        var version=doc.Str("version");
        var tag="v"+version;
        var prefix=Site+"/releases/download/"+tag+"/";
        var entry=doc.Items("artifacts").Single(x=>x.Str("file").EndsWith("-Guest.mrpack",StringComparison.Ordinal));
        var pack=new Package(tag,"QA","",new(prefix+entry.Str("file"),entry.Str("sha256"),entry.GetProperty("bytes").GetInt64()),
            new(prefix+"FrostWar-"+version+"-manifest.json",HashFile(manifestFile),new FileInfo(manifestFile).Length));
        pack.Validate();
        Check(Matches(guest,pack.Guest.Sha,pack.Guest.Bytes),"matching Guest");
        Check(!Directory.Exists(dest),"use a fresh test directory");
        var engine=new Engine(dest,_=>{},default);
        using var locked=engine.LockFiles();
        var cache=At(dest,"cache/"+tag+"/mods");
        Directory.CreateDirectory(cache);
        using var z=ZipFile.OpenRead(guest);
        var index=z.JsonEntry("modrinth.index.json");
        var plan=GuestPlan.ReadPlan(doc,index,z,cache);
        foreach(var (file,path) in plan.Downloads)
        {
            string from=At(source,Path.GetFileName(path));
            Check(Matches(from,file.Sha,file.Bytes),"preverified external cache");
            File.Copy(from,path);
        }
        Directory.CreateDirectory(engine.Game);
        var seed=At(engine.Game,"options.txt");
        bool rollback=false;
        try { plan.Activate(engine.Game,()=>throw new IOException()); }
        catch(IOException){rollback=true;}
        Check(rollback&&!Directory.EnumerateFiles(engine.Game,"*",SearchOption.AllDirectories).Any(),"defaults rollback");
        await engine.InstallContent(pack,doc,guest,cache);
        var game=engine.Game;
        var dir=At(game,"mods");
        Check(Engine.Installed(dest)?.Tag==tag && Directory.GetFiles(dir).Length==plan.Mods.Count,"installed version");
        Check(!File.Exists(At(dir,"FrostSeasonServer.jar")),"client boundary");
        var fields=z.Entries.Where(x=>x.FullName.StartsWith("overrides/",StringComparison.Ordinal)
                      && !x.FullName.StartsWith("overrides/mods/",StringComparison.Ordinal)).ToArray();
        foreach(var file in fields)
        {
            using var stream=file.Open();
            Check(Matches(At(game,file.FullName[10..]),Hash(stream),file.Length),"installed defaults");
        }
        foreach(var item in plan.Mods) Check(Matches(At(dir,item.Key),item.Value),"mod integrity");
        if(doc.TryGetProperty("mods",out var mods))
        {
            foreach(var mod in mods.EnumerateArray())
                Check(Matches(At(dir,mod.Str("file")),mod.Str("sha256"),mod.GetProperty("bytes").GetInt64()),"pin");
            var invalid=JsonNode.Parse(doc.GetRawText())!;
            invalid["mods"]![0]!["sha256"]=new string('a',64);
            Refused(()=> {
                var wrong=GuestPlan.ReadPlan(JsonSerializer.SerializeToElement(invalid),index,z,cache);
                wrong.CheckFiles(cache,default);
            });
        }
        var original=File.Exists(seed)?File.ReadAllBytes(seed):null;
        var existing=At(game,"config/tacz-client.toml");
        var contents=File.Exists(existing)?File.ReadAllBytes(existing):null;
        File.WriteAllText(seed,"lang:en_us\n");
        EnsureParent(existing);
        File.WriteAllText(existing,"# local settings\n");
        var modPath=At(dir,plan.Mods.First().Key);
        File.WriteAllText(modPath,"QA");
        await engine.InstallContent(pack,doc,guest,cache);
        Check(File.ReadAllText(seed)=="lang:en_us\n" && File.ReadAllText(existing)=="# local settings\n","preferences");
        foreach(var item in plan.Mods) Check(Matches(At(dir,item.Key),item.Value),"repair");
        if(original!=null)File.WriteAllBytes(seed,original);else File.Delete(seed);
        if(contents!=null)File.WriteAllBytes(existing,contents);else File.Delete(existing);
        Console.WriteLine($"PASS offline Guest {tag} / {plan.Mods.Count} mods / {fields.Length} extra files, repair, local edits, rollback");
    }
}
