package fw.market;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import static fw.market.SiteActors.*;

/** The original world has exactly one stick of dynamite. Keep its three
 * outcomes, access tests and actor sequence. Never roll a second vein. */
public final class Seam {
    private static final String KEY="beaverCache";
    private static final Class<?>[] NONE=new Class<?>[0],INT={int.class};
    private static final String[] NAMES={"Зелёная","Голубая","Лиловая"};
    private Seam(){}
    private static int chosen(Object round){return (int)invoke(round,"chosen",NONE);}
    private static boolean owns(Object round,ServerPlayer p,int route){
        return route>=0&&route<3&&(boolean)invoke(round,"owns",new Class<?>[]{UUID.class,int.class},p.getUUID(),route);
    }
    static void map(ServerPlayer p,Entity actor,int tab){listen(p,actor,tab,-1,Sounding.marks(p));}
    private static void listen(ServerPlayer p,Entity actor,int tab,int lane,int samples){
        if(!Market.near(p,actor)||!(actor instanceof groundwork.BeaverMiner)||!SiteBook.visible("beaver"))return;
        Object mine=SiteActors.mine(),data=mine==null?null:access(mine,"current");
        Object round=data==null?null:access(data,"round");
        int selected=round==null?-2:chosen(round);
        var u=new Page("beaver","Штольни","Одна связка на всю шахту");u.skin("winch");
        var form=u.form();form.addProperty("mode","survey");
        form.addProperty("marked",selected<0?lane:selected);
        String note;
        if(selected==-1){
            note=samples==0?"У завалов стоят приборы. Дойди до каждого по рельсам.":"Выбери цвет и послушай записанное эхо.";
            if(lane>=0&&(samples&1<<lane)==0)note="Нет замера. За этим цветом придётся идти вслепую.";
            if(lane>=0&&(samples&1<<lane)!=0){
                Object result=invoke(round,"outcome",INT,lane);
                note=switch(result.toString()){
                    case "VEIN"->"Коротко звякнуло. Крепкая порода, есть вкрапления.";
                    case "SPIDERS"->"По рельсу тянутся нити. За завалом скребутся.";
                    default->"Долгое гулкое эхо. За завалом большая пустота.";
                };
            }
            for(int i=0;i<3;i++){
                int route=i;
                u.button(31+115*i,57,108,66,NAMES[i],(samples&(1<<i))!=0?"Послушать эхо":"Нет замера",()->{
                    var type=invoke(round,"outcome",INT,route).toString();
                    if((samples&1<<route)!=0&&Settlement.sounds("beaver")){
                        p.playNotifySound(SoundEvents.ANVIL_HIT,SoundSource.BLOCKS,.24f,type.equals("VEIN")?1.32f:.57f);
                        if(type.equals("SPIDERS"))p.playNotifySound(SoundEvents.SPIDER_AMBIENT,SoundSource.HOSTILE,.33f,.92f);
                        if(type.equals("EMPTY"))p.playNotifySound(SoundEvents.STONE_HIT,SoundSource.BLOCKS,.57f,.54f);
                    }
                    listen(p,actor,tab,route,samples);
                });
            }
            if(lane>=0)u.primary(76,155,248,27,((samples&1<<lane)==0?"Взорвать вслепую · ":"Потратить связку · ")+NAMES[lane],"Эта штольня откроется только тебе. Второй связки нет.",()->{
                if(!Market.near(p,actor)||SiteActors.mine()!=mine||access(mine,"current")!=data||chosen(round)!=-1
                    ||Winch.occupied()||((groundwork.BeaverMiner)actor).phase()!=0){
                    MarketEvents.cue(p,"beaver","denied");
                    listen(p,actor,tab,lane,samples);return;
                }
                Page.close(p);
                invoke(mine,"select",new Class<?>[]{ServerPlayer.class,int.class,groundwork.BeaverMiner.class},p,lane,actor);
            });
        }else if(selected<0)note="Бригадир ещё не принял шахту.";
        else if((boolean)invoke(round,"claimed",NONE))note="Тайник уже разобрали. Подъёмник работает каждую смену.";
        else if(!owns(round,p,selected))note="Связка ушла другой бригаде. У подъёмника своя очередь.";
        else note=(boolean)access(data,"gateOpened")?"Твой проход открыт. Тайник у дальнего отбойника.":"Отойди от завала, фитиль уже горит.";
        form.addProperty("message",note);form.addProperty("sampled",samples);
        form.addProperty("selected",selected);form.addProperty("railBusy",Winch.occupied());
        u.button(29,201,168,24,"К подъёмнику",()->Winch.open(p,actor,tab));
        u.button(202,201,168,24,"Обход шахты",()->JobCounter.survey(p,actor,tab));
        u.show(p);
    }

