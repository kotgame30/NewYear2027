using System.IO.Compression;
namespace FrostWar;

// Both the guest and its manifest have already been verified against one release.
// Flattened manifests pin each JAR (including those downloaded from the index).
internal sealed class GuestPlan
{
    internal readonly Dictionary<string,string> Mods = new(StringComparer.OrdinalIgnoreCase);
    internal readonly List<(Payload,string)> Downloads = [];
    readonly List<(ZipArchiveEntry Entry,string File,string Sha)> bundled = [];
    readonly List<(string Path,byte[] Bytes)> overrides = [];
    readonly Dictionary<string,(long Bytes,string Sha)> pins = new(StringComparer.OrdinalIgnoreCase);
    const string Common = "overrides/mods/";
    const string Limits = "Неподдерживаемый состав клиентской сборки.";

    static string Name(string n)
    {
        Require(Regex.IsMatch(n,@"\A[A-Za-z0-9][A-Za-z0-9_+.\-]{0,170}\.jar\z") &&
            !n.Equals("FrostSeasonServer.jar",StringComparison.OrdinalIgnoreCase), Limits);
        return n;
    }
    static string Hex(string value,int length)
    {
        Require(value.Length==length && value.All(Uri.IsHexDigit),"Неверная контрольная сумма.");
        return value;
    }
    internal static bool Source(string value)
    {
        if(!Uri.TryCreate(value,UriKind.Absolute,out var uri) || uri.Scheme!="https" ||
           !uri.IsDefaultPort || uri.UserInfo.Length!=0 || uri.Fragment.Length!=0)return false;
        return uri.Host switch
        {
            "cdn.modrinth.com" => uri.AbsolutePath.StartsWith("/data/",StringComparison.Ordinal),
            "edge.forgecdn.net" => Net.ForgeFile(uri),
            _ => false
        };
    }

