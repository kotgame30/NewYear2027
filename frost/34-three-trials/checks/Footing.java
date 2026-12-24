package fw.lynx;
public final class Footing {
    public static void main(String[] args){
        for(int i=0;i<=72;i++){
            double gap=i*.1, length=Night.stop(gap,gap,false);
            assert length>=0&&length<=gap;
            if(gap>=1.4)assert Math.abs(gap-length-1.4)<.00001;
            assert Night.stop(gap,gap,true)==gap;
            assert Night.inside("rush",Night.BRAKE,length,0,0,gap);
            assert !Night.inside("rush",Night.BRAKE,length,0,0,length+Night.TIP+.01);
            assert !Night.inside("rush",Night.BRAKE,length,Night.HALF+.01,0,gap);
            assert !Night.inside("echo",Night.ECHO,length,0,1.56,gap);
        }
        var path=new Night.Charge(6,6);
        for(int t=Night.RUN+1;t<=Night.BRAKE;t++){
            double z=path.at(t)+1.2;
            var locked=new Night.Charge(6,path.contact(t,0,0,z));
            assert locked.at(t)>=path.at(t-1)&&locked.at(t)<=path.at(t);
            assert locked.touches(t,0,0,z)&&locked.stopped();
            assert locked.at(t)==locked.at(Night.BRAKE);
            assert !locked.touches(t,0,0,locked.limit()+Night.TIP+.01);
            assert !Night.inside("echo",Night.ECHO,locked.limit(),0,0,locked.limit()+Night.TIP+.01);
            assert path.contact(t,Night.HALF+.01,0,z)==6;
            assert path.contact(t,0,1.56,z)==6;
        }
        assert Night.stop(6,2.4,false)==6;
        assert Night.strike("retrace",Night.ECHO).equals("echo");
        assert Night.strike("retrace",Night.ECHO+1).isEmpty();
    }
}
