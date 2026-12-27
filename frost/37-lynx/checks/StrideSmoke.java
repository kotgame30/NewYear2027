package fw.lynx;

public final class StrideSmoke {
    public static void main(String[] args) {
        for(String clip:new String[]{"walk","run"}){
            Footfall foot=new Footfall();
            double stride=clip.equals("walk")?Footfall.WALK:Footfall.RUN;
            double ticks=clip.equals("walk")?20.8:13.6;
            for(int i=0;i<140;i++){
                double distance=stride*i/10;
                foot.advance(distance,0,i*17.,clip);
                double phase=foot.tick(clip,1)/ticks;
                assert Math.abs(Math.IEEEremainder(phase-i/10.,1))<.00001;
                assert Math.abs(foot.hem(.43f))<=.201&&Math.abs(foot.sway(.36f))<=.221;
                assert foot.tick(clip,.5f)==foot.tick(clip,.5f);
            }
            double stop=foot.tick(clip,1);
            for(int n=0;n<100;n++)foot.advance(stride*13.9,0,139*17,clip);
            assert Math.abs(Math.IEEEremainder((foot.tick(clip,1)-stop)/ticks,1))<1e-6;
            assert Math.abs(foot.hem(.5f))<.000001;
            assert Math.abs(foot.sway(.5f))<.000001;
        }
        System.out.println("PASS: distance-based stance, no phase creep, bounded inertia, fixed-step damping");
    }
}
