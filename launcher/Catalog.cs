namespace FrostWar;

internal sealed record Package(string Tag, string Title, string News, Payload Guest, Payload Manifest)
{
    internal Version Version => Version.Parse(Tag[1..]);
    internal string Page=>Site+"/releases/tag/"+Tag;
    internal void Validate()
    {
        Require(Catalog.GameTag.IsMatch(Tag),"Неподдерживаемая версия.");
        var prefix=Site+"/releases/download/"+Tag+"/FrostWar-"+Version;
        Guest.Validate(); Manifest.Validate();
        if(Tag==Baseline.Tag)
            Require(Guest.Url==Baseline.Guest.Url && Manifest.Url==Baseline.Manifest.Url &&
                    Guest.Bytes==Baseline.Guest.Bytes && Manifest.Bytes==Baseline.Manifest.Bytes &&
                    Guest.Sha.Equals(Baseline.Guest.Sha,StringComparison.OrdinalIgnoreCase) &&
                    Manifest.Sha.Equals(Baseline.Manifest.Sha,StringComparison.OrdinalIgnoreCase),
                    "Изменились файлы проверенного выпуска.");
        Require(Guest.Url.StartsWith(prefix+"-",StringComparison.Ordinal) &&
            Regex.IsMatch(Guest.Url[prefix.Length..],@"^-[a-zA-Z0-9._-]*Guest\.mrpack$") &&
            Manifest.Url==prefix+"-manifest.json" && Guest.Sha.Length==64 && Manifest.Sha.Length==64 &&
            Guest.Bytes<350_000_000 && Manifest.Bytes<1_000_000,"Неизвестный формат поставки.");
    }
    // A verified bootstrap release for PCs behind a shared GitHub API rate limit.
    internal static readonly Package Baseline = new("v0.9.8","Зимняя резиденция",
        "Собирайтесь у ёлки и выходите на лёд. Теперь забег можно провести отдельно от кампании.",
        new(Site+"/releases/download/v0.9.8/FrostWar-0.9.8-Lodge-Guest.mrpack",
            "ECC002FCB1F440FA624F669EC648CB293480E8670A8D78624A8886B93682F0C8",30361033),
        new(Site+"/releases/download/v0.9.8/FrostWar-0.9.8-manifest.json",
            "B9B4A4A56A694D25A37C2C6AF259D1F9DAF0D895B89B785FE5DBFD4A8A3D708F",4307));
}
internal sealed record Upgrade(Version Number,Payload File)
{
    internal string Url=>Site+"/releases/download/launcher-v"+Number+"/"+LauncherFile;
    internal void Validate()
    {
        File.Validate();
        Require(File.Url==Url && File.Sha.Length==64 && File.Bytes<220_000_000,"Неизвестный источник программы.");
    }
}
internal sealed record Catalog(Package[] Releases, Upgrade? Launcher)
{
    internal static readonly Regex GameTag = new(@"^v[0-9]{1,5}\.[0-9]{1,5}\.[0-9]{1,5}$");
    internal static readonly Catalog Offline = new([Package.Baseline],null);
    internal static Payload Asset(JsonElement a)
    {
        var digest=a.Str("digest");
        Require(digest.StartsWith("sha256:",StringComparison.Ordinal),"Нет контрольной суммы GitHub.");
        return new(a.Str("browser_download_url"),digest[7..],a.GetProperty("size").GetInt64());
    }
    internal static Catalog Parse(JsonElement feed)
    {
        var games=new List<Package>();
        Upgrade? launcher=null;
        foreach(var item in feed.EnumerateArray())
        {
            if(item.GetProperty("draft").GetBoolean())continue;
            string tag=item.Str("tag_name");
            var assets=item.Items("assets").Where(a=>a.Str("state")=="uploaded").ToArray();
            if(tag.StartsWith("launcher-",StringComparison.Ordinal) && GameTag.IsMatch(tag[9..]))
            {
                var files=assets.Where(a=>a.Str("name")==LauncherFile).ToArray();
                if(files.Length!=1)continue;
                var update=new Upgrade(Version.Parse(tag[10..]),Asset(files[0]));
                update.Validate();
                if(launcher==null || update.Number>launcher.Number)launcher=update;
                continue;
            }
            if(!GameTag.IsMatch(tag)||Version.Parse(tag[1..])<Package.Baseline.Version)continue;
            var guests=assets.Where(a=>a.Str("name").EndsWith("-Guest.mrpack",StringComparison.Ordinal)).ToArray();
            var manifests=assets.Where(a=>a.Str("name")=="FrostWar-"+tag[1..]+"-manifest.json").ToArray();
            if(guests.Length!=1 || manifests.Length!=1)continue;
            var title=item.Str("name").Split('·').Select(s=>s.Trim())
                .FirstOrDefault(s=>s.Length>0 && !s.Contains("FROST WAR",StringComparison.OrdinalIgnoreCase))??"Новости сборки";
            var articles=Regex.Split(item.Str("body"),@"\r?\n\s*\r?\n");
            var story=articles.Select(s=>s.Trim()).FirstOrDefault(s=>s.Length>24 && !s.StartsWith('#') &&
                !s.Contains("NeoForge") && !s.StartsWith('\u0060'))??"Подробнее о новой сборке на GitHub.";
            story=Regex.Replace(Regex.Replace(story,@"\[([^\]]+)\]\([^)]+\)","$1"),@"[\r\n\s*]+"," ").TrimStart(' ','-').Replace("\u0060","");
            var release=new Package(tag,title[..Math.Min(title.Length,80)],story[..Math.Min(story.Length,900)],
                Asset(guests.Single()),Asset(manifests.Single()));
            release.Validate();
            games.Add(release);
        }
        Require(games.Count>0,"В GitHub нет комплектов Guest с манифестом.");
        return new(games.OrderByDescending(g=>g.Version).ToArray(),launcher);
    }
    internal static async Task<Catalog> Fetch(CancellationToken token)=>Parse(await Net.Releases(token));
}
