global using System;
global using System.Collections.Generic;
global using System.Diagnostics;
global using System.IO;
global using System.Linq;
global using System.Net;
global using System.Net.Http;
global using System.Security.Cryptography;
global using System.Text;
global using System.Text.Json;
global using System.Text.RegularExpressions;
global using System.Threading;
global using System.Threading.Tasks;
global using static FrostWar.Files;
using System.IO.Compression;

namespace FrostWar;

internal static class Files
{
    internal const string Mc = "1.21.1", Neo = "21.1.268", Product = "FROST WAR";
    internal const string Site = "https://github.com/kotgame30/NewYear2027";
    internal const string Api = "https://api.github.com/repos/kotgame30/NewYear2027";
    internal const string LauncherFile = "FrostWarLauncher.exe";
    internal static readonly Version Build = new(typeof(Files).Assembly.GetName().Version!.ToString(3));
    internal static readonly string Home = File.Exists(Path.Combine(AppContext.BaseDirectory, "FrostWar.portable"))
        ? Path.Combine(AppContext.BaseDirectory, "LauncherData")
        : Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "FrostWarLauncher");
    internal static void Require(bool ok, string error)
    {
        if (!ok) throw new InvalidDataException(error);
    }

    internal static string At(string root, string sub)
    {
        var prefix = Path.TrimEndingDirectorySeparator(Path.GetFullPath(root)) + Path.DirectorySeparatorChar;
        Require(!Path.IsPathRooted(sub) && !sub.Contains(':') &&
            sub.Split('/', '\\').All(c => c.Length > 0 && c != "." && c != ".." && !c.EndsWith(' ') &&
                !c.EndsWith('.') && c.IndexOfAny(Path.GetInvalidFileNameChars()) < 0 &&
                !Regex.IsMatch(c, @"^(con|prn|aux|nul|com\d|lpt\d)(\.|$)", RegexOptions.IgnoreCase)),
            "Недопустимый путь установки.");
        var file = Path.GetFullPath(Path.Combine(prefix, sub));
        Require(file.StartsWith(prefix, StringComparison.OrdinalIgnoreCase), "Путь вне каталога игры.");
        return file;
    }

    internal static void EnsureParent(string file) => Directory.CreateDirectory(Path.GetDirectoryName(file)!);
    internal static string TempFor(string file) => file + "." + Guid.NewGuid().ToString("N") + ".part";
    internal static void Atomic(string file, Action<Stream> write)
    {
        EnsureParent(file);
        var tmp = TempFor(file);
        try
        {
            using (var stream = new FileStream(tmp, FileMode.CreateNew, FileAccess.Write, FileShare.None))
            {
                write(stream);
                stream.Flush(true);
            }
            File.Move(tmp, file, true);
        }
        finally { File.Delete(tmp); }
    }

    internal static void Save<T>(string file, T obj) => Atomic(file, s => JsonSerializer.Serialize(s, obj));
    internal static T Read<T>(string file) => JsonSerializer.Deserialize<T>(File.ReadAllBytes(file))
        ?? throw new InvalidDataException("Пустой файл " + Path.GetFileName(file));
    internal static string Hash(Stream stream, int length=64) => Convert.ToHexString(length switch
    {
        40 => SHA1.HashData(stream), 64 => SHA256.HashData(stream), 128 => SHA512.HashData(stream),
        _ => throw new InvalidDataException("Неизвестный тип контрольной суммы.")
    });
    internal static string HashFile(string file, int length=64)
    {
        using var s = File.OpenRead(file);
        return Hash(s, length);
    }
    internal static bool Matches(string file, string hash, long size=0)
        => File.Exists(file) && (size == 0 || new FileInfo(file).Length == size) &&
           HashFile(file,hash.Length).Equals(hash, StringComparison.OrdinalIgnoreCase);
    internal static JsonElement JsonEntry(this ZipArchive zip, string name, long max=2_000_000)
    {
        var entry = zip.Entries.Single(e => e.FullName == name);
        Require(entry.Length <= max, "Слишком большой индекс.");
        using var input = entry.Open();
        return JsonSerializer.Deserialize<JsonElement>(input);
    }
    internal static string Str(this JsonElement json, string key) => json.GetProperty(key).GetString()
        ?? throw new InvalidDataException("Пропущено поле " + key);
    internal static IEnumerable<JsonElement> Items(this JsonElement json,string key) =>
        json.GetProperty(key).EnumerateArray();

    internal static void CopyVerified(ZipArchiveEntry entry, string dest, string sha)
    {
        if (Matches(dest,sha,entry.Length)) return;
        Atomic(dest, output => {
            using var input = entry.Open();
            using var hash = IncrementalHash.CreateHash(HashAlgorithmName.SHA256);
            byte[] buffer = new byte[81920];
            long total = 0;
            int n;
            while ((n=input.Read(buffer)) > 0)
            {
                total += n;
                Require(total <= entry.Length, "Неверная длина файла.");
                hash.AppendData(buffer,0,n);
                output.Write(buffer,0,n);
            }
            Require(total == entry.Length && Convert.ToHexString(hash.GetHashAndReset()).Equals(sha,StringComparison.OrdinalIgnoreCase),
                "Повреждён файл " + Path.GetFileName(dest));
        });
    }

    internal static void Swap(string ready, string target)
    {
        var backup = target + ".previous";
        Require(!Directory.Exists(backup), "Осталась резервная папка. Проверьте " + backup);
        if (Directory.Exists(target)) Directory.Move(target, backup);
        try { Directory.Move(ready, target); }
        catch
        {
            if (Directory.Exists(backup) && !Directory.Exists(target)) Directory.Move(backup,target);
            throw;
        }
    }
}

