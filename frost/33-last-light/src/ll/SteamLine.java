package fw.ll;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import static net.minecraft.world.level.block.Blocks.*;

/** The two brick piers in the wet channel carry a reversible relief line.
 * The pulse advances over the dry sections only. Water and collision stay intact.
 * The west pier contains the only copy of the supplies. */
final class SteamLine {
    static final BlockPos DRIVE=new BlockPos(2112,104,-2827);
    static final BlockPos START=DRIVE.west(), ICE=new BlockPos(2095,104,-2827), END=ICE.east().above();
    static final int[] TAPS={2111,2109,2106,2103,2101,2098,2096};
    static final int TRAVEL=42, WINDOW=140, TOTAL=TRAVEL+WINDOW;
    private static final String OBJ="llglass";
    private static final WeakHashMap<ServerLevel,SteamLine> active=new WeakHashMap<>();
    private Method rpm;
    private UUID winding;
    private long expire;
    private int shown=-1;
    private boolean lit;

    static void register(){
        NeoForge.EVENT_BUS.addListener(SteamLine::tick);
        NeoForge.EVENT_BUS.addListener(SteamLine::click);
    }
    static int travel(int round){
        return switch((round-1)%4){case 0->TRAVEL;case 1->56;case 2->35;default->49;};
    }
    static int stage(int remaining){return stage(remaining,1);}
    static int stage(int remaining,int round){
        if(remaining<=0)return 0;
        int travel=travel(round);
        return Math.min(TAPS.length,1+Math.max(0,travel+WINDOW-remaining)*TAPS.length/travel);
    }
    static boolean receive(int remaining){return remaining>0&&remaining<=WINDOW;}
    private static boolean present(ServerLevel w){
        return w.hasChunkAt(DRIVE)&&w.hasChunkAt(ICE)&&Nocturne.get(w,OBJ,"nocturne")==1;
    }
    private static void place(ServerLevel w,BlockPos p,BlockState next){
        BlockState b=w.getBlockState(p);
        if(b==next)return;
        if(b.hasBlockEntity()){
            String id=BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString();
            if(!id.equals("create:cogwheel")&&!id.equals("create:hand_crank"))return;
        }
        w.setBlock(p,next,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS);
    }
    private static BlockState lever(Direction dir,boolean powered){
        return LEVER.defaultBlockState().setValue(LeverBlock.FACING,dir).setValue(LeverBlock.POWERED,powered);
    }
    private void manual(ServerLevel w){
        rpm=null;
        for(int i=0;i<3;i++)place(w,DRIVE.above(i),CHISELED_COPPER.defaultBlockState());
        place(w,START,lever(Direction.WEST,false));
    }
    SteamLine(ServerLevel w){
        if(BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse("create:hand_crank"))){
            try{
                var wheel=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:cogwheel"))
                    .defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.X);
                for(int i=0;i<3;i++)place(w,DRIVE.above(i),wheel);
                place(w,START,BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:hand_crank"))
                    .defaultBlockState().setValue(BlockStateProperties.FACING,Direction.WEST));
                var shaft=w.getBlockEntity(DRIVE.above(2));
                if(shaft!=null)rpm=shaft.getClass().getMethod("getSpeed");
            }catch(RuntimeException|ReflectiveOperationException ex){
                com.mojang.logging.LogUtils.getLogger().warn("Relief drive unavailable",ex);
            }
        }
        if(rpm==null)manual(w);
        // Tie the crank bearings into the same brick pier as the pressure pipe.
        // The channel is west of the hub and stays clear, including the two grates.
        for(int i=-1;i<=3;i++){
            Block back=i==1?OCHRE_FROGLIGHT:i==-1?POLISHED_DEEPSLATE:WAXED_CUT_COPPER;
            place(w,DRIVE.offset(1,i,0),back.defaultBlockState());
            for(int side:new int[]{-1,1}){
                Block edge=i==-1?POLISHED_DEEPSLATE:i==2?CHISELED_COPPER:
                    i==0||i==3?WAXED_WEATHERED_CUT_COPPER:DEEPSLATE_BRICKS;
                place(w,DRIVE.offset(0,i,side),edge.defaultBlockState());
            }
        }
        place(w,DRIVE.offset(1,0,1),WAXED_OXIDIZED_CUT_COPPER.defaultBlockState());
        boolean done=Nocturne.get(w,OBJ,"drain")==1;
        if(!done&&w.getBlockState(ICE).is(STONE_BRICKS))place(w,ICE,PACKED_ICE.defaultBlockState());
        place(w,ICE.above(),CHISELED_COPPER.defaultBlockState());
        place(w,END,lever(Direction.EAST,done));
        for(int i:new int[]{-1,3}){
            place(w,DRIVE.above(i),(i==-1?OCHRE_FROGLIGHT:WAXED_WEATHERED_CUT_COPPER).defaultBlockState());
            place(w,ICE.above(i),WAXED_WEATHERED_CUT_COPPER.defaultBlockState());
        }
        // Two narrow channels cross the service route. Bridge them at floor height
        // without blocking the water or cutting through the neighbouring wall pipe.
        for(int x:new int[]{2100,2108})for(int z=-2828;z<=-2827;z++){
            BlockPos g=new BlockPos(x,102,z);
            if(w.getBlockState(g).is(WATER))place(w,g,
                WAXED_COPPER_GRATE.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED,true));
        }
        display(w,Nocturne.get(w,OBJ,"purge"),done);
    }
    private void display(ServerLevel w,int left,boolean done){
        int n=done?TAPS.length:stage(left,fw.trials.Returns.round(w,fw.trials.Dungeon.GLASS));
        boolean catchable=receive(left);
        if(shown==n&&lit==catchable)return;
        for(int i=0;i<TAPS.length;i++){
            int x=TAPS[i];
            Block b=done?WAXED_EXPOSED_CUT_COPPER:i<n?OCHRE_FROGLIGHT:WAXED_CUT_COPPER;
            place(w,new BlockPos(x,102,-2827),b.defaultBlockState());
        }
        if(shown>=0&&n>shown){
            BlockPos k=new BlockPos(TAPS[n-1],103,-2827);
            w.playSound(null,k,SoundEvents.COPPER_BULB_TURN_ON,SoundSource.BLOCKS,.56f,.76f+.11f*n);
            w.sendParticles(ParticleTypes.CLOUD,k.getX()+.5,103.12,k.getZ()+.5,5,.12,.08,.08,.018);
        }
        if(catchable&&!lit)w.playSound(null,END,SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,.76f,1.4f);
        place(w,ICE.above(2),(done?SHROOMLIGHT:catchable?SEA_LANTERN:WAXED_CUT_COPPER).defaultBlockState());
        if(rpm==null)place(w,START,lever(Direction.WEST,left>0||done));
        shown=n;lit=catchable;
    }
    private static void hint(ServerPlayer p,String text){
        p.displayClientMessage(Component.literal(text),true);
    }
    private void send(ServerLevel w,ServerPlayer p){
        int left=WINDOW+travel(fw.trials.Returns.round(w,fw.trials.Dungeon.GLASS));
        Nocturne.set(w,OBJ,"purge",left);
        display(w,left,false);
        hint(p,"Пар пошёл по меди · открой клапан у белой лампы");
    }
    static void rearm(ServerLevel w){
        if(w.getBlockEntity(ICE) instanceof BarrelBlockEntity bin){
            fw.trials.Restock.stow(w,ICE,bin);
            w.setBlock(ICE,PACKED_ICE.defaultBlockState(),18);
        }
        active.put(w,new SteamLine(w));
    }
    private void open(ServerLevel w,ServerPlayer p){
        if(!w.getBlockState(ICE).is(PACKED_ICE))return;
        place(w,ICE,BARREL.defaultBlockState().setValue(BarrelBlock.FACING,Direction.EAST));
        if(!(w.getBlockEntity(ICE) instanceof BarrelBlockEntity bin))return;
        if(!fw.trials.Restock.reveal(w,ICE,bin,fw.trials.Dungeon.GLASS)){
        bin.setItem(11,new ItemStack(Items.GOLDEN_APPLE,1));
        bin.setItem(13,new ItemStack(Items.GOLDEN_CARROT,6));
        bin.setItem(15,new ItemStack(Items.ARROW,16));
        bin.setChanged();
        }
        fw.trials.Returns.discovery(fw.trials.Dungeon.GLASS,p);
        Nocturne.set(w,OBJ,"drain",1);
        Nocturne.set(w,OBJ,"purge",0);
        place(w,END,lever(Direction.EAST,true));
        display(w,0,true);
        w.playSound(null,ICE,SoundEvents.GLASS_BREAK,SoundSource.BLOCKS,.8f,.77f);
        w.sendParticles(ParticleTypes.CLOUD,2096.1,104.46,-2826.5,16,.22,.46,.28,.044);
        hint(p,"Сброс завершён · тайник оттаял, сопло безопасно");
    }
    private static void click(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        BlockPos at=e.getPos();
        if(!at.equals(START)&&!at.equals(END))return;
        ServerLevel w=p.serverLevel();
        if(w!=w.getServer().overworld()||!present(w))return;
        SteamLine line=active.computeIfAbsent(w,SteamLine::new);
        if(e.getHand()==InteractionHand.MAIN_HAND&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()
            &&p.getTags().contains("aurora_init")&&p.canInteractWithBlock(at,0)){
            Vec3 eye=p.getEyePosition(),dir=e.getHitVec().getLocation().subtract(eye);
            BlockHitResult pick=w.clip(new ClipContext(eye,eye.add(dir).add(dir.normalize().scale(.012)),
                ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
            if(pick.getType()==HitResult.Type.BLOCK&&pick.getBlockPos().equals(at)){
                int left=Nocturne.get(w,OBJ,"purge");
                if(Nocturne.get(w,OBJ,"drain")==1)hint(p,"Сопло перекрыто · запас кочегара оттаял");
                else if(Nocturne.get(w,OBJ,"heat")!=1)hint(p,"В трубе холодно · разожги котёл");
                else if(at.equals(END)){
                    if(receive(left))line.open(w,p);
                    else hint(p,left==0?"Пусти пар с другого конца медной линии":"Дождись белого света");
                }else if(left>0)hint(p,"Приёмный клапан на другом конце линии");
                else if(line.rpm!=null){
                    line.winding=p.getUUID();line.expire=w.getGameTime()+14;
                    e.setUseItem(TriState.FALSE);
                    return;
                }else line.send(w,p);
            }
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.CONSUME);
    }
    private static void tick(LevelTickEvent.Post e){
        if(!(e.getLevel() instanceof ServerLevel w)||w!=w.getServer().overworld()||w.players().isEmpty())return;
        if(!w.hasChunkAt(DRIVE)||!w.hasChunkAt(ICE))return;
        SteamLine line=active.get(w);
        if(line==null){
            if(w.getGameTime()%10!=0||!present(w))return;
            line=active.computeIfAbsent(w,SteamLine::new);
        }
        line.run(w);
    }
    private void run(ServerLevel w){
        if(Nocturne.get(w,OBJ,"drain")==1)return;
        int left=Nocturne.get(w,OBJ,"purge");
        if(winding!=null){
            var p=w.getServer().getPlayerList().getPlayer(winding);
            if(w.getGameTime()>expire||p==null||p.level()!=w||!p.isAlive()||p.isSpectator()
                ||!p.canInteractWithBlock(START,0)||left>0)winding=null;
            else try{
                var shaft=w.getBlockEntity(DRIVE.above(2));
                if(shaft!=null&&Math.abs(((Number)rpm.invoke(shaft)).doubleValue())>.01){
                    winding=null;send(w,p);
                }
            }catch(RuntimeException|ReflectiveOperationException ex){
                winding=null;manual(w);
            }
        }
        if(left<=0)return;
        Nocturne.set(w,OBJ,"purge",--left);
        display(w,left,false);
        if(left==0)w.playSound(null,END,SoundEvents.FIRE_EXTINGUISH,SoundSource.BLOCKS,.75f,.63f);
        else if(receive(left)&&left%20==0)w.sendParticles(ParticleTypes.CLOUD,2096.16,105.5,-2826.5,3,.12,.16,.12,.035);
    }
}