    internal static GuestPlan ReadPlan(JsonElement manifest, JsonElement index, ZipArchive zip, string cache)
    {
        var plan=new GuestPlan();
        var paths=new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var packed=new Dictionary<string,string>(StringComparer.OrdinalIgnoreCase);
        var locks=new Dictionary<string,JsonElement>(StringComparer.OrdinalIgnoreCase);
        bool flat=manifest.TryGetProperty("mods",out var mods);
        bool split=manifest.TryGetProperty("firstPartyMods",out var party);
        Require((flat||split) && zip.Entries.Count is >=2 and <=320,Limits);
        if(flat)
        {
            foreach(var mod in mods.EnumerateArray())
            {
                string name=Name(mod.Str("file"));
                long length=mod.GetProperty("bytes").GetInt64();
                Require(length>0 && plan.pins.TryAdd(name,(length,Hex(mod.Str("sha256"),64))),Limits);
            }
            Require(plan.pins.Count is >=1 and <=192,Limits);
        }
        if(split)
        {
            foreach(var mod in party.EnumerateArray())
                Require(packed.TryAdd(Name(mod.Str("file")),Hex(mod.Str("sha256"),64)),Limits);
            foreach(var mod in manifest.Items("serverModLock"))
                Require(locks.TryAdd(Name(mod.Str("file")),mod),Limits);
            Require(packed.Count is >0 and <=72 && locks.Count<=120,Limits);
        }
        long bytes=0;
        var resources=new Dictionary<string,JsonElement>(StringComparer.Ordinal);
        bool listed=manifest.TryGetProperty("clientFiles",out var extra);
        if(listed)
            foreach(var item in extra.EnumerateArray())
                Require(resources.TryAdd(item.Str("path"),item),Limits);
        foreach(var entry in zip.Entries)
        {
            string path=entry.FullName;
            Require(paths.Add(path),Limits);
            if(path=="modrinth.index.json")continue;
            if(path.StartsWith(Common,StringComparison.Ordinal))
            {
                string name=Name(path[Common.Length..]);
                string? sha=null;
                if(split)Require(packed.Remove(name,out sha),Limits);
                if(flat)
                {
                    Require(plan.pins.TryGetValue(name,out var pin) && pin.Bytes==entry.Length &&
                        (sha==null||pin.Sha.Equals(sha,StringComparison.OrdinalIgnoreCase)),Limits);
                    sha=pin.Sha;
                }
                Require(entry.Length is >0 and <=200_000_000 && sha!=null && plan.Mods.TryAdd(name,sha),Limits);
                plan.bundled.Add((entry,At(cache,name),sha!));
                continue;
            }

            Require(path.StartsWith("overrides/",StringComparison.Ordinal),Limits);
            var file=path["overrides/".Length..];
            // Only documented defaults and resource packs are allowed into the profile.
            Require((file is "options.txt" or "north.csv" or "config/bettercombat/server.json5" or
                "config/tacz-client.toml" or "config/tacz-common.toml" or "config/tacz-pre.toml" or
                "config/tacz-server.toml" || Regex.IsMatch(file,@"\Aresourcepacks/[a-zA-Z0-9][a-zA-Z0-9_+.\-]{0,100}\.zip\z")) &&
                entry.Length is >0 and <=32_000_000 && (bytes+=entry.Length)<=64_000_000,Limits);
            var contents=new byte[(int)entry.Length];
            using(var input=entry.Open())
            {
                input.ReadExactly(contents);
                Require(input.ReadByte()==-1,Limits);
            }
            if(listed)
            {
                Require(resources.Remove(file,out var item) && item.GetProperty("bytes").GetInt64()==entry.Length &&
                    item.Str("sha256").Equals(Convert.ToHexString(SHA256.HashData(contents)),StringComparison.OrdinalIgnoreCase),Limits);
            }
            plan.overrides.Add((file,contents));
        }
        Require(packed.Count==0 && resources.Count==0 && plan.bundled.Count is >0 and <=72,Limits);
        foreach(var item in index.Items("files"))
        {
            string path=item.Str("path");
            Require(path.StartsWith("mods/",StringComparison.Ordinal),Limits);
            var name=Name(path[5..]);
            var url=item.Items("downloads").Single().GetString()!;
            var size=item.GetProperty("fileSize").GetInt64();
            var sha=Hex(item.GetProperty("hashes").Str("sha512"),128);
            var shortHash=Hex(item.GetProperty("hashes").Str("sha1"),40);
            Require(Source(url) && (!flat || plan.pins.TryGetValue(name,out var pin) && pin.Bytes==size),Limits);
            if(split)
            {
                Require(locks.Remove(name,out var check) && check.Str("url")==url &&
                    check.GetProperty("size").GetInt64()==size &&
                    check.Str("sha512").Equals(sha,StringComparison.OrdinalIgnoreCase) &&
                    check.Str("sha1").Equals(shortHash,StringComparison.OrdinalIgnoreCase),Limits);
            }
            var payload=new Payload(url,sha,size);
            payload.Validate();
            Require(plan.Mods.TryAdd(name,sha) && plan.Downloads.Count<120,Limits);
            plan.Downloads.Add((payload,At(cache,name)));
        }
        Require(locks.Count==0 && (!flat||plan.pins.Count==plan.Mods.Count),Limits);
        return plan;
    }

    internal void Extract(CancellationToken token)
    {
        foreach(var (entry,file,sha) in bundled)
        {
            token.ThrowIfCancellationRequested();
            CopyVerified(entry,file,sha);
        }
    }

    internal void CheckFiles(string cache, CancellationToken token)
    {
        foreach(var pin in pins)
        {
            token.ThrowIfCancellationRequested();
            Require(Matches(At(cache,pin.Key),pin.Value.Sha,pin.Value.Bytes),"Файл отличается от манифеста "+pin.Key);
        }
    }

    internal void Activate(string game,Action activateMods)
    {
        var changes=new List<(string Path,byte[] Data)>();
        foreach(var (name,bytes) in overrides)
        {
            string dest=At(game,name);
            string check=game;
            foreach(string part in name.Split('/'))
            {
                check=At(check,part);
                try { Require(!File.GetAttributes(check).HasFlag(FileAttributes.ReparsePoint),Limits); }
                catch(FileNotFoundException){} catch(DirectoryNotFoundException){}
            }
            Require(!Directory.Exists(dest),Limits);
            // Keep existing preferences and user resources. The common JAR carries all mandatory assets.
            if(File.Exists(dest))continue;
            changes.Add((dest,bytes));
        }
        var installed=new List<string>();
        try
        {
            foreach(var (file,bytes) in changes)
            {
                EnsureParent(file);
                string temp=TempFor(file);
                try
                {
                    File.WriteAllBytes(temp,bytes);
                    File.Move(temp,file,false);
                }
                finally{File.Delete(temp);}
                installed.Add(file);
            }
            activateMods();
        }
        catch
        {
            foreach(var path in installed.AsEnumerable().Reverse())
                try { File.Delete(path); } catch(IOException){} catch(UnauthorizedAccessException){}
            throw;
        }
    }
}
