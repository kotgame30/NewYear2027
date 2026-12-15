
package groundwork;
import java.util.*;
public final class BeaverCheck {
 public static void main(String[] args){
  var owner=new UUID(1,1);var other=new UUID(2,2);var rolls=new HashSet<String>();
  for(int n=0;n<100;n++){
   var random=BeaverRound.start(new Random(n));rolls.add(Arrays.toString(random.order()));
  }
  if(rolls.size()!=6)throw new AssertionError("not all permutations "+rolls);
  for(int[] order:new int[][]{{0,1,2},{0,2,1},{1,0,2},{1,2,0},{2,0,1},{2,1,0}})for(int r=0;r<3;r++){
   var a=new BeaverRound(order);
   if(a.choose(owner,3)||a.claim(owner,r)||!a.choose(owner,r)||a.choose(other,(r+1)%3)||a.choose(owner,(r+1)%3)||a.claim(other,r)||a.claim(owner,(r+1)%3))throw new AssertionError("gating");
   var b=new BeaverRound(a.order(),a.winner(),a.chosen(),a.claimed());
   if(!b.owns(owner,r)||b.outcome(r).ordinal()!=order[r]||!b.claim(owner,r)||b.claim(owner,r))throw new AssertionError("persistence/claim");
   var c=new BeaverRound(b.order(),b.winner(),b.chosen(),b.claimed());
   if(c.claim(owner,r)||c.choose(other,r))throw new AssertionError("post-claim reload");
  }
  System.out.println("FROST BEAVER RULES PASS all routes, randomized outcomes, two players, reload and single claim");
 }
}
