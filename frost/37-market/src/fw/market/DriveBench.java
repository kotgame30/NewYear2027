package fw.market;

import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static fw.market.Resident.*;

/** A one-off service at the mechanic, independent of the atlas' ten quest indices.
 * The prop is the existing spruce stump. No lootable mechanism or second NPC. */
final class DriveBench {
    static final String KEY="drive_service_1";
    private static final UUID MINER=UUID.fromString("c87ef1b9-c79f-4773-8db6-31c8adaf8622");
    private static CompoundTag record(ServerPlayer p){return Ledger.data().getCompound(KEY).getCompound(p.getStringUUID());}
    static String title(ServerPlayer p){return switch(record(p).getInt("step")){
        case 1->"Проверь вращение";case 2->"Привод проверен";case 3->"Привод в порядке";
        default->"Проверка привода";};}
    static BlockPos at(Entity npc){
        // The stump stays beside the track even while the miner walks to the charge.
        var f=SiteBook.here("beaver");if(f!=null)return f.local(5,0,5);
        var off=new BlockPos(2,0,1).rotate(net.minecraft.world.level.block.Rotation.values()[
            Math.floorMod(Math.round(npc.getYRot()/90f),4)]);
        return npc.blockPosition().offset(off);
    }
    private static boolean intact(Entity npc){return npc.level().getBlockState(at(npc)).is(Blocks.STRIPPED_SPRUCE_LOG);}
    static void signal(ServerPlayer p){
        if(record(p).getInt("step")!=1)return;
        var npc=p.serverLevel().getEntity(MINER);
        if(npc==null||p.distanceToSqr(npc)>144||!intact(npc))return;
        Vec3 v=Vec3.atBottomCenterOf(at(npc).above());
        p.serverLevel().sendParticles(p,ParticleTypes.WAX_OFF,false,v.x,v.y+.12,v.z,3,.13,.04,.13,.03);
    }
    private static boolean valid(ServerPlayer p,Entity npc){
        return Market.ready(p)&&npc.getUUID().equals(MINER)&&Market.near(p,npc)&&ShopRole.identify(npc)!=null;
    }
    static boolean click(ServerPlayer p,BlockPos pos){
        if(!p.level().getBlockState(pos).is(Blocks.STRIPPED_SPRUCE_LOG)||!Market.ready(p)
            ||Page.busy(p)||!SiteBook.visible("beaver"))return false;
        Entity npc=p.serverLevel().getEntity(MINER);
        if(npc==null||!pos.equals(at(npc))||!intact(npc))return false;
        BooleanSupplier check=()->valid(p,npc)&&intact(npc)&&pos.equals(at(npc))&&pos.closerToCenterThan(p.position(),4.5);
        Page.open(p,check,false,()->{
            Page.locate(p,"beaver");
            if(record(p).getInt("step")==1)dial(p,npc,true,"");
            else{
                var role=ShopRole.identify(npc);
                Resident.enter(p,npc,role);
                open(p,npc,()->Resident.service(p,npc,role,0));
            }
        });
        return true;
    }
    static void open(ServerPlayer p,Entity npc,Runnable back){
        if(!valid(p,npc))return;
        var data=record(p);int step=data.getInt("step");
        if(step==1&&!intact(npc)){dial(p,npc,false,"Стойку убрали. Продолжим на моём запасном стенде.");return;}
        var u=new Page("beaver","Бобёр  ·  "+title(p),"Мастерская    ·    Пробная ось");u.skin("letter");
        u.bigIcon(32,64,39,step<2?"create:cogwheel":"create:shaft","Учебный привод");
        u.large(83,56,292,step==0?"Поменяли привод":step==1?"Стенд у бревна":step==2?"Работает!":"Всё ещё крутится",GREEN);
        String copy=switch(step){
            case 1->"Закрой окно и нажми ПКМ по торцу елового бревна рядом со мной. Я отметил его искрами. Подбери зацепление и проверь вал.";
            case 2->"Сошлось с меткой. Держи два настоящих вала на свою линию. Результат сохранён, можешь освободить место и вернуться.";
            case 3->"Теперь и сам знаешь. Каждая пара внешних шестерён меняет направление. Если понадобится ещё вал, распили андезитовый сплав.";
            default->"Мне нужна вторая пара глаз. Я кручу ведущую шестерню вправо. Подбери зацепление так, чтобы ведомый вал вращался по метке.";
        };
        u.wrap(83,78,286,6,copy);
        u.note(16,144,368,32,"personal");u.icon(26,151,"create:shaft","Вал × 2");
        u.text(51,155,314,step==3?"Два вала уже выданы. Спасибо за помощь.":"Два вала один раз · твои детали не нужны",GREEN);
        u.button(16,191,110,22,"Назад",()->{if(step==0)MarketEvents.cue(p,"beaver","decline");back.run();});
        if(step==0)u.primary(132,191,252,22,"Возьмусь за проверку",()->{
            String reason=Ledger.update(root->{
                var all=root.getCompound(KEY);if(all.contains(p.getStringUUID())||!valid(p,npc))return "Уже принято.";
                var row=new CompoundTag();row.putUUID("job",UUID.randomUUID());row.putInt("step",1);
                row.putBoolean("clockwise",row.getUUID("job").getLeastSignificantBits()<0);
                all.put(p.getStringUUID(),row);root.put(KEY,all);
                MarketEvents.record(root,row.getUUID("job"),p.getUUID(),"service_accepted","beaver","create:shaft",1,"accepted",0,0);
                return null;
            });
            if(reason==null)MarketEvents.cue(p,"beaver","accept");
            open(p,npc,back);
        });
        if(step==1)u.primary(132,191,252,22,"К стенду",()->{Page.close(p);signal(p);});
        if(step==2)u.primary(132,191,252,22,"Получить два вала",()->{
            String error=Ledger.commit(p,(root,b)->{
                var row=root.getCompound(KEY).getCompound(p.getStringUUID());
                if(row.getInt("step")!=2||!valid(p,npc))return "Проверка уже принята.";
                var item=CatalogIcon.stack("create:shaft");
                if(item.isEmpty())return "Валы сейчас недоступны. Выдача сохранена.";
                if(!b.add(item.copyWithCount(2)))return Shops.FULL;
                row.putInt("step",3);
                MarketEvents.record(root,row.getUUID("job"),p.getUUID(),"service_claimed","beaver","create:shaft",2,"free",0,0);
                return null;
            });
            if(error==null){MarketEvents.cue(p,"beaver","completed");open(p,npc,back);}
            else {MarketEvents.cue(p,"beaver","denied");Shops.browse(p,npc,ShopRole.identify(npc),1,0,error,true);}
        });
        u.hint("У каждого свой стенд. Твой помощник может подсказать решение.");u.show(p);
    }
    private static void dial(ServerPlayer p,Entity npc,boolean atBlock,String note){
        if(!valid(p,npc)||record(p).getInt("step")!=1){Page.close(p);return;}
        var row=record(p);boolean extra=row.getBoolean("idler"),target=row.getBoolean("clockwise");
        var u=new Page("beaver","Стенд  ·  Вид сверху","Ведущая крутится по часовой стрелке");u.skin("letter");
        var sheet=u.form();sheet.addProperty("station","drive");
        sheet.addProperty("target",target);sheet.addProperty("idler",extra);
        sheet.addProperty("note",note);
        u.large(29,48,344,target?"Нужен ход по часовой":"Нужен ход против часовой",INK);
        int start=extra?98:138;
        u.gear(start,79,44,1);
        if(extra)u.gear(start+42,79,44,-1);
        u.gear(start+(extra?84:42),79,44,extra?1:-1);
        u.text(21,92,77,"Ведущая",INK);
        u.text(247,92,124,extra?"По часовой":"Против часовой",GREEN);
        u.text(25,132,355,"Одна пара меняет направление. Сколько пар сейчас?",INK);
        u.wrap(25,150,355,3,note.isEmpty()?"Промежуточная шестерня остаётся на стенде.":note);
        u.button(16,191,187,22,extra?"Убрать промежуточную":"Вставить шестерню",()->{
            String err=Ledger.update(root->{
                var live=root.getCompound(KEY).getCompound(p.getStringUUID());
                if(!valid(p,npc)||live.getInt("step")!=1||live.getBoolean("idler")!=extra)return "Проверка изменилась.";
                live.putBoolean("idler",!extra);return null;
            });
            if(err==null){
                if(Settlement.active("beaver"))MarketEvents.cue(p,"beaver","mesh");
                else p.playNotifySound(SoundEvents.CHISELED_BOOKSHELF_INSERT,SoundSource.BLOCKS,.7f,1.3f);
            }
            dial(p,npc,atBlock,err==null?"Зацепление изменилось.":err);
        });
        u.primary(209,191,175,22,"Проверить вал",()->{
            if(extra!=target){MarketEvents.cue(p,"beaver","doubt");dial(p,npc,atBlock,"Крутится в другую сторону. Измени зацепление.");return;}
            String result=Ledger.update(root->{
                var live=root.getCompound(KEY).getCompound(p.getStringUUID());
                if(!valid(p,npc)||live.getInt("step")!=1||live.getBoolean("idler")!=live.getBoolean("clockwise")
                   ||atBlock&&!intact(npc))return "Сверь метку ещё раз.";
                live.putInt("step",2);
                MarketEvents.record(root,live.getUUID("job"),p.getUUID(),"drive_checked","beaver","create:shaft",1,"success",0,0);
                return null;
            });
            if(result!=null){dial(p,npc,atBlock,result);return;}
            MarketEvents.cue(p,"beaver","run");
            if(!Settlement.active("beaver"))p.playNotifySound(SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.41f,1.25f);
            var view=new Page("beaver","Привод проверен","Результат сохранён");view.skin("letter");
            view.bigIcon(34,80,40,"create:shaft","Два вала");
            view.wrap(94,87,262,4,"Вал вращается по метке. Теперь загляни к Бобру за деталями.");
            view.primary(23,185,354,24,"К Бобру",()->Page.close(p));view.show(p);
        });
        u.hint("Положение шестерни сохранится после выхода.");u.show(p);
    }
}