internal record Payload(string Url, string Sha, long Bytes)
{
    internal void Validate()
    {
        Require(Bytes > 0 && Bytes <= 600_000_000 && Sha.Length is 40 or 64 or 128 && Sha.All(Uri.IsHexDigit),
            "Неполные данные загрузки.");
        Net.Check(new Uri(Url));
    }
}

internal static class Net
{
    static readonly HttpClient Client = new(new SocketsHttpHandler {
        AutomaticDecompression=DecompressionMethods.GZip | DecompressionMethods.Deflate,
        AllowAutoRedirect=false, MaxConnectionsPerServer=16, ConnectTimeout=TimeSpan.FromSeconds(15),
        PooledConnectionLifetime=TimeSpan.FromMinutes(8)
    }) { Timeout=Timeout.InfiniteTimeSpan };

    internal const string AntiqueAtlasUrl = "https://mediafilez.forgecdn.net/files/6849/155/Antique%20Atlas-1.21.1-8.0.1-NeoForge.jar";

    internal static bool ModDownload(string source) =>
        source.StartsWith("https://cdn.modrinth.com/data/",StringComparison.Ordinal) || source==AntiqueAtlasUrl;

    internal static void Check(Uri url)
    {
        Require(url.IsAbsoluteUri && url.Scheme=="https" && url.IsDefaultPort && url.UserInfo.Length==0 &&
            (url.Host is "api.github.com" or "github.com" or "objects.githubusercontent.com" or "release-assets.githubusercontent.com"
                or "piston-meta.mojang.com" or "piston-data.mojang.com" or "resources.download.minecraft.net"
                or "libraries.minecraft.net" or "maven.neoforged.net" or "cdn.modrinth.com" || url.AbsoluteUri==AntiqueAtlasUrl),
            "Неизвестный источник файла.");
    }
    static async Task<HttpResponseMessage> Open(string source, CancellationToken token)
    {
        var url = new Uri(source);
        for (int i=0;i<5;i++)
        {
            Check(url);
            using var req = new HttpRequestMessage(HttpMethod.Get, url);
            req.Headers.UserAgent.ParseAdd("FrostWarLauncher/"+Build);
            if(url.Host=="api.github.com") req.Headers.Accept.ParseAdd("application/vnd.github+json");
            var result = await Client.SendAsync(req,HttpCompletionOption.ResponseHeadersRead,token);
            if(result.StatusCode==HttpStatusCode.OK) return result;
            var target=result.Headers.Location;
            int status=(int)result.StatusCode;
            result.Dispose();
            if(status is 301 or 302 or 303 or 307 or 308 && target!=null) { url=new Uri(url,target);continue; }
            throw new HttpRequestException($"{url.Host} · HTTP {status}");
        }
        throw new HttpRequestException("Слишком много перенаправлений.");
    }
    internal static async Task<JsonElement> Releases(CancellationToken token)
    {
        using var wait=CancellationTokenSource.CreateLinkedTokenSource(token);
        wait.CancelAfter(TimeSpan.FromSeconds(18));
        using var response = await Open(Api+"/releases?per_page=30",wait.Token);
        await response.Content.LoadIntoBufferAsync(4_000_000,wait.Token);
        return JsonSerializer.Deserialize<JsonElement>(await response.Content.ReadAsByteArrayAsync(wait.Token));
    }

    internal static async Task Get(Payload payload, string dest, CancellationToken token, Action<long>? received=null)
    {
        payload.Validate();
        token.ThrowIfCancellationRequested();
        if(Matches(dest,payload.Sha,payload.Bytes)) return;
        EnsureParent(dest);
        for(int attempt=0;;attempt++)
        {
            string part=TempFor(dest);
            try
            {
                using var wait=CancellationTokenSource.CreateLinkedTokenSource(token);
                wait.CancelAfter(TimeSpan.FromSeconds(40));
                using var response=await Open(payload.Url,wait.Token);
                await using var stream=await response.Content.ReadAsStreamAsync(wait.Token);
                await using (var output=new FileStream(part,FileMode.CreateNew,FileAccess.Write,FileShare.None,65536,true))
                {
                    byte[] buf=System.Buffers.ArrayPool<byte>.Shared.Rent(65536);
                    try {
                        long bytes=0;
                        while(true)
                        {
                            wait.CancelAfter(TimeSpan.FromSeconds(40));
                            int n=await stream.ReadAsync(buf,wait.Token);
                            if(n==0)break;
                            bytes+=n;
                            Require(bytes<=payload.Bytes,"Файл больше ожидаемого.");
                            await output.WriteAsync(buf.AsMemory(0,n),wait.Token);
                            received?.Invoke(bytes);
                        }
                    } finally {System.Buffers.ArrayPool<byte>.Shared.Return(buf);}
                }
                Require(Matches(part,payload.Sha,payload.Bytes),"Контрольная сумма не совпала. Повторите загрузку.");
                File.Move(part,dest,true);
                return;
            }
            catch(Exception e) when (e is IOException or HttpRequestException or TaskCanceledException or InvalidDataException)
            {
                token.ThrowIfCancellationRequested();
                if(attempt>=3) throw new IOException("Не удалось получить " + Path.GetFileName(dest) + ". " + e.Message,e);
                await Task.Delay((1<<attempt)*700+Random.Shared.Next(200),token);
            }
            finally { File.Delete(part); }
        }
    }
}
