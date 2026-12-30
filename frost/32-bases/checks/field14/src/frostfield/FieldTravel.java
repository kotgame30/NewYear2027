package frostfield;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Private practice save only. No command handler, custom payload, world file
 * path or position supplied by a player. All destinations are baked in the fixture. */
final class FieldTravel {
    private FieldTravel(){}
    private static Vec3 back;
    private static float backAngle,backTilt;
    private static MinecraftServer last;
    private static UUID who;
    static boolean available(Minecraft mc){
        return Boolean.getBoolean("frostbases.field14") && Boolean.getBoolean("frostbases.yard")
            && mc.hasSingleplayerServer() && safe(mc.getSingleplayerServer()) && mc.level!=null && mc.player!=null
            && mc.level.dimension()==net.minecraft.world.level.Level.OVERWORLD && mc.player.isAlive()
            && !mc.player.isSpectator() && mc.getCameraEntity()==mc.player;
    }
    private static boolean safe(MinecraftServer server){
        return server!=null && !server.isDedicatedServer() && !server.isPublished() && server.isRunning();
    }
    static boolean present(MinecraftServer server,ServerPlayer p) {
        return safe(server) && p!=null && !p.isRemoved() && p.isAlive() && !p.isSpectator()
            && server.isSingleplayerOwner(p.getGameProfile()) && server.getPlayerCount()==1
            && p.level()==server.overworld() && p.getTags().contains("frostbases_playground")
            && p.getTags().contains("field14");
    }
    static boolean permitted(MinecraftServer server,ServerPlayer p) {
        return present(server,p) && p.containerMenu==p.inventoryMenu && p.containerMenu.getCarried().isEmpty();
    }
    // A PauseScreen can submit a task while the integrated server is still
    // parked. Consume it once, after resuming, against the live player.
    private record Trip(MinecraftServer server,UUID id,Consumer<ServerPlayer> action){}
    private static final java.util.concurrent.atomic.AtomicReference<Trip> next =
        new java.util.concurrent.atomic.AtomicReference<>();
    // Only the private F6 street. A distant jump should not block an
    // integrated server tick on getChunk(FULL), then process a whole
    // second of movement as the visitor crosses the first sensor.
    private static final int TIMEOUT=80,NOTICE=24;
    private static final TicketType<ChunkPos> ARRIVAL=TicketType.create(
        "frostbases_field_landing",java.util.Comparator.comparingLong(ChunkPos::toLong),TIMEOUT+10);
    private record Landing(Trip trip,int entity,Vec3 start,ChunkPos pad,long since,String number){}
    private static Landing pending;

