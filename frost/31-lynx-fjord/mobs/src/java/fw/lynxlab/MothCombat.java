package fw.lynxlab;
import java.util.HashSet;
import java.util.Set;

public final class MothCombat {
 public static final int FPS=60,TPS=20,POLLEN_LOCK=12,POLLEN_RELEASE=16,POLLEN_READY=40,VEIL_LOCK=13,VEIL_RELEASE=18,VEIL_BIRTH=20,VEIL_CLEAR=80,VEIL_LIFE=VEIL_CLEAR-VEIL_BIRTH;
 public static final int VOLLEY_LIFE=12, SLOW_TICKS=30;
 public static final float DAMAGE_HP=5f;
 public static final double SLOW=.20, SPEED=.525, RANGE=6.3, DESCENT=.175, VEIL_WIDTH=5.6, VEIL_HEIGHT=2.24;
 public static boolean inCurtain(double depth,double side,double height,double width){
  return Math.abs(depth)<=.47 && Math.abs(side)<=width*.5 && Math.abs(height)<=VEIL_HEIGHT*.5;
 }
 public static double needleAngle(int i){if(i<0||i>=5)throw new IllegalArgumentException();return -30+i*15;}
 public enum Move { POLLEN, VEIL }
 public record Aim(double x,double z){
  public Aim { double n=Math.hypot(x,z);if(!Double.isFinite(n)||n<1e-8)throw new IllegalArgumentException();x/=n;z/=n; }
 }
 public record Input(Move request,Aim aim,boolean canStart,boolean interrupted){
  public Input {if(aim==null)throw new IllegalArgumentException();}
 }
 public record Output(String clip,double frame,double fxFrame,Aim aim,boolean locked,long launchVolley,long plantVeil,long clearVeil,double movement){
  public double seconds(){return frame/FPS;}
 }
 public record Hit(int target,float rawHp,double slow,int slowTicks){}
 private Move active;
 private int age,pollenGap,veilGap,flight,liveNeedles,veilLife;
 private boolean veilPlanted;
 private long sequence,cast,volley,veilId;
 private Aim locked;
 private final Set<Integer> hit=new HashSet<>();
 public boolean veilReady(){return veilGap<=1&&veilId==0;}
 public Output tick(Input in){
  if(pollenGap>0)--pollenGap;
  if(veilGap>0)--veilGap;
  if(flight>0&&--flight==0)retireVolley();
  long clear=0;
  if(veilLife>0&&--veilLife==0){clear=veilId;veilId=0;}
  if(in.interrupted){active=null;return free(in,clear);}
  if(active==null){
   if(in.canStart && ((in.request==Move.POLLEN&&pollenGap==0)||(in.request==Move.VEIL&&veilGap==0&&veilId==0))){
    active=in.request;age=0;cast=++sequence;locked=in.aim;veilPlanted=false;
    if(active==Move.POLLEN)pollenGap=50;else veilGap=132;
   } else return free(in,clear);
  } else ++age;
  boolean fixed=age>=(active==Move.POLLEN?POLLEN_LOCK:VEIL_LOCK);
  if(!fixed)locked=in.aim;
  if(active==Move.POLLEN){
   long fire=0;
   if(age==POLLEN_RELEASE){volley=cast;fire=volley;flight=VOLLEY_LIFE+1;liveNeedles=31;hit.clear();}
   var out=new Output("pollen",3*age,-1,locked,fixed,fire,0,clear,.64);
   if(age>=POLLEN_READY)active=null;
   return out;
  }
  double f=veilFrame(age);
  long plant=0;
  if(age==VEIL_BIRTH&&!veilPlanted){veilPlanted=true;veilId=cast;veilLife=VEIL_CLEAR-VEIL_BIRTH;plant=cast;}
  var out=new Output(f<=90?"veil":"recover",f<=90?f:f-90,f,locked,fixed,0,plant,clear,.58);
  if(f>=168)active=null;
  return out;
 }
 private static double veilFrame(int tick){
  if(tick<=18)return 58*tick/18.0;
  if(tick<=20)return 58+3.5*(tick-18);
  if(tick<=51)return 65+3*(tick-20);
  return Math.min(168,158+3*(tick-51));
 }
 // Report each needle's first swept collision. A wall consumes the needle with target=null.
 public Hit collide(long id,int needle,Integer target,boolean validEnemy){
  if(id==0||id!=volley||needle<0||needle>=5||(liveNeedles&(1<<needle))==0)return null;
  liveNeedles&=~(1<<needle);
  Hit result=target!=null&&validEnemy&&hit.add(target)?new Hit(target,DAMAGE_HP,SLOW,SLOW_TICKS):null;
  if(liveNeedles==0)retireVolley();
  return result;
 }
 public long reset(){long removed=veilId;active=null;age=pollenGap=veilGap=veilLife=0;veilId=0;retireVolley();return removed;}
 private void retireVolley(){volley=0;flight=0;liveNeedles=0;hit.clear();}
 private static Output free(Input in,long clear){return new Output(null,0,-1,in.aim,false,0,0,clear,1);}
}
