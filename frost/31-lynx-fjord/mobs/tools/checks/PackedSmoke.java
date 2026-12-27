package fw.lynxlab;
import java.util.*;
import javax.imageio.ImageIO;
import java.io.*;
public final class PackedSmoke{
 static void require(boolean good,String msg){if(!good)throw new AssertionError(msg);}
 static int probes;
 static void texture(String name)throws IOException{
  try(var stream=PackedSmoke.class.getResourceAsStream("/assets/frostlynxlab/textures/"+name+".png")){
   var png=ImageIO.read(Objects.requireNonNull(stream,name));
   require(png.getWidth()>=16&&png.getHeight()>=16,name);
  }
 }
 static void origin(PackedRig rig,String track,int frame,double x,double y,double z){
  var k=rig.tracks.get(track);
  require(Math.abs(k.sample(frame,0)-x)+Math.abs(k.sample(frame,1)-y)+Math.abs(k.sample(frame,2)-z)<.00001,"socket mismatch "+track);
 }
 public static void main(String[] args)throws Exception{
  var sets=Map.of("ice","chip gleam powder rime sliver wake","moth","rime shear star tail tip veil roll shard","toad","curve flash ice pearl shard slush steam","watchman","arc coal streak strike");
  for(String file:new String[]{"ice","watchman","toad","moth","watchman_chief","toad_chief"}){
   String kind=file.replace("_chief","");
   PackedRig rig=new PackedRig(file);
   require(rig.clips.size()==Map.of("ice",10,"watchman",9,"toad",7,"moth",13).get(kind)+(file.equals("watchman_chief")?1:0),"clip count "+kind);
   require(rig.clips.containsKey("ward")==file.equals("watchman_chief"),"shield stance "+file);
   texture("entity/"+kind);
   for(String fx:sets.get(kind).split(" "))texture("fx/"+kind+"_"+fx);
   for(int a:rig.quads)require(a>=0&&a<rig.mesh.length/11,"index");
   for(int i=0;i<rig.mesh.length;i+=11)for(int k=6;k<=7;k++)require(rig.mesh[i+k]>=0&&rig.mesh[i+k]<=1,"UV");
   double bottom=100;
   for(var entry:rig.clips.entrySet()){
    String name=entry.getKey();
    for(float f=0;f<=rig.last(name);f+=.5f){
     rig.pose(name,f,1);rig.solve();
     for(int i=0;i<rig.positions.length;i+=6){
      float x=rig.positions[i],y=rig.positions[i+1],z=rig.positions[i+2];
      if(!(Math.abs(x)<6&&Math.abs(z)<6&&Math.abs(y)<6))throw new AssertionError(kind+" "+name+" "+f);
      if(!name.equals("wall_climb"))bottom=Math.min(bottom,y);
     }
     probes++;
    }
   }
   require(bottom>=-0.001,kind+" ground contact "+bottom);
   for(var track:rig.tracks.values())for(var q:track.points())require(Float.isFinite(q),"NaN anchor");
   switch(kind){
    case "moth"->origin(rig,"fan2",48,0,1.5480325,1.3713682);
    case "ice"->origin(rig,"claw",49,.3361203,1.0042527,2.6698419);
    case "watchman"->{origin(rig,"bash",54,-.2577457,1.1689675,1.5594281);origin(rig,"sweep",53,-.1377951,1.6139126,1.5032148);}
    case "toad"->{origin(rig,"spit",51,0,1.1829262,1.3667932);origin(rig,"swipe",37,-.486,.5683714,1.708731);}
   }
   System.out.println(file+" OK clips="+rig.clips.size()+" joints="+rig.sockets.size()+" anchors="+rig.tracks.size()+" vertices="+rig.mesh.length/11+" minY="+bottom);
  }
  System.out.println("PACKED_RIG_OK samples="+probes);
 }
}
