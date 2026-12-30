package fw.aware;

import northatlas.*;
import static northatlas.Season.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

/** A preview grants no rights. Only a second, matching request can change a build. */
final class SeasonScroll extends Item {
    static final DeferredItem<SeasonScroll> SMALL=Pierce.ITEMS.register("lesser_oblivion",()->new SeasonScroll(false));
    static final DeferredItem<SeasonScroll> GREAT=Pierce.ITEMS.register("greater_oblivion",()->new SeasonScroll(true));
    static final long HOURS=12*3_600_000L;
    static final int TIMEOUT=1200;
    final boolean great;
    SeasonScroll(boolean great){
        super(new Item.Properties().stacksTo(1).rarity(great?Rarity.EPIC:Rarity.UNCOMMON));
        this.great=great;
    }
    static void init(){
        NeoForge.EVENT_BUS.addListener(SeasonScroll::damage);
        NeoForge.EVENT_BUS.addListener(SeasonScroll::shield);
    }
    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag f){
        lines.add(Component.literal(great?"§eВозвращает очки всех навыков":"§eВозвращает очки одной ветки, школы или книги"));
        lines.add(Component.literal("§7Зависимые ранги тоже вернут очки. Книги сохранятся."));
        lines.add(Component.literal("§bПКМ · Предпросмотр в атласе"));
        lines.add(Component.literal("§8Вне боя · Общий перерыв 12 ч"));
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(player instanceof ServerPlayer p){
            if(!SeasonProgress.active(p)||p.containerMenu!=p.inventoryMenu)return InteractionResultHolder.fail(stack);
            SeasonProgress.prepare(p);Alchemy.open(p,null);
            if(p.containerMenu instanceof LabMenu m){
                m.seasonEntry=great?2:1;
                if(great)request(p,m,SeasonPlan.ALL,false,0);
                m.syncPoints();m.broadcastChanges();
            }
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    static void deliver(ServerPlayer p,CompoundTag n){
        if(p.getInventory().getFreeSlot()<0||n.getBoolean("great"))return;
        if(!p.getInventory().add(new ItemStack(GREAT.get())))return;
        n.putBoolean("great",true);Season.dirty(p);
        p.sendSystemMessage(Component.literal("§6✦ §fЧетыре победы · Великий свиток забвения получен"));
        p.playNotifySound(SoundEvents.PLAYER_LEVELUP,SoundSource.PLAYERS,.28f,1.12f);
    }
    static void combat(ServerPlayer p){
        if(!SeasonProgress.active(p))return;
        Season.data(p).putLong("recentFight",System.currentTimeMillis()+15_000L);Season.dirty(p);
    }
    static void damage(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0)return;
        if(e.getEntity() instanceof ServerPlayer p)combat(p);
        if(e.getSource().getEntity() instanceof ServerPlayer p&&e.getEntity()!=p)combat(p);
    }
    static void shield(LivingShieldBlockEvent e){
        if(!e.getBlocked()||e.getBlockedDamage()<=0)return;
        if(e.getEntity() instanceof ServerPlayer p)combat(p);
        if(e.getDamageSource().getEntity() instanceof ServerPlayer p)combat(p);
    }
    static int remaining(long until){return (int)Math.clamp((until-System.currentTimeMillis()+999L)/1000L,0,Integer.MAX_VALUE);}
    static int danger(ServerPlayer p){
        int wait=remaining(Season.data(p).getLong("recentFight"));
        if(wait>0)return wait;
        if(!p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(28,16,28),
            mob->mob.isAlive()&&mob.getTarget()==p&&!mob.isNoAi()&&!mob.isAlliedTo(p)).isEmpty())return 1;
        if(Magic.locked(p)||NightMoves.busy(p)||Mastery.busy(p)||Stealth.occupied(p)||Archery.busy(p)
            ||Firearms.busy(p)||Defense.acting(p)||Melee.state(p).busy()||Pilgrimage.trials.containsKey(p))return 1;
        return 0;
    }
    static int item(ServerPlayer p,boolean all){
        var inv=p.getInventory();var scroll=all?GREAT.get():SMALL.get();
        for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).is(scroll))return i;
        return -1;
    }
    record Confirmation(int token,long until,SeasonPlan.Reset plan,int[] slots){}
    static int[] snapshot(ServerPlayer p,LabMenu menu){
        int[] a=Season.snapshot(p);
        a[LOCK]=danger(p);
        a[COOL]=remaining(Season.data(p).getLong("resetReady"));
        a[MINOR]=item(p,false)>=0?1:0;a[MAJOR]=item(p,true)>=0?1:0;
        a[OPEN]=menu.seasonEntry;
        if(menu.confirm!=null&&menu.confirm.until()<p.level().getGameTime())menu.confirm=null;
        if(menu.confirm!=null){
            var v=menu.confirm.plan();a[NONCE]=menu.confirm.token();a[CHOICE]=v.target();
            a[ALLOWED]=reason(p,v,a);a[REFUND]=v.refund();a[BINDINGS]=v.bindings();
        }
        return a;
    }
    // Stable failure codes, shared with the atlas. Check inventory again at commit.
    static int reason(ServerPlayer p,SeasonPlan.Reset plan,int[] info){
        if(!SeasonProgress.active(p))return 1;
        if(info[LOCK]>0)return 2;
        if(info[COOL]>0)return 3;
        if(info[plan.target()==SeasonPlan.ALL?MAJOR:MINOR]==0)return 4;
        if(plan.after()[97]<plan.before()[97]){
            for(int i=plan.after()[97]*9;i<18;i++)if(Alchemy.state(p).contains("bag"+i))return 5;
        }
        if(plan.refund()<=0||plan.refund()>info[SPENT])return 6;
        return 0;
    }
    static void request(ServerPlayer p,LabMenu m,int group,boolean apply,int nonce){
        if(m!=p.containerMenu||m.mode!=0||!m.stillValid(p)||!SeasonProgress.active(p))return;
        if(!apply&&group==-1){m.confirm=null;m.seasonEntry=0;return;}
        if(!SeasonPlan.valid(group))return;
        int[] ranks=SeasonProgress.ranks(p),slots=Loadout.read(p);
        if(!apply){
            var plan=SeasonPlan.plan(ranks,group,slots);
            m.confirm=plan==null?null:new Confirmation(1+p.getRandom().nextInt(Integer.MAX_VALUE-1),p.level().getGameTime()+TIMEOUT,plan,slots);
            return;
        }
        var c=m.confirm;
        if(c==null||nonce==0||nonce!=c.token()||c.plan().target()!=group)return;
        int[] info=snapshot(p,m);
        if(m.confirm==null||info[ALLOWED]!=0)return;
        m.confirm=null;
        if(!Arrays.equals(c.plan().before(),ranks)||!Arrays.equals(c.slots(),slots)){
            p.sendSystemMessage(Component.literal("§eНавыки изменились. Проверьте сумму ещё раз."));return;
        }
        int index=item(p,group==SeasonPlan.ALL);
        if(index<0)return;
        commit(p,m,c.plan(),slots,index);
    }
    private static void commit(ServerPlayer p,LabMenu menu,SeasonPlan.Reset plan,int[] slots,int index){
        var n=Season.data(p);var d=Alchemy.state(p);int[] a=plan.after();
        String[] keys=SeasonProgress.keys();
        // All validation precedes this section, which runs synchronously on the server thread.
        Season.apply(p,a,keys,false);
        for(int i=9;i<=27;i++)if(a[i]!=plan.before()[i])d.putInt("r"+(100+i),a[i]);
        for(int i=91;i<=105;i++)if(a[i]!=plan.before()[i])d.putInt("r"+(i-90),a[i]);
        if(a[143]!=plan.before()[143])d.putInt("r16",a[143]);
        for(int j=0;j<4;j++)if(slots[j]>=0&&slots[j]<a.length&&a[slots[j]]==0)d.remove("bind"+j);
        var inv=p.getInventory();inv.getItem(index).shrink(1);inv.setChanged();
        n.putLong("resetReady",System.currentTimeMillis()+HOURS);Season.dirty(p);
        menu.seasonEntry=0;
        boolean[] affected=new boolean[13];
        for(int i=0;i<a.length;i++)if(a[i]!=plan.before()[i]){
            var row=SeasonRates.get(i);
            if(row.group()>=140){affected[12]=true;if(i>=152&&i<=158)affected[3]=true;}
            else affected[row.group()]=true;
        }
        if(affected[3]){Magic.clear(p);if(SeasonPlan.invested(a,3)==0)Codex.data(p).remove("mage");}
        if(affected[4]){Cloak.stop(p);Crouch.apply(p);}
        if(affected[1])Melee.clearPlayer(p);
        if(affected[2])Firearms.reset(p);
        if(affected[7]||a[144]!=plan.before()[144])Defense.clean(p);
        if(affected[11]||a[171]!=plan.before()[171])Archery.forget(p);
        if(affected[12])Mastery.forget(p);
        Mastery.refresh(p);NightGear.sync(p);Melee.state(p).clockChanged=true;
        Season.sync(p);menu.refresh();
        p.playNotifySound(SoundEvents.ENCHANTMENT_TABLE_USE,SoundSource.PLAYERS,.55f,.84f);
        p.sendSystemMessage(Component.literal("§6✦ §fВозвращено очков · "+plan.refund()+"   §7Книги сохранены"));
    }
}
