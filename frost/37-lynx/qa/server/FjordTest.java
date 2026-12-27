package lynx.qa;

import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Integration only, never included in the four shipped modules. GameMode
 * clicks and interaction events use real reach and the real world's blocks.
 * Synthetic actors are positioned at the fixture being measured. */
@Mod("lynxsurvey")
public final class FjordTest {
    final String mode=System.getProperty("lynx.qa","");
    ServerLevel w;
    int tick;
    boolean finished;
    Party party;
    Crosswind bridge;
    Visitors visitors;
    PatrolCheck patrol;
    final List<ServerPlayer> actors=new ArrayList<>();
    final Set<ChunkPos> tickets=new HashSet<>();
    ServerPlayer a,b;
    final StringBuilder output=new StringBuilder();
    final List<BlockPos> targets=new ArrayList<>();
    static final int[][] FLOES={{3913,-242},{3913,-245},{3910,-245},{3907,-245},{3907,-242},{3910,-242}};
    static final int[][] CHESTS={
        {3821,130,-125,3818,130,-125},{3930,124,-148,3930,123,-150},
        {3948,144,-133,3951,144,-133},{3950,144,-113,3953,144,-113},
        {3864,82,-196,3861,82,-196}};
    public FjordTest() {
        if(mode.isBlank()||!Files.isRegularFile(Path.of(".lys-owned"))||!Files.isRegularFile(Path.of("Frost1211/.lys-owned")))
            throw new IllegalStateException("Private QA copy required");
        if(mode.equals("conflict"))NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,
                (net.neoforged.neoforge.event.server.ServerStartedEvent e)->{
                    var w=e.getServer().overworld();
                    var p=new BlockPos(4052,73,-125);
                    if(w.getBlockState(p).hasBlockEntity()||!w.getBlockState(p).is(Blocks.COBBLED_DEEPSLATE))
                        throw new AssertionError("Unexpected E3 source");
                    w.setBlock(p,Blocks.OAK_SIGN.defaultBlockState(),18);
                    if(!(w.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.SignBlockEntity))
                        throw new AssertionError("Sign fixture not ready");
                });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,(ServerTickEvent.Pre e)->{if(party!=null&&!finished)party.expose();});
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,(ServerTickEvent.Pre e)->{if(party!=null)party.conceal();});
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,this::tick);
    }
    void say(String s){System.out.println("LYS "+tick+" "+s);}
    void check(boolean ok,String label){if(!ok)throw new AssertionError(label);say("OK "+label);}
    void load(int x,int z,int radius){
        for(int i=-radius;i<=radius;i++)for(int j=-radius;j<=radius;j++){
            var c=new ChunkPos((x>>4)+i,(z>>4)+j);
            if(tickets.add(c)){w.setChunkForced(c.x,c.z,true);w.getChunk(c.x,c.z);}
        }
    }
    ServerPlayer player(int i){
        var p=new FakePlayer(w,new GameProfile(new UUID(6159311L,i),"FjordTest"+i)){
            @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float damage){
                if(patrol!=null)patrol.harm(this,source.getEntity(),damage);
                return super.hurt(source,damage);
            }
            @Override public OptionalInt openMenu(MenuProvider provider,
                java.util.function.Consumer<net.minecraft.network.RegistryFriendlyByteBuf> writer){
                if(provider==null)return OptionalInt.empty();
                var menu=provider.createMenu(1,getInventory(),this);
                if(menu==null)return OptionalInt.empty();
                containerMenu=menu;
                return OptionalInt.of(1);
            }
            @Override public void teleportTo(ServerLevel level,double x,double y,double z,float yaw,float pitch){
                moveTo(x,y,z,yaw,pitch);
            }
        };
        p.setGameMode(GameType.SURVIVAL);
        p.addTag("aurora_init");
        p.setPos(3863.5,114,22.5);
        w.addNewPlayer(p);actors.add(p);return p;
    }
    void move(ServerPlayer p,double x,double y,double z){
        p.moveTo(x,y,z,0,0);p.setDeltaMovement(Vec3.ZERO);p.setOnGround(true);p.resetFallDistance();
    }
    BlockPos click(ServerPlayer p,int... args){
        move(p,args[0]+.5,args[1],args[2]+.5);
        var q=new BlockPos(args[3],args[4],args[5]);
        var shape=w.getBlockState(q).getShape(w,q);
        Vec3 at=shape.isEmpty()?Vec3.atCenterOf(q):shape.bounds().getCenter().add(Vec3.atLowerCornerOf(q));
        Vec3 eye=p.getEyePosition();
        var hit=w.clip(new ClipContext(eye,eye.add(at.subtract(eye).normalize().scale(p.blockInteractionRange())),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        if(hit.getType()!=HitResult.Type.BLOCK||hit.getBlockPos().distManhattan(q)>1)
            throw new AssertionError("unreachable "+q+" from "+p.position()+" -> "+hit);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,hit.getLocation());
        var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        say("PRESS "+hit.getBlockPos().toShortString()+" "+result);
        return hit.getBlockPos().immutable();
    }
    void storage(BlockPos pos)throws Exception{
        var entity=w.getBlockEntity(pos);
        if(entity==null)throw new AssertionError("missing "+pos);
        var data=entity.saveWithFullMetadata(w.registryAccess());
        output.append(data.getAsString()).append("\n");
        say("NBT "+pos.toShortString()+" "+data.getList("Items",10).size());
    }
    void stock()throws Exception{
        if(tick==5){
            for(var c:CHESTS)load(c[3],c[5],0);
            load(3910,-242,1);a=player(1);
        }
        if(tick<20)return;
        if(tick%10==0&&tick<=60){
            int i=tick/10-2;
            var hit=click(a,CHESTS[i]);
            check(a.containerMenu instanceof ChestMenu,"opened "+i);
            var menu=(ChestMenu)a.containerMenu;
            var p=hit.below(i==1?1:2);
            check(menu.getContainer()==w.getBlockEntity(p),"inventory identity "+i);
            storage(p);targets.add(p);a.closeContainer();
        }
        if(tick>=70&&tick<130){
            int[] tile=FLOES[(tick-70)/10];
            move(a,tile[0]+.5,99,tile[1]+.5);
        }
        if(tick==135){
            var hub=new BlockPos(3910,98,-242);
            check(w.getBlockState(hub).is(Blocks.CHEST),"ice chest");
            var hit=click(a,3912,99,-242,3910,98,-242);
            check(hub.equals(hit)&&a.containerMenu instanceof ChestMenu,"open basin");
            storage(hub);targets.add(hub);a.closeContainer();
        }
        if(tick==155){
            var copy=output.toString();output.setLength(0);
            for(var pos:targets)storage(pos);
            check(copy.equals(output.toString()),"stable after closing six inventories");
            Files.writeString(Path.of("inventory.snbt"),copy);
            done();
        }
    }
    static Object field(Object o,String k)throws Exception{
        var f=(o instanceof Class<?> c?c:o.getClass()).getDeclaredField(k);f.setAccessible(true);return f.get(o);
    }
    @SuppressWarnings("unchecked")
    Map<String,Integer> flags()throws Exception{
        return (Map<String,Integer>)field(field(field(trace.Trace.class,"live"),"progress"),"flags");
    }
    // Persist the actual mechanism while it is in motion and observe the
    // unmodified saved clock on the next boot. Never edit a route flag.
    boolean resumedClosed;
    void lift()throws Exception{
        if(mode.equals("lift")){
            if(tick==5){load(3830,-168,1);a=player(11);}
            if(tick==15){
                roof(true);
                click(a,3830,152,-168,3830,152,-171);
                check(flags().containsKey("upgate"),"A5 released gate");
                roof(true);done();
            }
            return;
        }
        if(!flags().containsKey("upgate"))throw new AssertionError("lost gate flag");
        long age=w.getGameTime()-flags().get("upgate");
        if(age<36&&!resumedClosed){
            roof(true);resumedClosed=true;say("resumed lift age="+age);
        }
        if(age>=37){
            check(resumedClosed,"observed interrupted motion");
            roof(false);
            check(!w.getBlockState(new BlockPos(3897,144,-164)).is(Blocks.BARRIER),"A6 gate raised after restart");
            done();
        }
    }
    void roof(boolean closed){
        int count=0;
        for(var c:new int[][]{{3948,-180},{3984,-153}}){
            for(int i=-2;i<=2;i++)for(int h=145;h<150;h++){
                var block=w.getBlockState(new BlockPos(c[0]+i,h,c[1]));
                if(closed?block.is(Blocks.IRON_BARS):block.isAir())count++;
            }
        }
        check(count==50,"both roof grilles "+(closed?"closed":"clear")+" cells="+count);
    }
    void done(){
        finished=true;
        for(var p:actors)p.discard();
        tickets.forEach(c->w.setChunkForced(c.x,c.z,false));
        System.out.println("LYS COMPLETE "+mode);
    }
    void tick(ServerTickEvent.Post e){
        if(finished)return;
        w=e.getServer().overworld();tick++;
        try{
            if(tick>4000)throw new AssertionError("timeout");
            if(mode.equals("stock")||mode.equals("reopen"))stock();
            else if(mode.equals("park"))CacheCheck.park(this);
            else if(mode.equals("unseal"))CacheCheck.unseal(this);
            else if(mode.equals("lift")||mode.equals("lifting"))lift();
            else if(mode.equals("cliff")||mode.equals("escape")){if(tick==16)new Cliff(this).test();}
            else if(mode.equals("handover")||mode.equals("restore")||mode.equals("restored")){
                if(tick==10)party=new Party(this);
                if(party!=null)Transfer.tick(this);
            }
            else if(mode.equals("visitors")){
                if(tick==10)visitors=new Visitors(this);
                if(visitors!=null)visitors.tick();
            }
            else if(mode.equals("wind")){
                if(tick==10)bridge=new Crosswind(this);
                if(bridge!=null)bridge.tick();
            }
            else if(mode.equals("fall")){
                if(tick==10)party=new Party(this);
                if(party!=null)party.drop();
            }
            else if(mode.equals("limits")){if(tick==16)Boundaries.run(this);}
            else if(mode.equals("rearm")||mode.equals("again")){
                if(tick==10)patrol=new PatrolCheck(this);
                if(tick>10){
                    if(party!=null)party.play();
                    else if(mode.equals("rearm"))patrol.combat();
                    else patrol.resume();
                }
            }else if(mode.equals("group")||mode.equals("guard")||mode.equals("party")||Set.of("duet","defend","trade","conflict","awards").contains(mode)){
                if(tick==10)party=new Party(this);
                if(party!=null)party.play();
            }else throw new IllegalArgumentException(mode);
        }catch(Throwable ex){
            finished=true;if(party!=null)party.close();ex.printStackTrace();System.out.println("LYS FAILED "+mode+" at "+tick+" "+ex);
        }
    }
}
