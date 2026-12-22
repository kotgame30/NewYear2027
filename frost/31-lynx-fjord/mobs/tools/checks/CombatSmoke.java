package fw.lynxlab;
public final class CombatSmoke {
 public static void main(String[] args) {
  HoundCombat bite=HoundCombat.BITE,dash=HoundCombat.DASH;
  if(HoundRig.CLIPS.size()!=8||HoundRig.HEAD<=0||HoundCombat.choose(1.0)!=bite||HoundCombat.choose(3.0)!=dash||HoundCombat.choose(5.0)!=null)throw new AssertionError();
  if(bite.damage!=5f||bite.contact!=9||bite.lock>=bite.contact||!bite.contact(0,0,.8,0,1)||bite.contact(1,0,.8,0,1)||bite.contact(0,0,-.8,0,1))throw new AssertionError();
  if(dash.damage!=7.5f||dash.contact!=18||dash.lock!=11||dash.missCooldown<=dash.hitCooldown||dash.rise(15)<.2||dash.rise(21)!=0||!dash.swept(0,0,1.44,0,.4,0,1)||dash.swept(.94,0,1.44,0,.4,0,1))throw new AssertionError();
  for(String n:new String[]{"Jaw","FL_Paw","FR_Paw"})if(HoundRig.joint(n)<1)throw new AssertionError();
  for(HoundCombat c:HoundCombat.values()){
    var frames=HoundRig.CLIPS.get(c.clip).frames();
    if(frames.length!=1+3*c.done)throw new AssertionError();
    double travel=0;int calls=0;
    for(int age=0;age<=c.done;age++){
      if(age>0)travel+=c.step(age);
      var root=frames[age*3];
      if(Math.abs(root[2]-travel)>.00001||Math.abs(root[1]-c.rise(age))>.00001)throw new AssertionError("root "+age);
      if(c.clearAt(age,false,false,true,true))calls++;
      if(c.clearAt(age,true,false,true,true)||c.clearAt(age,false,true,true,true)||c.clearAt(age,false,false,false,true)||c.clearAt(age,false,false,true,false))throw new AssertionError();
    }
    if(calls!=1||HoundCombat.damaged(false,20,19)||HoundCombat.damaged(true,20,20)||!HoundCombat.damaged(true,20,15))throw new AssertionError();
    System.out.println(c+" clip + root at all ticks OK, cooldown "+c.hitCooldown+"/"+c.missCooldown+", blocked / duplicate / occlusion checks OK");
  }
  for(String a:new String[]{"walk","run","idle","bite","dash","hurt","hop"}){
   float low=100;int n=0;
   for(String b:HoundRig.CLIPS.keySet())if(!a.equals(b)){
    for(int i=0;i<64;i++){
      var rig=new HoundPose();float phase=i/64f;
      rig.solve(a,(HoundRig.CLIPS.get(a).frames().length-1)/3f,phase,0);
      for(int j=0;j<=18;j++){
        float age=j/6f;
        rig.solve(b,age,(phase+age*.07f)%1,age+.125f);
        for(int k=0;k<rig.bones.length;k++)low=Math.min(low,rig.low(k));
        n++;
      }
    }
   }
   System.out.println("from "+a+" sampled "+n+" poses, low = "+low);
   if(!(low>=0))throw new AssertionError("floor "+a);
  }
  for(HoundCombat c:HoundCombat.values()){
    var rig=new HoundPose();rig.solve("run",0,.45f,0);
    for(int i=0;i<=c.done*3;i++){
      float frame=rig.solve(c.clip,i/3f,0,(i+1)/3f);
      var root=rig.bones[0];
      if(root.m30()!=0||root.m31()!=0||root.m32()!=0||Math.abs(frame-i)>.0001f)throw new AssertionError("double motion or shifted frame");
      if(i==c.contact*3){
        var jaw=rig.bones[HoundRig.joint("Jaw")].transformPosition(new org.joml.Vector3f(0,-.41f,.02f));
        System.out.println(c+" tip "+jaw);
        if(Math.abs(jaw.z-1.25)>.02||Math.abs(jaw.y-(c==bite?.8:.941))>.01)throw new AssertionError("tip");
      }
    }
  }
  System.out.println("HOUND_LOGIC_OK 8 clips, 34 bones, 5/7.5 raw HP, hits 9/18 ticks, directional miss and dash sweep");
 }
}