    /** Called only after Groundwork has checked ownership, the opened gate
     * and both cave spiders. True consumes the old direct inventory path. */
    @SuppressWarnings("unchecked")
    public static boolean reveal(ServerPlayer p,BlockPos chest,Object mine){
        if(Market.cashOnly()||!SiteBook.managed())return false;
        // Never fall back to a second, unjournalled reward if our ledger is locked.
        if(!Ledger.live(p.getServer())||SiteActors.mine()!=mine)return true;
        if(!Market.ready(p)||Page.busy(p))return true;
        var data=(SavedData)access(mine,"current");
        Object round=access(data,"round");int r=chosen(round);
        if(!owns(round,p,r)||!at(p,chest,r))return true;
        if(!Ledger.data().contains(KEY)){
            var out=invoke(round,"outcome",INT,r);
            var stacks=(List<ItemStack>)invoke(mine,"items",new Class<?>[]{ServerLevel.class,out.getClass()},p.serverLevel(),out);
            if(Ledger.update(root->{
                if(root.contains(KEY)||!at(p,chest,r))return "Уже вскрыт.";
                root.put(KEY,ClaimTray.seal(root,p,stacks,false));return null;
            })!=null)return true;
        }
        var tray=Ledger.data().getCompound(KEY);
        if(!ClaimTray.belongs(tray,p))return true;
        if(!ClaimTray.open(tray)){finish(p,data,round,r);return true;}
        p.serverLevel().playSound(null,chest,SoundEvents.CHEST_OPEN,SoundSource.BLOCKS,.71f,.81f);
        Page.open(p,()->at(p,chest,r)&&access(mine,"current")==data&&owns(round,p,r),false,()->{
            Page.locate(p,"beaver");show(p,data,round,r,null);
        });
        return true;
    }
    private static boolean at(ServerPlayer p,BlockPos chest,int r){
        var frame=SiteBook.here("beaver");
        if(frame==null||!SiteBook.visible("beaver")||!frame.local(7*(r-1),0,-14).equals(chest)||
           !p.level().getBlockState(chest).is(Blocks.CHEST)||!chest.closerToCenterThan(p.position(),5))return false;
        var hit=p.level().clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),Vec3.atCenterOf(chest),
            net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
        return chest.equals(hit.getBlockPos());
    }
    private static void finish(ServerPlayer p,SavedData data,Object round,int r){
        // The journal is authoritative. Only mirror a successful withdrawal;
        // after a crash between the saves, a second click just repairs this bit.
        if((boolean)invoke(round,"claim",new Class<?>[]{UUID.class,int.class},p.getUUID(),r)){
            data.setDirty();p.serverLevel().getDataStorage().save();
        }
    }
    private static void show(ServerPlayer p,SavedData data,Object round,int r,String error){
        var tray=Ledger.data().getCompound(KEY);
        var u=new Page("beaver","Тайник · "+NAMES[r],"Твоя штольня");u.skin("winch");
        var form=u.form();boolean loaded=ClaimTray.open(tray);
        form.addProperty("mode",loaded?"cache":"delivered");form.addProperty("err",error==null?"":error);
        ClaimTray.view(form,p,tray);
        if(loaded)u.primary(74,141,252,31,"Забрать содержимое",()->{
            String reason=Ledger.commit(p,(root,b)->ClaimTray.take(root,p,b,root.getCompound(KEY),tray.getUUID("job"),-1,"beaver","cache_opened"));
            if(reason==null){
                finish(p,data,round,r);p.playNotifySound(SoundEvents.BUNDLE_INSERT,SoundSource.PLAYERS,.8f,.9f);
            }
            show(p,data,round,r,reason);
        });
        u.button(84,201,232,24,loaded?"Оставить в тайнике":"Закрыть",()->Page.close(p));
        u.show(p);
    }
}
