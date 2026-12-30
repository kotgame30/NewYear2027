package fw.tracks;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.client.gui.screens.TitleScreen;
import java.io.File;import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
@EventBusSubscriber(modid="frosttracks")
public class TestWalk {
 static volatile int stage;static int n,x,z,c;static boolean opened;
 @SubscribeEvent public static void server(ServerTickEvent.Post e){
  var server=e.getServer();if(server.isDedicatedServer()||server.getPlayerCount()==0)return;
  var p=server.getPlayerList().getPlayers().getFirst();var l=p.serverLevel();
  n++;if(n%100==0)System.out.println("CHECK "+n+" "+p.position()+" "+p.onGround()+" "+p.isInvisible()+" "+p.isSpectator()+" "+p.getAbilities().flying+" "+Tracks.surface(l,p.position())+" "+p.getXRot());
  if(n==15){p.setInvulnerable(true);p.getPersistentData().remove("fwDecoyUntil");p.teleportTo(l,3100.5,230,3100.5,0,20);}if(n==40){
   p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.removeAllEffects();p.getAbilities().flying=false;p.onUpdateAbilities();x=3100;z=3100;l.setDayTime(6000);l.setWeatherParameters(12000,0,false,false);
   for(int a=-10;a<=10;a++)for(int b=-6;b<=18;b++){
    var at=new BlockPos(x+a,249,z+b);
    l.setBlock(at,(b==6?Blocks.STONE_BRICKS:Blocks.SNOW_BLOCK).defaultBlockState(),2);
    l.setBlock(at.above(),Blocks.AIR.defaultBlockState(),2);if(b>=9&&b<=14)l.setBlock(at.above(),Blocks.SNOW.defaultBlockState(),2);
   }
   p.teleportTo(l,x+.5,250,z+.5,0,20);p.addTag("fw_trace2");p.addTag("fw_decoy2");p.addTag("fw_tracks2");p.addTag("fw_spot1");
  }
  if(n==50||n==65)System.out.println("GROUND "+l.getBlockState(new BlockPos(x,249,z))+" "+p.isAlive()+" "+l.dimension());if(n==145)p.teleportTo(l,x+.5,250,z+13.8,180,42);if(n==160){
   var tr=Tracks.worlds.get(l);
   System.out.println("TRACKS_TEST count="+tr.prints.size()+" lifetimes="+tr.prints.values().stream().map(t->t.life()).distinct().toList()+" stone="+tr.prints.values().stream().filter(t->(int)Math.floor(t.pos().z())==z+6).count());
   p.teleportTo(l,x+.5,250,z+13.8,180,34);stage=1;
  }
  if(n==201){
    p.setShiftKeyDown(true);p.setYRot(90);
    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL,3));
    var at=p.blockPosition();var hit=new net.minecraft.world.phys.BlockHitResult(at.getCenter(),net.minecraft.core.Direction.UP,at,false);
    for(int k=0;k<2;k++)Tracks.snowball(new PlayerInteractEvent.RightClickBlock(p,net.minecraft.world.InteractionHand.MAIN_HAND,at,hit));
    System.out.println("FAKE "+Tracks.worlds.get(l).prints.values().stream().filter(t->t.decoy()!=null).count()+" ammo="+p.getMainHandItem().getCount());
   }
   if(n==230){
   p.teleportTo(l,x+.5,250,z+5.9,180,38);stage=2;
  }
  if(n==260){
    Tracks.inspect(p);
    for(int r=0;r<3;r++)Tracks.add(Tracks.worlds.get(l),new net.minecraft.world.phys.Vec3(x+3.5+r,250,z+4.5),0,true,l.getGameTime(),Tracks.lifetime(r),null,false);
  }
  if(n==520||n==990||n==1110||n==1290||n==1470)System.out.println("EXPIRE "+n+" "+Tracks.worlds.get(l).prints.values().stream().map(t->t.life()).toList());
  if(n==1475){p.setInvulnerable(false);stage=3;}
 }
 @SubscribeEvent public static void client(ClientTickEvent.Post e){
  var mc=Minecraft.getInstance();mc.options.pauseOnLostFocus=false;
  if(!opened&&mc.screen instanceof TitleScreen&&mc.getOverlay()==null){
   opened=true;mc.createWorldOpenFlows().openWorld("Demo_World",()->mc.stop());
  }
  if(mc.level!=null&&mc.player!=null){
   mc.options.hideGui=true;mc.options.keyUp.setDown(n>=60&&n<128);if(n>=140){mc.player.setYRot(180);mc.player.setXRot(42);mc.player.yRotO=180;mc.player.xRotO=42;}
   if(mc.screen!=null&&mc.screen.getClass().getName().contains("DemoIntro"))mc.setScreen(null);
   if(stage!=0&&stage!=c){
    c=stage;if(c==3){System.out.println("CLIENT_FINAL "+Draw.marks.size());mc.stop();return;}
    System.out.println("TRACKS_CLIENT "+Draw.marks.size());
    Screenshot.grab(new File("."),"verify"+c+".png",mc.getMainRenderTarget(),msg->System.out.println(msg.getString()));
   }
  }
 }
}
