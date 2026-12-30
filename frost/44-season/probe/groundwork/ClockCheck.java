package groundwork;
import java.util.*;
import static groundwork.RotationClock.*;
public final class ClockCheck {
    public static void main(String[] args) {
        if(!ClockCheck.class.desiredAssertionStatus())throw new IllegalStateException();
        var r=Rules.parse(new Properties());
        int majors=0,minors=0,omitted=0;
        for(int seed=0;seed<256;seed++){
            var c=new RotationClock(r,new Random(seed+20270101L));
            int target=c.major;
            assert target>=7200&&target<=10800;
            for(int t=0;t<10000;t++)assert c.advance(false,true,true,true)==Due.NONE;
            assert c.major==target;
            boolean small=false,permit=seed%2==0;
            for(int t=1;t<=target;t++){
                var d=c.advance(true,true,true,permit);
                if(d==Due.NONE){assert t<target;continue;}
                if(d==Due.SMALL){
                    assert !small&&t>=3000&&t<=5400&&target-t>=1800;
                    small=true;minors++;c.accepted(d);
                }else{
                    assert t==target&&d==Due.SIGNAL;c.accepted(d);majors++;
                    if(!small)omitted++;
                }
            }
            int until=c.major;
            for(int t=1;t<=until;t++){
                boolean clear=t>600;
                var d=c.advance(true,clear,clear,permit);
                if(d==Due.SMALL)c.accepted(d);
                else assert d==(t==until?(permit?Due.REQUEST:Due.SIGNAL):Due.NONE);
            }
            c.apply(1,1,1,1);
            assert c.advance(true,true,true,permit)==(permit?Due.REQUEST:Due.SIGNAL);
            c.apply(1,1,1,1);
            assert c.advance(true,true,false,false)==Due.NONE;
            assert c.major>=600&&c.minor<0;
            c.apply(3601,1,1,1);
            assert c.advance(true,false,true,true)==Due.NONE&&c.minor<0;
            c.apply(200,1,1,1);
            assert c.advance(true,true,true,true)==Due.NONE&&c.minor<0;
        }
        assert omitted>0 && minors>0;
        for(int frozen=0;frozen<=300;frozen++){
            assert Latch.choose(true,frozen)==Latch.LINED;
            assert Latch.choose(false,frozen)==(frozen>12?Latch.ICED:Latch.PLAIN);
            assert Latch.thaw(frozen)>=0 && Latch.thaw(frozen)<=frozen;
            for(var method:Latch.values())assert Latch.valueOf(method.name())==method;
            assert Latch.warm(Latch.unlock(frozen),frozen+34);
            assert !Latch.warm(Latch.unlock(frozen),frozen+35);
        }
        assert Latch.STEAM.ticks<Latch.LINED.ticks&&Latch.LINED.ticks<Latch.PLAIN.ticks&&Latch.PLAIN.ticks<Latch.ICED.ticks;
        for(int mask=0;mask<8;mask++)for(int slot=0;slot<3;slot++){
            assert !signalAllowed(slot,mask,true,false,110);
            assert !signalAllowed(slot,mask,false,false,-1);
            boolean live=(mask&(1<<slot))==0;
            assert signalAllowed(slot,mask,false,false,45)==live;
            assert signalAllowed(slot,mask,false,true,45)==(live&&slot!=2);
            assert signalAllowed(slot,mask,false,true,105)==live;
            assert !signalAllowed(slot,mask|1<<slot,false,false,105);
        }
        System.out.printf("OK rotation %d major, %d minor, %d skipped%n",majors,minors,omitted);
    }
}
