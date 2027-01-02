package fw.market;

import com.google.gson.JsonObject;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;

/** The well already exists in every edition of the pier. The line holds one
 * consignment per person, with no reference to a chest BE or absolute position.
 * A dive reserves one article. Only hauling it out on land transfers it. */
final class Lifeline {
    private static final String ROLE="walrus",BOOK="moorings";
    private static final ShopRole KEEPER=ShopRole.values().stream().filter(r->ROLE.equals(r.face)).findFirst().orElseThrow();
    private static final String AGAIN="Этот тюк уже на канате.",WATER="Нырни за красным поплавком.",
        LOST="Снасть изменилась. Выбери ещё раз.";
    private static final List<ItemStack> OLD=List.of(new ItemStack(Items.NAME_TAG),
        new ItemStack(Items.IRON_INGOT,3),new ItemStack(Items.GLOW_INK_SAC,2));
    private static CompoundTag record(CompoundTag root,ServerPlayer p){
        return root.getCompound(BOOK).getCompound(p.getStringUUID());
    }
    private static CompoundTag current(ServerPlayer p){return record(Ledger.data(),p);}
    private static boolean tied(CompoundTag record){return ClaimTray.open(record.getCompound("load"));}
    static boolean waiting(ServerPlayer p){return tied(current(p));}
    private static boolean commissioned(CompoundTag record,long shift){return record.getLong("shift")==shift+1;}
    // Braid plus a small weight. Unlike a blanket discount these aren't paid out as coins.
    private static List<ItemStack> drift(long shift){
        int tide=Math.floorMod(shift,4);
        return List.of(tide%2==0?new ItemStack(Items.SLIME_BALL,2):new ItemStack(Items.HONEYCOMB,3),
            new ItemStack(Items.GLOW_INK_SAC),new ItemStack(switch(tide){
                case 0->Items.WET_SPONGE;case 1->Items.SEA_LANTERN;case 2->Items.NAUTILUS_SHELL;default->Items.SPONGE;
            }));
    }
    // Groundwork still drops the real key on a successful catch, owns the
    // old claimed bit and decides which item is a key. Never roll another one.
    private static SavedData archive(ServerPlayer p){
        var fish=SiteActors.pier();
        if(fish==null)return null;
        try{return (SavedData)SiteActors.invoke(fish,"state",new Class<?>[]{ServerLevel.class},p.serverLevel());}
        catch(RuntimeException|LinkageError incompatible){return null;}
    }
    private static CompoundTag marks(SavedData a){
        if(a==null)return null;
        try{return (CompoundTag)SiteActors.access(a,"claimed");}catch(RuntimeException missing){return null;}
    }
    private static int key(Bag bag){
        var fish=SiteActors.pier();
        if(fish!=null)for(int i=0;i<37;i++)if(bag.get(i).is(Items.TRIPWIRE_HOOK))try{
            if(Boolean.TRUE.equals(SiteActors.invoke(fish,"isKey",new Class<?>[]{ItemStack.class},bag.get(i))))return i;
        }catch(RuntimeException|LinkageError missing){return -1;}
        return -1;
    }
    private static boolean locked(ServerPlayer p,CompoundTag row){
        var marked=marks(archive(p));
        return !row.getBoolean("unlocked")&&marked!=null&&!marked.getBoolean(p.getStringUUID());
    }
    // If the server exits between the durable ledger decision and SavedData
    // becoming dirty, replay just this monotonic marker, never the reward.
    static void reconcile(ServerPlayer p){
        if(!Ledger.live(p.getServer())||p.level().dimension()!=Level.OVERWORLD||!current(p).getBoolean("unlocked"))return;
        var archive=archive(p);var ids=marks(archive);var k=p.getStringUUID();
        if(ids!=null&&!ids.getBoolean(k)){ids.putBoolean(k,true);archive.setDirty();}
    }
    static boolean hit(SiteFrame f,BlockPos pos,BlockState block){
        if(f==null||f.mode().equals("off"))return false;
        if(block.is(Blocks.CHEST))return f.local(-1,-3,3).equals(pos);
        if(!NorthHouses.street(f.design()))return false;
        return block.is(Blocks.STRIPPED_DARK_OAK_LOG)&&f.local(-3,0,4).equals(pos)
            ||block.is(Blocks.LANTERN)&&f.local(-3,1,4).equals(pos);
    }
    private static boolean here(ServerPlayer p,SiteFrame f){
        return p.level().dimension()==Level.OVERWORLD&&f==SiteBook.here(ROLE)&&SiteBook.visible(ROLE)
            &&Market.ready(p)&&SiteActors.pier()!=null;
    }
    private static boolean sight(ServerPlayer p,BlockPos pos,double range){
        if(!pos.closerToCenterThan(p.getEyePosition(),Math.min(range,p.blockInteractionRange()+.45)))return false;
        var hit=p.level().clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(pos),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.BLOCK&&pos.equals(hit.getBlockPos());
    }
    private static boolean wet(ServerPlayer p){return p.isEyeInFluid(FluidTags.WATER);}
    private static boolean breathing(ServerPlayer p){return !wet(p)||p.getAirSupply()>85;}
    private static boolean below(ServerPlayer p,SiteFrame f){
        var chest=f.local(-1,-3,3);
        return here(p,f)&&wet(p)&&p.getEyeY()<f.anchor().getY()-.31&&p.getAirSupply()>85
            &&p.level().getBlockState(chest).is(Blocks.CHEST)&&sight(p,chest,2.88);
    }
    private static boolean deck(ServerPlayer p,SiteFrame f,Entity npc){
        if(!here(p,f)||wet(p)||p.getY()<f.anchor().getY()-.22)return false;
        if(npc!=null)return ShopRole.identify(npc)==KEEPER&&Market.near(p,npc);
        return sight(p,f.local(-3,0,4),4.8)||sight(p,f.local(-3,1,4),4.8);
    }
    static boolean click(ServerPlayer p,BlockPos pos){
        var f=SiteBook.here(ROLE);var block=p.level().getBlockState(pos);
        if(f==null||p.level().dimension()!=Level.OVERWORLD||SiteActors.pier()==null||!hit(f,pos,block))return false;
        // Never intercept ordinary chests on a non-campaign map.
        if(f.mode().equals("legacy")&&(SiteBook.current==null||!SiteBook.current.original))return false;
        if(!here(p,f)||Page.busy(p)||!sight(p,pos,4.87))return true;
        reconcile(p);
        if(!breathing(p)){surface(p,f);return true;}
        boolean chest=block.is(Blocks.CHEST);
        if(chest&&below(p,f)){
            Page.open(p,()->below(p,f),false,()->{
                Page.locate(p,ROLE);
                splash(p,f);
                var row=current(p);
                boolean old=row.getBoolean("unlocked")&&row.getInt("mask")!=7||
                    locked(p,row)&&key(Bag.of(p))>=0;
                dive(p,f,old,"");
            });
        }else if(!wet(p)){
            Page.open(p,()->here(p,f)&&!wet(p)&&sight(p,pos,4.87),false,()->{
                Page.locate(p,ROLE);desk(p,f,null,0,chest?WATER:"");
            });
        }else surface(p,f);
        return true;
    }
    private static void splash(ServerPlayer p,SiteFrame f){
        var v=f.local(-.5,-1.89,3.47);
        p.serverLevel().sendParticles(ParticleTypes.BUBBLE,v.x,v.y,v.z,10,.21,.08,.23,.015);
        p.playNotifySound(SoundEvents.CHEST_OPEN,SoundSource.BLOCKS,.58f,.72f);
    }
    private static void surface(ServerPlayer p,SiteFrame f){
        var v=f.local(-1.68,-.4,3.55);
        p.serverLevel().sendParticles(ParticleTypes.BUBBLE,v.x,v.y,v.z,18,.2,.3,.2,.055);
        p.playNotifySound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE,SoundSource.BLOCKS,.5f,1.08f);
    }
    private static void hitch(ServerPlayer p,SiteFrame f,long shift,boolean old,int index,int mask,boolean wasOpen){
        if(!below(p,f)){Page.close(p);return;}
        String failed=Ledger.commit(p,(root,b)->{
            if(!below(p,f)||index<0||index>=3||!MarketEvents.service(p,"walrus.line"))return LOST;
            var all=root.getCompound(BOOK);var row=all.getCompound(p.getStringUUID());
            if(tied(row))return AGAIN;
            if(old){
                if(row.getBoolean("unlocked")!=wasOpen||row.getInt("mask")!=mask||(mask&(1<<index))!=0)return LOST;
                if(!wasOpen){
                    int slot=key(b);
                    if(!locked(p,row)||slot<0)return "Нужен старый ключ со дна.";
                    b.get(slot).shrink(1);row.putBoolean("unlocked",true);
                }
            }else{
                if(Shops.active()!=shift||commissioned(row,shift))return "Другой груз — со сменой прилива.";
                if(!b.take(new ItemStack(Items.STRING),2)||!b.take(new ItemStack(Items.COPPER_INGOT),1))
                    return "Нужны две нити и слиток меди.";
                row.putLong("shift",shift+1);
            }
            // Only the chosen object is on the other end of the line. A second
            // diver, a timeout and a later tide cannot change this selection.
            var tray=ClaimTray.seal(root,p,List.of((old?OLD:drift(shift)).get(index)),false);
            row.put("load",tray);row.putInt("slot",index);row.putBoolean("old",old);
            all.put(p.getStringUUID(),row);root.put(BOOK,all);
            return null;
        });
        if(failed!=null){dive(p,f,old,failed);return;}
        reconcile(p);surface(p,f);
        p.playNotifySound(SoundEvents.TRIPWIRE_ATTACH,SoundSource.BLOCKS,.74f,.85f);
        MarketEvents.cue(p,ROLE,"approved");
        dive(p,f,old,"");
    }
    private static void pull(ServerPlayer p,SiteFrame f,Entity npc,int tab,UUID expected){
        if(!deck(p,f,npc)){Page.close(p);return;}
        String error=Ledger.commit(p,(root,b)->{
            if(!deck(p,f,npc))return "Выйди на настил.";
            var row=record(root,p);var load=row.getCompound("load");
            String issue=ClaimTray.take(root,p,b,load,expected,-1,ROLE,"salvage_collected");
            if(issue!=null)return issue;
            if(row.getBoolean("old"))row.putInt("mask",row.getInt("mask")|1<<row.getInt("slot"));
            return null;
        });
        if(error!=null){desk(p,f,npc,tab,error);return;}
        MarketEvents.cue(p,ROLE,"completed");
        Settlement.reel(p);
        p.playNotifySound(SoundEvents.FISHING_BOBBER_RETRIEVE,SoundSource.BLOCKS,.8f,.78f);
        var v=f.local(-1.77,.04,3.54);
        p.serverLevel().sendParticles(ParticleTypes.SPLASH,v.x,v.y,v.z,24,.24,.14,.21,.068);
        var u=new Page(ROLE,"На палубе","В инвентаре");u.skin("diving");
        var form=u.form();form.addProperty("mode","land");
        ClaimTray.view(form,p,current(p).getCompound("load"));
        u.primary(119,193,162,25,"К лебёдке",()->desk(p,f,npc,tab,""));
        u.show(p);
    }
    private static void dive(ServerPlayer p,SiteFrame f,boolean old,String note){
        if(!below(p,f)){Page.close(p);return;}
        var row=current(p);var b=Bag.of(p);long shift=Shops.active();
        boolean open=row.getBoolean("unlocked"),haul=tied(row);
        int mask=row.getInt("mask");
        boolean box=open?mask!=7:locked(p,row)&&key(b)>=0;
        boolean original=box&&old;
        boolean clear=!commissioned(row,shift);
        boolean supply=b.count(new ItemStack(Items.STRING))>=2&&b.count(new ItemStack(Items.COPPER_INGOT))>0;
        String cost=original?open?"Замок открыт":"Старый ключ со дна":"Нить × 2  +  слиток меди";
        String sub=haul?"На канате. Наверх!":!note.isEmpty()?note:
            !original&&!clear?"Следующий груз через "+Shops.time():cost;
        var u=new Page(ROLE,haul?"Подцеплено":original?"Старый сундук":"Под пирсом",sub);u.skin("diving");
        var form=u.form();form.addProperty("mode",haul?"tied":"dive");
        form.addProperty("payable",original||supply&&clear);
        if(haul){
            ClaimTray.view(form,p,row.getCompound("load"));
            u.primary(112,192,176,25,"Всплываю",()->Page.close(p));
        }else{
            ClaimTray.describe(form,original?OLD:drift(shift));form.addProperty("old",original);
            form.addProperty("mask",original?mask:0);
            for(int i=0;i<3;i++){
                int k=i;boolean gone=original&&(mask&(1<<k))!=0;
                u.button(27+118*k,57,110,91,gone?"Пусто":"Подцепить "+(k+1),gone?"Уже поднято":cost,
                    !gone&&(original||supply&&clear)?()->hitch(p,f,shift,original,k,mask,open):null);
            }
            if(box)u.button(32,192,157,25,original?"Трал":"Старый сундук",()->dive(p,f,!original,""));
            u.button(box?204:112,192,box?163:176,25,"За воздухом",()->Page.close(p));
        }
        u.show(p);
    }
    static void offer(ServerPlayer p,Entity npc,int tab){
        var f=SiteBook.here(ROLE);
        if(f==null||SiteActors.pier()==null||!here(p,f)){
            galley(p,npc,tab);return;
        }
        reconcile(p);
        desk(p,f,npc,tab,"");
    }
    private static void galley(ServerPlayer p,Entity npc,int tab){
        Galley.offer(p,npc,KEEPER,()->Shops.browse(p,npc,KEEPER,tab,0,"",false),
            ()->JobCounter.letters(p,npc,tab));
    }
    private static void desk(ServerPlayer p,SiteFrame f,Entity npc,int tab,String msg){
        if(!here(p,f)||wet(p)){Page.close(p);return;}
        var row=current(p);var b=Bag.of(p);
        boolean full=tied(row),today=commissioned(row,Shops.active());
        boolean key=row.getBoolean("unlocked")?row.getInt("mask")!=7:locked(p,row)&&key(b)>=0;
        var label=full?"Сигнал снизу":"Красный буй";
        var u=new Page(ROLE,label,msg);u.skin("diving");
        var form=u.form();form.addProperty("mode",full?"reel":"pier");
        form.addProperty("key",key);form.addProperty("open",row.getBoolean("unlocked"));
        form.addProperty("sent",Integer.bitCount(row.getInt("mask")&7));
        form.addProperty("done",today);form.addProperty("time",Shops.time());
        form.addProperty("supply",b.count(new ItemStack(Items.STRING))>=2&&b.count(new ItemStack(Items.COPPER_INGOT))>0);
        if(full){
            var tray=row.getCompound("load");ClaimTray.view(form,p,tray);
            UUID id=tray.getUUID("job");
            u.primary(178,132,174,26,deck(p,f,npc)?"Поднять тюк":"К лебёдке",deck(p,f,npc)?()->pull(p,f,npc,tab,id):()->Page.close(p));
        }else{
            ClaimTray.describe(form,key?OLD:drift(Shops.active()));
            form.addProperty("mask",key?row.getInt("mask"):0);
            u.primary(178,132,174,26,today&&!key?"Оставить до смены":"К проруби",()->{
                surface(p,f);Page.close(p);
            });
        }
        if(npc!=null){
            u.button(23,193,94,25,"К прилавку",()->Shops.browse(p,npc,KEEPER,tab,0,"",false));
            u.button(122,193,114,25,"Коптильня",()->galley(p,npc,tab));
            u.button(241,193,135,25,"Спор с Моржом",()->JobCounter.letters(p,npc,tab));
        }else u.button(121,193,158,25,"На причал",()->Page.close(p));
        u.show(p);
    }
}
