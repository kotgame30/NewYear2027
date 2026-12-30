package fw.market;

import java.io.IOException;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import static fw.market.SitePlan.*;

/** Reattach the same Groundwork entities. Their original state machines and saved-data
 * factories remain authoritative, including mine selection, pier rewards and outfit contents. */
public final class SiteActors {
    private SiteActors(){}
    private static final UUID CART=UUID.fromString("0665a372-02ca-4fdc-bccd-1e0297a49af0");
    private static final UUID CHARGE=UUID.fromString("65bb2a59-2c2d-497c-98d9-03bac0b92330");
    private static final UUID OLD_GREEN=UUID.fromString("ca10cf61-592a-4f69-bee0-8d362925f3fc");
    private static final Set<UUID> SPIDERS=Set.of(UUID.fromString("340b99db-f05c-4c61-8f0c-def081fac094"),UUID.fromString("18c731ca-900a-4056-9cf5-11beee68e507"));
    private static Object mine,fish;
    private static ServerLevel host;
    private static long activated=-1;
    public static void owner(String id,Object obj){
        if(id.equals("beaver"))mine=obj;
        if(id.equals("walrus"))fish=obj;
    }
    static Object mine(){return mine;}
    static Object pier(){return fish;}
    static void stop(){Winch.stop();host=null;activated=-1;SiteSync.clear();}
    static Object access(Object owner,String key,Object... values){
        try{
            var type=owner instanceof Class<?> c?c:owner.getClass();
            var field=type.getDeclaredField(key);field.setAccessible(true);
            if(values.length>0)field.set(owner,values[0]);
            return field.get(owner);
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Нет поля "+key,e);}
    }
    static Object invoke(Object owner,String key,Class<?>[] signature,Object... args){
        try{
            var cl=owner.getClass();var method=cl.getDeclaredMethod(key,signature);
            method.setAccessible(true);return method.invoke(owner,args);
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Нет метода "+key,e);}
    }
    public static boolean owns(String key){return SiteBook.moved(key)!=null;}
    static boolean belongs(String id,Entity e){
        if(id.startsWith("foma."))return e==Foma.live||e instanceof Gelik;
        if(id.equals("beaver")&&e instanceof WinchRig)return true;
        if(id.equals("beaver")&&e instanceof groundwork.BeaverProp&&(CART.equals(e.getUUID())||CHARGE.equals(e.getUUID())))return true;
        var role=ShopRole.identify(e);
        return role!=null&&role.face.equals(id);
    }
    static boolean loaded(ServerLevel w,Box box){
        if(!w.hasChunksAt(box.low(),box.high()))return false;
        for(int x=box.low().getX()>>4;x<=box.high().getX()>>4;x++)for(int z=box.low().getZ()>>4;z<=box.high().getZ()>>4;z++)
            if(!w.areEntitiesLoaded(ChunkPos.asLong(x,z)))return false;
        return true;
    }
    static void checkSource(SiteBook b,String id)throws IOException{
        var f=b.get(id);var h=b.design(f);var level=b.level;
        var box=h.box(f);
        for(var socket:h.actors){
            var e=level.getEntity(socket.uuid());
            if(e!=null&&(!box.area().inflate(1).contains(e.position())||!type(e).equals(socket.type())||e.isVehicle()))
                throw new IOException("Конфликт персонажа · "+id);
        }
        if(id.equals("grinch")&&level.getEntity(OLD_GREEN)!=null)
            throw new IOException("Сначала завершить штатную миграцию старого продавца");
        if(id.equals("beaver")){
            if(mine==null)throw new IOException("Для шахты нужен штатный параметр -Dfrost.beaver=true");
            if((long)access(mine,"sceneAt")>=0||SPIDERS.stream().anyMatch(k->level.getEntity(k)!=null))
                throw new IOException("Сначала закончить сцену шахты и бой");
        }
        if(id.equals("walrus")&&fish==null)throw new IOException("Нужен параметр -Dfrost.walrus=true");
        for(var e:level.getEntities((Entity)null,box.area(),e->!e.isSpectator()&&!belongs(id,e))){
            if(f.mode().equals("build")||e.isVehicle()||e instanceof groundwork.BathSeat)
                throw new IOException("Освободи старое место · "+id+" · "+box.line());
        }
    }
    static void close(SiteBook b,String id){
        if(id.equals("beaver")){
            Winch.stop();
            for(var p:b.level.players())if(p.containerMenu.getClass().getName().equals("groundwork.BeaverMenu"))p.closeContainer();
        }
        // The vanilla quest dialog also validates the exact entity and distance again.
        if(!id.startsWith("foma."))SiteSync.close(b,id);
    }
    private static String type(Entity e){return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();}
    private static void pose(ServerLevel w,SiteFrame f,Socket socket,boolean force)throws IOException{
        var point=f.local(socket.x(),socket.y(),socket.z());
        var e=w.getEntity(socket.uuid());boolean add=e==null;
        if(add){
            var type=BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(socket.type())).orElseThrow(()->new IOException("Пропал тип "+socket.type()));
            e=type.create(w);
            if(e==null)throw new IOException("Не удалось создать "+socket.name());
            e.setUUID(socket.uuid());
            if(!socket.name().isBlank())e.setCustomName(Component.literal(socket.name()));
            if(f.id().equals("grinch"))e.addTag("lucky_shelter_vendor");
        }else if(!type(e).equals(socket.type()))throw new IOException("Чужая сущность заняла ID · "+f.id());
        // A small correction of a fixed chair must also reach an old save.
        // Leave the tailor his full walk to the shelves.
        double slack=switch(f.id()){
            case "sable" -> 25;
            case "crow","walrus","yeti" -> NorthHouses.street(f.design())?.0025:.08;
            default -> .08;
        };
        if(!add&&!force&&e.distanceToSqr(point)<slack)return;
        if(e instanceof groundwork.BeaverProp prop)prop.form(socket.uuid().equals(CART)?0:1);
        if(e instanceof groundwork.SableTailor){
            access(e,"routeX",Double.NaN);access(e,"audience",(Object)null);
            access(e,"patrol",false);access(e,"atShelf",false);access(e,"nextPatrol",0L);
        }
        float yaw=f.yaw(socket.yaw());e.moveTo(point.x,point.y,point.z,yaw,0);
        e.setYHeadRot(yaw);e.yRotO=yaw;e.setOldPosAndRot();
        if(add&&!w.addFreshEntity(e))throw new IOException("Занят UUID · "+f.id());
    }
    static boolean openLane(ServerLevel w,int x){
        if(mine==null)return false;
        var data=access(mine,"current");if(data==null||!(boolean)access(data,"gateOpened"))return false;
        int i=(int)invoke(access(data,"round"),"chosen",new Class<?>[0]);
        return i>=0&&i<3&&Math.abs(x-(i*7-7))<=1;
    }
    @SuppressWarnings({"unchecked","rawtypes"})
    private static void miner(ServerLevel w,SiteFrame f,boolean force)throws IOException{
        if(mine==null)throw new IOException("Нет механики шахты");
        if((long)access(mine,"sceneAt")>=0&&!force)return;
        var factory=(SavedData.Factory)access(mine,"FACTORY");
        var data=w.getDataStorage().computeIfAbsent(factory,"frost_beaver_mine_v1");
        access(mine,"current",data);access(mine,"ready",true);
        if(!(boolean)access(data,"built")){access(data,"built",true);data.setDirty();}
        int n=(int)invoke(access(data,"round"),"chosen",new Class<?>[0]);
        if(n>=0&&!(boolean)access(data,"gateOpened")&&force){
            // Preserve a selected lane across an interrupted presentation, just as the
            // original state machine does. No loot, no new roll and no second selection.
            access(mine,"sceneAt",w.getGameTime());
        }
        var rig=new Socket("luckygroundwork:beaver_prop",CART,"",3.45,0,4.4,0);pose(w,f,rig,force);
        if(n<0||!(boolean)access(data,"gateOpened"))
            pose(w,f,new Socket(rig.type(),CHARGE,"",5.5,1,5.5,0),force);
        else if(force){
            if(w.getEntity(CHARGE) instanceof groundwork.BeaverProp prop)prop.discard();
            invoke(mine,"open",new Class<?>[]{ServerLevel.class,int.class,boolean.class},w,n,false);
        }
    }
    static void activate(SiteBook b,SiteFrame frame)throws IOException{
        String id=frame.id();
        if(id.equals("board")){Market.plaza(frame);return;}
        if(frame.road())return;
        var h=b.design(frame);
        if(frame.mode().equals("off")){
            for(var socket:h.actors){
                var old=b.level.getEntity(socket.uuid());
                if(old!=null&&type(old).equals(socket.type()))old.discard();
            }
            if(id.equals("beaver")){
                for(var key:List.of(CART,CHARGE))if(b.level.getEntity(key) instanceof groundwork.BeaverProp prop)prop.discard();
                if(mine!=null)access(mine,"ready",false);
            }
            if(id.equals("walrus")&&fish!=null)access(fish,"ready",false);
            return;
        }
        ensure(b,frame,true);
    }
    static void ensure(SiteBook b,SiteFrame f,boolean force)throws IOException{
        var h=b.design(f);var w=b.level;
        if(!force&&!loaded(w,h.box(f)))return;
        if(f.id().equals("beaver")&&mine!=null&&!force&&(long)access(mine,"sceneAt")>=0)return;
        for(var socket:h.actors)pose(w,f,socket,force);
        if(f.id().equals("beaver"))miner(w,f,force);
        if(f.id().equals("walrus")){
            if(fish==null)throw new IOException("Нет механики причала");
            access(fish,"ready",true);
            for(int x=-2;x<=0;x++)for(int z=2;z<=3;z++){
                var p=f.local(x,-1,z);if(w.getBlockState(p).is(net.minecraft.world.level.block.Blocks.ICE))
                    w.setBlockAndUpdate(p,net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            }
        }
    }
    static void tick(ServerLevel w){
        var b=SiteBook.current;if(b==null||!b.ready||b.level!=w||!b.issue.isEmpty())return;
        if(w.getGameTime()%40!=0&&host==w&&activated==b.edition)return;
        boolean initial=host!=w;host=w;activated=b.edition;
        for(String id:HOMES){
            var f=SiteBook.moved(id);
            if(f==null||id.equals("board")||SiteBook.locked(id))continue;
            try{
                if(loaded(w,b.design(f).box(f))){
                    var entity=w.getEntity(b.design(f).actors.getFirst().uuid());
                    ensure(b,f,initial||entity==null||id.equals("beaver")&&access(mine,"current")==null);
                }
            }catch(RuntimeException|IOException e){
                b.moving.add(id);System.err.println("[FrostMarket] Suspended "+id+" · "+e);
            }
        }
    }
    static void join(EntityJoinLevelEvent event){
        var b=SiteBook.current;
        if(b==null||event.getLevel()!=b.level||!event.loadedFromDisk())return;
        var e=event.getEntity();
        // Catch stale copies in chunks saved before a host crash. Do not remove lookalikes.
        String id=null;
        if(e instanceof groundwork.BeaverProp)id="beaver";
        else if(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("luckygroundwork")){
            var role=ShopRole.identify(e);if(role!=null&&role.resident())id=role.face;
        }
        if(id==null||!belongs(id,e))return;
        var f=b.get(id);
        if(f.mode().equals("off")&&f.revision()>0||SiteBook.moved(id)!=null&&!b.design(f).box(f).area().contains(e.position())){
            event.setCanceled(true);return;
        }
        // Older saves can stream a seated actor before the rest of the house.
        // Adjust the old socket within the same block, without loading chunks
        // inside EntityJoinLevelEvent or moving unrelated characters.
        if(!NorthHouses.street(f.design())||!(id.equals("walrus")||id.equals("crow")||id.equals("yeti")))return;
        var actor=b.design(f).actors.getFirst();
        if(!actor.uuid().equals(e.getUUID()))return;
        var revised=f.local(actor.x(),actor.y(),actor.z());
        var old=b.designs.get(id).actors.getFirst();
        if(e.position().distanceToSqr(f.local(old.x(),old.y(),old.z()))<.0001&&
            BlockPos.containing(revised).equals(e.blockPosition())){
            e.setPos(revised);e.setOldPosAndRot();
        }
    }
    static void syncAll(SiteBook book){for(var p:book.level.players())SiteSync.sync(p);}
}
