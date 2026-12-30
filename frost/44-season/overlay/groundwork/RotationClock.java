package groundwork;
import java.util.Properties;
import java.util.Random;

/** One schedule measured in active seconds. A missed window cannot turn into a queue. */
final class RotationClock {
    enum Due { NONE,SIGNAL,REQUEST,SMALL }
    record Rules(int low,int high,int briefLow,int briefHigh,int lead,int duration,boolean auto) {
        Rules{
            if(low<60||high>480||low>high||briefLow<30||briefHigh>high||briefLow>briefHigh||
                lead<60||lead>420||duration<150||duration>900)throw new IllegalArgumentException("Invalid interval");
        }
        static Rules parse(Properties p){
            String a=p.getProperty("automatic","true").strip();
            if(!a.equals("true")&&!a.equals("false"))throw new IllegalArgumentException();
            return new Rules(num(p,"major.min",120),num(p,"major.max",180),num(p,"minor.min",50),
                num(p,"minor.max",90),num(p,"signal.lead",150),num(p,"signal.duration",450),a.equals("true"));
        }
        private static int num(Properties p,String k,int v){return Integer.parseInt(p.getProperty(k,Integer.toString(v)).strip());}
    }
    private final Rules config;
    private final Random rng;
    int major,minor,sequence,small;
    RotationClock(Rules r,Random dice){config=r;rng=dice;reset();}
    private int span(int l,int h){return 60*l+rng.nextInt((h-l)*60+1);}
    private void reset(){major=span(config.low,config.high);minor=span(config.briefLow,config.briefHigh);}
    void apply(int main,int other,int k,int s){
        if(main>0&&main<=config.high*60)major=main;
        if(other>=-1&&other<=config.briefHigh*60)minor=other;
        sequence=Math.max(0,k);
        small=Math.max(0,s);
    }
    void accepted(Due d){
        if(d==Due.SIGNAL||d==Due.REQUEST){sequence++;reset();}
        else if(d==Due.SMALL){small++;minor=-1;major=Math.max(major,30*60);}
    }
    void skip(Due d){
        if(d==Due.SIGNAL||d==Due.REQUEST){major=600+rng.nextInt(601);minor=-1;}
        else if(d==Due.SMALL)minor=-1;
    }
    static boolean signalAllowed(int slot,int taken,boolean visited,boolean priorWinner,int age){
        if(slot<0||slot>=3||(taken&(1<<slot))!=0||visited||age<0)return false;
        return slot!=2||age>=(priorWinner?105:45);
    }
    Due advance(boolean active,boolean group,boolean clear,boolean canOrder){
        if(!active||!config.auto)return Due.NONE;
        if(major>0)major--;
        if(minor>0)minor--;
        if(major<=0){
            if(!group||!clear){skip(Due.SIGNAL);return Due.NONE;}
            return canOrder&&sequence%2==1?Due.REQUEST:Due.SIGNAL;
        }
        if(minor==0){
            minor=-1;
            if(major>=30*60&&group&&clear&&rng.nextInt(4)!=0)return Due.SMALL;
        }
        return Due.NONE;
    }
}
