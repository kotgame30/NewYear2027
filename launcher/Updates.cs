namespace FrostWar;

// Offers are resolved by semantic version, not GitHub's "latest" marker.
// Keep a declined release installed until the user asks to check again or a newer tag appears.
internal static class UpdatesPolicy
{
    internal static Package Choose(Catalog feed,Package? current) =>
        current is null || feed.Releases[0].Version>current.Version ? feed.Releases[0] : current;
    internal static bool OfferGame(Catalog feed,Package? current,Settings settings,bool manual=false) =>
        current!=null && feed.Releases[0].Version>current.Version &&
        (manual || settings.SkipGame!=feed.Releases[0].Tag);
    internal static bool OfferLauncher(Catalog feed,Settings settings,bool manual=false) =>
        feed.Launcher is { } offered && offered.Number>Build &&
        (manual || settings.SkipLauncher!=offered.Number.ToString());
}

internal static class Patcher
{
    static string Self => Environment.ProcessPath ?? throw new IOException("Не удалось определить путь к лаунчеру.");
    static Version VerifyExe(string file,string sha)
    {
        Require(sha.Length==64 && Matches(file,sha) && !File.GetAttributes(file).HasFlag(FileAttributes.ReparsePoint),
            "Контрольная сумма программы не совпала.");
        var info=FileVersionInfo.GetVersionInfo(file);
        Require(info.CompanyName=="FROST WAR" && info.ProductName=="FROST WAR Launcher" && info.InternalName=="FrostWarLauncher.dll",
            "Файл не является лаунчером FROST WAR.");
        return new Version(info.FileMajorPart,info.FileMinorPart,info.FileBuildPart);
    }
    static string Child(string original,string id)
    {
        Require(Guid.TryParseExact(id,"N",out _) && original.EndsWith(".exe",StringComparison.OrdinalIgnoreCase),
            "Недопустимый путь обновления.");
        return original+".new-"+id+".exe";
    }
    static void Run(string file,params string[] args)
    {
        var info=new ProcessStartInfo(file){UseShellExecute=false,WorkingDirectory=Path.GetDirectoryName(file)!};
        foreach(var arg in args)info.ArgumentList.Add(arg);
        using var next=Process.Start(info) ?? throw new IOException("Не удалось запустить обновление.");
    }
    internal static async Task Stage(Upgrade upgrade,Action<Step> notify,CancellationToken cancel)
    {
        upgrade.Validate();
        Require(upgrade.Number>Build,"Эта версия уже установлена.");
        string id=Guid.NewGuid().ToString("N"),dest=Child(Self,id),before=HashFile(Self);
        Require(VerifyExe(Self,before)==Build,"Обновлять можно только собранный EXE.");
        await Net.Get(upgrade.File,dest,cancel,n=>notify(new(100d*n/upgrade.File.Bytes,"Обновляю лаунчер",
            $"{n/1048576d:N1} / {upgrade.File.Bytes/1048576d:N1} МБ")));
        cancel.ThrowIfCancellationRequested();
        Handoff(dest,id,upgrade.Number,before,upgrade.File.Sha);
    }
    internal static void Handoff(string file,string id,Version expected,string before,string after)
    {
        Require(Child(Self,id)==file && VerifyExe(file,after)==expected && expected>Build,"Версия файла не совпала.");
        Run(file,"--finish-update",id,Environment.ProcessId.ToString(),before,after);
    }
    static void WaitForExit(string id)
    {
        try {
            using var p=Process.GetProcessById(int.Parse(id));
            Require(p.WaitForExit(20000),"Старое окно ещё открыто. Закройте его и повторите обновление.");
        }catch(ArgumentException){}
    }
    // Only the versioned child beside a verified older copy of this exact application can replace it.
    // The target path is derived from our own name, never from a command-line pathname.
    internal static bool ProcessUpdate(string[] args)
    {
        if(args is ["--finish-update",var id,var pid,var oldSha,var newSha])
        {
            string target=Self[..^(".new-"+id+".exe").Length];
            Require(Child(target,id)==Self && VerifyExe(Self,newSha)==Build,"Некорректный файл обновления.");
            WaitForExit(pid);
            Require(VerifyExe(target,oldSha)<Build,"Исходный файл изменился.");
            string staged=TempFor(target), backup=target+".previous-"+id+".bak";
            try {
                File.Copy(Self,staged);
                Require(Matches(staged,newSha),"Ошибка копирования.");
                File.Replace(staged,target,backup);
                try { Run(target,"--updated",id,Environment.ProcessId.ToString(),newSha); }
                catch {File.Replace(backup,target,null);throw;}
            } finally {File.Delete(staged);}
            return true;
        }
        if(args is ["--updated",var childId,var childPid,var checksum])
        {
            string child=Child(Self,childId);
            if(Matches(Self,checksum) && Matches(child,checksum))
            {
                WaitForExit(childPid);
                try {File.Delete(child);}catch(IOException){}catch(UnauthorizedAccessException){}
            }
        }
        return false;
    }
}