    static void toGate(BlockPos pad,String number,Consumer<ServerPlayer> arrival){
        use(p->{
            if(!Street.allowed(p) || !p.serverLevel().getWorldBorder().isWithinBounds(pad))return;
            var at=new ChunkPos(pad);
            if(ready(p.getServer(),at)){arrival.accept(p);return;}
            // One short-lived ticket, no forced chunks, no background
            // access to level state. All commands are authored locally.
            p.serverLevel().getChunkSource().addRegionTicket(ARRIVAL,at,2,at);
            pending=new Landing(new Trip(p.getServer(),p.getUUID(),arrival),p.getId(),p.position(),
                at,p.serverLevel().getGameTime(),number);
        });
    }
    private static boolean ready(MinecraftServer server,ChunkPos pad){
        var chunks=server.overworld().getChunkSource();
        for(int z=pad.z-1;z<=pad.z+1;z++)for(int x=pad.x-1;x<=pad.x+1;x++)
            if(chunks.getChunkNow(x,z)==null)return false;
        return true;
    }
    private static void cancel(MinecraftServer s){
        var task=pending;
        pending=null;
        if(task!=null && task.trip.server==s)
            s.overworld().getChunkSource().removeRegionTicket(ARRIVAL,task.pad,2,task.pad);
    }
    private static void approach(MinecraftServer s){
        var task=pending;
        if(task==null)return;
        var p=s.getPlayerList().getPlayer(task.trip.id);
        if(s!=task.trip.server || !permitted(s,p) || task.entity!=p.getId() ||
                !Street.allowed(p) || p.position().distanceToSqr(task.start)>9){
            cancel(s);
            return;
        }
        long wait=s.overworld().getGameTime()-task.since;
        if(ready(s,task.pad)){
            // Clear our delayed notice before the action can post a kit
            // warning. Never leave “loading” over an already playable bay.
            if(wait>NOTICE)p.displayClientMessage(Component.empty(),true);
            try{task.trip.action.accept(p);}
            finally{cancel(s);}
        }else if(wait>=TIMEOUT){
            cancel(s);
            p.displayClientMessage(Component.literal("Стенд ещё загружается. Повтори переход через F6."),true);
        }else if(wait==NOTICE){
            p.displayClientMessage(Component.literal("Загружается стенд "+task.number+"…"),true);
        }
    }
    static void drain(MinecraftServer s){
        var trip=next.getAndSet(null);
        if(trip==null){approach(s);return;}
        cancel(s);
        if(s!=trip.server())return;
        var id=trip.id();
        var p=s.getPlayerList().getPlayer(id);
        if(!permitted(s,p)){
            if(Boolean.getBoolean("frostbases.clientCheck"))
                System.out.println("FIELD15 VISIT denied: player="+(p!=null)+" private="+safe(s));
            return;
        }
        if(last!=s || !id.equals(who)){last=s;who=id;back=null;}
        trip.action().accept(p);
    }
    static void use(Consumer<ServerPlayer> action){
        var mc=Minecraft.getInstance();
        if(!available(mc))return;
        var server=mc.getSingleplayerServer();
        var id=mc.player.getUUID();
        next.set(new Trip(server,id,action));
    }
    static void forget(){next.set(null);pending=null;last=null;back=null;who=null;}
    private static boolean room(ServerPlayer p,Vec3 v){
        var level=p.serverLevel();
        var pos=BlockPos.containing(v);
        if(!level.getWorldBorder().isWithinBounds(pos))return false;
        level.getChunkAt(pos);
        if(!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)
            || !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty())return false;
        var space=new AABB(v.x-.32,v.y,v.z-.32,v.x+.32,v.y+1.86,v.z+.32);
        return level.noCollision(p,space);
    }
    static boolean move(ServerPlayer p,Vec3 aim,float yaw,float pitch){
        Vec3 target=null;
        for(var shift:new int[][]{{0,0},{-1,0},{1,0},{0,-1},{0,1},{-1,-1},{1,-1},{-1,1},{1,1}}){
            var v=aim.add(shift[0],0,shift[1]);
            if(room(p,v)){target=v;break;}
        }
        if(target==null){
            p.displayClientMessage(Component.literal("На площадке занято. Освободи проход или выбери соседний стенд."),true);
            return false;
        }
        if(!p.isPassenger() && p.onGround() && room(p,p.position())){
            back=p.position();backAngle=p.getYRot();backTilt=p.getXRot();
        }
        p.stopRiding();p.stopUsingItem();p.setSprinting(false);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance=0;
        p.teleportTo(p.serverLevel(),target.x,target.y,target.z,yaw,pitch);
        p.setYHeadRot(yaw);
        if(TestField.compass(p.getMainHandItem())){
            for(int i=0;i<9;i++)if(p.getInventory().getItem(i).isEmpty()){
                p.getInventory().selected=i;
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(i));
                break;
            }
        }
        return true;
    }
    static void home(){
        if(Exercises.ENABLED)Exercises.select(Stops.lookup(Stops.VISIT,"alarm"),2,true,Exercises.Path.LOOK,false,true);
        else use(p->move(p,new Vec3(144.5,61,-38.12),0,6));
    }
    static void previous(){
        use(p->{
            if(back!=null)move(p,back,backAngle,backTilt);
            else move(p,new Vec3(144.5,61,-38.12),0,6);
        });
    }
    static void visit(Stops.Stop row,int style){
        if(!Stops.ALL.contains(row) || style<0 || style>3)return;
        if(Exercises.ENABLED && row.section()==Stops.VISIT){
            Exercises.select(row,style>0?style:Exercises.read().series(),Exercises.proposed(row.key()),Exercises.Path.LOOK,false,false);
            return;
        }
        use(p->{
            if(row.exhibit()){
                Exercises.leave(p);
                double dz=style==0?6.62:2.55;
                double shift=switch(style){case 1->4;case 3->-4;default->0;};
                var dest=new Vec3(row.x()+shift,61,row.z()-dz);
                var angle=(float)Math.toDegrees(Math.atan2(62.62-row.y(),dz));
                move(p,dest,0,angle);
            }else move(p,new Vec3(row.x(),row.y(),row.z()),row.yaw(),row.pitch());
        });
    }
    static void role(){
        if(Exercises.ENABLED){Exercises.flip();return;}
        use(p->{
            if(p.isCreative())p.setGameMode(GameType.SURVIVAL);
            p.addTag("frostbases_flip");
        });
    }
    static void flight(){
        use(p->{
            if(p.isCreative()){
                if(!p.onGround() || !room(p,p.position()))move(p,new Vec3(144.5,61,-38.12),0,6);
                if(p.fallDistance>0 || !room(p,p.position()))return;
                p.setGameMode(GameType.SURVIVAL);
            }else{
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying=true;
                p.onUpdateAbilities();
            }
        });
    }
    static void rest(){
        use(p->{
            p.setHealth(p.getMaxHealth());
            p.getFoodData().setFoodLevel(20);
            p.getFoodData().setSaturation(8);
            p.removeAllEffects();p.clearFire();
            p.displayClientMessage(Component.literal("Можно пробовать снова"),true);
        });
    }
}
