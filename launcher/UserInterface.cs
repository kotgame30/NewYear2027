using System.Windows;
using System.Windows.Media;
using System.Windows.Threading;

namespace FrostWar;

public sealed class SnowField : FrameworkElement
{
    readonly record struct Flake(double X,double Y,double Speed,double Radius,Brush Brush);
    readonly Flake[] flakes;
    readonly Stopwatch time=new();
    readonly DispatcherTimer timer=new(DispatcherPriority.Background){ Interval=TimeSpan.FromMilliseconds(40) };
    public SnowField()
    {
        var seed=new Random(27);
        // Keep the explicit in-app choice available on PCs with Windows transitions disabled.
        bool gentle=!SystemParameters.ClientAreaAnimation || (RenderCapability.Tier>>16)==0;
        if(gentle)timer.Interval=TimeSpan.FromMilliseconds(65);
        flakes=Enumerable.Range(0,gentle?48:76).Select(i=>{
            var brush=new SolidColorBrush(Color.FromArgb((byte)seed.Next(86,206),224,248,255));
            brush.Freeze();
            double k=seed.NextDouble();
            return new Flake(seed.NextDouble(),seed.NextDouble(),(gentle?8:11)+k*(gentle?17:24),.65+k*k*1.34,brush);
        }).ToArray();
        timer.Tick+=(_,_)=>InvalidateVisual();
        Unloaded+=(_,_)=>Enable(false);
    }
    public void Enable(bool run)
    {
        Visibility=run?Visibility.Visible:Visibility.Collapsed;
        if(run){time.Start();timer.Start();}else{timer.Stop();time.Stop();}
    }
    protected override void OnRender(DrawingContext dc)
    {
        var w=ActualWidth;var h=ActualHeight;
        if(w==0||h==0)return;
        double t=time.Elapsed.TotalSeconds;
        foreach(var f in flakes)
        {
            double x=(f.X*w+18*Math.Sin(t*.65+f.Y*12)+t*f.Speed*.28+w)%w;
            double y=(f.Y*h+t*f.Speed)%h;
            dc.DrawEllipse(f.Brush,null,new Point(x,y),f.Radius,f.Radius);
        }
    }
}
