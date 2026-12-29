package fw.market;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import static fw.market.Resident.*;

/** The pier provisioner. Only two catalogue swaps can be mounted on this
 * rack. Both use the same live limit and receipt as the regular counter. */
final class Galley {
    private static ShopCatalog.Offer stock(ServerPlayer p,ShopRole role,boolean fish){
        String key=fish?"walrus.smoke":"walrus.rations";
        var payment=fish?Items.COD:Items.DRIED_KELP;
        var food=fish?Items.COOKED_COD:Items.COOKED_BEEF;
        for(var o:Shops.settlement().getOrDefault(role,List.of())){
            if(!o.id().equals(key)||!o.swap()||o.goods().item()!=payment||o.receive().item()!=food||!OfferRules.visible(p,o))continue;
            return o;
        }
        return null;
    }
    private static int left(ServerPlayer p,ShopCatalog.Offer o,long shift){
        return o==null?0:Shops.remaining(Ledger.data().getCompound("shops"),p.getStringUUID(),shift,o);
    }
    static void offer(ServerPlayer p,Entity npc,ShopRole role,Runnable back,Runnable greet){
        var bag=Bag.of(p);
        var cod=stock(p,role,true);
        var ration=stock(p,role,false);
        long now=Shops.active();
        boolean seaweed=ration!=null&&left(p,ration,now)>0&&(
            p.getMainHandItem().is(Items.DRIED_KELP)||left(p,cod,now)==0||
            bag.count(ration.goods().sample())>=ration.goods().amount()&&bag.count(cod.goods().sample())<cod.goods().amount());
        show(p,npc,role,back,greet,!seaweed,"",false);
    }
    private static void show(ServerPlayer p,Entity npc,ShopRole role,Runnable back,Runnable greet,
                             boolean fish,String message,boolean error){
        if(!Market.near(p,npc)||ShopRole.identify(npc)!=role){Page.close(p);return;}
        var bag=Bag.of(p);
        long shift=Shops.active();
        var o=stock(p,role,fish);
        int stock=left(p,o,shift);
        boolean available=stock>0;
        int have=o==null?0:bag.count(o.goods().sample());
        int cost=o==null?0:o.goods().amount();
        int get=o==null?0:o.receive().amount();
        var u=new Page("walrus","Морж  ·  На вылазку",bag.funds());u.skin("letter");
        var form=u.form();form.addProperty("station","galley");
        form.addProperty("fish",fish);form.addProperty("left",stock);
        form.addProperty("have",have);form.addProperty("need",cost);
        form.addProperty("take",get);form.addProperty("done",!message.isEmpty()&&!error);
        Runnable switcher=()->show(p,npc,role,back,greet,!fish,"",false);
        if(fish){
            u.primary(17,45,103,21,"Коптильня",null);
            u.button(122,45,90,21,"Сухпаёк",switcher);
        }else{
            u.button(17,45,103,21,"Коптильня",switcher);
            u.primary(122,45,90,21,"Сухпаёк",null);
        }
        u.text(231,52,146,o==null?"Сейчас нет":available?"Осталось партий  "+stock:"Партии закончились",available?GREEN:RED);
        if(o!=null){
            u.bigIcon(42,91,32,o.goods().id(),o.goods().name());
            u.bigIcon(229,91,32,o.receive().id(),o.receive().name());
            u.text(92,92,80,fish?"Сырая треска":"Ламинария",INK);
            u.text(92,109,80,"Есть  "+have+" / "+cost,have>=cost?GREEN:RED);
            u.text(286,92,91,fish?"Жареная треска":"Стейк",INK);
            u.large(286,109,91,"× "+get,GREEN);
        }else u.wrap(54,91,304,2,"Этот припас пока не достать. Загляни за другой партией.");
        String detail=message.length()>0?message:!available?"Спроси в лавке о других припасах.":
            fish?"Здесь копчу без соли. В дальний путь — самое то.":"Принимаю только сушёную ламинарию.";
        u.wrap(22,147,200,3,detail,error?RED:INK);
        Runnable pack=()->{
            var issue=Shops.settle(p,npc,role,o,shift,"",1,0,-1);
            boolean ok=issue==null;
            String result=ok?"Получено  ·  "+o.payout():issue.startsWith("Нужна полная партия")?
                (fish?"Нужна сырая треска":"Нужна сушёная ламинария")+" × "+cost+".":issue;
            if(ok)Settlement.provisions(p,npc,fish);
            show(p,npc,role,back,greet,fish,result,!ok);
        };
        if(available)u.primary(233,145,145,26,fish?"Закоптить "+cost:"Собрать паёк",o.line(),pack);
        else u.button(233,145,145,26,"Сменить припас",switcher);
        u.button(16,190,84,22,"Назад",back);
        u.button(104,190,125,22,"К обменам",()->Shops.browse(p,npc,role,2,0,"",false));
        u.button(233,190,151,22,"Узнать о клёве",greet);
        u.hint("Улов с причала пригодится на вылазке.");
        u.show(p);
    }
}
