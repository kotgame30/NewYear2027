package fw.market;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import static fw.market.Resident.*;

/** The flue tester is a bypass on the boiler. It samples the real hearth,
 * weather and shift. It never lets a visitor turn off the public stove. No
 * fuel is removed on a test or on closing the screen. */
final class Flue {
    private static int draft(ServerPlayer p,long shift){
        var level=p.serverLevel();
        var home=SiteBook.moved("yeti");
        BlockPos at=home==null?new BlockPos(1653,65,-1571):home.local(-2,0,-2);
        var state=level.getBlockState(at);
        if(!state.is(Blocks.CAMPFIRE)||!state.getValue(CampfireBlock.LIT))return 0;
        return level.isThundering()?2:level.isRaining()?3:4+Math.floorMod(shift,2);
    }
    private static String air(int target){
        return switch(target){
            case 2 -> "Грозовой ветер";case 3 -> "Сырой воздух";
            case 4 -> "Ровный ветер";case 5 -> "Затишье";default -> "Очаг погас";
        };
    }
    static void offer(ServerPlayer p,Entity npc,ShopRole role,Runnable back,Runnable greet){
        show(p,npc,role,back,greet,3,-1,"",false);
    }
    private static void show(ServerPlayer p,Entity npc,ShopRole role,Runnable back,Runnable greet,
                             int notch,int previous,String note,boolean error){
        if(!Market.near(p,npc)||ShopRole.identify(npc)!=role){Page.close(p);return;}
        long shift=Shops.active();
        int target=draft(p,shift);
        boolean cold=target==0,ready=notch==target;
        int reading=cold?0:Math.clamp(3+notch-target,0,6);
        String condition=cold?"Нужен огонь":ready?"Тяга в норме":notch<target?"Тяга слабая":"Уносит жар";
        var bag=Bag.of(p);
        var order=Shops.settlement().getOrDefault(role,List.of()).stream()
            .filter(o->o.id().equals("yeti.coals")&&o.kind()==ShopCatalog.Kind.FIRST&&
                o.goods().item()==Items.CHARCOAL&&OfferRules.visible(p,o)).findFirst().orElse(null);
        int stock=order==null?0:Shops.remaining(Ledger.data().getCompound("shops"),p.getStringUUID(),shift,order);
        int count=order==null?0:bag.count(order.goods().sample());
        int need=order==null?0:order.goods().amount();
        int coins=order==null?0:OfferRules.total(p,order,1);
        boolean open=stock>0&&coins>0;
        String cargo=!open?order==null?"Сейчас топливо не принимаю":"Первая поставка закрыта":
            "Древесный уголь × "+need;
        var u=new Page("yeti","Йети  ·  Котельная",bag.funds());u.skin("letter");
        var form=u.form();form.addProperty("station","flue");form.addProperty("reading",reading);
        form.addProperty("from",previous<0?reading:previous);form.addProperty("notch",notch);
        form.addProperty("ready",ready);form.addProperty("cold",cold);
        // Classic view is fully keyboard-operable without the skins or sound.
        u.text(35,65,112,"Тяга   "+reading+" / 6");
        u.text(35,84,112,"Норма   3");
        u.text(35,103,112,"Заслонка   "+notch+" / 6");
        u.large(172,51,196,condition,ready?GREEN:RED);
        u.text(172,72,200,air(target)+"   ·   "+(cold?"—":notch+" / 6"),INK);
        u.bigIcon(173,96,23,"minecraft:charcoal","Древесный уголь");
        u.text(204,93,170,cargo,GREEN);
        u.text(204,109,170,open?"При себе  "+count+" / "+need:"Можно просто проверить тягу.",INK);
        u.wrap(171,133,200,2,note.isBlank()?
            cold?"Проверь, горит ли очаг.":ready?(open?"Подходит. Приму всю партию.":"Заслонка стоит как надо."):
            notch<target?"Открой заслонку до зелёной метки.":"Прикрой заслонку до зелёной метки.":
            note,error?RED:INK);
        u.button(18,157,72,23,"Прикрыть",notch>0&&!cold?()->adjust(p,npc,role,back,greet,notch-1,reading):null);
        u.button(94,157,72,23,"Открыть",notch<6&&!cold?()->adjust(p,npc,role,back,greet,notch+1,reading):null);
        if(open)u.primary(171,157,209,23,"Сдать "+need+"  ·  +"+coins+" мон.","Проверка тяги бесплатна. Сдаётся одна партия.",()->{
            if(!ready||draft(p,Shops.active())!=target){
                MarketEvents.cue(p,role.face,"doubt");
                show(p,npc,role,back,greet,notch,reading,ready?"Ветер переменился. Проверь тягу.":"Сначала выставь тягу. Топливо оставь у себя.",true);
                return;
            }
            String problem=Shops.settle(p,npc,role,order,shift,"",1,coins,-1);
            String reason=problem==null?"Принято "+need+" шт.   ·   +"+coins+" мон.":
                problem.startsWith("Нужна полная партия")?"Нужно "+need+" шт. древесного угля без меток.":problem;
            show(p,npc,role,back,greet,notch,reading,reason,problem!=null);
        });else u.button(171,157,209,23,"Другие поставки",()->Shops.browse(p,npc,role,0,0,"",false));
        u.button(16,190,90,22,"Назад",back);
        u.button(111,190,114,22,"Взять чай","Два корня имбиря, сахар и стеклянная бутылочка.",
            ()->Shops.browse(p,npc,role,1,0,"",false));
        u.button(230,190,154,22,"Поприветствовать",greet);
        u.hint("Для очага — обычный уголь и еловое полено.");
        u.show(p);
    }
    private static void adjust(ServerPlayer p,Entity npc,ShopRole role,Runnable back,Runnable greet,int notch,int previous){
        int target=draft(p,Shops.active());
        int reading=target==0?0:Math.clamp(3+notch-target,0,6);
        Settlement.valve(p,npc,notch,reading);
        if(notch==target&&target!=0)MarketEvents.cue(p,role.face,"approved");
        show(p,npc,role,back,greet,notch,previous,"",false);
    }
}
