package fw.theatre;
public final class CallTime {
    public static void main(String[] args){
        for(String block:new String[]{"zinc_ore","deepslate_zinc_ore","limestone","asurine","crimsite","ochrum","scoria","veridium"})
            assert SnowBuild.naturalCreate(block);
        for(String block:new String[]{"brass_casing","shaft","fluid_pipe","hand_crank","creative_crate","crushed_raw_zinc","polished_veridium"})
            assert !SnowBuild.naturalCreate(block);
        for(int n=1;n<=2;n++){
            int length=LightCue.cycle(n),start=n==1?36:30,end=n==1?58:48;
            assert !LightCue.accepts(n,-1);
            for(int t=0;t<3*length;t++){
                int k=t%length;
                assert LightCue.accepts(n,t)==(k>=start&&k<end);
                assert LightCue.step(n,t)==LightCue.step(n,t+length);
            }
        }
        int solved=0;
        for(int a=0;a<3;a++)for(int b=0;b<3;b++)for(int c=0;c<3;c++){
            int stage=LightCue.mask(LightCue.mask(LightCue.mask(0,a),b),c);
            if(stage==3){assert a==2&&b==0&&c==1;solved++;}
        }
        assert solved==1;
        for(int n=0;n<3;n++)assert LightCue.mask(LightCue.order(n),n)==LightCue.order(n)+1;
        assert LightCue.mask(1,2)==1&&LightCue.mask(2,2)==1;
        assert LightCue.mask(2,0)==0&&LightCue.mask(3,0)==3;
        assert StageBrake.HOLD==480;
        assert !CallSheet.clear(17,true,true)&&CallSheet.clear(24,true,true);
        assert !CallSheet.clear(-4,false,false)&&CallSheet.clear(8,false,false);
        assert !CallSheet.clear(10,false,true)&&CallSheet.clear(10,true,false);
    }
}
