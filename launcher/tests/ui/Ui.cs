using System;
using System.IO;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using System.Threading.Tasks;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Linq;
using System.Text.Json;
using System.Threading;
using FrostWar;

static class Ui
{
    static MainWindow window=null!;
    static string root="";
    static int exit=1;
    static T Get<T>(string id) where T:FrameworkElement => (T)window.FindName(id);
    static string Text(string id)=>Get<TextBlock>(id).Text;
    static bool Seen(string id)=>Get<FrameworkElement>(id).IsVisible;
    static void Check(bool success,string desc)
    {
        if(!success)throw new InvalidOperationException("FAIL "+desc);
        Console.WriteLine("PASS "+desc);
    }
    static async Task Until(Func<bool> ready,int seconds=15)
    {
        var time=DateTime.UtcNow.AddSeconds(seconds);
        while(!ready()){
            if(DateTime.UtcNow>time)throw new TimeoutException(Text("PanelTitle")+" / "+Text("Problem")+" / "+Text("Job"));
            await Task.Delay(120);
        }
    }
    static async Task Click(string id)
    {
        var button=Get<Button>(id);
        if(!button.IsVisible||!button.IsEnabled)throw new InvalidOperationException(id+" unavailable");
        button.RaiseEvent(new RoutedEventArgs(Button.ClickEvent));
        await Task.Delay(240);
    }
    static void Snap(string file)
    {
        window.UpdateLayout();
        var bitmap=new RenderTargetBitmap(1200,700,96,96,PixelFormats.Pbgra32);
        var visual=new DrawingVisual();
        using(var dc=visual.RenderOpen())
            dc.DrawRectangle(new VisualBrush(window),null,new Rect(0,0,1200,700));
        bitmap.Render(visual);
        var encoder=new PngBitmapEncoder();
        encoder.Frames.Add(BitmapFrame.Create(bitmap));
        using var output=File.Create(Path.Combine(root,file+".png"));encoder.Save(output);
    }
    static async Task Reply(TcpListener listener,CancellationToken cancel)
    {
        using var peer=await listener.AcceptTcpClientAsync(cancel);
        var stream=peer.GetStream();
        var data=new byte[512];
        int n=await stream.ReadAsync(data,cancel);
        Check(n>12 && data[1]==0 && data[2]==0xff && data[3]==5,"1.21.1 status handshake");
        byte[] response=Encoding.UTF8.GetBytes("""{"players":{"online":3,"max":6}}""");
        await stream.WriteAsync(new byte[]{(byte)(response.Length+2),0,(byte)response.Length}.Concat(response).ToArray(),cancel);
    }
    static async Task Exercise(bool install)
    {
        using var limit=new CancellationTokenSource(TimeSpan.FromMinutes(30));
        using var listener=new TcpListener(IPAddress.Loopback,0);
        listener.Start();
        var port=((IPEndPoint)listener.LocalEndpoint).Port;
        var response=Reply(listener,limit.Token);
        await Task.Delay(1100);
        Check(Seen("Weather") && Get<FrameworkElement>("Glow").HasAnimatedProperties,"snow and lantern active");
        Snap("home");await Task.Delay(500);Snap("later");
        await Click("Stories");
        await Until(()=>!Text("FeedInfo").Contains("Проверяю"),30);
        Check(Seen("StoryPane") && Text("Article").Length>24,"news in launcher");
        Snap("news");await Click("Back");
        await Click("Preferences");
        Snap("settings");
        await Click("Legal");
        Check(Seen("MessagePane")&&Text("Message").Contains("MIT License") && Text("Message").Length>50000,"runtime notices packed");
        await Click("Back");
        await Click("Preferences");
        Get<TextBox>("Ram").Text="16";
        await Click("MainAction");
        Check(Seen("Problem"),"invalid RAM stays editable");
        Get<TextBox>("Ram").Text="3072";
        Get<TextBox>("ScreenWidth").Text="960";
        Get<TextBox>("ScreenHeight").Text="540";
        Get<CheckBox>("Snow").IsChecked=false;
        await Click("MainAction");
        Check(!Seen("Shade") && !Seen("Weather"),"launcher settings including animations");
        await Click("PlayButton");
        Check(Seen("AccountPane"),"play asks guest");
        Snap("profile");
        await Click("MainAction");
        Check(Seen("Problem")&&Text("Problem").Contains("Ник"),"empty name");
        Get<TextBox>("Nick").Text="TrialWolf";
        Get<TextBox>("Host").Text="play.example.org:70000";
        await Click("MainAction");
        Check(Seen("Problem")&&Text("Problem").Contains("IP"),"invalid port");
        Get<TextBox>("Host").Text="127.0.0.1:"+port;
        await Click("MainAction");
        Check(Seen("Problem")&&Text("Problem").Contains("право"),"local consent required");
        Snap("invalid");
        await Click("Back");
        await Click("Profile");
        Get<TextBox>("Nick").Text="TrialWolf";
        Get<TextBox>("Host").Text="127.0.0.1:"+port;
        Get<CheckBox>("Consent").IsChecked=true;
        Get<TextBox>("InstallPath").Text=Path.Combine(root,"Новый клиент");
        await Click("MainAction");
        await Until(()=>Text("PingText").Contains("3 / 6"));
        await response;
        Check(Text("PlayerName")=="TrialWolf" && !Seen("Shade"),"saved nickname, private endpoint, live loopback counter");
        Snap("counter");
        await Click("Preferences");
        await Click("Updates");
        await Until(()=>Text("PanelTitle")!="Проверяю обновления",25);
        Check(Text("PanelTitle")=="Обновлений нет","manual feed refresh");
        await Click("Back");
        await Click("PlayButton");
        await Until(()=>Seen("Progress"));
        Snap("install");
        await Click("CancelWork");
        await Until(()=>!Seen("Progress"));
        Check(!Seen("Shade") && !File.Exists(Path.Combine(root,"Новый клиент","selected.json")),"interrupted first download is not active");
        if(!install)return;
        await Click("PlayButton");
        await Until(()=>Seen("Progress"));
        await Until(()=>!Seen("Progress"),1600);
        if(Seen("Shade"))throw new Exception(Text("PanelTitle")+" "+Text("Message"));
        Check(File.Exists(Path.Combine(root,"Новый клиент","session.json")),"UI install reaches Java start after cancellation");
    }
    [STAThread]
    public static int Main(string[] args)
    {
        if(args.Length<1)throw new ArgumentException("Supply an empty QA folder.");
        root=Path.GetFullPath(args[0]);
        if(Directory.Exists(root))throw new IOException("Use a new empty QA directory.");
        Directory.CreateDirectory(root);
        File.WriteAllText(Path.Combine(AppContext.BaseDirectory,"FrostWar.portable"),"");
        string data=Path.Combine(AppContext.BaseDirectory,"LauncherData");
        if(Directory.Exists(data))throw new IOException("Use a new, empty test output folder.");

        var app=new App {ShutdownMode=ShutdownMode.OnExplicitShutdown};
        app.InitializeComponent();
        window=new MainWindow {WindowStartupLocation=WindowStartupLocation.Manual,Left=-26000,Top=-26000,ShowActivated=false,ShowInTaskbar=false};
        app.MainWindow=window;
        window.ContentRendered+=Run;
        window.Show();Dispatcher.Run();return exit;
        async void Run(object? sender,EventArgs e)
        {
            window.ContentRendered-=Run;
            try {await Exercise(args.Contains("--install"));exit=0;}
            catch(Exception ex){Console.Error.WriteLine(ex);}
            finally {
                window.Close();
                if(Directory.Exists(data))Directory.Move(data,Path.Combine(root,"LauncherData"));
                Dispatcher.CurrentDispatcher.InvokeShutdown();
            }
        }
    }
}
