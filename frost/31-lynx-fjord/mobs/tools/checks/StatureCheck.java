package fw.lynxlab;
public class StatureCheck{
 public static void main(String[] args) {
  PackedRig r=new PackedRig("watchman");
  float[] factor={1.19f*.97f,.97f,.97f};
  int measured=0;float worst=0, floor=10,top=0;
  for(String c:r.clips.keySet()){
   for(float f=0;f<=r.last(c);f+=.5f){
    r.pose(c,f,1);r.solve();
    for(int j=1;j<r.positions.length;j+=6){
     float height=r.positions[j]*factor[1];
     floor=Math.min(height,floor);if(c.equals("idle"))top=Math.max(top,height);
    }
    var a=c.equals("bash")?WatchmanCombat.Attack.BASH:WatchmanCombat.Attack.SWEEP;
    if(!a.clip.equals(c)||f<a.igniteFrame||f>=a.trailEnd)continue;
    for(int dim=0;dim<3;dim++){
     float min=100,max=-100;
     for(int j=r.lit*6+dim;j<r.positions.length;j+=6){
      float p=r.positions[j]*factor[dim];min=Math.min(p,min);max=Math.max(p,max);
     }
     float spark=r.tracks.get(c).sample(f,dim)*factor[dim];
     worst=Math.max(worst,Math.max(min-spark,spark-max));
    }
    measured++;
   }
  }
  System.out.println("WATCHMAN clips="+r.clips.size()+" floor="+floor+" idleTop="+top+" litFrom="+r.lit+" vertices="+r.positions.length/6+" FX samples="+measured+" max outside lit bounds="+worst);
  if(floor<-.00001||Math.abs(top-1.98f)>.012f||measured==0||worst>.005)throw new AssertionError();
 }
}
