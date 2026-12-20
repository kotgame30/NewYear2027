package fw.theatre;


import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

final class AttackStride {
 private AttackStride(){}
 static boolean move(RoomActor actor,AttackStrideRules.Move mode,int age,int lock,int hit,int end,Vec3 toward,Vec3 locked){

  int turn=(actor.getId()&1)==0?1:-1;
  var step=AttackStrideRules.plan(mode,age,lock,hit,end,toward.x,toward.z,locked.x,locked.z,turn);
  if(safeStep(actor,step))return true;
  if(age>lock&&age<=hit)return false;
  return safeStep(actor,AttackStrideRules.plan(mode,age,lock,hit,end,toward.x,toward.z,locked.x,locked.z,-turn));
 }
 private static boolean safeStep(RoomActor a,AttackStrideRules.Step step){
  if(Math.abs(step.x())+Math.abs(step.z())<.0005)return false;
  var v=new Vec3(step.x(),0,step.z());
  var from=a.position();var next=from.add(v);
  double margin=a.getBbWidth()*.5+.05;
  if(a.slot==null&&!a.bounds().inflate(-margin,0,-margin).contains(next.add(0,.14,0)))return false;
  if(a.level().noCollision(a,a.getBoundingBox().move(v.x,-.16,v.z)))return false;
  if(!a.level().noCollision(a,a.getBoundingBox().move(v)))return false;
  a.move(MoverType.SELF,v);
  return a.position().distanceToSqr(from)>1e-6;
 }
 // Exercises the same collision-aware motion code on spawned server entities.
 static boolean probe(RoomActor actor,AttackStrideRules.Move mode,int lock,int contact,int end){
  // Spawned entities have not ticked the engine's on-ground test yet.
  actor.move(MoverType.SELF,new Vec3(0,-.04,0));
  var initial=actor.position(); var f=new Vec3(1,0,0);
  boolean wind=move(actor,mode,1,lock,contact,end,new Vec3(2.6,0,0),f);
  boolean recover=move(actor,mode,contact+1,lock,contact,end,new Vec3(2.6,0,0),f);
  boolean valid=wind&&recover&&actor.position().distanceToSqr(initial)>.001;
  Theatre.LOG.info("ATTACK_STRIDE_SERVER_PROBE mode={} windup={} recovery={} travelled={} grounded={}",mode,wind,recover,actor.position().distanceTo(initial),actor.onGround());
  return valid;
 }
}
