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
        await InstallContent(pack,manifest,mrpack,At(folder,"mods"));
    }

    // Content installation is also exercised offline against the verified release cache.
    internal async Task InstallContent(Package pack,JsonElement manifest,string mrpack,string cache)
    {
        Require(Matches(mrpack,pack.Guest.Sha,pack.Guest.Bytes),"Пакет Guest изменился во время установки.");
        using var z=ZipFile.OpenRead(mrpack);
        var index=z.JsonEntry("modrinth.index.json");
        var deps=index.GetProperty("dependencies");
        Require(index.GetProperty("formatVersion").GetInt32()==1 && index.Str("game")=="minecraft" &&
            index.Str("versionId")==pack.Version.ToString() && deps.Str("minecraft")==Mc && deps.Str("neoforge")==Neo,
            "Этот пакет несовместим с платформой лаунчера.");
        var plan=GuestPlan.ReadPlan(manifest,index,z,cache);
        plan.Extract(token);
        await Group(plan.Downloads,92,99,"Устанавливаю моды");
        plan.CheckFiles(cache,token);
        token.ThrowIfCancellationRequested();
        Directory.CreateDirectory(Game);
        plan.Activate(Game,()=>Activate(pack,cache,plan.Mods));
        notify(new(100,"Сборка готова",pack.Tag));
    }

    void Activate(Package pack,string cache,Dictionary<string,string> files)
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
        try {Save(active,pack);}
        catch {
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
