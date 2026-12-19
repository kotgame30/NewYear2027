namespace FrostWar;

internal sealed record Settings
{
    internal static string FileName=>At(Home,"settings.json");
    public string Nick {get;init;}="";
    public string Host {get;init;}="";
    public string Directory {get;init;}=At(Home,"Client");
    public int Ram {get;init;}=4096;
    public int Width {get;init;}=1280;
    public int Height {get;init;}=720;
    public bool Snow {get;init;}=true;
    public bool Consented {get;init;}
    public string? SkipGame {get;init;}
    public string? SkipLauncher {get;init;}
    internal static Settings Load()
    {
        if(!File.Exists(FileName))return new();
        var result=Read<Settings>(FileName);
        Require(result.Nick!=null && result.Host!=null && result.Directory!=null,"Настройки повреждены.");
        return result;
    }
    internal void CheckDimensions()
    {
        Require(Ram is >=2048 and <=32768,"Выберите от 2 до 32 ГБ памяти.");
        Require(Width is >=800 and <=7680 && Height is >=480 and <=4320,"Проверьте размер окна.");
    }
    internal Settings Checked()
    {
        string nick=Nick.Trim();
        Require(Regex.IsMatch(nick,@"\A[A-Za-z0-9_]{3,16}\z"),"Ник — от 3 до 16 латинских букв, цифр или знаков _.");
        CheckDimensions();
        var host=Endpoint.Parse(Host);
        var dir=Engine.Normalize(Directory);
        Engine.CheckFolder(dir);
        Require(Consented,"Подтвердите право на игру и согласие с условиями Minecraft.");
        return this with {Nick=nick,Host=host.Address,Directory=dir};
    }
    internal void Store()=>Save(FileName,this);
}

internal sealed partial class Engine
{
    sealed record Session(int Id,long Start);
    string SessionPath=>At(root,"session.json");
    internal bool GameAlive()
    {
        if(!File.Exists(SessionPath))return false;
        Session s=Read<Session>(SessionPath);
        try {
            using var p=Process.GetProcessById(s.Id);
            return !p.HasExited && p.StartTime.ToUniversalTime().Ticks==s.Start;
        } catch(ArgumentException){return false;}
          catch(InvalidOperationException){return false;}
    }
    static string LocalId(string nick)
    {
        var b=MD5.HashData(Encoding.UTF8.GetBytes("OfflinePlayer:"+nick));
        b[6]=(byte)((b[6]&15)|0x30);
        b[8]=(byte)((b[8]&63)|0x80);
        return Convert.ToHexString(b).ToLowerInvariant();
    }
    internal static IEnumerable<string> Expand(JsonElement source, string type,Dictionary<string,string> values)
    {
        foreach(var argument in source.GetProperty("arguments").Items(type))
        {
            JsonElement arg=argument;
            if(arg.ValueKind==JsonValueKind.Object)
            {
                if(!Allowed(arg))continue;
                arg=arg.GetProperty("value");
            }
            JsonElement[] pieces=arg.ValueKind==JsonValueKind.String?[arg]:arg.EnumerateArray().ToArray();
            foreach(var piece in pieces)
                yield return Regex.Replace(piece.GetString()!,@"\$\{([^}]+)\}",m=>values[m.Groups[1].Value]);
        }
    }

    internal string[] Arguments(Settings options)
    {
        var vanilla=Read<JsonElement>(McVersion);
        var loader=Read<JsonElement>(NeoVersion);
        Require(loader.Str("mainClass")=="cpw.mods.bootstraplauncher.BootstrapLauncher" &&
            loader.Str("id")==NeoId && loader.Str("inheritsFrom")==Mc,"Нужна проверка NeoForge.");
        string native=At(Core,"natives");
        Directory.CreateDirectory(native);
        var cp=string.Join(';',ClassPath(vanilla,loader).Select(a=>At(Libs,a.Str("path"))));
        var values=new Dictionary<string,string> {
            ["natives_directory"]=native,["library_directory"]=Libs,["classpath_separator"]=";",
            ["launcher_name"]="FrostWarLauncher",["launcher_version"]=Build.ToString(),["version_name"]=NeoId,
            ["classpath"]=cp,["auth_player_name"]=options.Nick,["game_directory"]=Game,["assets_root"]=Assets,
            ["assets_index_name"]=vanilla.GetProperty("assetIndex").Str("id"),
            ["auth_uuid"]=LocalId(options.Nick),["auth_access_token"]="0",["clientid"]="0",["auth_xuid"]="0",
            ["user_type"]="legacy",["version_type"]="release",["resolution_width"]=options.Width.ToString(),
            ["resolution_height"]=options.Height.ToString()
        };
        return ["-Xms256m","-Xmx"+options.Ram+"m","-Dfile.encoding=UTF-8",
            ..Expand(vanilla,"jvm",values),..Expand(loader,"jvm",values),loader.Str("mainClass"),
            ..Expand(vanilla,"game",values),..Expand(loader,"game",values)];
    }

    internal Process Play(Settings options)
    {
        options=options.Checked();
        Require(!GameAlive() && Installed(root)!=null,"Игра уже запущена или установка не завершена.");
        ServerBook.Set(root,Game,Endpoint.Parse(options.Host));
        string prefs=At(Game,"options.txt");
        if(!File.Exists(prefs))
            Atomic(prefs,s=>s.Write("lang:ru_ru\nrenderDistance:10\nsimulationDistance:6\nmaxFps:90\n"u8));
        token.ThrowIfCancellationRequested();
        var psi=JavaStart(Path.Combine(Path.GetDirectoryName(Java)!,"javaw.exe"),Game);
        foreach(var arg in Arguments(options))psi.ArgumentList.Add(arg);
        // Keep secrets and arguments out of logs. This profile never contains an account token.
        var process=Process.Start(psi)??throw new IOException("Windows не запустила игру.");
        Save(SessionPath,new Session(process.Id,process.StartTime.ToUniversalTime().Ticks));
        return process;
    }
}
