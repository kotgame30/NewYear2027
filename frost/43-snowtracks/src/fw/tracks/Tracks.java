package fw.tracks;

import java.util.*;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

@Mod("frosttracks")
public final class Tracks {
    // The Atlas installs a server-only rank provider. The standalone mod can
    // still display tracks without a profile or the Atlas on its classpath.
    private static volatile java.util.function.ToIntBiFunction<ServerPlayer,String> skills=(p,k)->0;
    public static void bind(java.util.function.ToIntBiFunction<ServerPlayer,String> provider){
        skills=Objects.requireNonNull(provider);
    }
    static final int LIMIT=4096, RANGE=24;
    static final Map<ServerLevel,Trail> worlds=new HashMap<>();
    static final class Trail {
        final Map<Integer,Print> prints=new LinkedHashMap<>();
        final Map<ServerPlayer,Walk> walkers=new HashMap<>();
    }
    static int sequence;
    static final class Walk {
        int actions=-1; Vec3 last; double distance; boolean left;
        final Set<Integer> sent=new HashSet<>();
    }
    public record Print(int id,Vec3 pos,int dir,boolean left,long born,int life,UUID decoy,boolean suspect,UUID chain) {}
    private static volatile java.util.function.Predicate<ServerPlayer> reader=p->false;
    public static void onRead(java.util.function.Predicate<ServerPlayer> callback){reader=Objects.requireNonNull(callback);}
    // The server alone knows which footprints belong together. Neither chain nor decoy is a component of Stamp.
    public static List<Print> near(ServerPlayer p,double range){
        Trail trail=worlds.get(p.serverLevel());if(trail==null)return List.of();
        ServerLevel l=p.serverLevel();long now=l.getGameTime();
        var out=new ArrayList<Print>();
        for(var s:trail.prints.values()){
            if(now-s.born>=s.life||p.distanceToSqr(s.pos)>range*range)continue;
            Stamp t=new Stamp(s,now);
            if(exposed(l,t.block,t.height))out.add(s);
        }
        return out;
    }
    /** A public trail gets an unguessable, server-owned chain. Only its issuer can retire it. */
    public static void clearTrail(ServerLevel level,UUID id){
        var trail=worlds.get(level);
        if(id!=null&&trail!=null)trail.prints.values().removeIf(f->id.equals(f.chain));
    }
    public static boolean erase(ServerLevel level,Print print){
        var trail=worlds.get(level);
        return print.decoy!=null&&trail!=null&&trail.prints.remove(print.id,print);
    }
    public static boolean stamp(ServerLevel l,Vec3 at,Vec3 direction,UUID chain,boolean left,boolean falseTrail,int life){
        Vec3 top=surface(l,at);if(top==null||life<1||life>4800)return false;
        add(worlds.computeIfAbsent(l,v->new Trail()),top,Math.atan2(direction.z,direction.x),left,l.getGameTime(),life,falseTrail?chain:null,false,chain);
        return true;
    }
    record Stamp(int id,BlockPos block,int dx,int dz,int height,int angle,boolean left,int age,int life) {
        Stamp(Print p,long now){
            this(p.id,BlockPos.containing(p.pos.x,p.pos.y-.01,p.pos.z),
             quant(p.pos.x),quant(p.pos.z),(int)Math.round((p.pos.y-Math.floor(p.pos.y-.01))*8),
             p.dir,p.left,(int)(now-p.born),p.life);
        }
        static int quant(double d){return (int)((d-Math.floor(d))*256);}
        double x(){return block.getX()+(dx+.5)/256;}
        double z(){return block.getZ()+(dz+.5)/256;}
        double y(){return block.getY()+height/8.;}
    }
    record Batch(List<Stamp> add,List<Integer> remove) implements CustomPacketPayload {
        static final Type<Batch> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosttracks","steps"));
        public Type<Batch> type(){return TYPE;}
        static final StreamCodec<ByteBuf,Batch> CODEC=new StreamCodec<>(){
            public void encode(ByteBuf b,Batch m){
                b.writeShort(m.add.size());
                for(Stamp s:m.add)b.writeInt(s.id).writeLong(s.block.asLong()).writeByte(s.dx).writeByte(s.dz)
                    .writeByte(s.height).writeByte(s.angle).writeBoolean(s.left).writeShort(s.age).writeShort(s.life);
                b.writeShort(m.remove.size());for(int i:m.remove)b.writeInt(i);
            }
            public Batch decode(ByteBuf b){
                List<Stamp>a=new ArrayList<>();List<Integer>r=new ArrayList<>();
                for(int n=b.readUnsignedShort();n>0;n--)a.add(new Stamp(b.readInt(),BlockPos.of(b.readLong()),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),b.readUnsignedByte(),b.readBoolean(),b.readUnsignedShort(),b.readUnsignedShort()));
                for(int n=b.readUnsignedShort();n>0;n--)r.add(b.readInt());
                return new Batch(a,r);
            }
        };
    }
    // Only the reader receives a transient list of visible stamp ids. Never send
    // an owner, a trail id, or a flag for every fake track in the area.
    record Focus(int actions,List<Integer> suspect) implements CustomPacketPayload {
        static final Type<Focus> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosttracks","focus"));
        public Type<Focus> type(){return TYPE;}
        static final StreamCodec<ByteBuf,Focus> CODEC=new StreamCodec<>(){
            public void encode(ByteBuf b,Focus v){
                b.writeByte(v.actions);b.writeByte(v.suspect.size());for(int id:v.suspect)b.writeInt(id);
            }
            public Focus decode(ByteBuf b){
                int actions=b.readUnsignedByte(),n=b.readUnsignedByte();List<Integer> ids=new ArrayList<>(n);
                for(int i=0;i<n;i++)ids.add(b.readInt());return new Focus(actions,ids);
            }
        };
    }
    private static int actions(ServerPlayer p){
        return (rank(p,"decoy")>0?1:0)|(rank(p,"spot")>0||rank(p,"tracks")>0?2:0);
    }
    public static void syncSkills(ServerPlayer p){
        if(p.connection==null)return;
        int bits=actions(p);
        var trail=worlds.get(p.serverLevel());
        var walk=trail==null?null:trail.walkers.get(p);
        if(walk!=null)walk.actions=bits;
        PacketDistributor.sendToPlayer(p,new Focus(bits,List.of()));
    }
    public Tracks(IEventBus bus){
        bus.addListener(Tracks::network);
        NeoForge.EVENT_BUS.addListener(Tracks::tick);
        NeoForge.EVENT_BUS.addListener(Tracks::commands);
        NeoForge.EVENT_BUS.addListener(Tracks::snowball);
        NeoForge.EVENT_BUS.addListener(Tracks::preventDoubleUse);
        NeoForge.EVENT_BUS.addListener(Tracks::unload);
    }
    static void network(RegisterPayloadHandlersEvent e){
        e.registrar("2").playToClient(Focus.TYPE,Focus.CODEC,(m,c)->c.enqueueWork(()->Draw.receive(m)));
        e.registrar("2").playToClient(Batch.TYPE,Batch.CODEC,(m,c)->c.enqueueWork(()->Draw.receive(m)));
    }
    static void unload(LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel l)worlds.remove(l);}
    static int layers(Level l,BlockPos b){
        if(!l.hasChunkAt(b))return 0;
        var state=l.getBlockState(b);
        return state.is(Blocks.SNOW_BLOCK)?8:state.is(Blocks.SNOW)?state.getValue(SnowLayerBlock.LAYERS):0;
    }
    static boolean exposed(Level l,BlockPos b,int h){
        return h!=0&&layers(l,b)==h&&l.getBlockState(b.above()).getCollisionShape(l,b.above()).isEmpty()&&layers(l,b.above())==0;
    }
    static Vec3 surface(Level l,Vec3 p){
        var b=BlockPos.containing(p.x,p.y+.03,p.z);
        if(layers(l,b)==0)b=b.below();
        int h=layers(l,b);
        if(!exposed(l,b,h))return null;
        double y=b.getY()+h*.125;
        return Math.abs(y-p.y)>.16?null:new Vec3(p.x,y,p.z);
    }
    static int rank(ServerPlayer p,String key){
        var tags=p.getTags();
        int legacy=tags.isEmpty()?0:tags.contains("fw_"+key+"2")?2:tags.contains("fw_"+key+"1")?1:0;
        return Math.max(legacy,skills.applyAsInt(p,key));
    }
    static int lifetime(int rank){return 1200-180*rank;}
    static void add(Trail tr,Vec3 pos,double a,boolean left,long now,int life,UUID fake,boolean hint,UUID chain){
        if(tr.prints.size()>=LIMIT)tr.prints.remove(tr.prints.keySet().iterator().next());
        int id=++sequence;
        tr.prints.put(id,new Print(id,pos,(int)Math.round(a*128/Math.PI)&255,left,now,life,fake,hint,chain));
    }
    static void walk(ServerLevel l,Trail tr,ServerPlayer p,Walk w,long now){
        Vec3 pos=p.position(),old=w.last;w.last=pos;
        if(old==null||p.isSpectator()||p.isInvisible()||p.isPassenger()||!p.isAlive()||p.getAbilities().flying||!p.onGround()||p.isInWater()){w.distance=0;return;}
        Vec3 diff=pos.subtract(old);double len=diff.horizontalDistance();
        if(len>1.3||Math.abs(diff.y)>1.1){w.distance=0;return;}
        if(len<.002)return;
        double step=p.isCrouching()?.53:p.isSprinting()?.98:.76;
        w.distance+=len;
        if(w.distance<step)return;
        w.distance%=step;w.left=!w.left;
        double a=Math.atan2(diff.z,diff.x),side=w.left?-.133:.133;
        Vec3 top=surface(l,pos.add(-Math.sin(a)*side,0,Math.cos(a)*side));
        if(top!=null)add(tr,top,a,w.left,now,lifetime(rank(p,"trace")),null,false,p.getUUID());
    }
    static void tick(LevelTickEvent.Post e){
        if(!(e.getLevel() instanceof ServerLevel l))return;
        if(l.players().isEmpty()&&!worlds.containsKey(l))return;
        Trail tr=worlds.computeIfAbsent(l,k->new Trail());long now=l.getGameTime();
        tr.walkers.keySet().removeIf(p->p.isRemoved()||p.serverLevel()!=l);
        for(ServerPlayer p:l.players())walk(l,tr,p,tr.walkers.computeIfAbsent(p,k->new Walk()),now);
        if(now%3!=0)return;
        tr.prints.values().removeIf(s->{
            if(now-s.born>=s.life)return true;
            if((s.id&7)!=((now/3)&7))return false;
            Stamp t=new Stamp(s,now);
            return l.hasChunkAt(t.block)&&!exposed(l,t.block,t.height);
        });
        for(ServerPlayer p:l.players()){
            Walk w=tr.walkers.get(p);
            int actions=actions(p);
            if(w.actions!=actions&&p.connection!=null){
                PacketDistributor.sendToPlayer(p,new Focus(actions,List.of()));w.actions=actions;
            }
            List<Integer> gone=new ArrayList<>();
            w.sent.removeIf(id->{Print s=tr.prints.get(id);if(s!=null&&p.distanceToSqr(s.pos)<676)return false;gone.add(id);return true;});
            List<Stamp> fresh=new ArrayList<>();
            for(Print s:tr.prints.values())if(p.distanceToSqr(s.pos)<RANGE*RANGE&&w.sent.add(s.id)){
                fresh.add(new Stamp(s,now));if(fresh.size()==128)break;
            }
            if(!fresh.isEmpty()||!gone.isEmpty())PacketDistributor.sendToPlayer(p,new Batch(fresh,gone));
        }
    }
    // Some clients follow use-on with an item-use packet on PASS. Suppress only
    // this same-hand duplicate on the server, including failed/cooling decoys.
    static final Map<ServerPlayer,Use> gestures=new WeakHashMap<>();
    record Use(long tick,net.minecraft.world.InteractionHand hand){}
    static void preventDoubleUse(PlayerInteractEvent.RightClickItem e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getItemStack().is(Items.SNOWBALL))return;
        var last=gestures.remove(p);
        if(last!=null&&e.getHand()==last.hand&&p.level().getGameTime()-last.tick<=1&&p.isShiftKeyDown()){
            e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
    static boolean readerCallback(ServerPlayer p){return reader.test(p);}
    static void snowball(PlayerInteractEvent.RightClickBlock e){
        var p=e.getEntity();
        if(!p.isShiftKeyDown()||layers(e.getLevel(),e.getPos())==0)return;
        if(e.getLevel().isClientSide()){
            if(Draw.handles(e.getItemStack(),e.getHand())){
                e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }
        if(e.getItemStack().isEmpty()&&e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND&&!p.getOffhandItem().is(Items.SNOWBALL)&&p instanceof ServerPlayer reader&&(rank(reader,"tracks")>0||rank(reader,"spot")>0)){
            if(!readerCallback(reader))inspect(reader);e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);return;
        }
        if(!e.getItemStack().is(Items.SNOWBALL))return;
        if(!(p instanceof ServerPlayer sp)||rank(sp,"decoy")==0||!p.isAlive()||p.isSpectator())return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        var l=sp.serverLevel();long now=l.getGameTime();
        gestures.put(sp,new Use(now,e.getHand()));
        if(p.getCooldowns().isOnCooldown(Items.SNOWBALL))return;
        long remaining=p.getPersistentData().getLong("fwDecoyUntil")-now;
        if(remaining>0){p.displayClientMessage(Component.literal("Ложный след · "+((remaining+19)/20)+" с"),true);return;}
        var tr=worlds.computeIfAbsent(l,k->new Trail());
        double a=Math.toRadians(p.getYRot()+90);int count=rank(sp,"decoy")==2?7:4;
        Vec3 start=surface(l,p.position());
        if(start==null||!sp.onGround()||sp.isPassenger()){
            p.displayClientMessage(Component.literal("Встаньте на снег, чтобы оставить след"),true);return;
        }
        boolean placed=false;UUID cast=UUID.randomUUID();
        for(int i=1;i<=count;i++){
            double side=i%2==0?.133:-.133;
            Vec3 q=start.add(.76*i*Math.cos(a)-side*Math.sin(a),0,.76*i*Math.sin(a)+side*Math.cos(a));
            if(!l.hasChunkAt(BlockPos.containing(q)))break;
            Vec3 dst=surface(l,q);
            if(dst==null||!l.noCollision(p,p.getBoundingBox().move(dst.subtract(p.position())))||
               l.clip(new ClipContext(start.add(0,.35,0),dst.add(0,.35,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)break;
            if(i==1){
                placed=true;
                tr.prints.values().removeIf(s->p.getUUID().equals(s.decoy));
                if(!p.isCreative())e.getItemStack().shrink(1);
                p.getCooldowns().addCooldown(Items.SNOWBALL,5);
                p.getPersistentData().putLong("fwDecoyUntil",now+600);
            }
            add(tr,dst,a,i%2==1,now,300,p.getUUID(),i%3==2,cast);
        }
        if(!placed)p.displayClientMessage(Component.literal("Впереди нет места для ложной дорожки"),true);
    }
    public static int inspect(ServerPlayer p){
        if(!p.isAlive()||p.isSpectator()||p.isRemoved())return 0;
        int r=rank(p,"tracks");boolean spot=rank(p,"spot")>0;
        if(!spot&&r==0){p.displayClientMessage(Component.literal("Нужен Следопыт или Чтение следов"),true);return 0;}
        ServerLevel l=p.serverLevel();long now=l.getGameTime();
        long left=p.getPersistentData().getLong("fwLookUntil")-now;
        if(left>0){p.displayClientMessage(Component.literal("Осмотр · "+((left+19)/20)+" с"),true);return 0;}
        p.getPersistentData().putLong("fwLookUntil",now+100);
        Print best=null;double score=1;List<Integer> hints=new ArrayList<>();int seen=0;
        var tr=worlds.get(l);
        if(tr!=null)for(var s:tr.prints.values()){
            double d=p.distanceToSqr(s.pos);if(d>64||now-s.born>=s.life)continue;
            Stamp stamp=new Stamp(s,now);
            if(!exposed(l,stamp.block,stamp.height))continue;
            Vec3 eye=p.getEyePosition(),end=s.pos.add(0,.03,0);
            double off=1-p.getLookAngle().dot(end.subtract(eye).normalize());
            if(off>.17||l.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            seen++;if(spot&&s.suspect&&hints.size()<32)hints.add(s.id);
            if(r>0&&d<=36&&off<score&&now-s.born<=600*r){best=s;score=off;}
        }
        String text="";
        if(best!=null){
            long age=now-best.born;
            String[] dirs={"Восток","Юго-восток","Юг","Юго-запад","Запад","Северо-запад","Север","Северо-восток"};
            text=dirs[((best.dir+16)/32)%8]+" · "+(age<200?"до 10 с":age<600?"10–30 с":"30–60 с");
        }
        if(spot&&text.isEmpty()&&seen>0&&hints.isEmpty())text="Явных признаков подделки нет";
        if(!hints.isEmpty())PacketDistributor.sendToPlayer(p,new Focus(actions(p),hints));
        if(!hints.isEmpty())text+=(text.isEmpty()?"":" · ")+"Возможная подделка";
        p.displayClientMessage(Component.literal(text.isEmpty()?"Нет читаемых следов":text),true);return 1;
    }
    static void commands(RegisterCommandsEvent e){
        var root=literal("snowtracks").then(literal("inspect").executes(c->inspect(c.getSource().getPlayerOrException())));
        for(String key:List.of("trace","decoy","tracks","spot"))root.then(literal(key).requires(s->s.hasPermission(2)).then(argument("rank",integer(0,key.equals("spot")?1:2)).executes(c->{
            var p=c.getSource().getPlayerOrException();int n=getInteger(c,"rank");
            p.removeTag("fw_"+key+"1");p.removeTag("fw_"+key+"2");if(n>0)p.addTag("fw_"+key+n);
            syncSkills(p);p.displayClientMessage(Component.literal(key+" · "+n),true);return 1;
        })));
        e.getDispatcher().register(root);
    }
}
