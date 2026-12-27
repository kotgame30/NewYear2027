package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.server.level.*;
import net.minecraft.resources.ResourceLocation;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;

/** Single-player in a disposable copy of the pre-built campaign. Only dedicated clients
 * get all campaign services. These are isolated interactions, not a walkthrough. */
final class CampaignWalk {
    static final ResourceLocation ENTRY=ResourceLocation.parse("snowroot:forest/threshold");
    static final boolean switches=name.startsWith("switches-");
    static final boolean hot=name.startsWith("switches-hot");
    static final String[] KEYS=hot?new String[]{"vent","drain","drain"}:switches?new String[]{"handle","signal","handle","fan","vent","drain","heat"}:new String[]{"lock2","lock1","lock1","lock2","lock2"};
    static final List<net.minecraft.world.level.ChunkPos> tickets=new ArrayList<>();
    static final List<net.minecraft.world.entity.Mob> paused=new ArrayList<>();
    static final Map<net.minecraft.world.entity.Mob,Vec3> stood=new HashMap<>();
    static void park(ServerPlayer p,Vec3 v){
        for(var mob:p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
            new AABB(v,v).inflate(16))){
            if(!mob.isNoAi()){mob.setNoAi(true);paused.add(mob);}
            if(mob.position().distanceTo(v)<5.5){
                stood.putIfAbsent(mob,mob.position());
                mob.moveTo(v.add(0,0,10));mob.setDeltaMovement(Vec3.ZERO);
            }
        }
    }
    static int sequence;
    static void event(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
        row("usedBlock","step",sequence,"client",e.getLevel().isClientSide,"block",e.getLevel().getBlockState(e.getPos()).getBlock().toString(),
                "at",e.getPos().toShortString(),"gun",e.getItemStack().getItem() instanceof IGun,"hand",e.getHand().name(),"cancelled",e.isCanceled());
    }
    static final String[] HELD=hot?new String[]{"glock_17","m870","sks_tactical"}:switches?new String[]{"sks_tactical","glock_17","m870","sks_tactical","glock_17","m870","glock_17"}:new String[]{"m870","glock_17","empty","sks_tactical","empty"};
    static volatile Reach.Pose spot;
    static volatile boolean ready;
    static volatile boolean released;
    static final boolean second=name.startsWith("visit-back");
    static final boolean nativeUse=!name.equals("visit-gate");
    static void report(ServerPlayer p,String where)throws Exception{
        var state=call(Reach.RITUAL,"state",new Class[]{ServerLevel.class},p.serverLevel());
        String room=(String)call(Reach.RITUAL,"recall",new Class[]{ServerPlayer.class,state.getClass()},p,state);
        var a=p.getServer().getAdvancements().get(ENTRY);
        row("visit","stage",where,"x",p.getX(),"y",p.getY(),"z",p.getZ(),"alive",p.isAlive(),
           "valid",p.getGameProfile()!=null&&p.gameMode.isSurvival(),"room",room,
           "achievement",a!=null&&p.getAdvancements().getOrStartProgress(a).isDone(),
           "first",Reach.active(p,"lock1"),"second",Reach.active(p,"lock2"));
    }
    static void move(ServerPlayer p,double x,double y,double z,float yaw,float pitch){
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.teleportTo(p.serverLevel(),x,y,z,yaw,pitch);
    }
    static void step(Display d,Minecraft m,int t)throws Exception{
        if(d.broken!=null)throw new IllegalStateException(d.broken);
        var server=m.getSingleplayerServer();
        if(t==40){
            m.setWindowActive(true);m.setScreen(null);m.options.guiScale().set(2);m.resizeDisplay();
            m.options.hideGui=false;m.setWindowActive(true);
            var list=new ServerList(m);list.load();
            row("addressBook","size",list.size(),"address",list.size()==1&&"127.0.0.1:39640".equals(list.get(0).ip));
        }
        if(t==87&&switches){m.setWindowActive(true);m.setScreen(null);}
        if(t==48)net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,true,CampaignWalk::event);
        if(switches&&t==58){
            server.execute(()->{
                try{
                    var p=server.getPlayerList().getPlayers().getFirst();var w=p.serverLevel();
                    p.getInventory().clearContent();
                    p.setGameMode(GameType.SURVIVAL);p.setInvulnerable(true);
                    p.getAbilities().invulnerable=true;p.onUpdateAbilities();
                    for(int cx=130;cx<=132;cx++){
                        var chunk=new ChunkPos(cx,-177);
                        if(w.setChunkForced(cx,-177,true))tickets.add(chunk);
                        w.getChunk(cx,-177);
                    }
                }catch(Throwable failure){d.broken=failure;}
            });
        }
        if(!switches&&(t==58||t==111||t==123||t==165||t==178||t==253||t==279)){
            server.execute(()->{
                try{
                    var p=server.getPlayerList().getPlayers().getFirst();var w=p.serverLevel();
                    if(t==58){
                        p.setGameMode(GameType.SURVIVAL);
                        report(p,"loaded");
                        if(second)return;
                        p.getInventory().clearContent();
                        p.getFoodData().setFoodLevel(20);p.setHealth(p.getMaxHealth());
                        move(p,32.5,160,857.5,180,4);
                    }
                    if(t==111)report(p,"gate");
                    if(t==123)move(p,14.5,127,768.5,180,0);
                    if(t==165)report(p,"camp");
                    if(t==178){p.hurt(p.damageSources().genericKill(),10000);}
                    if(t==253)report(p,"respawn");
                    if(t==279)p.setInvulnerable(true);
                }catch(Throwable failure){d.broken=failure;}
            });
        }
        if(second&&t==98){end();m.stop();return;}
        if(!switches&&(t==107||t==161||t==252))Display.shot(m,"spot"+t);
        if(t==212&&!switches){if(m.player.isDeadOrDying())m.player.respawn();m.setScreen(null);}
        int offset=switches?148:300;
        if(t<offset)return;
        int now=(t-offset)%116,i=(t-offset)/116;
        if(i==KEYS.length){
            if(now==0)server.execute(()->{
                try{
                    var p=server.getPlayerList().getPlayers().getFirst();
                    if(!switches)report(p,"leave");
                    p.setInvulnerable(false);p.getAbilities().invulnerable=false;p.onUpdateAbilities();p.getInventory().clearContent();
                    stood.forEach((mob,point)->mob.setPos(point));
                    for(var mob:paused)mob.setNoAi(false);
                    for(var q:tickets)p.serverLevel().setChunkForced(q.x,q.z,false);
                    if(switches)move(p,1680.5,66,-1570.5,0,0);
                    else move(p,14.5,127,768.5,180,0);
                }catch(Throwable failure){d.broken=failure;}
            });
            if(now==27){end();m.stop();}
            return;
        }
        String k=KEYS[i],item=HELD[i];
        if(now==0){
            ready=false;spot=null;released=false;sequence=i;
            server.execute(()->{
                try{
                    var p=server.getPlayerList().getPlayers().getFirst();var w=p.serverLevel();
                    p.getInventory().clearContent();p.stopUsingItem();
                    if(!item.equals("empty"))p.setItemInHand(InteractionHand.MAIN_HAND,GunItemBuilder.create()
                        .setId(ResourceLocation.parse("tacz:"+item)).setAmmoCount(2).setAmmoInBarrel(true)
                        .setFireMode(FireMode.SEMI).build(w.registryAccess()));
                    p.inventoryMenu.broadcastChanges();
                    spot=Reach.find(p,k);
                    if(spot==null)throw new IllegalStateException("No contact "+k);
                    Vec3 v=spot.feet();if(switches)park(p,v);move(p,v.x,v.y,v.z,spot.yaw(),spot.pitch());
                    row("preClick","step",i,"held",item,"key",k,"at",spot.ray().getBlockPos().toShortString(),"feet",p.position().toString(),"tagged",p.getTags().contains("aurora_init"),"old",Reach.active(p,k));
                    ready=true;
                }catch(Throwable failure){d.broken=failure;}
            });
        }
        if(now==5&&!ready){d.t--;return;}
        if(switches&&ready&&((now%5==1&&now<63)||(hot&&now>52&&now<87)))server.execute(()->{
            try{park(server.getPlayerList().getPlayers().getFirst(),spot.feet());}catch(Throwable failure){d.broken=failure;}
        });
        if(switches&&(now==46||hot&&now==61))server.execute(()->{
            try{
                var p=server.getPlayerList().getPlayers().getFirst();var v=spot.feet();
                if(p.position().distanceTo(v)>.15)move(p,v.x,v.y,v.z,spot.yaw(),spot.pitch());
            }catch(Throwable failure){d.broken=failure;}
        });
        if(now==49||now==60){
            m.setWindowActive(true);
            if(!m.mouseHandler.isMouseGrabbed())m.setScreen(null);
            m.player.setYRot(spot.yaw());m.player.setXRot(spot.pitch());
        }
        if(now==66)Display.shot(m,k+"-"+i);
        if(now==87&&switches)Display.shot(m,k+"-"+i+"-use");
        if(now==70||now==75){
            if(now==70){
                String target=m.hitResult instanceof BlockHitResult b&&b.getType()==HitResult.Type.BLOCK?b.getBlockPos().toShortString():"none";
                row("aim","step",i,"at",target,"ok",Reach.valve(k)?m.hitResult instanceof EntityHitResult ent&&ent.getEntity() instanceof net.minecraft.world.entity.Interaction:target.equals(spot.ray().getBlockPos().toShortString()),
                     "allowed",m.hitResult instanceof BlockHitResult bh&&com.tacz.guns.config.util.InteractKeyConfigRead.canInteractBlock(m.level.getBlockState(bh.getBlockPos())),
                     "input",com.tacz.guns.util.InputExtraCheck.isInGame(),"mouse",m.mouseHandler.isMouseGrabbed(),"clientPos",m.player.position().toString(),"reach",m.player.blockInteractionRange(),"dim",m.level.dimension().location().toString(),
                     "entity",m.hitResult instanceof EntityHitResult ent?ent.getEntity().getType().toString():"none",
                     "item",m.player.getMainHandItem().getItem().toString(),"weapon",m.player.getMainHandItem().getItem() instanceof IGun,"screen",m.screen==null?"world":m.screen.getClass().getName());
            }
            if(!m.isWindowActive())m.setWindowActive(true);
            if(nativeUse&&!item.equals("empty"))m.keyboardHandler.keyPress(m.getWindow().getWindow(),79,0,now==70?1:0,0);
            else call(m.mouseHandler,"onPress",new Class[]{long.class,int.class,int.class,int.class},
               m.getWindow().getWindow(),1,now==70?1:0,0);
        }
        if(now==94)server.execute(()->{
            try{
                var p=server.getPlayerList().getPlayers().getFirst();var stack=p.getMainHandItem();
                if(hot){
                    var w=p.serverLevel();
                    var bin=w.getBlockEntity(new net.minecraft.core.BlockPos(2095,104,-2827));
                    int count=0;if(bin instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity box)
                        for(int j=0;j<box.getContainerSize();j++)count+=box.getItem(j).getCount();
                    row("steam","step",i,"floor",p.getY(),"hot",Reach.active(p,"heat"),
                       "time",call("fw.ll.Nocturne","get",new Class[]{ServerLevel.class,String.class,String.class},w,"llglass","purge"),
                       "opened",Reach.active(p,"drain"),"items",count);
                }
                row("postClick","step",i,"held",item,"key",k,"active",Reach.active(p,k),"feet",p.position().toString(),"dimension",p.level().dimension().location().toString(),
                    "valid",p.gameMode.isSurvival(),"tagged",p.getTags().contains("aurora_init"),
                    "left",stack.getItem() instanceof IGun gun?gun.getCurrentAmmoCount(stack)+(gun.hasBulletInBarrel(stack)?1:0):0);
                released=true;
            }catch(Throwable failure){d.broken=failure;}
        });
        if(now==110&&!released){d.t--;return;}
    }
}
