using System.IO.Compression;
namespace FrostWar;

internal sealed partial class Engine
{
    const string Marker = ".frost-war-installation";
    internal static string Normalize(string directory)
    {
        Require(Path.IsPathFullyQualified(directory) && !directory.StartsWith(@"\\") && directory.IndexOfAny([';','"','\r','\n'])<0,
            "Выберите локальную папку без точки с запятой.");
        string normalized=Path.TrimEndingDirectorySeparator(Path.GetFullPath(directory));
        Require(normalized.Length>3 && normalized.Length<=124,"Выберите более короткий путь к папке игры.");
        return normalized;
    }
    internal static void CheckFolder(string directory)
    {
        var path=Normalize(directory);
        if(!Directory.Exists(path))return;
        Require(!File.GetAttributes(path).HasFlag(FileAttributes.ReparsePoint),"Укажите обычную папку, без перенаправления.");
        if(!Directory.EnumerateFileSystemEntries(path).Any())return;
        string own=At(path,Marker);
        Require(File.Exists(own) && File.ReadAllText(own)=="FrostWar/1",
            "Эта папка занята. Выберите пустую папку или установку этого лаунчера.");
    }

    internal FileStream LockFiles()
    {
        CheckFolder(root);
        Directory.CreateDirectory(root);
        string marker=At(root,Marker);
        if(!File.Exists(marker))Atomic(marker,s=>s.Write("FrostWar/1"u8));
        FileStream handle;
        try {handle=File.Open(At(root,"install.lock"),FileMode.OpenOrCreate,FileAccess.ReadWrite,FileShare.None);}
        catch(IOException){throw new IOException("Эту установку уже использует другое окно.");}
        try
        {
            foreach(var p in new[]{"game","platform","assets","cache","runtime","game/mods","history"})
            {
                string path=At(root,p);
                if(Directory.Exists(path))
                    Require(!File.GetAttributes(path).HasFlag(FileAttributes.ReparsePoint),"Связанные папки установки не поддерживаются.");
            }
            if(GameAlive()) throw new IOException("Игра уже запущена. Сначала выйдите из Minecraft.");
            return handle;
        }
        catch {handle.Dispose();throw;}
    }

    internal static Package? Installed(string directory)
    {
        var file=At(directory,"selected.json");
        if(!File.Exists(file) || !File.Exists(At(directory,Marker)))return null;
        var pkg=Read<Package>(file);
        pkg.Validate();
        return pkg;
    }

    static string JarName(string n)
    {
        Require(Regex.IsMatch(n,@"\A[A-Za-z0-9][A-Za-z0-9_+.\-]{0,170}\.jar\z"),"Некорректное имя мода.");
        return n;
    }

    internal async Task Install(Package pack)
    {
        pack.Validate();
        if(!File.Exists(At(root,"selected.json")) && !File.Exists(At(root,"cache/java-21.zip")))
        {
            var volume=new DriveInfo(Path.GetPathRoot(root)!);
            Require(volume.AvailableFreeSpace>=2L*1024*1024*1024,"Для установки нужно 2 ГБ свободного места. Выбери другой диск в настройках.");
        }
        string folder=At(root,"cache/"+pack.Tag);
        string manifestFile=At(folder,"manifest.json");
        string mrpack=At(folder,"guest.mrpack");
        notify(new(0,"Сверяю состав сборки",pack.Tag));
        await Net.Get(pack.Manifest,manifestFile,token);
        var manifest=Read<JsonElement>(manifestFile);
        Require(manifest.Str("version")==pack.Version.ToString() && manifest.Str("minecraft")==Mc && manifest.Str("neoforge")==Neo,
            "Для этой сборки нужна другая версия платформы. Обновите лаунчер.");
        var guest=manifest.Items("artifacts").Single(x=>x.Str("file").EndsWith("-Guest.mrpack",StringComparison.Ordinal));
        Require(guest.Str("file")==Path.GetFileName(pack.Guest.Url) && guest.GetProperty("bytes").GetInt64()==pack.Guest.Bytes &&
            guest.Str("sha256").Equals(pack.Guest.Sha,StringComparison.OrdinalIgnoreCase),"Guest и манифест не совпадают.");
        await Bootstrap();
        await Download(pack.Guest,mrpack,87,92,"FROST WAR "+pack.Version);
        string cache=At(folder,"mods");
        using var z=ZipFile.OpenRead(mrpack);
        var index=z.JsonEntry("modrinth.index.json");
        var deps=index.GetProperty("dependencies");
        Require(index.GetProperty("formatVersion").GetInt32()==1 && index.Str("game")=="minecraft" &&
            index.Str("versionId")==pack.Version.ToString() && deps.Str("minecraft")==Mc && deps.Str("neoforge")==Neo,
            "Этот пакет несовместим с платформой лаунчера.");
        var builtins=manifest.Items("firstPartyMods").ToArray();
        var external=manifest.Items("serverModLock").ToArray();
        var north = z.Entries.SingleOrDefault(e=>e.FullName=="overrides/north.csv");
        Require(builtins.Length is > 0 and <=32 && external.Length<=120 &&
                z.Entries.Count==builtins.Length+1+(north==null?0:1) && index.Items("files").Count()==external.Length,
                "Состав модов изменился. Нужен обновлённый лаунчер.");
        var verified=new Dictionary<string,string>(StringComparer.OrdinalIgnoreCase);
        foreach(var mod in builtins)
        {
            var name=JarName(mod.Str("file"));
            var sha=mod.Str("sha256");
            var entry=z.Entries.Single(e=>e.FullName=="overrides/mods/"+name);
            Require(sha.Length==64 && entry.Length is >0 and <=160_000_000,"Неожиданный размер мода.");
            verified.Add(name,sha);
            CopyVerified(entry,At(cache,name),sha);
        }
        var add=new List<(Payload,string)>();
        foreach(var mod in external)
        {
            var name=JarName(mod.Str("file"));
            var f=index.Items("files").Single(x=>x.Str("path")=="mods/"+name);
            var sha=mod.Str("sha512");
            var url=mod.Str("url");
            var len=mod.GetProperty("size").GetInt64();
            Require(Net.ModDownload(url) &&
                f.Items("downloads").Single().GetString()==url &&
                f.GetProperty("fileSize").GetInt64()==len && sha.Length==128 &&
                f.GetProperty("hashes").Str("sha512")==sha && f.GetProperty("hashes").Str("sha1")==mod.Str("sha1"),
                "Не совпала зависимость "+name);
            verified.Add(name,sha);
            add.Add((new(url,sha,len),At(cache,name)));
        }
        await Group(add,92,99,"Устанавливаю моды");
        token.ThrowIfCancellationRequested();
        Directory.CreateDirectory(Game);
        var northBytes = ReadNorth(north);
        Activate(pack,cache,verified,northBytes);
        notify(new(100,"Сборка готова",pack.Tag));
    }

