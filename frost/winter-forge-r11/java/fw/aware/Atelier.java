package fw.aware;

import static fw.aware.NorthArms.*;
import java.util.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The work order is private to one player. Completion rechecks every precondition on the server thread. */
@EventBusSubscriber(modid="frosteye")
public final class Atelier {
    static final int BOOK=1<<12,CRAFTED=1<<13,AWAKE=1<<14,CARRY=1<<15,INGOTS=1<<16,CRYSTAL=1<<17,
        CATALYST=1<<18,GEMS=1<<19,SUN=1<<20,SPACE=1<<21,TABLE=1<<22,PARTIAL=1<<23;
    static final int FORGE=1,AWAKEN=2,REPLACE=3,LENGTH=40;
    static final String[] NOTES={"","Подойди к кузнечному столу","Дождись выхода из боя","Сначала прочитай книгу",
        "Изучи больше разных навыков","Это оружие уже выковано","Не хватает материалов","Освободи место в инвентаре",
        "Принеси выкованное оружие","Не хватает рангов специализации","Оружие уже пробуждено","Оружие при тебе",
        "Работа прервана. Материалы у тебя","Оружие выковано","Оружие пробуждено","Клеймо обновлено",
        "Не удалось создать оружие. Материалы у тебя","Ковка уже идёт"};
    static final Map<ServerPlayer,Session> visits=new WeakHashMap<>();
    static final Map<ServerPlayer,int[]> limits=new WeakHashMap<>();
    static final class Session{
        int ticket,index,kind,left;
        final BlockPos station;final ServerLevel level;int end;
        Session(ServerPlayer p,BlockPos pos,int i){
            station=pos==null?null:pos.immutable();level=p.serverLevel();index=i;roll(p);
        }
        void roll(ServerPlayer p){end=p.tickCount+2400;ticket=1+p.getRandom().nextInt(Integer.MAX_VALUE-1);}
    }
    static boolean allow(ServerPlayer p){
        int[] burst=limits.computeIfAbsent(p,k->new int[]{p.tickCount,0});
        if(burst[0]!=p.tickCount){burst[0]=p.tickCount;burst[1]=0;}
        return ++burst[1]<=5;
    }
    static boolean near(ServerPlayer p,BlockPos pos){
        if(pos==null||!Workshop.nearby(p,pos)||!p.level().getBlockState(pos).is(Blocks.SMITHING_TABLE))return false;
        var hit=p.level().clip(new ClipContext(p.getEyePosition(),pos.getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos);
    }
    static boolean free(ServerPlayer p){
        return p.isAlive()&&!p.isSpectator()&&Mastery.free(p)&&!Magic.locked(p)&&NightGear.lock(p)<=0&&!p.isUsingItem()&&
            p.inventoryMenu.getCarried().isEmpty();
    }
    static void guide(ServerPlayer p,int chapter){
        var b=Chapters.owner(chapter);if(b==null)return;
        var a=plan(b.number());
        var line=net.minecraft.network.chat.Component.literal("Открыта специализация «"+b.name()+"»\nЧертёж  ·  ").withColor(0xe4c181)
            .append(net.minecraft.network.chat.Component.literal(a.name()).withColor(a.color()))
            .append(net.minecraft.network.chat.Component.literal("  ›").withColor(0xa6c8df));
        p.sendSystemMessage(line.withStyle(style->style
            .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,"/frostforge "+a.id()))
            .withHoverEvent(new net.minecraft.network.chat.HoverEvent(net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT,
                net.minecraft.network.chat.Component.literal("Посмотреть чертёж. Для ковки изучи "+a.need()+" навыка из "+b.nodes().length+" и подойди к кузнечному столу.")))));
    }
    static int open(ServerPlayer p,int i,BlockPos table){
        if(p.isRemoved()||p.isSpectator()||p.containerMenu!=p.inventoryMenu)return 0;
        if(i<=0||i>21){
            i=primary(id(p.getMainHandItem()));
            if(i==0)i=primary(id(p.getOffhandItem()));
            if(i==0)for(var a:plans)if(Codex.known(p,a.book().id())&&!ledger(p).hasUUID(a.key())){i=a.id();break;}
        }
        if(table==null&&p.pick(5,1,false) instanceof BlockHitResult h&&near(p,h.getBlockPos()))table=h.getBlockPos();
        var v=new Session(p,table,Math.max(1,i));visits.put(p,v);page(p,v,0);return 1;
    }
    @SubscribeEvent public static void register(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("frostforge").executes(c->open(c.getSource().getPlayerOrException(),0,null))
            .then(Commands.argument("class",IntegerArgumentType.integer(1,21)).executes(c->
                open(c.getSource().getPlayerOrException(),IntegerArgumentType.getInteger(c,"class"),null))));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void table(PlayerInteractEvent.RightClickBlock e){
        if(e.getHand()!=InteractionHand.MAIN_HAND||!e.getEntity().isShiftKeyDown()||!e.getItemStack().isEmpty()||
            !e.getLevel().getBlockState(e.getPos()).is(Blocks.SMITHING_TABLE)||e.getEntity().isSpectator())return;
        if(e.getEntity() instanceof ServerPlayer p){
            if(!near(p,e.getPos()))return;
            open(p,0,e.getPos());
        }
        e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
    }
    static ItemStack find(ServerPlayer p,int i){
        var inv=p.getInventory();
        for(int j=0;j<inv.getContainerSize();j++){
            var stack=inv.getItem(j);
            if(stamped(p,stack,i))return stack;
        }
        return ItemStack.EMPTY;
    }
    static boolean space(ServerPlayer p,int i){
        int n=i==11?2:1;
        for(var s:p.getInventory().items)if(s.isEmpty()&&--n==0)return true;
        return false;
    }
    static boolean test(int bits,int flag){return (bits&flag)==flag;}
    static int known(int bits){return bits&63;}
    static int ranks(int bits){return (bits>>6)&63;}
    static int flags(ServerPlayer p,Plan a,boolean table){
        int count=0,ranks=0;
        for(var n:a.book().nodes()){
            int k=Math.clamp(Chapters.rankOf(p,n.id()),0,n.cost().length);
            ranks+=k;if(k>0)count++;
        }
        var l=ledger(p);
        boolean x=!find(p,a.id()).isEmpty(),y=a.id()!=11||!find(p,NOON).isEmpty();
        return count|(ranks<<6)|(Codex.known(p,a.book().id())?BOOK:0)|(l.hasUUID(a.key())?CRAFTED:0)|
            (l.getBoolean("aw."+a.key())?AWAKE:0)|(x&&y?CARRY:0)|(a.id()==11&&x!=y?PARTIAL:0)|
            (Workshop.needs(p,Items.IRON_INGOT,a.iron(),false)?INGOTS:0)|(Workshop.needs(p,Items.AMETHYST_SHARD,a.shards(),false)?CRYSTAL:0)|
            (Workshop.needs(p,a.focus(),a.count(),false)?CATALYST:0)|(Workshop.needs(p,Items.DIAMOND,a.diamonds(),false)?GEMS:0)|
            (Workshop.needs(p,Items.GOLD_INGOT,a.gold(),false)?SUN:0)|(space(p,a.id())?SPACE:0)|(table?TABLE:0);
    }
    static int reason(Plan a,int bits,int op){
        if(!test(bits,BOOK))return 3;
        if(known(bits)<a.need())return 4;
        if(op==AWAKEN){
            if(test(bits,AWAKE))return 10;
            if(!test(bits,CARRY|CRAFTED))return 8;
            if(a.training(known(bits),ranks(bits))<2)return 9;
            if(!test(bits,GEMS|SUN|CRYSTAL))return 6;
        }else{
            if(op==FORGE&&test(bits,CRAFTED))return 5;
            if(op==REPLACE&&(!test(bits,CRAFTED)||test(bits,CARRY)))return 11;
            if(!test(bits,SPACE))return 7;
            if(!test(bits,INGOTS|CRYSTAL|CATALYST))return 6;
        }
        return test(bits,TABLE)?0:1;
    }
    static void page(ServerPlayer p,Session v,int note){
        boolean table=v.level==p.serverLevel()&&near(p,v.station);
        int[] cells=new int[21];for(var a:plans)cells[a.id()-1]=flags(p,a,table);
        ForgeWire.send(p,new ForgeWire.Page(v.ticket,v.index,v.kind,note,v.left,cells));
    }
    static void refresh(ServerPlayer p,int i,int ticket){
        var v=visits.get(p);
        if(v==null||v.ticket!=ticket||v.kind!=0||i<1||i>21)return;
        v.index=i;v.end=p.tickCount+2400;page(p,v,0);
    }
    static void close(ServerPlayer p,int ticket){
        var v=visits.get(p);if(v!=null&&v.ticket==ticket)visits.remove(p);
    }
    static void begin(ServerPlayer p,int i,int op,int ticket){
        var v=visits.get(p);
        if(v==null||v.ticket!=ticket||v.kind!=0||i<1||i>21||op<1||op>3)return;
        v.index=i;var a=plan(i);
        int why=reason(a,flags(p,a,v.level==p.serverLevel()&&near(p,v.station)),op);
        if(why==0&&!free(p))why=2;
        if(why!=0){page(p,v,why);return;}
        v.kind=op;v.left=LENGTH;v.end=p.tickCount+2400;
        page(p,v,0);strike(p,v,false);
    }
    static void strike(ServerPlayer p,Session v,boolean done){
        var at=v.station.getCenter().add(0,.63,0);
        p.level().playSound(null,v.station,done?SoundEvents.AMETHYST_BLOCK_CHIME:SoundEvents.ANVIL_USE,SoundSource.BLOCKS,
            done?.85f:.26f,done?1.12f:.86f+(LENGTH-v.left)*.009f);
        ForgeWire.fx(p,null,v.index,done?2:1,v.kind,done?42:16,at,at.add(0,1.35,0));
    }
    static int finish(ServerPlayer p,Session v){
        int i=v.index,op=v.kind;var a=plan(i);
        if(v.level!=p.serverLevel()||!near(p,v.station)||!free(p)||reason(a,flags(p,a,true),op)!=0)return 12;
        var l=ledger(p);boolean awake=op==AWAKEN||l.getBoolean("aw."+a.key());
        var serial=op==AWAKEN?l.getUUID(a.key()):UUID.randomUUID();
        List<ItemStack> originals=new ArrayList<>(2),output=new ArrayList<>(2);
        try{
            for(int raw:i==11?new int[]{11,NOON}:new int[]{i}){
                if(op==AWAKEN)originals.add(find(p,raw));
                var s=op==AWAKEN?originals.getLast().copy():create(p,raw,serial);
                if(id(s)!=raw||s.getCount()!=1)return 16;
                if(awake)awaken(s);output.add(s);
            }
        }catch(RuntimeException failure){
            com.mojang.logging.LogUtils.getLogger().error("Winter forge failed before consuming any materials",failure);return 16;
        }
        // Every ingredient is a distinct registry entry. All checks and construction precede payment.
        Workshop.needs(p,Items.AMETHYST_SHARD,a.shards(),true);
        if(op==AWAKEN){
            Workshop.needs(p,Items.DIAMOND,a.diamonds(),true);Workshop.needs(p,Items.GOLD_INGOT,a.gold(),true);
            for(int k=0;k<output.size();k++)originals.get(k).applyComponents(output.get(k).getComponentsPatch());
        }else{
            Workshop.needs(p,Items.IRON_INGOT,a.iron(),true);Workshop.needs(p,a.focus(),a.count(),true);
            for(var s:output)p.getInventory().setItem(p.getInventory().getFreeSlot(),s);
        }
        l.putUUID(a.key(),serial);l.putBoolean("aw."+a.key(),awake);
        p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();strike(p,v,true);
        return 12+op;
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var v=visits.get(p);if(v==null)return;
        if(p.isRemoved()||!p.isAlive()||p.tickCount>v.end||p.serverLevel()!=v.level||p.containerMenu!=p.inventoryMenu){visits.remove(p);return;}
        if(v.kind==0)return;
        int note=0;
        if(!free(p)||!near(p,v.station))note=12;
        else if(--v.left<=0)note=finish(p,v);
        else if(v.left%13==0)strike(p,v,false);
        if(note>0){v.kind=0;v.left=0;v.roll(p);page(p,v,note);}
    }
    @SubscribeEvent public static void bye(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p){visits.remove(p);limits.remove(p);}
    }
}
