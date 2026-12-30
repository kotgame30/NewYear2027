package fw.market.guide;

import java.util.List;
import fw.market.guide.MarketBook.*;

/** JDK 21 regression check for the catalogue projection. No client or JEI required. */
public final class GuideCheck {
    private static void check(boolean valid, String why) {
        if (!valid) throw new AssertionError(why);
    }

    private static Row sale(int price) {
        return MarketBook.project(true,"foma.glock","Фома","STOCK",
            new Good("tacz:ammo#tacz:9mm",24),null,price,State.CURRENT).orElseThrow();
    }

    private static Row quartz(String id, String who, int amount) {
        return MarketBook.project(true,id,who,"SWAP",new Good("minecraft:diorite",amount),
            new Good("minecraft:quartz",4),0,State.REPEAT).orElseThrow();
    }

    public static void main(String[] args) {
        var crow=quartz("crow.w07_quartz","Ворон",32);
        var sable=quartz("sable.w07_quartz","Соболь",48);
        var gun=sale(5);
        var quartz=crow.route().result();
        check(crow.route().cost().qty()==32 && quartz.equals(new Good("minecraft:quartz",4)),"swap");
        check(gun.route().cost().equals(new Good("frostmarket:coin",5)) &&
            !gun.route().result().equals(new Good("tacz:ammo#tacz:12g",24)),"typed price");
        var pearls=MarketBook.project(true,"grinch.pantry_ender_pearl","Гринч","STOCK",
            new Good("minecraft:ender_pearl",4),null,4,State.REPEAT).orElseThrow();
        check(pearls.route().fixedPrice(pearls.state()) && !gun.route().fixedPrice(gun.state()) &&
            !crow.route().fixedPrice(crow.state()),"permanent stock");
        for (String kind:List.of("ORDER","PERSONAL","FIRST","unknown"))
            check(MarketBook.project(true,"x","Ворон",kind,quartz,null,3,State.CURRENT).isEmpty(),kind);
        check(MarketBook.project(false,"x","Фома","STOCK",quartz,null,1,State.CURRENT).isEmpty(),"access");
        check(MarketBook.project(true,"x","Ворон","SWAP",quartz,null,0,State.CURRENT).isEmpty(),"invalid swap");

        var book=new MarketBook();
        var offers=List.of(crow,sable,gun);
        var cards=book.apply(1,offers).add();
        check(cards.size()==3,"different vendors");
        var card=cards.get(2);
        check(book.apply(2,List.of(crow,sable,new Row(gun.route(),State.SOLD_OUT,0))).empty() &&
            card.state()==State.SOLD_OUT && card.left()==0,"stock changed in place");
        check(book.apply(3,List.of(crow,sable)).hide().getFirst()==card,"hide");
        check(book.apply(2,offers).empty() && !card.visible(),"stale");
        check(book.apply(4,offers).show().getFirst()==card,"restore same identity");
        try {
            book.apply(5,List.of(gun,sale(6)));
            throw new AssertionError("duplicate offer");
        } catch (IllegalArgumentException expected) { }
        var revised=List.of(sale(6),sable,crow);
        var change=book.apply(5,revised);
        check(change.hide().getFirst()==card && change.add().size()==1,"price change");
        for (int i=6;i<1006;i++) check(book.apply(i,revised).empty(),"repeat");

        GuideCache.accept(9,offers,1);
        var connected=new MarketBook();
        int[] counts={0,0};
        GuideCache.bind((n,rows)->{
            var d=connected.apply(n,rows);
            counts[0]+=d.add().size()+d.show().size()-d.hide().size();
            counts[1]++;
        });
        GuideCache.accept(8,List.of(),0);
        GuideCache.accept(10,List.of(gun,gun),0);
        check(counts[0]==3 && counts[1]==1 && GuideCache.removed()==1,"early or invalid snapshot");
        GuideCache.disconnect();
        check(counts[0]==0 && GuideCache.removed()==0,"logout");
        GuideCache.accept(0,List.of(pearls),0);
        check(counts[0]==1 && counts[1]==3,"different profile");
        GuideCache.unbind();
        GuideCache.disconnect();
        System.out.println("GuideCheck OK");
    }
}
