package fw.ll;
public final class AfterLight {
    public static void main(String[] args){
        for(int a=0;a<5;a++)for(int b=0;b<5;b++){
            int light=(a==0||a==3?1:0)+(b==0||b==3?1:0);
            assert CastSpacing.gap(a,b)==new int[]{21,14,10}[light];
            assert CastSpacing.gap(a,b)==CastSpacing.gap(b,a);
        }
        for(int hand:new int[]{-1,1})for(int duration:new int[]{16,22}){
            var zero=net.minecraft.world.phys.Vec3.ZERO;
            var arc=new MirrorStep(zero,new net.minecraft.world.phys.Vec3(1,0,0),hand,"reflect",duration);
            assert arc.point(0).equals(zero);
            assert Math.abs(arc.point(duration).x-duration*6.25/16)<1e-6&&arc.point(duration).z==0;
            assert Math.abs(arc.point(duration/2).z+hand*1.10)<1e-6;
            for(int j=1;j<=duration;j++){
                var d=arc.point(j).subtract(arc.point(j-1));
                assert d.length()<=.55&&d.x>0&&d.y==0;
            }
        }
        for(boolean echo:new boolean[]{false,true}){
            int end=Resonance.limit(echo);
            assert !Resonance.crosses(echo,2,35,0);
            assert !Resonance.crosses(echo,end,end+1,0);
            for(int i=0;i<135;i++){
                double r=.05*i;
                boolean out=false,back=false;
                for(float last=33;last<end;last+=2.22f){
                    float frame=last+2.22f;
                    if(!Resonance.crosses(echo,last,frame,r))continue;
                    if(!echo||last<Resonance.RIM)out=true;
                    if(echo&&frame>Resonance.RETURN)back=true;
                }
                assert out&&back==echo : r;
            }
        }
        assert Resonance.radius(true,60)==Resonance.REACH;
        assert !Resonance.crosses(true,59,61,6.8);
        assert Resonance.radius(true,82)==0;
        assert !Resonance.crosses(true,56,59,7.3);
        assert Resonance.crosses(true,56,59,6.8);
        assert SteamLine.stage(0)==0;
        int previous=0;
        for(int left=SteamLine.TOTAL;left>0;left--){
            int stage=SteamLine.stage(left);
            assert stage>=previous&&stage<=previous+1&&stage<=SteamLine.TAPS.length;
            previous=stage;
            assert SteamLine.receive(left)==(left<=140);
        }
        assert !SteamLine.receive(0)&&previous==SteamLine.TAPS.length;
        GlassThreshold threshold=new GlassThreshold();
        assert !threshold.cross(0,2200.04,65,-2831.5,true);
        assert !threshold.cross(1,2199.95,65,-2831.5,true);
        assert !threshold.cross(2,2202.5,65,-2831.5,true);
        assert !threshold.cross(3,2199,65,-2831.5,true);
        assert !threshold.cross(6,2202,65,-2831.5,true);
        assert !threshold.cross(7,2201,66,-2831.5,false);
        assert threshold.cross(8,2199.8,66,-2831.5,false);
        assert !threshold.cross(9,2200.1,65,-2831.5,true);
        assert !threshold.cross(10,2199.9,65,-2831.5,true);
        assert !threshold.cross(11,2202,65,-2831.5,true);
        assert !threshold.cross(12,2200.8,65,-2831.5,true);
        assert !threshold.cross(15,2199.8,65,-2831.5,true);
    }
}
