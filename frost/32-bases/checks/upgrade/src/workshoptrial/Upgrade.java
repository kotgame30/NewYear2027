package workshoptrial;

import frostbases.Panel;
import frostbases.RaidPolicy;
import java.nio.file.*;
import java.util.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static frostbases.RaidPolicy.Action.*;

/** A separate test mod. No command, account, profile or world is part of the production mod.
 * Two explicit markers and loopback are required even when the test property is set. */
@Mod("frostbases_upgrade")
public final class Upgrade {
    static final String MODE=System.getProperty("frostbases.upgrade","");
    static final BlockPos CORE=new BlockPos(96,74,96), SAFE=CORE.east(3),
        CELL=CORE.east(6), BENCH=CORE.south(6);
    static ServerLevel w;
    static ServerPlayer p;
    static Path folder;
    int tick,delay,stage;
    boolean done;
    public Upgrade(IEventBus bus){
        if(Set.of("old","new","again").contains(MODE)){
            NeoForge.EVENT_BUS.addListener(this::tick);
            if(MODE.equals("new"))Bench.listen();
        }
    }
    static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    static void position(BlockPos at) {
        p.closeContainer();
        p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()-2.35,0,22);
        p.lookAt(Anchor.EYES,Vec3.atCenterOf(at));
    }
    static void hand(ItemStack s){
        p.setItemInHand(InteractionHand.MAIN_HAND,s);
        p.inventoryMenu.broadcastChanges();
    }
    static void use(BlockPos pos) {
        p.lookAt(Anchor.EYES,Vec3.atCenterOf(pos));
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(pos).add(0,0,-.5),Direction.NORTH,pos,false));
    }
    static void place(BlockPos at,String recipe){
        position(at);
        hand(w.getRecipeManager().byKey(ResourceLocation.parse("frostbases:"+recipe)).orElseThrow()
            .value().getResultItem(w.registryAccess()).copyWithCount(1));
        var floor=at.below();
        var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(floor).add(0,.5,0),Direction.UP,floor,false));
        check(result.consumesAction() && p.getMainHandItem().isEmpty() && w.getBlockEntity(at)!=null,"place "+recipe);
    }
    static void click(String what){
        var m=(Panel)p.containerMenu;
        for(int i=0;i<m.view().lines().size();i++)if(m.view().lines().get(i).text().startsWith(what)){
            check(m.clickMenuButton(p,m.code(i)),"press "+what);return;
        }
        throw new AssertionError("no "+what+" in "+m.view());
    }
    static int diamonds()throws Exception{
        var save=NbtIo.readCompressed(folder.resolve("data/frostbases.nbt"),NbtAccounter.unlimitedHeap());
        var bases=save.getList("bases",Tag.TAG_COMPOUND);
        check(bases.size()==1,"exactly one shelter");
        int count=0;
        for(var tag:bases.getCompound(0).getCompound("vault").getList("slots",Tag.TAG_COMPOUND)){
            var stack=ItemStack.parseOptional(w.registryAccess(),(CompoundTag)tag);
            if(stack.is(Items.DIAMOND))count+=stack.getCount();
        }
        return count;
    }
    void tick(ServerTickEvent.Post event){
        if(done)return;
        try{
            var s=event.getServer();
            if(w==null){
                folder=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
                check(s.isDedicatedServer() && "127.0.0.1".equals(s.getLocalIp())
                    && folder.equals(Path.of("world").toAbsolutePath().normalize())
                    && Files.isRegularFile(Path.of("ALLOW-UPGRADE-QA"))
                    && Files.isRegularFile(folder.resolve("DISPOSABLE-COPY")),"only a marked local copy");
                w=s.overworld();
            }
            if(s.getPlayerList().getPlayers().isEmpty())return;
            check(s.getPlayerList().getPlayers().size()==1,"one local test client");
            p=s.getPlayerList().getPlayers().getFirst();
            check(p.getGameProfile().getName().equals("WorkshopQA"),"only test profile");
            if(p.tickCount<60 || delay-->0)return;
            check(++tick<1300,"timeout "+stage);
            if(stage==0){
                p.setGameMode(GameType.SURVIVAL);
                w.getChunkAt(CORE);
                if(MODE.equals("old")){
                    check(!Files.exists(folder.resolve("data/frostbases.nbt")),"old needs empty test world");
                    for(var pos:BlockPos.betweenClosed(CORE.offset(-4,-1,-5),CORE.offset(9,-1,9)))
                        w.setBlockAndUpdate(pos,Blocks.STONE_BRICKS.defaultBlockState());
                    p.getInventory().clearContent();
                }
                position(CORE);stage++;delay=45;return;
            }
            if(stage==1){
                if(MODE.equals("old")){
                    place(CORE,"core_standard");use(CORE);click("Закрепить");p.closeContainer();
                    place(SAFE,"vault_phineas");use(SAFE);click("Закрепить");p.closeContainer();
                    hand(new ItemStack(Items.DIAMOND,11));use(SAFE);click("Вложить");p.closeContainer();
                    check(p.getMainHandItem().isEmpty(),"11 deposited");
                    place(CELL,"battery_despicable");
                }
                position(CORE);
                check(RaidPolicy.permits(p,CORE,CONFIGURE) && !RaidPolicy.frozen(w,CORE.south()),"owner online");
                position(SAFE);
                check(RaidPolicy.permits(p,SAFE,WITHDRAW) && !RaidPolicy.permits(p,SAFE,BREACH),"vault rights");
                check(!RaidPolicy.canMove(w,SAFE,SAFE.east()) && !w.destroyBlock(SAFE,true),"immovable safe");
                for(var face:Direction.values())
                    check(w.getCapability(Capabilities.ItemHandler.BLOCK,SAFE,face)==null,"no inventory port");
                check(diamonds()==11,"expected 11 diamonds");
                System.out.println("BASECOPY "+MODE+" core, vault, rights, 11 diamonds, movement and six faces OK");
                position(CELL);stage++;delay=14;return;
            }
            if(stage==2){
                var port=w.getCapability(Capabilities.EnergyStorage.BLOCK,CELL,Direction.DOWN);
                check(port!=null && port.canReceive(),"battery");
                if(MODE.equals("old"))check(port.receiveEnergy(37,false)==37,"37 paid FE");
                check(port.getEnergyStored()==37,"saved FE "+port.getEnergyStored());
                System.out.println("BASECOPY "+MODE+" stored 37 FE");
                if(MODE.equals("new")){
                    place(BENCH,"fabricator_standard");position(BENCH);
                    stage++;delay=20;return;
                }
                if(MODE.equals("again"))Bench.restored();
            }
            if(stage>2 && !Bench.run())return;
            p.closeContainer();done=true;
            System.out.println("BASECOPY PASS "+MODE);
        }catch(Throwable failure){
            done=true;System.out.println("BASECOPY FAIL "+stage+" "+failure);
            failure.printStackTrace();
        }
    }
}
