using System.Windows;

namespace FrostWar;

public partial class App : Application
{
    Mutex? instance;
    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        try {
            if(Patcher.ProcessUpdate(e.Args)){Shutdown();return;}
            var id=Convert.ToHexString(SHA256.HashData(Encoding.UTF8.GetBytes(Home.ToUpperInvariant())))[..20];
            instance=new Mutex(false,@"Local\FrostWar.Launcher."+id,out bool created);
            if(!created)
            {
                MessageBox.Show("Лаунчер уже открыт. Переключитесь на него на панели задач.",Product);
                Shutdown();return;
            }
            MainWindow=new MainWindow();
            MainWindow.Show();
        }
        catch(Exception ex)
        {
            MessageBox.Show(ex.GetBaseException().Message,Product,MessageBoxButton.OK,MessageBoxImage.Warning);
            Shutdown(1);
        }
    }
    protected override void OnExit(ExitEventArgs e){instance?.Dispose();base.OnExit(e);}
}
