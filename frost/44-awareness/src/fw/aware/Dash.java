package fw.aware;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@EventBusSubscriber(modid="frosteye")
public final class Dash {
 record Request(int forward,int left) implements CustomPacketPayload{
  static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","step_request"));
  public Type<Request> type(){return TYPE;}
  static final StreamCodec<ByteBuf,Request> CODEC=new StreamCodec<>(){
   public void encode(ByteBuf b,Request v){b.writeByte(v.forward).writeByte(v.left);}
   public Request decode(ByteBuf b){return new Request(b.readByte(),b.readByte());}
  };
 }
 static int ticks(int style,double distance){
  if(style==25)return distance>2?6:5;
  return Math.max(distance>2?8:7,(int)Math.ceil(distance*2));
 }
 record Run(int id,double x,double z,double distance,int style) implements CustomPacketPayload{
  Run(int id,double x,double z,double distance){this(id,x,z,distance,0);}
  static final Type<Run> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","step"));
  public Type<Run> type(){return TYPE;}
  static final StreamCodec<ByteBuf,Run> CODEC=new StreamCodec<>(){
   public void encode(ByteBuf b,Run v){b.writeInt(v.id).writeDouble(v.x).writeDouble(v.z).writeDouble(v.distance).writeByte(v.style);}
   public Run decode(ByteBuf b){return new Run(b.readInt(),b.readDouble(),b.readDouble(),b.readDouble(),b.readUnsignedByte());}
  };
 }
 @SubscribeEvent public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent e){
  e.getDispatcher().register(literal("frostdash").requires(s->s.hasPermission(2)).then(argument("rank",integer(0,2)).executes(c->{
   var p=c.getSource().getPlayerOrException();int r=getInteger(c,"rank");
   p.removeTag("fw_dash1");p.removeTag("fw_dash2");if(r>0)p.addTag("fw_dash"+r);
   Cloak.msg(p,"Короткий скачок · "+(r==0?"снят":r));return 1;
  })));
 }
 // LocalPlayer performs ordinary collision-resolved movement. The server
 // grants the path length once and checks actual travel before any rush hit.
 static double curve(int style,int frame,int duration){
  double t=Math.clamp(frame/(double)duration,0.,1.);
  return style==25?t+.065*Math.sin(Math.PI*t):.5-.5*Math.cos(Math.PI*t);
 }
 static double stride(Player p,int style,Vec3 dir,double amount){
  return style==0?advance(p,dir,amount,.12):advance(p,dir,amount);
 }
 static boolean free(Player p,AABB box){return p.level().getWorldBorder().isWithinBounds(box)&&p.level().noCollision(p,box);}

 static double advance(Player p,Vec3 dir,double range){
  return advance(p,dir,range,.5);
 }
 static double advance(Player p,Vec3 dir,double range,double gap){
  double safe=trace(p,dir,range);
  if(safe<=0)return 0;
  var box=p.getBoundingBox();
  for(var x:p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,box.expandTowards(dir.scale(safe)).inflate(.68,.1,.68),v->v!=p&&v.isAlive()&&!v.isSpectator()&&v.isPickable())){
   var body=x.getBoundingBox().inflate(p.getBbWidth()/2+.12,0,p.getBbWidth()/2+.12);
   var a=box.getCenter();
   var corridor=new AABB(body.minX,body.minY-p.getBbHeight()/2+.02,body.minZ,body.maxX,body.maxY+p.getBbHeight()/2-.02,body.maxZ);
   if(corridor.contains(a)){
    if(x.position().subtract(p.position()).dot(dir)>0)return 0;
    continue;
   }
   var hit=corridor.clip(a,a.add(dir.scale(safe+gap+.01)));
   if(hit.isPresent())safe=Math.min(safe,Math.max(0,a.distanceTo(hit.get())-gap));
  }
  return safe;
 }
 static double trace(Player p,Vec3 dir,double range){
  var l=p.level();AABB box=p.getBoundingBox();
  int n=(int)Math.ceil(range*16);if(n==0)return 0;
  Vec3 step=dir.scale(range/n);double margin=.075;
  for(int i=0;i<n;i++){
   AABB next=box.move(step);
   if(!free(p,next)){
    double h=Math.min(.6,p.maxUpStep());
    if(h<=0||!free(p,box.expandTowards(0,h,0))||!free(p,next.move(0,h,0)))return range*i/n;
    next=next.move(0,h,0);
   }
   double down=Entity.collideBoundingBox(p,new Vec3(0,-.66,0),next,l,List.of()).y;
   if(down<-.605)return range*i/n;
   next=next.move(0,down,0);
   var foot=next.getBottomCenter().add(dir.scale(margin));
   AABB probe=new AABB(foot.x-.025,foot.y-.61,foot.z-.025,foot.x+.025,foot.y+.001,foot.z+.025);
   if(l.noCollision(p,probe))return range*i/n;
   box=next;
  }
  return range;
 }
 static void cast(ServerPlayer p,Request req){
  if(!p.isAlive()||p.isRemoved()||p.isSpectator())return;
  int r=Stealth.rank(p,85);
  long now=p.level().getGameTime();var d=p.getPersistentData();
  long left=Math.max(d.getLong("fwDashUntil"),Math.max(d.getLong("fwSharedDashUntil"),d.getLong("fwStealthAfterMelee")))-now;
  int energy=Smoke.energy(p,now);
  String fail=r==0?"Навык не изучен":left>0?"Короткий скачок · "+((left+19)/20)+" с":Cloak.heavy(p)?"Снимите тяжёлую броню":energy<16?"Не хватает выносливости":!p.onGround()||p.isPassenger()||p.isSleeping()||p.isInWaterOrBubble()||p.isInLava()||p.isFallFlying()||p.getAbilities().flying?"Нужна опора под ногами":null;
  if(fail!=null){Cloak.msg(p,fail);return;}
  double a=Math.toRadians(p.getYRot());int f=Integer.signum(req.forward),side=Integer.signum(req.left);
  if(f==0&&side==0)f=-1;
  Vec3 dir=new Vec3(side*Math.cos(a)-f*Math.sin(a),0,side*Math.sin(a)+f*Math.cos(a)).normalize();
  double dist=stride(p,0,dir,r+1);
  if(dist<.25){Cloak.msg(p,"Нет места для скачка");return;}
  Cloak.stop(p);Shadow.clear(p);Pierce.cancel(p);
  var state=Melee.state(p);state.stepEnd=now+ticks(0,dist);state.stepOrigin=null;state.stepBonus=0;
  Melee.state(p).clockChanged=true;d.putLong("fwDashUntil",now+Trail.cooldown(p,85,240));Weave.dodge(p);d.putLong("fwSharedDashUntil",now+200);
  d.putInt("fwSmokeEnergy",energy-16);d.putLong("fwSmokeAt",now);
  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Run(p.getId(),dir.x,dir.z,dist));
  p.level().playSound(null,p.blockPosition(),SoundEvents.BREEZE_SLIDE,SoundSource.PLAYERS,.55f,1.42f);
 }
}
