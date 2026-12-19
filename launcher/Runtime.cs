using System.IO.Compression;
namespace FrostWar;

internal sealed record Step(double Percent, string Caption, string Detail = "");
internal sealed partial class Engine(string root, Action<Step> notify, CancellationToken token)
{
    internal const string NeoId = "neoforge-" + Neo;
    const string Generated = "net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-";
    const string ForgePath = "net/neoforged/neoforge/" + Neo + "/neoforge-" + Neo;
    const string JavaId = "jdk-21.0.13.1+2-jre";
    static readonly Payload JavaFile = new("https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jre_x64_windows_hotspot_21.0.13.1_2.zip",
        "e15ee1e54a5a3b38027a09cedfa87bc3348d7dd3ce50866dd3d9671d7fffc6c1",49108427);
    static readonly Payload InstallerFile = new("https://maven.neoforged.net/releases/"+ForgePath+"-installer.jar",
        "6e9da1f350ab34b303ebdec2d446389bd176632d84b61f7ba52eb5a80086c8ff",6992416);
    static readonly Payload VanillaFile = new("https://piston-meta.mojang.com/v1/packages/467f556e32880aa59b8eb2d209e83d96202cf94a/1.21.1.json",
        "467f556e32880aa59b8eb2d209e83d96202cf94a",38472);

    internal string Root=>root;
    internal string Game=>At(root,"game");
    string Core=>At(root,"platform/"+Mc+"-"+Neo);
    string Assets=>At(root,"assets");
    string Libs=>At(Core,"libraries");
    string Java=>At(root,"runtime/"+JavaId+"/bin/java.exe");
    string McVersion=>At(Core,"versions/"+Mc+"/"+Mc+".json");
    string NeoVersion=>At(Core,"versions/"+NeoId+"/"+NeoId+".json");
    string Installer=>At(root,"cache/"+NeoId+"-installer.jar");
    internal static readonly string[] Outputs = [Generated+"slim.jar",Generated+"extra.jar",Generated+"srg.jar",ForgePath+"-client.jar"];
    static Payload From(JsonElement obj)=>new(obj.Str("url"),obj.Str("sha1"),obj.GetProperty("size").GetInt64());

    async Task Download(Payload item,string file,int from,int to,string caption)
    {
        notify(new(from,caption));
        var timer=Stopwatch.StartNew();
        await Net.Get(item,file,token,n=>{
            if(timer.ElapsedMilliseconds<140)return;
            timer.Restart();
            notify(new(from+(to-from)*n/(double)item.Bytes,caption,$"{n/1048576d:N1} / {item.Bytes/1048576d:N1} МБ"));
        });
        notify(new(to,caption));
    }
    async Task Group(IEnumerable<(Payload,string)> items,int from,int to,string caption)
    {
        var list=items.ToArray();
        int done=0;
        long total=list.Sum(pair=>pair.Item1.Bytes), verifiedOrReceived=0;
        var timer=Stopwatch.StartNew();
        notify(new(from,caption,$"0 / {list.Length}"));
        await Parallel.ForEachAsync(list,new ParallelOptions{ CancellationToken=token, MaxDegreeOfParallelism=12 },async (item,ct)=>{
            long counted=0;
            void Progress(long bytes,bool complete)
            {
                lock(timer)
                {
                    // A retry starts at zero. Never count the same bytes from two attempts twice.
                    verifiedOrReceived+=Math.Max(0,bytes-counted);
                    counted=Math.Max(counted,bytes);
                    if(complete)done++;
                    if(timer.ElapsedMilliseconds>=160 || done==list.Length)
                    {
                        timer.Restart();
                        double fraction=.3*done/list.Length+.7*verifiedOrReceived/total;
                        notify(new(from+(to-from)*fraction,caption,
                            $"{done} / {list.Length}   ·   {verifiedOrReceived/1048576d:N0} / {total/1048576d:N0} МБ"));
                    }
                }
            }
            await Net.Get(item.Item1,item.Item2,ct,bytes=>Progress(bytes,false));
            Progress(item.Item1.Bytes,true);
        });
    }
    async Task PrepareJava()
    {
        string zip=At(root,"cache/java-21.zip");
        await Download(JavaFile,zip,0,8,"Java 21");
        using var a=ZipFile.OpenRead(zip);
        int i=0;
        foreach(var entry in a.Entries)
        {
            token.ThrowIfCancellationRequested();
            if(entry.Name.Length==0)continue;
            Require(entry.FullName.StartsWith(JavaId+"/",StringComparison.Ordinal),"Неподдерживаемая структура Java.");
            string file=At(At(root,"runtime"),entry.FullName);
            using var input=entry.Open();
            string sha=Hash(input);
            CopyVerified(entry,file,sha);
            if(++i%60==0)notify(new(8+3d*i/a.Entries.Count,"Проверяю Java 21"));
        }
        Require(File.Exists(Java) && File.Exists(At(root,"runtime/"+JavaId+"/bin/javaw.exe")),"Java не найдена.");
    }
    internal static bool Allowed(JsonElement obj)
    {
        if(!obj.TryGetProperty("rules",out var rules))return true;
        bool allow=false;
        foreach(var rule in rules.EnumerateArray())
        {
            if(rule.TryGetProperty("os",out var os))
            {
                if(os.TryGetProperty("name",out var name)&&name.GetString()!="windows")continue;
                if(os.TryGetProperty("arch",out var arch)&&arch.GetString() is not ("x86_64" or "amd64"))continue;
                if(os.TryGetProperty("version",out var regex)&&!Regex.IsMatch(Environment.OSVersion.Version.ToString(),regex.GetString()!))continue;
            }
            if(rule.TryGetProperty("features",out var features) &&
               features.EnumerateObject().Any(p=>p.Value.GetBoolean()!=(p.Name=="has_custom_resolution")))continue;
            allow=rule.Str("action")=="allow";
        }
        return allow;
    }
    static IEnumerable<JsonElement> ClassPath(JsonElement mc,JsonElement neo)
    {
        var keys=new HashSet<string>();
        foreach(var lib in neo.Items("libraries").Concat(mc.Items("libraries")))
        {
            if(!Allowed(lib))continue;
            var parts=lib.Str("name").Split(':');
            var key=string.Join(':',parts.Where((_,i)=>i!=2));
            if(keys.Add(key))yield return lib.GetProperty("downloads").GetProperty("artifact");
        }
    }

