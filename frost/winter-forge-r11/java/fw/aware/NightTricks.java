package fw.aware;

import fw.tracks.Tracks;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static fw.aware.NightSignal.*;
import static fw.aware.NightGear.*;
import static fw.aware.NightRelics.note;

/** Route playback, paper seals, smoke doubles and the short-lived sword imprint. */
@EventBusSubscriber(modid="frosteye")
public final class NightTricks {
    static final class Route {
        final ServerLevel level;
        final long born;
        final ArrayDeque<Vec3> path=new ArrayDeque<>();
        double length;
        Vec3 fox;
        long next;
        Route(ServerPlayer p){level=p.serverLevel();born=Melee.now(p);path.add(p.position());}
        void add(Vec3 point){
            double gap=point.distanceTo(path.getLast());
            if(gap<.49)return;
            length+=gap;path.add(point);
            while(length>128&&path.size()>1){
                Vec3 first=path.removeFirst(),second=path.getFirst();double span=first.distanceTo(second);
                double extra=length-128;
                if(span>extra){path.addFirst(first.lerp(second,extra/span));length=128;break;}
                length-=span;
            }
        }
        boolean tick(ServerPlayer p,long now){
            if(p.level()!=level||p.isRemoved()||p.isSpectator()||!p.isAlive()||!has(p,3))return false;
            if(fox==null){
                if(path.getLast().distanceToSqr(p.position())>16)return false;
                add(p.position());return true;
            }
            if(now<next)return true;
            if(!level.hasChunkAt(BlockPos.containing(fox)))return false;
            if(Tracks.crossed(p,fox,born)){
                fx(p,null,303,1,55,fox,fox.add(Steel.face(p)));
                level.playSound(null,BlockPos.containing(fox),SoundEvents.FOX_SCREECH,SoundSource.PLAYERS,.53f,1.56f);
                note(p,"Лис нашёл чужой след");return false;
            }
            if(path.isEmpty()){note(p,"Лис вернулся к началу тропы");return false;}
            Vec3 step=path.removeLast();
            if(!Melee.clear(p,fox.add(0,.39,0),step.add(0,.39,0))){note(p,"Тропа лиса перекрыта");return false;}
            int duration=Math.max(2,(int)Math.ceil(fox.distanceTo(step)*3.1));
            fx(p,null,3,0,duration+1,fox,step);fox=step;next=now+duration;return true;
        }
    }
    Route route;
    Smoke.Bank smoke;
    LivingEntity echo;
    static NightTricks of(ServerPlayer p){return pair(p).tricks;}
    static void listen(ServerPlayer p,List<Vec3> path){
        if(!ready(p,15)||path.isEmpty())return;
        int n=Math.min(5,path.size());
        for(int i=0;i<n;i++){
            var point=path.get(i);
            privateFx(p,15,i+1,60,point,i<n-1?path.get(i+1):i>0?point.add(point.subtract(path.get(i-1))):point.add(Steel.face(p)));
        }
        p.playNotifySound(SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM,SoundSource.PLAYERS,.47f,.79f);delay(p,15,240);
    }
    static void camp(ServerPlayer p){
        of(p).route=new Route(p);show(p,103,0,21,p.position());
        note(p,"Лис запомнит последние 128 блоков · ПКМ сладкой ягодой");
        Solitary.chime(p,SoundEvents.FOX_AMBIENT,1.27f);
    }
    static boolean feed(ServerPlayer p,ItemStack item){
        if(!has(p,3)||!Alchemy.plain(item,Items.SWEET_BERRIES))return false;
        var r=of(p).route;
        if(r==null||r.fox!=null||r.level!=p.level()||r.path.size()<2)return false;
        if(!p.isCreative())item.shrink(1);
        r.fox=p.position();Solitary.chime(p,SoundEvents.FOX_EAT,1.24f);return true;
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void berry(PlayerInteractEvent.RightClickItem e){
        if(e.getEntity() instanceof ServerPlayer p&&e.getHand()==InteractionHand.MAIN_HAND&&feed(p,e.getItemStack())){
            e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
        }
    }
    static void spent(PlayerInteractEvent.RightClickBlock e){e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);}
    @SubscribeEvent(priority=EventPriority.HIGH) public static void use(PlayerInteractEvent.RightClickBlock e){
        if(e.getHand()!=InteractionHand.MAIN_HAND||!e.getEntity().isAlive()||e.getEntity().isSpectator())return;
        var level=e.getLevel();var cell=e.getPos();var state=level.getBlockState(cell);
        var item=e.getItemStack();boolean shift=e.getEntity().isShiftKeyDown();
        if(!(e.getEntity() instanceof ServerPlayer p)){
            if(level.isClientSide&&(
              state.getBlock() instanceof CampfireBlock&&state.getValue(CampfireBlock.LIT)&&item.isEmpty()&&NightView.has(3)
              ||state.getBlock() instanceof DoorBlock&&(shift&&item.is(Items.PAPER)&&NightView.has(7)||item.is(Items.SHEARS)&&NightView.sealed(cell))
              ||shift&&state.is(Blocks.SMITHING_TABLE)&&NightView.has(13)&&Relics.mark(item)>0&&e.getEntity().getOffhandItem().is(item.getItem())))spent(e);
            return;
        }
        if(!p.canInteractWithBlock(cell,.15)||!Aim.permitted(p,cell)||p.containerMenu!=p.inventoryMenu)return;
        if(state.getBlock() instanceof CampfireBlock&&state.getValue(CampfireBlock.LIT)&&item.isEmpty()&&has(p,3)){
            spent(e);camp(p);return;
        }
        if(state.is(Blocks.SMITHING_TABLE)&&shift&&has(p,13)&&Relics.mark(item)>0&&p.getOffhandItem().is(item.getItem())){
            spent(e);engrave(p,cell,item,p.getOffhandItem());return;
        }
        if(!(state.getBlock() instanceof DoorBlock door))return;
        if(state.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER)cell=cell.below();
        if(!Aim.permitted(p,cell)||!Aim.permitted(p,cell.above()))return;
        if(item.is(Items.SHEARS)){
            if(!p.mayUseItemAt(cell,e.getFace()==null?Direction.UP:e.getFace(),item))return;
            boolean cut=false;
            for(var f:NightField.areas)if(f.id==7&&f.live()&&level==f.level&&cell.equals(f.block)){f.close();cut=true;}
            if(cut)spent(e);
            return;
        }
        if(!shift||!has(p,7)||!Alchemy.plain(item,Items.PAPER))return;
        spent(e);
        if(!door.type().canOpenByHand()||!p.mayUseItemAt(cell,e.getFace()==null?Direction.UP:e.getFace(),item)
            ||state.getValue(DoorBlock.OPEN)){note(p,"Нужна доступная закрытая дверь");return;}
        var a=new NightField(p,7,cell.getCenter().add(0,.5,0),1200);
        a.block=cell.immutable();a.face=Vec3.atLowerCornerOf(state.getValue(DoorBlock.FACING).getNormal());
        a.to=a.at.add(a.face);a.door=door;a.start();
        if(!p.isCreative())item.shrink(1);Solitary.chime(p,SoundEvents.BOOK_PAGE_TURN,.91f);
        note(p,"Билет приклеен · 60 с · 32 блока");
    }
    static void ticket(NightField a){
        if(a.p.distanceToSqr(a.at)>32*32||!a.level.hasChunkAt(a.block)||!has(a.p,7)){a.close();return;}
        var s=a.level.getBlockState(a.block);
        if(s.getBlock()!=a.door){a.close();return;}
        if(!s.getValue(DoorBlock.OPEN))return;
        a.close();self(a.p,107,0,29);
        a.p.playNotifySound(SoundEvents.SHEEP_SHEAR,SoundSource.PLAYERS,1.0f,.88f);
        note(a.p,"✦  Билет сгорел. Дверь открыли");
    }
    /** Both stacks are explicit. Only the inscription ID and its author are transferred. */
    static boolean engrave(ServerPlayer p,BlockPos table,ItemStack a,ItemStack b){
        var m=Magic.of(p);int mark=Relics.mark(a);
        if(a!=p.getMainHandItem()||b!=p.getOffhandItem()||!has(p,13)||m.r(153)<1||!m.available()||Magic.locked(p)||lock(p)>0||
            !Aim.permitted(p,table)||!p.canInteractWithBlock(table,.1)||!p.level().getBlockState(table).is(Blocks.SMITHING_TABLE)){
            note(p,"Работайте у стола вне боя с навыком «Кузнец артефактов»");return false;
        }
        var record=Alchemy.data(a);
        boolean valid=mark==5&&Melee.sword(a)||mark==6&&a.getItem() instanceof ArmorItem||mark>1000&&NorthArms.isShield(a)&&Relics.wards(mark-1000)&&m.r(153)>=2;
        if(!valid||!record.hasUUID("fwSmith")||!p.getUUID().equals(record.getUUID("fwSmith"))){
            note(p,"Резец принимает только ваше собственное вплетение");return false;
        }
        if(!a.isDamaged()||a.getCount()!=1||a==b||b.getCount()!=1||!b.is(a.getItem())||Relics.mark(b)!=0||
            !b.isDamageableItem()||!b.getEnchantments().isEmpty()||b.has(DataComponents.CUSTOM_DATA)||
            NightRelics.index(a)>=0||NightRelics.index(b)>=0){
            note(p,"В основной руке изношенная вещь, во второй чистая того же типа");return false;
        }
        ItemStack gem=null;
        for(var s:p.getInventory().items)if(Alchemy.plain(s,Items.AMETHYST_SHARD)){gem=s;break;}
        if(gem==null){note(p,"Нужен осколок аметиста в инвентаре");return false;}
        var lines=new ArrayList<>(b.getOrDefault(DataComponents.LORE,ItemLore.EMPTY).lines());
        if(lines.size()>=256)return false;
        lines.add(Component.literal("✧ "+Relics.detail(mark)).withStyle(net.minecraft.ChatFormatting.AQUA));
        var lore=new ItemLore(lines);
        CustomData.update(DataComponents.CUSTOM_DATA,b,d->{d.putInt("fwEtching",mark);d.putUUID("fwSmith",p.getUUID());});
        b.set(DataComponents.LORE,lore);gem.shrink(1);a.shrink(1);p.getInventory().setChanged();
        show(p,13,mark,32,table.getCenter().add(0,.5,0));
        Solitary.chime(p,SoundEvents.SMITHING_TABLE_USE,1.33f);note(p,"Вплетение перенесено · "+Relics.detail(mark));return true;
    }
    static void imprint(ServerPlayer p,LivingEntity x){
        if(!ready(p,4)||!Aim.enemy(p,x)||!Melee.sword(p.getMainHandItem())||of(p).echo!=null)return;
        var a=new NightField(p,4,x.position(),20);a.target=x;a.face=Vec3.directionFromRotation(0,x.getYRot());a.to=a.at.add(a.face);
        a.start();delay(p,4,600);Solitary.chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.53f);
    }
    static boolean linked(NightField a){
        return a.live()&&a.target!=null&&Aim.enemy(a.p,a.target)&&a.target.distanceToSqr(a.at)<25
            &&Aim.clearTo(a.p,a.object(),a.target)&&Aim.clearTo(a.p,a.p.getEyePosition(),a.target);
    }
    static boolean echoing(ServerPlayer p,LivingEntity x){return of(p).echo==x;}
    public static boolean strike(ServerPlayer p){
        if(NightMoves.busy(p)||!has(p,4)||!Melee.sword(p.getMainHandItem())||p.isUsingItem()||p.getAttackStrengthScale(.5f)<.72f||
           Melee.state(p).busy()||Stealth.occupied(p)||of(p).echo!=null)return false;
        var a=NightField.find(p,4);if(a==null||!linked(a))return false;
        Vec3 eye=p.getEyePosition();double reach=Math.min(3.5,p.entityInteractionRange());
        Vec3 hit=a.contact(eye,eye.add(p.getLookAngle().scale(reach)));
        if(hit==null||!Melee.clear(p,eye,hit))return false;
        var other=Aim.pick(p,reach,false,.05);if(other!=null&&other.getBoundingBox().distanceToSqr(eye)<=hit.distanceToSqr(eye))return false;
        of(p).echo=a.target;a.close();a.burst(hit);
        try{p.attack(a.target);}finally{of(p).echo=null;}
        return true;
    }
    void doubleAt(ServerPlayer p,Smoke.Bank b){
        var center=b.center().add(0,-1.15,0);
        Vec3 v=center.subtract(p.position()).multiply(1,0,1).normalize();
        if(v.lengthSqr()<.5)v=Steel.face(p).scale(-1);
        var first=Aim.floor(p,center.add(v.scale(b.radius()-.58)),1,1.6);
        if(first==null||!Melee.clear(p,b.center(),first.add(0,1,0))||!Aim.dry(p,first,.58,1.78))return;
        int n=0;
        for(int i=1;i<=40;i++){
            var point=first.add(v.scale(.23*i));
            if(!Aim.dry(p,point,.58,1.78)||!Aim.permitted(p,BlockPos.containing(point)))break;
            var foot=Aim.floor(p,point,.52,.7);if(foot==null||Math.abs(foot.y-point.y)>.41)break;
            n=i;
        }
        if(n==0)return;
        fx(p,p,5,0,n,first,first.add(v.scale(n*.23)));
        delay(p,5,600);Solitary.chime(p,SoundEvents.WOOL_STEP,1.45f);
    }
    void smoke(ServerPlayer p,long t){
        if(!ready(p,5)){smoke=null;return;}
        for(var b:Smoke.banks.values()){
            if(b.level()!=p.level()||t>=b.start()+b.duration())continue;
            if(p.position().add(0,1.15,0).distanceToSqr(b.center())<b.radius()*b.radius()){smoke=b;return;}
        }
        if(smoke!=null&&p.level()==smoke.level()&&t<smoke.start()+smoke.duration()&&p.distanceToSqr(smoke.center())<30)doubleAt(p,smoke);
        smoke=null;
    }
    public static void shard(ServerPlayer p,ItemStack shield){
        if(!ready(p,12)||!NorthArms.isShield(shield)||shield.isEmpty())return;
        Vec3 v=Steel.face(p);
        for(double angle:new double[]{.43,-.43,1.39,-1.39,3.14}){
            var at=Aim.floor(p,p.position().add(v.yRot((float)angle).scale(1.95)),1,2.1);
            if(at==null||!Aim.clearTo(p,at.add(0,.35,0),p)||!Aim.permitted(p,BlockPos.containing(at)))continue;
            var a=new NightField(p,12,at,60);a.item=shield;a.to=p.getEyePosition().add(0,-.7,0);
            a.start();delay(p,12,500);
            Solitary.chime(p,SoundEvents.AMETHYST_CLUSTER_BREAK,1.37f);return;
        }
    }
    static void glass(NightField a){
        var p=a.p;if(a.item.isEmpty()||!p.getCooldowns().isOnCooldown(a.item.getItem())){a.close();return;}
        var spot=a.at.add(0,.18,0);var box=new AABB(spot,spot).inflate(.29,.18,.29);
        for(var x:a.level.getEntitiesOfClass(LivingEntity.class,box,x->x==p||Aim.enemy(p,x))){
            if(x==p){
                if(!p.getInventory().contains(a.item))return;
                p.getCooldowns().removeCooldown(a.item.getItem());
                Solitary.chime(p,SoundEvents.SHIELD_BLOCK,1.62f);
                fx(p,p,112,0,12,spot,Omen.middle(p));
            }else a.burst(spot);
            a.close();break;
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var q=of(p);long t=Melee.now(p);
        if(q.route!=null&&!q.route.tick(p,t))q.route=null;
        if(q.smoke!=null||has(p,5))q.smoke(p,t);
    }
}
