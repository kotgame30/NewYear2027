package fw.ll;

public class GlassLimits {
    public static void main(String[] args){
        // The entire pane-contact range is sampled in one-sixteenth tick increments.
        for(int at=14;at<=21;at++){
            assert Hunt.afterShatter(at,at)==at*Hunt.RAM_RATE;
            float prior=-1;
            int window=0;
            for(int j=0;j<=72*16;j++){
                float tick=j/16f,f=Hunt.afterShatter(tick,at);
                assert f>prior && (j==0||f-prior<=Hunt.RAM_RATE/16+.0001f);
                if(tick<=at)assert f==tick*Hunt.RAM_RATE;
                if(tick>=28)assert f==tick*1.5f;
                assert (f>=42&&f<102)==(tick>=28&&tick<68);
                if(j%16==0&&f>=42&&f<102)window++;
                prior=f;
            }
            assert window==40;
        }
        System.out.println("PASS all 8 ram contacts, monotonic blade and root clock, original 40-tick window");
        for(int i=0;i<3;i++){
            int period=Conservatory.periods[i];
            int ticks=0;
            for(int j=0;j<period;j++){
                if(Conservatory.window(j,i))ticks++;
                for(long offset:new long[]{-3L*period,1L*period,period*1000000000L}){
                    assert Conservatory.window(j,i)==Conservatory.window(j+offset,i);
                }
            }
            assert ticks==24;
            assert !Conservatory.window(period-13,i)&&Conservatory.window(period-12,i);
            assert Conservatory.window(11,i)&&!Conservatory.window(12,i);
        }
        for(boolean right:new boolean[]{false,true}){
            int gaps=0;
            for(int x=0;x<10;++x){
                double cell=(x-4.5)*Glasshouse.CELL;
                boolean unlit=Glasshouse.slit(right,cell);
                if(unlit)gaps++;
                assert unlit==(x==(right?6:2)||x==(right?7:3));
                assert Glasshouse.lit(false,false,cell,Glasshouse.LENS_MID);
                assert Glasshouse.lit(true,right,cell,Glasshouse.LENS_MID)!=unlit;
                assert !Glasshouse.lit(true,right,cell,4.87);
            }
            assert gaps==2;
            for(int i=-190;i<=190;++i)for(int j=0;j<=490;++j)
                assert Glasshouse.lit(true,right,.01*i,.01*j)==Glasshouse.lit(true,!right,-.01*i,.01*j);
        }
        for(int h=1;h<=75;h++)for(int speed=-5;speed<=12;speed++){
            var start=new net.minecraft.world.phys.Vec3(0,65.35+.1*h,0);
            var velocity=new net.minecraft.world.phys.Vec3(.1,.035*speed,0);
            double t=Silver.landing(start.y,velocity.y);
            assert Math.abs(Silver.fall(start,velocity,t).y-Silver.FLOOR)<1e-8;
            assert Math.abs(Silver.fall(start,velocity,t-1.e-6).y-Silver.FLOOR)<1e-5;
            for(int step=0;step<110;step++)assert Silver.fall(start,velocity,.2*step).y>=Silver.FLOOR;
        }
        for(int first=0;first<4;first++)for(int second=0;second<4;second++){
            int turnB=Math.floorMod(3-second,4),turnA=Math.floorMod(2-first+turnB,4);
            assert Math.floorMod(first+turnA-turnB,4)==2&&Math.floorMod(second+turnB,4)==3;
            assert turnA+turnB<=6;
        }
        for(int i=0;i<25;i++){
            double z=-2833.97+i*.2;
            var t=new GlassThreshold();
            assert !t.cross(89,2201.6,65,z,false);
            assert !t.cross(90,2200.2,65,z,false);
            assert !t.cross(91,2199.8,65,z,true);
            assert !t.cross(92,2202.5,65,z,true);
            assert !t.cross(93,2201.4,65,z,true);
            assert !t.cross(94,2200.1,65,z,true);
            assert t.cross(95,2199.3,65,z,true);
            assert !t.cross(96,2199,65,z,true);
        }
        System.out.println("PASS periods, keeper refuge, all lens states, grounded and airborne threshold");
    }
}