    static ProcessStartInfo JavaStart(string exe,string cwd)
    {
        var psi=new ProcessStartInfo(exe){WorkingDirectory=cwd, UseShellExecute=false,CreateNoWindow=true};
        foreach(var k in new[]{"JAVA_TOOL_OPTIONS","_JAVA_OPTIONS","JDK_JAVA_OPTIONS","CLASSPATH"})psi.Environment.Remove(k);
        return psi;
    }
    async Task ProcessInstaller()
    {
        notify(new(35,"Устанавливаю NeoForge","Подготовка клиента"));
        string profile=At(Core,"launcher_profiles.json");
        if(!File.Exists(profile))Save(profile,new { profiles=new {},settings=new {} });
        var psi=JavaStart(Java,Core);
        psi.RedirectStandardOutput=true;
        psi.RedirectStandardError=true;
        foreach(var arg in new[]{"-Xmx1536m","-Djava.awt.headless=true","-Dfile.encoding=UTF-8",
                                    "-jar",Installer,"--offline","--installClient",Core})
            psi.ArgumentList.Add(arg);
        using var process=Process.Start(psi)??throw new IOException("Не удалось запустить Java.");
        var std=process.StandardOutput.ReadToEndAsync();
        var err=process.StandardError.ReadToEndAsync();
        // Let the official installer finish its current writes before honouring a cancellation.
        await process.WaitForExitAsync();
        string result=await std+"\n"+await err;
        Atomic(At(root,"neo-install.log"),s=>s.Write(Encoding.UTF8.GetBytes(result)));
        token.ThrowIfCancellationRequested();
        Require(process.ExitCode==0 && File.Exists(NeoVersion) && Outputs.All(p=>File.Exists(At(Libs,p))),
            "NeoForge не завершил установку. Подробности в neo-install.log.");
    }
    async Task PreparePlatform()
    {
        await Download(VanillaFile,McVersion,11,12,"Проверяю версию Minecraft");
        var mc=Read<JsonElement>(McVersion);
        var downloads=mc.GetProperty("downloads");
        await Download(From(downloads.GetProperty("client")),Path.ChangeExtension(McVersion,"jar"),12,16,"Minecraft Java "+Mc);
        await Download(InstallerFile,Installer,16,18,"NeoForge "+Neo);
        var all=new Dictionary<string,Payload>(StringComparer.OrdinalIgnoreCase);
        using(var z=ZipFile.OpenRead(Installer))
        {
            foreach(var lib in z.JsonEntry("install_profile.json").Items("libraries")
                     .Concat(z.JsonEntry("version.json").Items("libraries"))
                     .Concat(mc.Items("libraries").Where(Allowed)))
            {
                var a=lib.GetProperty("downloads").GetProperty("artifact");
                string path=At(Libs,a.Str("path"));
                var data=From(a);
                Require(!all.TryGetValue(path,out var exists)||exists.Sha==data.Sha,"Два разных источника одной библиотеки.");
                all[path]=data;
            }
        }
        all[At(Libs,Generated+"mappings.txt")]=From(downloads.GetProperty("client_mappings"));
        await Group(all.Select(kv=>(kv.Value,kv.Key)),18,35,"Библиотеки игры");
        var receipt=At(Core,"neo.json");
        var derived=Outputs.Select(name=>At(Libs,name)).Append(NeoVersion).ToArray();
        if(!ValidDerived(derived,receipt))
        {
            foreach(var file in derived)
                if(File.Exists(file)) File.Move(file,TempFor(file));
            await ProcessInstaller();
            Save(receipt,derived.Select(p=>HashFile(p)).ToArray());
        }
        Require(Read<JsonElement>(NeoVersion).Str("id")==NeoId,"NeoForge другой версии.");
    }
    static bool ValidDerived(string[] paths,string receipt)
    {
        if(!File.Exists(receipt))return false;
        try {
            var hashes=Read<string[]>(receipt);
            return hashes.Length==paths.Length && paths.Select((p,i)=>hashes[i]?.Length==64 && Matches(p,hashes[i])).All(b=>b);
        } catch (Exception ex) when(ex is JsonException or InvalidDataException){return false;}
    }
    async Task PrepareAssets()
    {
        var index=Read<JsonElement>(McVersion).GetProperty("assetIndex");
        string file=At(Assets,"indexes/"+index.Str("id")+".json");
        await Download(From(index),file,41,42,"Индекс ресурсов");
        var list=Read<JsonElement>(file).GetProperty("objects").EnumerateObject().Select(obj=>obj.Value)
            .DistinctBy(o=>o.Str("hash")).Select(obj=>{
                string sha=obj.Str("hash");
                string name=sha[..2]+"/"+sha;
                return (new Payload("https://resources.download.minecraft.net/"+name,sha,obj.GetProperty("size").GetInt64()),
                    At(Assets,"objects/"+name));
            });
        await Group(list,42,87,"Звуки, текстуры и языки");
    }
    internal async Task Bootstrap()
    {
        await PrepareJava();
        await PreparePlatform();
        await PrepareAssets();
    }
}
