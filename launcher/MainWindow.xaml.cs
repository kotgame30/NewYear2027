using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Threading;
using Microsoft.Win32;

namespace FrostWar;

public partial class MainWindow : Window
{
    enum View { Home, Identity, Options, News, NewGame, NewApp, Error, Info, Offline }
    View view;
    Settings settings=new();
    Package? installed;
    Catalog catalog=Catalog.Offline;
    Task<Catalog>? lookup;
    readonly CancellationTokenSource life=new();
    CancellationTokenSource? job, ping;
    readonly DispatcherTimer monitor=new(){Interval=TimeSpan.FromSeconds(60)};
    bool checking, busy, quit, running, fresh, pendingPlay, offlineAccepted;
    string readError="";
    Package newest=>UpdatesPolicy.Choose(catalog,installed);
    static Visibility ShowIf(bool condition)=>condition?Visibility.Visible:Visibility.Collapsed;
    public MainWindow()
    {
        InitializeComponent();
        var area=SystemParameters.WorkArea;
        double scale=Math.Min(1,Math.Min((area.Width-16)/1200,(area.Height-16)/700));
        Width=1200*scale;Height=700*scale;
        AppBuild.Text="FROST WAR Launcher  "+Build;
        try {settings=Settings.Load();}
        catch { readError="Параметры не читаются. Создай профиль заново. Файлы игры сохранены."; }
        Versions.Text="Minecraft "+Mc+"   ·   NeoForge "+Neo;
        monitor.Tick+=(_,_)=>{
            if(running && !busy)UpdateHome();
            RefreshPing();
        };
    }
    void Ready(object sender,RoutedEventArgs args)
    {
        UpdateHome();
        if(readError.Length>0)ShowMessage("Проверь настройки",readError,true);
        RefreshPing();
        monitor.Start();
        _=CheckFeed(false);
    }
    void UpdateHome()
    {
        try {
            installed=Engine.Installed(settings.Directory);
            running=new Engine(settings.Directory,_=>{},default).GameAlive();
        }catch(Exception e) {
            installed=null;running=false;
            readError="Не удаётся открыть запись установки. Проверь папку в настройках. "+Explain(e);
        }
        PlayerName.Text=string.IsNullOrEmpty(settings.Nick)?"Выбрать ник":settings.Nick;
        PlayText.Text=running?"ИГРА ЗАПУЩЕНА":"ИГРАТЬ";
        PlayText.FontSize=running?20:26;
        PlayButton.IsEnabled=!running;
        Triangle.Visibility=ShowIf(!running);
        Profile.IsEnabled=Server.IsEnabled=!busy&&!running;
        Preferences.IsEnabled=!busy;
        RenderNews();
        Motion();
    }
    void RenderNews()
    {
        Package info=newest;
        Headline.Text=info.Title;
        NewsKicker.Text="ОБНОВЛЕНИЕ  "+info.Version;
        Intro.Text=info.Tag==Package.Baseline.Tag?Package.Baseline.News:info.News;
        var chosen=installed??info;
        VersionText.Text="FROST WAR  "+chosen.Version+
            (installed==null?"   ·   К установке":installed.Version<info.Version?"   ·   Есть обновление":"");
    }
    static string Explain(Exception e) => e switch {
        OperationCanceledException=>"Время ожидания истекло. Проверь подключение и повтори.",
        UnauthorizedAccessException=>"Нет доступа к папке. Выбери папку с правом записи.",
        JsonException=>"Не удалось прочитать файл данных. Проверь соединение и повтори.",
        HttpRequestException=>"Сервис загрузки недоступен. "+e.Message,
        InvalidOperationException=>"Изменился формат пакета. Проверь обновления лаунчера. "+e.Message,
        _=>e.Message
    };
    void Motion()
    {
        if(!IsLoaded)return;
        bool on=settings.Snow && WindowState!=WindowState.Minimized && view==View.Home && !running;
        Weather.Enable(on);
        Glow.BeginAnimation(OpacityProperty,on?new DoubleAnimation(.20,.74,TimeSpan.FromSeconds(2.45)){
            AutoReverse=true,RepeatBehavior=RepeatBehavior.Forever,
            EasingFunction=new SineEase{EasingMode=EasingMode.EaseInOut}}:null);
    }
    void Open(View target,string kicker,string title,string primary,string secondary="")
    {
        view=target;
        Stage.IsEnabled=false;
        InstallPath.IsEnabled=Browse.IsEnabled=!running;
        Shade.Visibility=Visibility.Visible;
        Overline.Text=kicker;PanelTitle.Text=title;
        MainAction.Content=primary;
        Secondary.Content=secondary;
        Secondary.Visibility=ShowIf(secondary.Length>0);
        AccountPane.Visibility=ShowIf(view==View.Identity);
        SettingsPane.Visibility=Actions.Visibility=ShowIf(view==View.Options);
        FolderPanel.Visibility=ShowIf(view==View.Options || (view==View.Identity && (!settings.Consented || installed==null)));
        StoryPane.Visibility=ShowIf(view==View.News);
        MessagePane.Visibility=ShowIf(view is View.NewGame or View.NewApp or View.Error or View.Info or View.Offline);
        Problem.Visibility=Visibility.Collapsed;
        if(settings.Snow && SystemParameters.ClientAreaAnimation)
            Shade.BeginAnimation(OpacityProperty,new DoubleAnimation(.18,1,TimeSpan.FromMilliseconds(135)));
        MainAction.Focus();
        Motion();
    }
    void ShowMessage(string title,string text,bool failure=false)
    {
        Open(failure?View.Error:View.Info,failure?"FROST WAR   /   ПРОВЕРКА":"FROST WAR",title,"Понятно",
            failure && Directory.Exists(settings.Directory)?"Открыть папку":"");
        Message.Text=text;
        MessagePane.ScrollToTop();
    }
    void Alert(string text)
    {
        Problem.Text=text;Problem.ToolTip=text;Problem.Visibility=Visibility.Visible;
    }
    void Home()
    {
        view=View.Home;
        Shade.Visibility=Visibility.Collapsed;
        Stage.IsEnabled=true;
        UpdateHome();
    }
    void CancelView()
    {
        pendingPlay=false;
        Home();
    }
    void Identity(bool play)
    {
        InstallPath.IsEnabled=Browse.IsEnabled=true;
        pendingPlay=play;
        Open(View.Identity,settings.Consented?"ПРОФИЛЬ   /   ПОДКЛЮЧЕНИЕ":"ПЕРВЫЙ ЗАПУСК",
            settings.Consented?"Ник и сервер":"Добро пожаловать",
            !play?"Сохранить":installed==null?"Установить и играть":"Сохранить и играть","Назад");
        Nick.Text=settings.Nick;
        Host.Text=settings.Host;
        Consent.IsChecked=settings.Consented;
        InstallPath.Text=settings.Directory;
        FolderHelp.Text="Нужно 2 ГБ свободного места для Java, Minecraft и модов.";
        var box=settings.Nick.Length==0?Nick:Host;
        box.Focus();box.SelectAll();
    }
    void Options()
    {
        Open(View.Options,"FROST WAR   /   ПАРАМЕТРЫ","Настройки","Сохранить","Отмена");
        Ram.Text=settings.Ram.ToString();ScreenWidth.Text=settings.Width.ToString();ScreenHeight.Text=settings.Height.ToString();
        Snow.IsChecked=settings.Snow;
        InstallPath.Text=settings.Directory;
        FolderHelp.Text=running?"Перед сменой папки выйди из игры.":"Смена папки создаёт отдельную установку. Старая остаётся на месте.";
        InstallPath.IsEnabled=Browse.IsEnabled=!running;
        Folder.IsEnabled=Directory.Exists(settings.Directory);
        Repair.IsEnabled=!running && installed!=null && settings.Consented;
        Updates.IsEnabled=!running && !checking;
        Repair.ToolTip="Сверить установленную версию и восстановить повреждённые или отсутствующие файлы";
    }
    void Apply(Settings value)
    {
        value.Store();
        settings=value;
        readError="";
        Home();
        RefreshPing();
    }
    void SaveOptions()
    {
        if(!int.TryParse(Ram.Text,out var ram)||!int.TryParse(ScreenWidth.Text,out var wide)||
            !int.TryParse(ScreenHeight.Text,out var high))throw new InvalidDataException("Параметры окна и памяти задаются числами.");
        string directory=Engine.Normalize(InstallPath.Text.Trim());
        Engine.CheckFolder(directory);
        Settings result=settings with {Ram=ram,Width=wide,Height=high,Directory=directory,Snow=Snow.IsChecked==true};
        result.CheckDimensions();
        Apply(result);
    }
    void News()
    {
        var release=newest;
        Open(View.News,"НОВОСТИ   /   FROST WAR  "+release.Version,release.Title,"Релиз на GitHub ↗","На главную");
        Article.Text=release.News;
        FeedInfo.Text=fresh?"Новости из GitHub Releases. Версии игры и сервера должны совпадать.":
            checking?"Проверяю GitHub…":"Сохранённая новость. Проверь обновления в настройках.";
    }
    async Task CheckFeed(bool manual)
    {
        if(checking || busy)return;
        checking=true;
        string? error=null;
        if(manual)ShowMessage("Проверяю обновления","Запрашиваю список версий с GitHub…");
        try {
            lookup=Catalog.Fetch(life.Token);
            catalog=await lookup;
            fresh=true;offlineAccepted=false;
        }
        catch(Exception ex){fresh=false;error=Explain(ex);}
        finally {checking=false;}
        if(life.IsCancellationRequested)return;
        RenderNews();
        Updates.IsEnabled=!running&&!busy;
        if(view==View.News)News();
        if(busy||running||pendingPlay||(manual?view!=View.Info:view!=View.Home))return;
        if(manual && error!=null){ShowMessage("Не удалось проверить версии",error,true);return;}
        if(Offer(manual))return;
        if(manual)
            ShowMessage("Обновлений нет","Лаунчер "+Build+" и сборка "+newest.Version+" — последние доступные версии."+
                (installed==null?" Для первой установки нажми «Играть».":""));
    }
    bool Offer(bool manual)
    {
        if(!fresh)return false;
        if(UpdatesPolicy.OfferLauncher(catalog,settings,manual))
        {
            var update=catalog.Launcher!;
            Open(View.NewApp,"ОБНОВЛЕНИЕ   /   ЛАУНЧЕР","Новая версия "+update.Number,"Обновить лаунчер","Оставить "+Build);
            Message.Text=$"Скачать {update.File.Bytes/1048576d:N1} МБ с GitHub и перезапустить лаунчер? Профиль и игра останутся на месте.\n\nПропущенную версию можно получить позже в настройках.";
            return true;
        }
        if(UpdatesPolicy.OfferGame(catalog,installed,settings,manual))
        {
            Open(View.NewGame,"ОБНОВЛЕНИЕ   /   СБОРКА","FROST WAR  "+newest.Version,
                pendingPlay?"Обновить и играть":"Обновить сборку","Оставить "+installed!.Version);
            Message.Text=newest.Title+"\n\n"+newest.News+"\n\nПроверь версию сервера у хозяина. Пропущенную сборку можно установить позже через настройки.";
            return true;
        }
        return false;
    }
    async Task Go()
    {
        if(busy || running)return;
        if(!settings.Consented || settings.Host.Length==0 || settings.Nick.Length==0){Identity(true);return;}
        pendingPlay=true;
        if(checking && lookup!=null)
        {
            StartProgress(new(0,"Проверяю обновления","GitHub Releases"));
            try {catalog=await lookup.WaitAsync(job!.Token);fresh=true;}
            catch(Exception){fresh=false;}
            bool stop=job!.IsCancellationRequested;
            EndProgress();
            if(stop){pendingPlay=false;return;}
        }
        if(Offer(false))return;
        if(!fresh && !offlineAccepted && installed==null)
        {
            Open(View.Offline,"ПЕРВАЯ УСТАНОВКА","Список версий недоступен","Установить "+newest.Version,"Отмена");
            Message.Text="Сейчас не удалось узнать последнюю версию. Можно скачать проверенный комплект "+newest.Version+
                " из GitHub Releases. Для загрузки всё равно нужен интернет.";
            return;
        }
        await Prepare(installed??newest,true);
    }
    void StartProgress(Step step)
    {
        busy=true;
        job=new CancellationTokenSource();
        Home();
        Progress.Visibility=Visibility.Visible;Standard.Visibility=Visibility.Collapsed;
        CancelWork.IsEnabled=true;
        CancelWork.Content="Отменить";
        Display(step);
    }
    void Display(Step step)
    {
        if(job==null || job.IsCancellationRequested)return;
        Job.Text=step.Caption;Details.Text=step.Detail;
        Percent.Text=Math.Floor(step.Percent)+"%";
        FillBar.Width=Math.Max(4,(Track.ActualWidth>0?Track.ActualWidth:942)*Math.Clamp(step.Percent/100d,0,1));
    }
    Action<Step> Report()
    {
        var handle=job;
        return s=>Dispatcher.InvokeAsync(()=>{if(handle==job)Display(s);});
    }
    void EndProgress()
    {
        job?.Dispose();job=null;
        busy=false;
        Progress.Visibility=Visibility.Collapsed;Standard.Visibility=Visibility.Visible;
        Home();
        if(quit && !life.IsCancellationRequested)Close();
    }
    async Task Prepare(Package pack,bool play)
    {
        if(busy||running)return;
        pendingPlay=false;
        var cfg=settings.Checked();
        StartProgress(new(0,"Подготовка игры"));
        Process? game=null;
        string? failure=null;
        var notify=Report();
        var cancel=job!.Token;
        try {
            game=await Task.Run(async()=>{
                var engine=new Engine(cfg.Directory,notify,cancel);
                using var handle=engine.LockFiles();
                await engine.Install(pack);
                cancel.ThrowIfCancellationRequested();
                if(!play)return null;
                notify(new(100,"Запускаю Minecraft","Открываю главное меню"));
                return engine.Play(cfg);
            });
            if(game!=null)
            {
                CancelWork.IsEnabled=false;
                CancelWork.Content="Запуск…";
                Display(new(100,"Запускаю Minecraft","Ожидаю окно игры"));
                // Do not leave an unexplained gap between clicking Play and Java creating a window.
                for(int i=0;i<100 && !cancel.IsCancellationRequested && !game.HasExited;i++)
                {
                    game.Refresh();
                    if(game.MainWindowHandle!=IntPtr.Zero)break;
                    await Task.Delay(200);
                }
            }
        }
        catch(OperationCanceledException) when(cancel.IsCancellationRequested){}
        catch(Exception ex){failure=Explain(ex);}
        finally {EndProgress();}
        if(quit){game?.Dispose();return;}
        if(failure!=null){ShowMessage("Не удалось подготовить игру",failure,true);return;}
        if(game==null)
        {
            if(!cancel.IsCancellationRequested)
                ShowMessage("Сборка готова","Файлы FROST WAR "+pack.Version+" проверены. Для запуска нажми «Играть».");
            return;
        }
        WindowState=WindowState.Minimized;
        try {
            await game.WaitForExitAsync(life.Token);
            if(life.IsCancellationRequested)return;
            UpdateHome();
            WindowState=WindowState.Normal;
            if(game.ExitCode!=0)
                ShowMessage("Minecraft завершился с ошибкой","Код "+game.ExitCode+
                    ". Попробуй «Восстановить файлы» в настройках. Журнал игры хранится в game\\logs\\latest.log.",true);
        }
        catch(OperationCanceledException) when(life.IsCancellationRequested){}
        finally {game.Dispose();}
    }
    async Task UpgradeProgram()
    {
        if(catalog.Launcher==null || busy || running)return;
        StartProgress(new(0,"Обновляю лаунчер"));
        var notify=Report();
        var cancel=job!.Token;
        string? error=null;
        try {
            await Task.Run(()=>Patcher.Stage(catalog.Launcher,notify,cancel));
            quit=true;
        }catch(OperationCanceledException)when(cancel.IsCancellationRequested){}
        catch(Exception ex){error=Explain(ex);}
        finally {EndProgress();}
        if(!quit && error!=null)
            ShowMessage("Не удалось обновить лаунчер",error+"\n\nСкачай новую версию из GitHub Releases. Текущий EXE не изменён.",true);
    }
    async void RefreshPing()
    {
        if(life.IsCancellationRequested || WindowState==WindowState.Minimized)return;
        ping?.Cancel();
        if(string.IsNullOrEmpty(settings.Host))
        {
            PingText.Text="Указать сервер";Light.Fill=Brushes.LightSteelBlue;return;
        }
        using var request=CancellationTokenSource.CreateLinkedTokenSource(life.Token);
        ping=request;
        if(!PingText.Text.Contains("игрок")&&!PingText.Text.StartsWith("Сервер"))
            PingText.Text="Проверяю сервер";
        try {
            var result=await Endpoint.Parse(settings.Host).Ping(request.Token);
            if(request.IsCancellationRequested)return;
            PingText.Text=$"Сервер   {result.Online} / {result.Capacity}";
            Light.Fill=new SolidColorBrush(Color.FromRgb(89,232,174));
        }
        catch(Exception){
            if(request.IsCancellationRequested)return;
            PingText.Text="Сервер не отвечает";Light.Fill=Brushes.SandyBrown;
        }
        finally {if(ping==request)ping=null;}
    }
    static void OpenLink(string location)
    {
        try{Process.Start(new ProcessStartInfo(location){UseShellExecute=true})?.Dispose();}
        catch{MessageBox.Show("Windows не смогла открыть ссылку или папку.",Product);}
    }
    void OpenFolder()
    {
        var dir=Engine.Normalize(settings.Directory);
        if(Directory.Exists(dir))OpenLink(dir);
    }
    async void MainClick(object sender,RoutedEventArgs args)
    {
        try {
            switch(view)
            {
                case View.Identity:
                    Apply((settings with {Nick=Nick.Text,Host=Host.Text,Consented=Consent.IsChecked==true,
                        Directory=InstallPath.Text.Trim()}).Checked());
                    if(pendingPlay)await Go();
                    break;
                case View.Options: SaveOptions();break;
                case View.News: OpenLink(newest.Page);break;
                case View.NewGame: await Prepare(newest,pendingPlay);break;
                case View.NewApp: await UpgradeProgram();break;
                case View.Offline: offlineAccepted=true;await Go();break;
                default: CancelView();break;
            }
        }
        catch(Exception e){
            if(view==View.Home)ShowMessage("Проверь настройки",Explain(e),true);
            else Alert(Explain(e));
        }
    }
    async void SecondaryClick(object sender,RoutedEventArgs args)
    {
        try {
            switch(view)
            {
                case View.NewApp:
                    Apply(settings with {SkipLauncher=catalog.Launcher!.Number.ToString()});
                    if(pendingPlay)await Go();else Offer(false);
                    break;
                case View.NewGame:
                    Apply(settings with {SkipGame=newest.Tag});
                    if(pendingPlay)await Go();
                    break;
                case View.Error:OpenFolder();break;
                default:CancelView();break;
            }
        }catch(Exception e){ShowMessage("Проверь настройки",Explain(e),true);}
    }
    async void PlayClick(object sender,RoutedEventArgs args)
    {
        try{await Go();}
        catch(Exception e){ShowMessage("Проверь настройки",Explain(e),true);}
    }
    void BrowseClick(object sender,RoutedEventArgs args)
    {
        var picker=new OpenFolderDialog{Title="Пустая папка или установленный клиент FROST WAR",Multiselect=false};
        if(picker.ShowDialog(this)==true)InstallPath.Text=picker.FolderName;
    }
    async void RepairClick(object sender,RoutedEventArgs args)
    {
        if(installed==null||busy||running)return;
        try{await Prepare(installed,false);}
        catch(Exception e){ShowMessage("Проверь настройки",Explain(e),true);}
    }
    async void UpdatesClick(object sender,RoutedEventArgs args)
    {
        if(checking || busy || running)return;
        pendingPlay=false;
        await CheckFeed(true);
    }
    void CancelClick(object sender,RoutedEventArgs args)
    {
        job?.Cancel();
        CancelWork.IsEnabled=false;
        Job.Text="Завершаю текущую операцию…";Details.Text="";
    }
    void ProfileClick(object sender,RoutedEventArgs args)=>Identity(false);
    void ServerClick(object sender,RoutedEventArgs args)=>Identity(false);
    void SettingsClick(object sender,RoutedEventArgs args)=>Options();
    void FolderClick(object sender,RoutedEventArgs args)=>OpenFolder();
    void LegalClick(object sender,RoutedEventArgs args)
    {
        static string ReadNotice(string name)
        {
            using var input=typeof(MainWindow).Assembly.GetManifestResourceStream(name)!;
            using var data=new StreamReader(input);
            return data.ReadToEnd();
        }
        ShowMessage("Лицензии", "FROST WAR Launcher — независимый проект. Не является официальным продуктом Minecraft. Не одобрен и не связан с Mojang или Microsoft.\n\n.NET 10\n"+ReadNotice("core-license")+"\n\nWindows Desktop\n"+ReadNotice("desktop-license")+"\n\n"+ReadNotice("core-notices"));
    }
    void TermsClick(object sender,RoutedEventArgs args)=>OpenLink("https://www.minecraft.net/en-us/eula");
    void HomeClick(object sender,RoutedEventArgs args){if(!busy){UpdateHome();RefreshPing();}}
    void NewsClick(object sender,RoutedEventArgs args)=>News();
    void BackClick(object sender,RoutedEventArgs args)=>CancelView();
    void ShadeDown(object sender,MouseButtonEventArgs e){if(e.OriginalSource==Shade)CancelView();}
    void Drag(object sender,MouseButtonEventArgs e)
    {
        if(!e.Handled && e.ButtonState==MouseButtonState.Pressed)DragMove();
    }
    void MinClick(object sender,RoutedEventArgs args)=>WindowState=WindowState.Minimized;
    void CloseClick(object sender,RoutedEventArgs args)=>Close();
    void WindowStateChanged(object? sender,EventArgs e)
    {
        Motion();
        if(IsLoaded && WindowState==WindowState.Normal){UpdateHome();RefreshPing();}
    }
    void KeyPressed(object sender,KeyEventArgs e)
    {
        if(e.Key==Key.Escape && view!=View.Home){CancelView();e.Handled=true;}
        if(e.Key==Key.Enter && e.OriginalSource is TextBox && view is View.Options or View.Identity)
        {e.Handled=true; MainClick(sender,e);}
    }
    void Leaving(object? sender,System.ComponentModel.CancelEventArgs e)
    {
        if(busy){e.Cancel=true;quit=true;CancelClick(this,new RoutedEventArgs());return;}
        monitor.Stop();life.Cancel();Weather.Enable(false);
    }
}
