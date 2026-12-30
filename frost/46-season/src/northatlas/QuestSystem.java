package northatlas;

import groundwork.QuestBridge;
import groundwork.TailorBridge;
import net.minecraft.world.entity.player.Player;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemSmeltedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class QuestSystem {
    static final BlockPos FIRE=new BlockPos(1653,65,-1571);
    private record Session(int id,int npc,int until){}
    private static final Map<ServerPlayer,Session> CHATS=new WeakHashMap<>();
    private static final Map<ServerPlayer,QuestPackets.State> SENT=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> LAST_ACTION=new WeakHashMap<>();

    static void install(IEventBus game){
        QuestBridge.merchantConversation=(p,e)->{
            if(!SkillData.active(p)||!inReach(p,e))return false;
            AtlasMod.discover(p,e,true);
            return openConversation(p,e,0);
        };
        TailorBridge.upgradeAllowed=p->QuestLedger.of(p).page(p).phase[QuestDef.HAUL]==2;
        QuestBridge.luckyOpened=p->{Season.lucky(p);bump(p,QuestDef.FIRST_LOOT,1,3);sableOuting(p,3);};
        game.addListener(EventPriority.LOWEST,QuestSystem::mineForSable);
        QuestBridge.crowTrade=p->flag(p,QuestDef.CROW_TRADE,1);
        QuestBridge.bathSat=p->{if((marks(p,QuestDef.BATH)&3)==3)flag(p,QuestDef.BATH,4);};
        game.addListener(EventPriority.LOWEST,QuestSystem::fish);
        game.addListener(QuestSystem::smelt);
        game.addListener(EventPriority.HIGH,QuestSystem::fuel);
    }
    static int npcOf(Entity e){
        if(e==null)return -1;
        if(QuestBridge.merchantTarget(e))return 0;
        var site=Sites.match(e);
        if(site!=null)return site.ordinal();
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("luckygroundwork:crow_counter")?2:-1;
    }
    static boolean talk(ServerPlayer p,Entity e,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND||!SkillData.active(p)||!inReach(p,e))return false;
        int npc=npcOf(e);
        if(p.isShiftKeyDown()&&npc!=Sites.SABLE.ordinal())return false;
        if(npc<=0)return false; // The shop handler owns both hand variants for merchants.
        if(npc==Sites.CROW.ordinal()&&QuestBridge.acceptsCrowPayment(p.getMainHandItem()))return false;
        return openConversation(p,e,npc);
    }
    private static boolean openConversation(ServerPlayer p,Entity e,int npc){
        var old=CHATS.get(p);
        if(old!=null&&old.id()==e.getId()&&old.until()-2396>p.tickCount)return true;
        CHATS.put(p,new Session(e.getId(),npc,p.tickCount+2400));
        if(npc==Sites.SABLE.ordinal())TailorBridge.converse(p,e);
        var db=QuestLedger.of(p);var page=db.page(p);
        if(page.remember(npc,1+npc))db.setDirty();
        int q=preferred(p,page,npc);
        if(q>=0&&page.remember(npc,code(q,0)))db.setDirty();
        sync(p,true);QuestPackets.open(p,npc,e.getId());return true;
    }
    private static boolean inReach(ServerPlayer p,Entity e){
        return e!=null&&e.isAlive()&&e.level()==p.level()&&p.distanceToSqr(e)<=36&&p.hasLineOfSight(e);
    }
    static void choose(ServerPlayer p,QuestPackets.Choose click){
        if(click.action()<0||click.action()>7||p.containerMenu!=p.inventoryMenu)return;
        var chat=CHATS.get(p);
        if(chat==null||p.tickCount>=chat.until()||!SkillData.active(p)||chat.id()!=click.entity()||chat.npc()!=click.npc())return;
        var entity=p.serverLevel().getEntity(chat.id());
        if(!inReach(p,entity)||npcOf(entity)!=chat.npc())return;
        if(LAST_ACTION.getOrDefault(p,-30)+3>p.tickCount)return;
        LAST_ACTION.put(p,p.tickCount);
        if(chat.npc()==Sites.SABLE.ordinal())TailorBridge.converse(p,entity);
        if(chat.npc()==5&&(click.action()==2||click.action()==5)){
            CHATS.remove(p);TailorBridge.service(p,entity,click.action()==5);return;
        }
        if(chat.npc()==5&&(click.action()==6||click.action()==7)){
            var db=QuestLedger.of(p);var page=db.page(p);int option=click.quest();
            if(option<1||option>3)return;
            if(click.action()==6&&page.phase[QuestDef.SEAM]==1&&page.marks[QuestDef.SEAM]==0){
                if(option==3){page.marks[QuestDef.SEAM]=1;TailorBridge.stitch(p,entity);}
                else page.remember(5,69+option);
                db.setDirty();sync(p,true);
            }
            if(click.action()==7&&page.phase[QuestDef.HAUL]==1&&page.haulRoute==0&&TailorBridge.hasBackpack(p)){
                page.haulRoute=option;page.haulBaseline=haulLoad(p,option);
                page.remember(5,74+option);db.setDirty();sync(p,true);
            }
            return;
        }
        if(click.action()==2){
            if(chat.npc()!=0&&chat.npc()!=4)return;
            CHATS.remove(p);QuestBridge.service(p,chat.npc(),entity);return;
        }
        if(click.action()==4){
            if(chat.npc()>=1&&chat.npc()<=3){
                var db=QuestLedger.of(p);
                if(db.page(p).remember(chat.npc(),64+chat.npc()))db.setDirty();
                sync(p,true);
            }
            return;
        }
        int q=click.quest();if(q<0||q>=QuestDef.ALL.length)return;
        var def=QuestDef.ALL[q];if(def.npc()!=chat.npc())return;
        var db=QuestLedger.of(p);var page=db.page(p);
        int state=state(p,page,q);
        if(click.action()==3){
            if(state!=QuestPackets.LOCKED&&page.remember(def.npc(),code(q,0)))db.setDirty();
        }else if(click.action()==0&&state==QuestPackets.AVAILABLE){
            page.phase[q]=1;page.marks[q]=0;db.setDirty();
        }else if(click.action()==1&&state==QuestPackets.READY){
            if(!finish(p,page,q)){sync(p,true);return;}
            page.phase[q]=2;db.setDirty();
            if(q==QuestDef.SEAM)TailorBridge.stitch(p,entity);

        }
        sync(p,true);
    }
    static void tick(ServerPlayer p){
        if(!SkillData.active(p))return;
        if(p.tickCount%5==0&&doing(p,QuestDef.BEAVER)){
            int entrance=QuestBridge.beaverEntrance(p);
            if(entrance>=0&&entrance<3)flag(p,QuestDef.BEAVER,1<<entrance);
        }
        if(p.tickCount%20==0)sync(p,false);
    }
    private static void sableOuting(ServerPlayer p,int route){
        if(!doing(p,QuestDef.HAUL)||!TailorBridge.hasBackpack(p))return;
        long dx=(long)p.getBlockX()-Sites.SABLE.x,dz=(long)p.getBlockZ()-Sites.SABLE.z;
        if(dx*dx+dz*dz<48*48)return;
        if(QuestLedger.of(p).page(p).haulRoute==route)flag(p,QuestDef.HAUL,1);
    }
    private static void mineForSable(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e){
        if(e.isCanceled()||!(e.getPlayer() instanceof ServerPlayer p)||!e.getState().getBlock().builtInRegistryHolder().key().location().getPath().endsWith("_ore"))return;
        sableOuting(p,1);
    }
    private static int haulLoad(ServerPlayer p,int route){
        return TailorBridge.backpackMatching(p,s->switch(route){
            case 1->s.is(Items.RAW_IRON)||s.is(Items.RAW_COPPER)||s.is(Items.RAW_GOLD)||s.is(Items.COAL)||s.is(Items.DIAMOND)||s.is(Items.EMERALD)||s.is(Items.REDSTONE)||s.is(Items.LAPIS_LAZULI);
            case 2->fishBit(s)!=0;
            case 3->s.is(Items.BREAD)||s.is(Items.AMETHYST_SHARD)||s.is(Items.IRON_INGOT)||s.is(Items.COOKED_BEEF)||s.is(Items.GOLDEN_APPLE)||s.is(Items.GOLD_NUGGET)||s.is(Items.GOLD_INGOT)||s.is(Items.DIAMOND);
            default->false;
        });
    }
    private static boolean doing(ServerPlayer p,int q){return SkillData.active(p)&&QuestLedger.of(p).page(p).phase[q]==1;}
    private static int marks(ServerPlayer p,int q){return QuestLedger.of(p).page(p).marks[q];}
    private static void flag(ServerPlayer p,int q,int bit){
        if(!doing(p,q))return;
        var db=QuestLedger.of(p);var page=db.page(p);
        if((page.marks[q]&bit)==bit)return;
        page.marks[q]|=bit;db.setDirty();sync(p,false);
    }
    private static void bump(ServerPlayer p,int q,int n,int max){
        if(!doing(p,q))return;
        var db=QuestLedger.of(p);var page=db.page(p);
        int before=page.marks[q];page.marks[q]=Math.min(max,before+n);
        if(before!=page.marks[q]){db.setDirty();sync(p,false);}
    }
    private static void fish(ItemFishedEvent e){
        if(e.isCanceled()||!(e.getEntity() instanceof ServerPlayer p)||!SkillData.active(p))return;
        int mask=0,count=0;
        for(var stack:e.getDrops()){
            int bit=fishBit(stack);
            if(bit!=0){mask|=bit;count+=stack.getCount();}
        }
        if(count==0)return;
        sableOuting(p,2);
        if(QuestBridge.isPier(e.getHookEntity().blockPosition())&&Math.abs(e.getHookEntity().getY()-62.8)<=1.2){
            bump(p,QuestDef.PIER,count,3);if((mask&3)!=0)flag(p,QuestDef.DINNER,mask&3);
        }
        flag(p,QuestDef.VARIETY,mask);
    }
    private static int fishBit(ItemStack s){
        return s.is(Items.COD)?1:s.is(Items.SALMON)?2:s.is(Items.TROPICAL_FISH)?4:s.is(Items.PUFFERFISH)?8:0;
    }
    private static void smelt(ItemSmeltedEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!doing(p,QuestDef.DINNER))return;
        int bit=e.getSmelting().is(Items.COOKED_COD)?1:e.getSmelting().is(Items.COOKED_SALMON)?2:0;
        if((marks(p,QuestDef.DINNER)&bit)!=0)flag(p,QuestDef.DINNER,bit<<2);
    }
    private static void fuel(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getPos().equals(FIRE)||!doing(p,QuestDef.BATH))return;
        var held=p.getItemInHand(e.getHand());
        int bit=held.is(Items.COAL)?1:held.is(Items.SPRUCE_LOG)?2:0;
        if(bit==0)return;
        var block=p.serverLevel().getBlockState(FIRE);if(!block.is(Blocks.CAMPFIRE))return;
        e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
        if((marks(p,QuestDef.BATH)&bit)!=0)return;
        held.shrink(1);flag(p,QuestDef.BATH,bit);
        if(!block.getValue(CampfireBlock.LIT))p.serverLevel().setBlockAndUpdate(FIRE,block.setValue(CampfireBlock.LIT,true));
        p.serverLevel().playSound(null,FIRE,SoundEvents.CAMPFIRE_CRACKLE,SoundSource.BLOCKS,.8f,1f);
        p.displayClientMessage(Component.literal((marks(p,QuestDef.BATH)&3)==3?"Очаг растоплен. Присядь на лавку.":"Топливо добавлено."),true);
    }
    private static boolean has(ServerPlayer p,Item item){return p.getInventory().contains(new ItemStack(item));}
    private static void take(ServerPlayer p,Item item){
        var inv=p.getInventory();
        var plain=new ItemStack(item);
        for(int i=0;i<inv.getContainerSize();i++)if(ItemStack.isSameItemSameComponents(inv.getItem(i),plain)){
            inv.getItem(i).shrink(1);inv.setChanged();return;
        }
        throw new IllegalStateException("Validated quest ingredient no longer present");
    }
    private static Item dinnerFish(ServerPlayer p,int n){
        if((n&4)!=0&&has(p,Items.COOKED_COD))return Items.COOKED_COD;
        return (n&8)!=0&&has(p,Items.COOKED_SALMON)?Items.COOKED_SALMON:null;
    }
    private static final Item[][] ERRANDS={{Items.SPRUCE_SAPLING,Items.SNOWBALL},{Items.LANTERN,Items.CHAIN},
        {Items.SWEET_BERRIES,Items.GLASS_BOTTLE},{Items.SPRUCE_FENCE,Items.COPPER_INGOT}};
    private static int progress(ServerPlayer p,QuestLedger.Page page,int q){
        var d=QuestDef.ALL[q];
        if(page.phase[q]==2)return d.target();
        if(page.phase[q]==0)return 0;
        if(q>=10){int v=0;for(Item it:ERRANDS[q-10])if(has(p,it))v++;return v;}
        int m=page.marks[q];
        return switch(q){
            case QuestDef.DINNER-> (m&3)==0?0:(m&12)==0?1: dinnerFish(p,m)!=null&&has(p,Items.BREAD)?3:2;
            case QuestDef.BATH,QuestDef.BEAVER->Integer.bitCount(m&7);
            case QuestDef.VARIETY->Math.min(3,Integer.bitCount(m&15));
            case QuestDef.HAUL-> (m&1)==0?0:TailorBridge.hasBackpack(p)&&haulLoad(p,page.haulRoute)>page.haulBaseline?2:1;
            case QuestDef.CROW_SHINY->(has(p,Items.AMETHYST_SHARD)?1:0)+(has(p,Items.GOLD_NUGGET)?1:0)+(has(p,Items.GLOW_INK_SAC)?1:0);
            default->Math.min(d.target(),m);
        };
    }
    private static int state(ServerPlayer p,QuestLedger.Page page,int q){
        if(q==QuestDef.HAUL&&page.phase[q]==0&&!TailorBridge.hasBackpack(p))return QuestPackets.LOCKED;
        return state(page,q,progress(p,page,q));
    }
    private static int state(QuestLedger.Page page,int q,int progress){
        if(page.phase[q]==2)return QuestPackets.COMPLETE;
        if(page.phase[q]==1)return progress>=QuestDef.ALL[q].target()?QuestPackets.READY:QuestPackets.ACTIVE;
        int req=QuestDef.ALL[q].requires();
        return req>=0&&page.phase[req]!=2?QuestPackets.LOCKED:QuestPackets.AVAILABLE;
    }
    private static int code(int quest,int stage){return 16+quest*4+stage+(quest>=12?16:0);}
    private static int preferred(ServerPlayer p,QuestLedger.Page page,int npc){
        int best=-1,priority=-1;
        for(int i=0;i<QuestDef.ALL.length;i++)if(QuestDef.ALL[i].npc()==npc){
            int s=state(p,page,i),rank=switch(s){case 2->4;case 0->3;case 1->2;case 4->1;default->0;};
            if(rank>priority){best=i;priority=rank;}
        }
        return best;
    }
    static void sync(ServerPlayer p,boolean force){
        var db=QuestLedger.of(p);var page=db.page(p);int n=QuestDef.ALL.length;
        if(force)reconcile(p,db,page);
        int[] states=new int[n], progress=new int[n];
        for(int i=0;i<n;i++){
            progress[i]=progress(p,page,i);states[i]=i==QuestDef.HAUL&&page.phase[i]==0&&!TailorBridge.hasBackpack(p)?QuestPackets.LOCKED:state(page,i,progress[i]);
            if(page.phase[i]==0)continue;
            int npc=QuestDef.ALL[i].npc();
            boolean changed=page.remember(npc,1+npc)|page.remember(npc,code(i,0))|page.remember(npc,code(i,1));
            if(states[i]==QuestPackets.READY||states[i]==QuestPackets.COMPLETE)changed|=page.remember(npc,code(i,2));
            if(states[i]==QuestPackets.COMPLETE)changed|=page.remember(npc,code(i,3));
            if(changed)db.setDirty();
        }
        var snapshot=page.history.clone();
        var old=SENT.get(p);
        if(!force&&old!=null&&Arrays.equals(old.states(),states)&&Arrays.equals(old.progress(),progress)&&Arrays.deepEquals(old.history(),snapshot)&&old.haulRoute()==page.haulRoute)return;
        var next=new QuestPackets.State(states,progress,snapshot,page.haulRoute);
        SENT.put(p,next);QuestPackets.send(p,next);
    }
    private static final String RECEIPTS="frostwar_quest_receipts_v1";

    // A player's inventory may have reached disk before the world's SavedData files.
    // Reconcile completion and point entries by stable ID, never by replaying the delivery.
    private static void reconcile(ServerPlayer p,QuestLedger ledger,QuestLedger.Page page){
        var receipts=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(RECEIPTS);
        var skills=SkillData.of(p);var player=skills.player(p);boolean changed=false;
        for(int q=0;q<QuestDef.ALL.length;q++){
            var d=QuestDef.ALL[q];
            if(page.phase[q]!=2&&!receipts.getBoolean(d.id())&&!player.quests.contains(d.id()))continue;
            if(page.phase[q]!=2){page.phase[q]=2;ledger.setDirty();}
            changed|=skills.recordQuest(player,d);
        }
        if(changed)SkillPackets.send(p,0);
    }
    private static boolean finish(ServerPlayer p,QuestLedger.Page page,int q){
        var d=QuestDef.ALL[q];var skills=SkillData.of(p);var player=skills.player(p);
        var root=p.getPersistentData();
        var persist=root.getCompound(Player.PERSISTED_NBT_TAG);
        var receipts=persist.getCompound(RECEIPTS);
        if(receipts.getBoolean(d.id())||player.quests.contains(d.id()))return true;
        var inv=p.getInventory();var backup=new ItemStack[inv.getContainerSize()];
        for(int i=0;i<backup.length;i++)backup[i]=inv.getItem(i).copy();
        boolean saved=false;
        try{
            if(!deliver(p,page,q))return false;
            receipts.putBoolean(d.id(),true);
            persist.put(RECEIPTS,receipts);
            root.put(Player.PERSISTED_NBT_TAG,persist);
            QuestBridge.persistReward(p);
            saved=true;
        }catch(java.io.IOException ex){
            com.mojang.logging.LogUtils.getLogger().error("Quest hand-in not saved",ex);
            p.displayClientMessage(Component.literal("Не удалось сохранить награду. Попробуй позже."),true);
            return false;
        }finally{
            if(!saved){
                receipts.remove(d.id());
                for(int i=0;i<backup.length;i++)inv.setItem(i,backup[i]);
            }
            inv.setChanged();p.containerMenu.broadcastChanges();
        }
        if(skills.recordQuest(player,d))SkillPackets.send(p,0);
        return true;
    }
    private static boolean deliver(ServerPlayer p,QuestLedger.Page page,int q){
        if(q>=10){
            for(Item it:ERRANDS[q-10])if(!has(p,it))return false;
            for(Item it:ERRANDS[q-10])take(p,it);
            return true;
        }
        // Point values never replace the four original item hand-ins.
        if(q!=QuestDef.DINNER&&q!=QuestDef.CROW_TRADE&&q!=QuestDef.SEAM&&q!=QuestDef.PIER){
            if(q==QuestDef.CROW_SHINY){take(p,Items.AMETHYST_SHARD);take(p,Items.GOLD_NUGGET);take(p,Items.GLOW_INK_SAC);}
            return true;
        }
        var inv=p.getInventory();
        List<ItemStack> rewards;
        if(q==QuestDef.DINNER){
            var fish=dinnerFish(p,page.marks[q]);if(fish==null||!has(p,Items.BREAD))return false;
            take(p,fish);take(p,Items.BREAD);
            rewards=List.of(new ItemStack(Items.GOLDEN_APPLE),new ItemStack(Items.COOKED_BEEF,4));
        }else if(q==QuestDef.CROW_TRADE){
            rewards=List.of(new ItemStack(Items.SPYGLASS));
        }else if(q==QuestDef.SEAM){
            rewards=List.of(new ItemStack(Items.LEATHER,3),new ItemStack(Items.STRING,4));
        }else if(q==QuestDef.PIER){
            var rod=new ItemStack(Items.FISHING_ROD);rod.set(DataComponents.CUSTOM_NAME,Component.literal("Северный клёв"));
            var enchant=p.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            rod.enchant(enchant.getHolderOrThrow(Enchantments.LURE),2);
            rod.enchant(enchant.getHolderOrThrow(Enchantments.UNBREAKING),2);
            rewards=List.of(rod);
        }else return false;
        for(var stack:rewards){
            inv.add(stack);
            if(!stack.isEmpty()){
                p.displayClientMessage(Component.literal("Освободи место в инвентаре, чтобы забрать награду."),true);return false;
            }
        }
        return true;
    }
}
