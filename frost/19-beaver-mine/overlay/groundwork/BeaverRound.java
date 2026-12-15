
package groundwork;
import java.util.Objects;
import java.util.UUID;
import java.util.random.RandomGenerator;
final class BeaverRound {
 enum Outcome { VEIN, SPIDERS, EMPTY }
 private final int[] order;
 private UUID winner;
 private int chosen=-1;
 private boolean claimed;
 BeaverRound(int[] order){this(order,null,-1,false);}
 BeaverRound(int[] order,UUID winner,int chosen,boolean claimed){
  if(order.length!=3||order[0]<0||order[0]>2||order[1]<0||order[1]>2||order[2]<0||order[2]>2||order[0]==order[1]||order[0]==order[2]||order[1]==order[2])throw new IllegalArgumentException("Invalid route assignment");
  if((winner==null&&(chosen!=-1||claimed))||(winner!=null&&(chosen<0||chosen>2)))throw new IllegalArgumentException("Invalid round state");
  this.order=order.clone();this.winner=winner;this.chosen=chosen;this.claimed=claimed;
 }
 static BeaverRound start(RandomGenerator r){int[] a={0,1,2};for(int i=2;i>=1;i--){int j=r.nextInt(i+1),t=a[i];a[i]=a[j];a[j]=t;}return new BeaverRound(a);}
 boolean choose(UUID p,int route){
  if(winner!=null||route<0||route>2)return false;
  winner=Objects.requireNonNull(p);chosen=route;return true;
 }
 boolean owns(UUID p,int route){return winner!=null&&winner.equals(p)&&chosen==route;}
 boolean claim(UUID p,int route){if(!owns(p,route)||claimed)return false;claimed=true;return true;}
 int[] order(){return order.clone();}
 UUID winner(){return winner;}
 int chosen(){return chosen;}
 boolean claimed(){return claimed;}
 Outcome outcome(int route){return Outcome.values()[order[route]];}
}
