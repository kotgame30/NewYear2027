package fw.aware;

import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.entity.living.*;
import northatlas.AtlasPoints;
import static fw.aware.Mastery.*;
import static fw.aware.Chapters.*;
import java.util.*;

@EventBusSubscriber(modid="frosteye")
final class Camp {
    record Site(BlockPos at,int dir) {
        Vec3 center(){return Vec3.atBottomCenterOf(at);}
        boolean covers(BlockPos p){return Math.abs(at.getX()-p.getX())<=1&&Math.abs(at.getZ()-p.getZ())<=1&&p.getY()>=at.getY()-1&&p.getY()<=at.getY()+2;}
    }
    static final class Book extends SavedData{
        final Map<UUID,Site> sites=new LinkedHashMap<>();
        static Book load(CompoundTag tag,HolderLookup.Provider lookup){
            Book b=new Book();
            for(var item:tag.getList("tents",10)){
                var entry=(CompoundTag)item;if(entry.hasUUID("owner"))b.sites.put(entry.getUUID("owner"),new Site(BlockPos.of(entry.getLong("at")),entry.getInt("dir")&3));
            }
            return b;
        }
        @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){
            var tents=new ListTag();
            sites.forEach((id,site)->{
                var e=new CompoundTag();e.putUUID("owner",id);e.putLong("at",site.at.asLong());e.putInt("dir",site.dir);tents.add(e);
            });
            tag.put("tents",tents);return tag;
        }
    }
    static Book book(ServerPlayer p){return p.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Book::new,Book::load),"frost_camps");}
    record Setup(BlockPos pos,int dir,ItemStack held,long end){}
    record Pot(BlockPos pos,Site site,int count,Item meat,ItemStack held,long end){}
    static final class Rest {
        BlockPos at;long since,next,lastHeat;
        boolean done;
        int previous,fraction;
    }
    static final Map<ServerPlayer,Setup> setup=new IdentityHashMap<>();
    static final Map<ServerPlayer,Pot> pots=new IdentityHashMap<>();
    static final Map<ServerPlayer,Rest> seated=new IdentityHashMap<>();
    static final Map<ServerPlayer,Long> alert=new IdentityHashMap<>();
    static final Set<Item> MEAT=Set.of(Items.BEEF,Items.MUTTON,Items.PORKCHOP,Items.CHICKEN,Items.RABBIT,Items.COOKED_BEEF,Items.COOKED_MUTTON,Items.COOKED_PORKCHOP,Items.COOKED_CHICKEN,Items.COOKED_RABBIT);
    static boolean busy(ServerPlayer p){return setup.containsKey(p)||pots.containsKey(p);}
    static void forget(ServerPlayer p){if(setup.containsKey(p)||pots.containsKey(p))breakRest(p);seated.remove(p);alert.remove(p);}
    static void breakRest(ServerPlayer p){
        var setupNow=setup.remove(p);var cooking=pots.remove(p);
        if(cooking!=null)ChapterFX.at(p,POT,ChapterFX.END,cooking.pos.getCenter(),1,0);
        if(setupNow!=null)ChapterFX.at(p,CANVAS,ChapterFX.END,Vec3.atBottomCenterOf(setupNow.pos),1,0);
        if(cooking!=null||setupNow!=null)Cloak.msg(p,"Походные припасы сохранены");
        var r=seated.get(p);if(r!=null){r.at=null;r.done=false;}
        alert.put(p,now(p)+100);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void hurt(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0)return;
        if(e.getEntity() instanceof ServerPlayer p)breakRest(p);
        if(e.getSource().getEntity() instanceof ServerPlayer p)breakRest(p);
    }
    @SubscribeEvent public static void attack(AttackEntityEvent e){if(e.getEntity() instanceof ServerPlayer p)breakRest(p);}
    // This is a read of FrostBases' claim registry even when the owner is online and the base is unlocked.
    // Use the narrow query here only on tent placement, never create new blocks in the claim.
    static boolean own(ServerPlayer p,BlockPos at){
        if(!net.neoforged.fml.ModList.get().isLoaded("frostbases"))return true;
        try{
            var service=Class.forName("frostbases.ShelterService");var lookup=service.getDeclaredMethod("forLevel",net.minecraft.world.level.Level.class);
            lookup.setAccessible(true);var live=lookup.invoke(null,p.level());if(live==null)return true;
            var field=service.getDeclaredField("store");field.setAccessible(true);var db=field.get(live);
            var find=db.getClass().getDeclaredMethod("at",BlockPos.class);find.setAccessible(true);
            for(int i=-1;i<=1;i++)for(int k=-1;k<=1;k++)for(int y=-1;y<3;y++){
                var b=find.invoke(db,at.offset(i,y,k));if(b==null)continue;
                var owner=b.getClass().getDeclaredMethod("owner");owner.setAccessible(true);
                if(!p.getUUID().equals(owner.invoke(b)))return false;
            }
            return true;
        }catch(ReflectiveOperationException|RuntimeException ex){
            com.mojang.logging.LogUtils.getLogger().warn("Could not check tent claim, declined",ex);return false;
        }
    }
    static boolean dungeon(BlockPos q){
        int x=q.getX(),z=q.getZ();
        return x>=3785&&x<=4179&&z>=-302&&z<=-15||x>=-462&&x<=-292&&z>=-3421&&z<=-3259||
            x>=2086&&x<=2296&&z>=-2880&&z<=-2769||x>=2162&&x<=2174&&z>-2769&&z<=-2672||
            x>=-158&&x<=227&&z>=552&&z<=950;
    }
    static boolean clear(ServerPlayer p,BlockPos at){
        if(dungeon(at)||!own(p,at))return false;
        var w=p.level();
        for(int i=-1;i<=1;i++)for(int k=-1;k<=1;k++){
            var q=at.offset(i,0,k);
            if(dungeon(q)||!Aim.permitted(p,q)||!w.getBlockState(q.below()).isFaceSturdy(w,q.below(),Direction.UP))return false;
            for(int y=0;y<3;y++){
                var s=w.getBlockState(q.above(y));
                if(!s.isAir()&&!(y==0&&s.is(Blocks.SNOW)&&s.getValue(SnowLayerBlock.LAYERS)<=2))return false;
            }
        }
        for(var site:book(p).sites.values())if(Math.abs(at.getX()-site.at.getX())<3&&Math.abs(at.getZ()-site.at.getZ())<3&&Math.abs(at.getY()-site.at.getY())<3)return false;
        return true;
    }
    static boolean lit(ServerPlayer p,BlockPos q){
        return p.level().hasChunkAt(q)&&CampfireBlock.isLitCampfire(p.level().getBlockState(q));
    }
    static BlockPos fire(ServerPlayer p,Site site){
        var at=site.at;var cursor=new BlockPos.MutableBlockPos();
        double closest=16.01;BlockPos best=null;
        for(int i=-4;i<=4;i++)for(int k=-4;k<=4;k++)for(int y=-1;y<=1;y++){
            if(i*i+k*k>16||Math.max(Math.abs(i),Math.abs(k))<=1)continue;
            cursor.setWithOffset(at,i,y,k);double d=p.distanceToSqr(cursor.getCenter());
            if(d<=closest&&lit(p,cursor)&&Melee.clear(p,p.getEyePosition(),cursor.getCenter().add(0,.35,0))){best=cursor.immutable();closest=d;}
        }
        return best;
    }
    static boolean contents(ServerPlayer p,Item meat,int n,boolean consume){
        return Workshop.needs(p,Items.POTATO,1,consume)&&Workshop.needs(p,Items.CARROT,1,consume)&&Workshop.needs(p,meat,1,consume)&&Workshop.needs(p,Items.BOWL,n,consume);
    }
    static boolean cook(ServerPlayer p,BlockPos at){
        if(!free(p)||!has(p,POT)||Magic.locked(p))return reject(p,"Нужен Дымный котелок вне боя");
        var site=book(p).sites.get(p.getUUID());
        if(site==null||site.at.distSqr(at)>17||!lit(p,at)||!Aim.permitted(p,at))return reject(p,"Разведите костёр в четырёх блоках от палатки");
        if(pots.values().stream().anyMatch(a->a.pos.equals(at)))return reject(p,"Этот костёр занят");
        int capacity=rankOf(p,POT)+1;
        while(capacity>0&&!Workshop.needs(p,Items.BOWL,capacity,false))capacity--;
        int idx=Alchemy.find(p,s->MEAT.contains(s.getItem())&&Alchemy.plain(s,s.getItem()));
        if(capacity==0||idx<0)return reject(p,"Положите в инвентарь миски и мясо");
        var meat=p.getInventory().getItem(idx).getItem();
        if(!contents(p,meat,capacity,false))return reject(p,"Нужны картофель, морковь, мясо и миска для каждой порции");
        pots.put(p,new Pot(at.immutable(),site,capacity,meat,p.getMainHandItem().copy(),now(p)+400));
        ChapterFX.at(p,POT,ChapterFX.CAMP,at.getCenter(),400,capacity);
        Cloak.msg(p,"Похлёбка · "+capacity+" порц. · 20 с");return true;
    }
    static boolean place(ServerPlayer p,BlockPos at){
        if(!free(p)||!has(p,CANVAS)||Magic.locked(p))return reject(p,"Нужна Походная палатка вне боя");
        var old=book(p).sites.get(p.getUUID());if(old!=null)return reject(p,"Сначала сверните палатку · "+old.at.toShortString());
        if(!p.getMainHandItem().is(Supplies.TENT.get())||!clear(p,at))return reject(p,"Нужна свободная площадка 3 × 3 вне подземелья и чужих владений");
        int dir=p.getDirection().getOpposite().get2DDataValue();
        setup.put(p,new Setup(at.immutable(),dir,p.getMainHandItem().copy(),now(p)+80));
        ChapterFX.at(p,CANVAS,ChapterFX.BUILD,Vec3.atBottomCenterOf(at),80,dir);
        Cloak.msg(p,"Установка · 4 с");return true;
    }
    static void fold(ServerPlayer p,Site site){
        if(!free(p)||!site.equals(book(p).sites.get(p.getUUID()))||p.distanceToSqr(site.center())>30)return;
        book(p).sites.remove(p.getUUID());book(p).setDirty();
        Workshop.give(p,new ItemStack(Supplies.TENT.get()));ChapterFX.at(p,CANVAS,ChapterFX.END,site.center(),14,site.dir);
        sound(p,CANVAS);Cloak.msg(p,"Палатка свёрнута");
    }
    // Own tent on snow takes precedence over the empty-hand footprint inspection.
    @SubscribeEvent(priority=EventPriority.HIGH) public static void use(PlayerInteractEvent.RightClickBlock e){
        if(e.getHand()!=InteractionHand.MAIN_HAND)return;
        var s=e.getItemStack();var pos=e.getPos();var w=e.getLevel();
        boolean tent=s.is(Supplies.TENT.get()),kettle=s.is(Supplies.POT_ITEM.get())&&CampfireBlock.isLitCampfire(w.getBlockState(pos));
        boolean pack=s.isEmpty()&&e.getEntity().isShiftKeyDown();
        if(!tent&&!kettle&&!pack)return;
        if(e.getEntity() instanceof ServerPlayer p&&AtlasPoints.canUse(p)){
            if(tent){
                if(e.getFace()!=Direction.UP){reject(p,"Выберите ровную поверхность");}
                else place(p,w.getBlockState(pos).is(Blocks.SNOW)?pos:pos.above());
            }else if(kettle)cook(p,pos);
            else{
                var site=book(p).sites.get(p.getUUID());if(site==null||!site.covers(pos)||pos.getY()>site.at.getY()||p.getOffhandItem().is(Items.SNOWBALL))return;
                fold(p,site);
            }
        }else if(pack)return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
    }
    static void soup(ServerPlayer p,ItemStack s){
        if(!s.is(Supplies.SOUP.get())||!AtlasPoints.canUse(p))return;
        p.getFoodData().eat(6,.55f);s.shrink(1);Workshop.give(p,new ItemStack(Items.BOWL));
        Alchemy.state(p).putLong("soupHeat",now(p)+1200);
        p.playSound(SoundEvents.GENERIC_EAT);ChapterFX.at(p,POT,ChapterFX.AURA,p.position(),25,1);
        Cloak.msg(p,"Тепло похлёбки · 60 с");
    }
    static void warmth(ServerPlayer p,Rest s,long t){
        var d=Alchemy.state(p);
        if(p.isInWater()&&p.level().getBiome(p.blockPosition()).value().coldEnoughToSnow(p.blockPosition())){
            d.remove("travelHeat");d.remove("soupHeat");
        }
        int cur=p.getTicksFrozen();int change=cur-s.previous;
        if(change>0&&change<=4&&(p.isInPowderSnow||p.level().isRainingAt(p.blockPosition())||
            p.level().isRaining()&&p.level().getBiome(p.blockPosition()).value().coldEnoughToSnow(p.blockPosition()))){
            int percent=s.lastHeat>t||d.getLong("soupHeat")>t?100:d.getLong("travelHeat")>t&&has(p,WARMTH)?35:0;
            s.fraction+=change*percent;
            if(s.fraction>=100){p.setTicksFrozen(cur-s.fraction/100);s.fraction%=100;}
        }
        s.previous=p.getTicksFrozen();
    }
    static boolean resting(ServerPlayer p,long t){
        return !Magic.locked(p)&&!FieldCare.down(p)&&!p.isPassenger()&&!p.isSwimming()&&
            !p.isSprinting()&&p.getDeltaMovement().horizontalDistanceSqr()<.008&&alert.getOrDefault(p,0L)<=t;
    }
    static void attend(ServerPlayer p,Site site,long t,Book b){
        if(!has(p,BUNK)||!resting(p,t)||p.distanceToSqr(site.center())>64)return;
        var fire=fire(p,site);if(fire==null)return;
        var group=p.serverLevel().players().stream().filter(x->x.distanceToSqr(fire.getCenter())<=16&&ally(p,x)&&
            AtlasPoints.canUse(x)&&resting(x,t)&&Melee.clear(x,x.getEyePosition(),fire.getCenter().add(0,.35,0)))
            .sorted(Comparator.comparingDouble(x->x==p?-1:x.distanceToSqr(fire.getCenter()))).limit(4).toList();
        for(var q:group){
            var r=seated.computeIfAbsent(q,k->new Rest());
            if(r.at!=null&&!r.at.equals(fire)&&t-r.next<11)continue;
            if(!fire.equals(r.at)||t-r.next>12){r.since=t;r.at=fire;r.done=false;}
            if(r.next==t)continue;
            r.next=t;long age=t-r.since;
            if(age<200||age>800||r.done)continue;
            if(age==200)Cloak.msg(q,"Тёплый круг · отдых начат");
            if(age>200&&age%100==0){
                q.heal(1);Vitals.setMana(q,Math.min(100,Vitals.mana(q)+3));Melee.energy(q,Melee.energy(q)+4);
                ChapterFX.send(p,BUNK,ChapterFX.LINK,q,28,0,fire.getCenter(),q.getBoundingBox().getCenter());
            }
            if(age==800){
                if(has(q,WARMTH))Alchemy.state(q).putLong("travelHeat",t+6000);
                Cloak.msg(q,has(q,WARMTH)?"Полный отдых · тепло на 5 минут":"Отдых завершён");r.done=true;
            }
        }
    }
    static void tick(ServerPlayer p,long t){
        var s=setup.get(p);var b=book(p);
        if(s!=null){
            if(!ItemStack.matches(p.getMainHandItem(),s.held)||p.containerMenu!=p.inventoryMenu||
                p.distanceToSqr(s.pos.getCenter())>30||!has(p,CANVAS)||Magic.locked(p)){breakRest(p);}
            else if(t>=s.end){
                if(!clear(p,s.pos)||b.sites.containsKey(p.getUUID())){breakRest(p);return;}
                setup.remove(p);p.getMainHandItem().shrink(1);var site=new Site(s.pos,s.dir);
                b.sites.put(p.getUUID(),site);b.setDirty();
                ChapterFX.at(p,CANVAS,ChapterFX.CAMP,site.center(),58,site.dir);
                Cloak.msg(p,"Палатка готова · Shift + ПКМ пустой рукой по полу для сворачивания");
                p.level().playSound(null,s.pos,SoundEvents.WOOL_PLACE,SoundSource.BLOCKS,.7f,1);
            }
        }
        var pot=pots.get(p);
        if(pot!=null){
            if(!lit(p,pot.pos)||!ItemStack.matches(p.getMainHandItem(),pot.held)||p.distanceToSqr(pot.pos.getCenter())>28||
               p.containerMenu!=p.inventoryMenu||!pot.site.equals(b.sites.get(p.getUUID()))||!has(p,POT)||!contents(p,pot.meat,pot.count,false)){breakRest(p);}
            else if(t>=pot.end){
                pots.remove(p);contents(p,pot.meat,pot.count,true);
                for(int i=0;i<pot.count;i++)Workshop.give(p,new ItemStack(Supplies.SOUP.get()));
                ChapterFX.at(p,POT,ChapterFX.LIGHT,pot.pos.getCenter(),20,pot.count);Cloak.msg(p,"Похлёбка готова · "+pot.count);
            }
        }
        var r=seated.computeIfAbsent(p,k->new Rest());
        if(t%10==0){
            for(var site:b.sites.values()){
                if(site.covers(p.blockPosition()))r.lastHeat=t+11;
                if(t%40==0&&p.distanceToSqr(site.center())<48*48)
                    ChapterFX.mark(p,CANVAS,ChapterFX.CAMP,null,58,site.dir,site.center(),site.center());
            }
            var home=b.sites.get(p.getUUID());if(home!=null)attend(p,home,t,b);
        }
        warmth(p,r,t);
    }
}