    // Download already verifies the hash of the whole Guest archive against the release manifest.
    internal static byte[]? ReadNorth(ZipArchiveEntry? north)
    {
        if(north==null)return null;
        Require(north.Length is >0 and <=262_144,"Неожиданный размер north.csv.");
        using var source=north.Open();
        var data=new byte[(int)north.Length];
        source.ReadExactly(data);
        Require(source.ReadByte()==-1,"Не совпал размер north.csv.");
        return data;
    }

    void Activate(Package pack,string cache,Dictionary<string,string> files,byte[]? north)
    {
        string mods=At(Game,"mods"),active=At(root,"selected.json");
        string stage=At(root,"pending-mods");
        string previous=mods+".previous";
        string Backup(string folder)
        {
            string target=At(root,"history/"+DateTime.UtcNow.ToString("yyyyMMdd-HHmmss")+"-"+Guid.NewGuid().ToString("N"));
            EnsureParent(target);
            Directory.Move(folder,target);
            return target;
        }
        if(Directory.Exists(previous))
        {
            if(!Directory.Exists(mods))Directory.Move(previous,mods);
            else Backup(previous);
        }
        if(Directory.Exists(stage))Backup(stage);
        bool valid=Directory.Exists(mods) && Directory.EnumerateFileSystemEntries(mods).Count()==files.Count &&
            files.All(kv=>Matches(At(mods,kv.Key),kv.Value));
        if(!valid)
        {
            Directory.CreateDirectory(stage);
            foreach(var pair in files)
            {
                token.ThrowIfCancellationRequested();
                string path=At(stage,pair.Key);
                File.Copy(At(cache,pair.Key),path);
                Require(Matches(path,pair.Value),"Ошибка записи "+pair.Key);
            }
            token.ThrowIfCancellationRequested();
            Swap(stage,mods);
        }
        string northPath=At(Game,"north.csv");
        byte[]? oldNorth=null;
        bool northWritten=false;
        try
        {
            if(north!=null)
            {
                if(File.Exists(northPath))
                {
                    var existing=new FileInfo(northPath);
                    Require(!existing.Attributes.HasFlag(FileAttributes.ReparsePoint) && existing.Length<=262_144,
                        "Некорректный прежний файл north.csv.");
                    oldNorth=File.ReadAllBytes(northPath);
                }
                Atomic(northPath,s=>s.Write(north));
                northWritten=true;
            }
            Save(active,pack);
        }
        catch
        {
            if(northWritten)
            {
                if(oldNorth==null)File.Delete(northPath);
                else Atomic(northPath,s=>s.Write(oldNorth));
            }
            if(!valid && Directory.Exists(previous))
            {
                Backup(mods);
                Directory.Move(previous,mods);
            }
            throw;
        }
        if(Directory.Exists(previous)) Backup(previous);
    }
}
