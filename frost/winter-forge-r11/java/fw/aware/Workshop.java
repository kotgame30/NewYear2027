package fw.aware;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import northatlas.AtlasPoints;
import static fw.aware.Chapters.*;
import static fw.aware.Mastery.*;
import static fw.aware.Alchemy.data;
import static fw.aware.Alchemy.plain;
import java.util.*;

@EventBusSubscriber(modid="frosteye")
public final class Workshop {
    private static final String HEART="frosteye.heart.",SEDIMENT="frosteye.amber.";
    record Task(int id,int variant,BlockPos at,Block block,ItemStack a,ItemStack b,int ticks,long end) {}
    static final Map<ServerPlayer,Task> work=new IdentityHashMap<>();
    static boolean busy(ServerPlayer p){return work.containsKey(p);}
    static void forget(ServerPlayer p){work.remove(p);Gear11.forget(p);}
    static boolean station(Block b){return BuiltInRegistries.BLOCK.getKey(b).toString().equals("tacz:gun_smith_table");}
    static boolean nearby(ServerPlayer p,BlockPos pos){
        return p.distanceToSqr(pos.getCenter())<=20&&Aim.permitted(p,pos)&&p.canInteractWithBlock(pos,1);
    }
    static boolean needs(ServerPlayer p,Item item,int count,boolean take){
        int left=count;
        for(int i=0;i<36;i++){var it=p.getInventory().getItem(i);if(plain(it,item)){
            int n=Math.min(left,it.getCount());left-=n;if(take)it.shrink(n);if(left==0)return true;
        }}
        return false;
    }
    static void give(ServerPlayer p,ItemStack s){p.getInventory().placeItemBackInInventory(s);}
    static boolean gearContext(Block b,ItemStack a,ItemStack off){
        return b==Blocks.SMITHING_TABLE&&(off.is(Items.COPPER_INGOT)||off.is(Supplies.SAMPLE.get())||
            NorthArms.isShield(a)&&off.is(Items.QUARTZ)&&Relics.mark(a)>1000||
            Melee.sword(a)&&Relics.mark(a)>0&&Gear11.partner(off))||
            b==Blocks.CRAFTING_TABLE&&Relics.mark(a)>0&&off.is(Items.QUARTZ);
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void bench(PlayerInteractEvent.RightClickBlock e){
        if(e.getHand()!=InteractionHand.MAIN_HAND||!e.getEntity().isShiftKeyDown())return;
        var pos=e.getPos();var st=e.getLevel().getBlockState(pos);var b=st.getBlock();
        ItemStack a=e.getItemStack(),off=e.getEntity().getOffhandItem();
        int id=0;
        if(st.is(BlockTags.ANVIL)){
            if(off.is(Supplies.PART.get())&&Gear11.chest(a))id=RIVET;
            else if(Gear11.iron(a)&&a.isDamaged()&&off.isEmpty())id=SALVAGE;
        }else if(b==Blocks.GRINDSTONE&&off.is(Supplies.PART.get())&&Melee.sword(a))id=HONE;
        else if(station(b)&&off.is(Supplies.PART.get())&&Firearms.model(a)!=null)id=ZERO;
        else if(gearContext(b,a,off)){
            id=b==Blocks.CRAFTING_TABLE||off.is(Supplies.SAMPLE.get())?SETTING:off.is(Items.COPPER_INGOT)?TEMPER:off.is(Items.QUARTZ)?MIRROR:MASTERWORK;
        }
        if(id==0)return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        if(e.getEntity() instanceof ServerPlayer p){
            if(!has(p,id)){reject(p,"Требуется · "+node(id).name());return;}
            if(id==SALVAGE)choose(p,pos,id);else start(p,pos,id,0);
        }
    }
    static int second(ItemStack s){return data(s).getInt("second")-1;}
    static boolean dual(ItemStack s){return Alchemy.id(s)>=0&&Alchemy.id(s)<8&&second(s)>=0&&second(s)<8&&second(s)!=Alchemy.id(s);}
    static boolean reagent(ItemStack s){return s.is(Items.GLOWSTONE_DUST)&&data(s).getInt("fwReagent")>0;}
    static boolean stand(ServerPlayer p,BlockPos pos){
        if(!AtlasPoints.canUse(p)||!nearby(p,pos))return false;
        var a=p.getMainHandItem();var b=p.getOffhandItem();
        var be=p.level().getBlockEntity(pos);if(be==null)return false;
        var d=be.getPersistentData();String user=p.getStringUUID();
        if(has(p,RESIDUE)&&a.isEmpty()&&d.getInt(SEDIMENT+user)>0){
            if(!free(p))return true;
            int n=d.getInt(SEDIMENT+user);if(n==1)d.remove(SEDIMENT+user);else d.putInt(SEDIMENT+user,n-1);
            be.setChanged();give(p,new ItemStack(Supplies.DUST.get()));ChapterFX.hit(p,RESIDUE,p);return true;
        }
        if(has(p,SATCHEL)&&(a.is(Supplies.BANDAGE.get())||b.is(Supplies.BANDAGE.get()))){
            start(p,pos,SATCHEL,a.is(Supplies.BANDAGE.get())?0:1);return true;
        }
        if(has(p,BUFFER)&&((plain(a,Items.SUGAR)||b.is(Items.HONEY_BOTTLE)||plain(a,Items.HONEY_BOTTLE)||plain(b,Items.SUGAR))&&(reagent(a)||reagent(b)))){
            start(p,pos,BUFFER,reagent(a)?0:1);return true;
        }
        if(!has(p,STONE))return false;
        if(plain(a,Items.AMETHYST_BLOCK)){
            if(!free(p)||Magic.locked(p))return true;
            if(d.getBoolean(HEART+user))return rejectHandled(p,"В стойке уже есть сердечник");
            a.shrink(1);d.putBoolean(HEART+user,true);be.setChanged();ChapterFX.at(p,STONE,ChapterFX.LIGHT,pos.getCenter(),20,0);
            return rejectHandled(p,"В основную руку возьмите двойное зелье, во вторую — пустую колбу");
        }
        if(dual(a)&&plain(b,Items.GLASS_BOTTLE)){choose(p,pos,STONE);return true;}
        return false;
    }
    static boolean rejectHandled(ServerPlayer p,String s){Cloak.msg(p,s);return true;}
    static void sediment(ServerPlayer p,BlockPos pos){
        int level=rankOf(p,RESIDUE);if(level<1)return;
        var be=p.level().getBlockEntity(pos);if(be==null)return;
        var tag=Alchemy.state(p);int n=tag.getInt("amber")+1;
        if(n<5-level){tag.putInt("amber",n);return;}
        var data=be.getPersistentData();String user=SEDIMENT+p.getStringUUID();
        data.putInt(user,data.getInt(user)+1);be.setChanged();tag.remove("amber");
        ChapterFX.at(p,RESIDUE,ChapterFX.LIGHT,pos.getCenter(),32,0);
        Cloak.msg(p,"Осадок готов · Shift + ПКМ пустой рукой по этой стойке");
    }
    static String error(ServerPlayer p,BlockPos pos,int id,int v){
        var a=p.getMainHandItem();var b=p.getOffhandItem();
        if(!nearby(p,pos)||!AtlasPoints.canUse(p)||!has(p,id))return "Станок недоступен";
        if(Magic.locked(p)||FieldCare.helping(p)||p.isUsingItem())return "Работайте вне боя";
        if(left(p,id)>0)return "До готовности · "+(left(p,id)+19)/20+" с";
        var state=p.level().getBlockState(pos);
        switch(id){
            case STONE:{
                var be=p.level().getBlockEntity(pos);
                if(be==null||!state.is(Blocks.BREWING_STAND)||!be.getPersistentData().getBoolean(HEART+p.getStringUUID()))return "Сначала вставьте аметистовый блок в стойку";
                if(!dual(a)||!plain(b,Items.GLASS_BOTTLE)||v<0||v>1)return "Нужны двойное зелье и пустая колба";
                break;
            }
            case SATCHEL:{
                var medicine=v==0?b:a;
                if(!state.is(Blocks.BREWING_STAND)||!(v==0?a:b).is(Supplies.BANDAGE.get())||second(medicine)>=0||
                    (Alchemy.id(medicine)!=3&&Alchemy.id(medicine)!=7))return "Нужны бинт и одинарный бальзам или противоядие";
                break;
            }
            case BUFFER:{
                var additive=v==0?b:a;
                if(!state.is(Blocks.BREWING_STAND)||!reagent(v==0?a:b)||!plain(additive,Items.SUGAR)&&!plain(additive,Items.HONEY_BOTTLE))return "К реактиву добавьте сахар или бутылочку мёда";
                break;
            }
            default:return Gear11.validate(p,state,id,a,b);
        }
        return "";
    }
    static int time(ServerPlayer p,int id){return 20*switch(id){
        case SATCHEL->5;case SALVAGE,HONE,RIVET->4;case SETTING->p.getOffhandItem().is(Supplies.SAMPLE.get())?(NorthArms.isShield(p.getMainHandItem())?12:8):6;
        case TEMPER,ZERO,MASTERWORK,MIRROR->8;case STONE->12;default->3;
    };}
    static boolean start(ServerPlayer p,BlockPos pos,int id,int v){
        if(!free(p))return reject(p,"Сначала завершите действие");
        String problem=error(p,pos,id,v);if(!problem.isEmpty())return reject(p,problem);
        int ticks=time(p,id);
        work.put(p,new Task(id,v,pos.immutable(),p.level().getBlockState(pos).getBlock(),p.getMainHandItem().copy(),p.getOffhandItem().copy(),ticks,now(p)+ticks));
        ChapterFX.at(p,id,ChapterFX.BUILD,pos.getCenter().add(0,.61,0),ticks,v);
        Cloak.msg(p,node(id).name()+" · "+ticks/20+" с");return true;
    }
    static void cancel(ServerPlayer p){
        var w=work.remove(p);if(w==null)return;
        ChapterFX.at(p,w.id,ChapterFX.END,w.at.getCenter(),4,0);Cloak.msg(p,"Остановлено · материалы сохранены");
    }
    static void tick(ServerPlayer p,long t){
        Gear11.tick(p,t);
        var w=work.get(p);if(w==null)return;
        var a=p.getMainHandItem();var b=p.getOffhandItem();
        if(p.containerMenu!=p.inventoryMenu||p.level().getBlockState(w.at).getBlock()!=w.block||
            !ItemStack.matches(a,w.a)||!ItemStack.matches(b,w.b)||!error(p,w.at,w.id,w.variant).isEmpty()){
            cancel(p);return;
        }
        var c=w.at.getCenter().add(0,.51,0);
        if(t<w.end){
            if((w.end-t)%24==0)p.level().playSound(null,w.at,w.block==Blocks.BREWING_STAND?SoundEvents.BREWING_STAND_BREW:w.id==HONE?SoundEvents.GRINDSTONE_USE:SoundEvents.SMITHING_TABLE_USE,SoundSource.BLOCKS,.24f,1.1f);
            return;
        }
        work.remove(p);
        switch(w.id){
            case STONE:{
                var be=p.level().getBlockEntity(w.at);if(be==null)return;
                ItemStack out=separate(p,a,w.variant);
                be.getPersistentData().remove(HEART+p.getStringUUID());be.setChanged();
                a.shrink(1);b.shrink(1);give(p,out);Mastery.start(p,STONE);break;
            }
            case SATCHEL:{
                boolean balm=Alchemy.id(w.variant==0?b:a)==3;a.shrink(1);b.shrink(1);
                give(p,new ItemStack(balm?Supplies.BALM.get():Supplies.ANTIDOTE.get()));give(p,new ItemStack(Items.GLASS_BOTTLE));break;
            }
            case BUFFER:{
                boolean honey=(w.variant==0?b:a).is(Items.HONEY_BOTTLE);
                a.shrink(1);b.shrink(1);give(p,new ItemStack(honey?Supplies.HONEY.get():Supplies.SUGAR.get()));
                if(honey)give(p,new ItemStack(Items.GLASS_BOTTLE));break;
            }
            default:Gear11.finish(p,w.id,a,b);
        }
        p.getInventory().setChanged();Mastery.sound(p,w.id);ChapterFX.at(p,w.id,ChapterFX.LIGHT,c,21,w.variant);
        Cloak.msg(p,"Готово · "+node(w.id).name());
    }
    static ItemStack separate(ServerPlayer p,ItemStack source,int variant){
        var tag=data(source);int id=variant==0?Alchemy.id(source):second(source);
        ItemStack result=Alchemy.make(p,id,-1);
        int power=tag.getInt(variant==0?"power":"secondaryRank");
        CustomData.update(DataComponents.CUSTOM_DATA,result,d->{d.putInt("power",power);
            for(String k:List.of("quality","boost","area"))d.putInt(k,tag.getInt(k));});
        var r=Alchemy.recipes[id];
        return Alchemy.label(result,r.name(),Alchemy.detail(id,tag.getInt("quality"),tag.getInt("boost"),power),
            "Нагрузка · "+r.load(),"Сердце тигля · качество "+tag.getInt("quality"));
    }
    static void choose(ServerPlayer p,BlockPos at,int id){
        if(!free(p))return;
        var s=error(p,at,id,0);if(!s.isEmpty()){reject(p,s);return;}
        p.openMenu(new SimpleMenuProvider((i,inv,u)->new Choices(i,p,at,id),
            Component.literal(id==SALVAGE?"Разбор · 4 с":"Сохраните один эффект")));
    }
    static final class Choices extends ChestMenu {
        final ServerPlayer p;final BlockPos at;final int id;final ItemStack a,b;
        Choices(int window,ServerPlayer p,BlockPos pos,int id){
            super(MenuType.GENERIC_9x3,window,p.getInventory(),new SimpleContainer(27),3);
            this.p=p;this.at=pos.immutable();this.id=id;
            a=p.getMainHandItem().copy();b=p.getOffhandItem().copy();
            for(int i=0;i<27;i++)getContainer().setItem(i,Alchemy.label(new ItemStack(i<9||i>17?Items.BLUE_STAINED_GLASS_PANE:Items.GRAY_STAINED_GLASS_PANE)," "));
            getContainer().setItem(4,a.copyWithCount(1));
            if(id==SALVAGE){
                getContainer().setItem(13,Alchemy.label(new ItemStack(Supplies.PART.get()),"Разобрать · 1 деталь","Трофей исчезнет после работы"));
            }else{
                getContainer().setItem(11,separate(p,a,0));getContainer().setItem(15,separate(p,a,1));
                getContainer().setItem(13,Alchemy.label(new ItemStack(Items.AMETHYST_BLOCK),"Синтез · 12 с","Невыбранное свойство исчезнет"));
            }
            getContainer().setItem(22,Alchemy.label(new ItemStack(Items.BARRIER),"Закрыть без изменений"));
        }
        @Override public boolean stillValid(Player u){return u==p&&ItemStack.matches(a,p.getMainHandItem())&&ItemStack.matches(b,p.getOffhandItem())&&nearby(p,at);}
        @Override public ItemStack quickMoveStack(Player u,int slot){return ItemStack.EMPTY;}
        @Override public void clicked(int slot,int button,ClickType type,Player u){
            if(!stillValid(u)||type!=ClickType.PICKUP||button!=0||!getCarried().isEmpty()){broadcastFullState();return;}
            if(slot==22){p.closeContainer();return;}
            if(id==SALVAGE?slot==13:slot==11||slot==15){p.closeContainer();start(p,at,id,slot==15?1:0);}
            else broadcastFullState();
        }
    }
    static void drink(ServerPlayer p,ItemStack s){
        if(left(p,BUFFER)>0){reject(p,"Откат буфера · "+(left(p,BUFFER)+19)/20+" с");return;}
        boolean honey=s.is(Supplies.HONEY.get());
        Alchemy.state(p).putLong("bufferEnd",now(p)+400);Alchemy.state(p).putBoolean("bufferHoney",honey);
        Mastery.start(p,BUFFER);s.shrink(1);Mastery.sound(p,BUFFER);ChapterFX.at(p,BUFFER,ChapterFX.AURA,p.position(),22,honey?1:0);
        Cloak.msg(p,(honey?"Защита от слабости":"Защита от замедления")+" · 20 с");
    }
    public static MobEffectInstance adjust(ServerPlayer p,MobEffectInstance e){
        if(!AtlasPoints.canUse(p)||e.isInfiniteDuration()||e.getDuration()<=20)return e;
        var tag=Alchemy.state(p);
        if(tag.getLong("bufferEnd")<=now(p)||!e.getEffect().is(tag.getBoolean("bufferHoney")?MobEffects.WEAKNESS:MobEffects.MOVEMENT_SLOWDOWN))return e;
        var prior=p.getEffect(e.getEffect());
        if(prior!=null&&(prior.getAmplifier()>e.getAmplifier()||prior.getAmplifier()==e.getAmplifier()&&prior.getDuration()>=e.getDuration()))return e;
        tag.remove("bufferEnd");ChapterFX.hit(p,BUFFER,p);
        return new MobEffectInstance(e.getEffect(),Math.max(20,e.getDuration()*3/4),e.getAmplifier(),e.isAmbient(),e.isVisible(),e.showIcon());
    }
}
