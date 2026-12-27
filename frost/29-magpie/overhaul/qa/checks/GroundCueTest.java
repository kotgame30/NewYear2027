package fw.theatre;

/** Angles, support, height and pushes on both sides of the physical edge. */
public final class GroundCueTest {
    private static void check(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args){
        check(StageMobRules.SWEEP_HIT-StageMobRules.SWEEP_LOCK==9);
        check(StageMobRules.HORN_START-StageMobRules.HORN_CUE==8);
        check(ThreaderRules.CONTACT-ThreaderRules.LOCK==8);
        // All three still have their full W11 contact damage and ordinary recoveries.
        check(StageMobRules.SWEEP_DAMAGE==20&&StageMobRules.HORN_DAMAGE==17.5&&ThreaderRules.DAMAGE==12.5);
        check(!GroundCue.EMPTY.fan(0,0,0)&&!GroundCue.EMPTY.echo(0,0,1)&&!GroundCue.EMPTY.wire(0,0,1));
        for(var mode:new AttackStrideRules.Move[]{AttackStrideRules.Move.CURTAIN,AttackStrideRules.Move.THREAD,AttackStrideRules.Move.HORN}){
            int impact=mode==AttackStrideRules.Move.CURTAIN?14:13;
            for(int t=6;t<=impact;t++)for(int x=-5;x<6;x++)for(int z=-5;z<6;z++){
                var p=AttackStrideRules.plan(mode,t,5,impact,29,x,z,.8,.6,-1);
                check(p.x()==0&&p.z()==0);
            }
            var p=AttackStrideRules.plan(mode,impact+1,5,impact,29,1,1,.8,.6,1);
            check(Math.hypot(p.x(),p.z())>.02);
        }
        int samples=0;
        for(int i=0;i<64;i++){
            double a=2*Math.PI*i/64,f=Math.cos(a),g=Math.sin(a);
            double x0=-353.72,z0=-3415.13;
            var fan=new GroundCue(x0,3,z0,f,g,StageMobRules.SWEEP_REACH);
            var echo=new GroundCue(x0,3,z0,f,g,StageMobRules.HORN_REACH);
            var wire=new GroundCue(x0,3,z0,f,g,ThreaderRules.REACH);
            var shortCue=new GroundCue(x0,3,z0,f,g,.73);
            for(double gap:new double[]{-.02,.02})for(int sign:new int[]{1,-1}){
                boolean inside=gap<0;
                // Suppose the mob was pushed 0.4 units beyond its mark.
                // Its current attack alone would hit all four edge samples.
                double r=StageMobRules.SWEEP_REACH+gap;
                check(StageMobRules.sweep(f*(r-.4),0,g*(r-.4),f,g,true));
                check(fan.fan(x0+f*r,3,z0+g*r)==inside);
                double l=ThreaderRules.HALF_WIDTH+gap;
                check(wire.wire(x0+f*3.2-sign*l*g,3,z0+g*3.2+sign*l*f)==inside);
                double w=StageMobRules.width(3.2)+gap;
                check(echo.echo(x0+f*3.2-sign*w*g,3,z0+g*3.2+sign*w*f)==inside);
                double theta=Math.acos(.46)+gap;
                check(fan.fan(x0+1.53*Math.cos(a+sign*theta),3,z0+1.53*Math.sin(a+sign*theta))==inside);
                for(int h:new int[]{0,2}){
                    boolean seen=inside&&h==0;
                    double x=x0+(.73+gap)*f,z=z0+(.73+gap)*g;
                    check(shortCue.wire(x,3+h,z)==seen);
                    check(shortCue.echo(x,3+h,z)==seen);
                    check(shortCue.fan(x,3+h,z)==seen);
                }
                samples+=10;
            }
        }
        check(samples==2560);
        System.out.println("PASS fixed ground marks, 2560 sector, wave and wire edge samples");
    }
}
