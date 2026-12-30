package fw.market;

import fw.market.api.CashDesk.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** Exact server rules only. In particular components, appraisal points and wear are
 * independent of the offer price. The fence does not price unknown decorated variants. */
final class GarageRates {
    static final int CAP=12;
    private static final Set<String> BID=Set.of("minecraft:diamond","minecraft:emerald","minecraft:iron_ingot","minecraft:gold_ingot");
    private final Map<Product,Price> prices=new LinkedHashMap<>();
    private final String revision;
    GarageRates(Path dir)throws IOException{
        Path file=dir.resolve("garage.tsv");
        if(Files.notExists(file))try(InputStream in=GarageRates.class.getResourceAsStream("/catalog/garage.tsv")){
            Files.copy(Objects.requireNonNull(in),file);
        }
        int index=0;
        for(String row:Files.readAllLines(file)){
            index++;
            if(row.isBlank()||row.stripLeading().startsWith("#"))continue;
            try{
                var a=row.split("\t",-1);
                if(a.length!=10||!Set.of("true","false").contains(a[5])||unsafe(a[0]))throw new IllegalArgumentException();
                var id=ResourceLocation.parse(a[0].split("@",2)[0]);
                var optional=BuiltInRegistries.ITEM.getOptional(id);
                if(optional.isEmpty())continue;
                int points=n(a,2),portion=n(a,3),wear=n(a,4);
                if(points<1||points>20000||portion<1||portion>99||wear<0||wear>100)throw new IllegalArgumentException();
                var product=new Product(a[0],a[1],points,portion,wear,Boolean.parseBoolean(a[5]));
                int sell=n(a,6),redeem=n(a,7),cost=n(a,8),parts=n(a,9);
                if(redeem<1||redeem>50000||cost<1||cost>50000||parts<1||parts>65535||
                    sell<0||sell>50000||(long)sell>(long)Math.min(redeem,cost)*parts)throw new IllegalArgumentException();
                if(!BID.contains(a[0])||wear!=0||!safeSale(optional.get(),portion,sell,parts))sell=0;
                if(prices.putIfAbsent(product,new Price(sell,redeem,cost,parts))!=null){
                    prices.remove(product);throw new IllegalArgumentException();
                }
            }catch(RuntimeException invalid){
                System.err.println("[FrostMarket] Ignoring unsafe garage.tsv line "+index);
            }
        }
        revision="garage/1/"+UUID.nameUUIDFromBytes(prices.toString().getBytes(StandardCharsets.UTF_8));
    }
    private static int n(String[] a,int i){return Integer.parseInt(a[i]);}
    private static boolean unsafe(String key){
        return !key.matches("[a-z0-9._-]+:[a-z0-9._/-]+(@[a-z0-9._-]+:[a-z0-9._/-]+)?")||
            key.startsWith("frostmarket:")||key.contains("backpack")||key.contains("shulker")||
            key.contains("lucky_coin")||key.contains("bundle")||key.contains("atlas")||
            key.startsWith("tacz:")||key.contains("container")||key.endsWith("gold_nugget");
    }
    private static boolean safeSale(Item item,int portion,int sell,int parts){
        if(Legacy.sells(item))return false;
        for(var group:Shops.catalog.lists().values())for(var offer:group){
            if(offer.swap()&&offer.receive().item()==item)return false;
            if(offer.sell()&&offer.goods().item()==item){
                // Even at the lowest permitted skill/bargaining price, never a profitable return.
                // Foma negotiates bundles. Test every affordable lot instead of rounding
                // the one-unit price down and locking safe small consignments.
                int bound=offer.id().startsWith("foma.")?offer.limit():1;
                for(int n=1;n<=bound;n++){
                    long floor=OfferRules.floor(n*offer.price());
                    if((long)sell*offer.goods().amount()*n>floor*portion*parts)return false;
                }
            }
        }
        return true;
    }
    String version(){return revision;}
    Price get(Product p){return prices.get(p);}
    static int balance(net.minecraft.nbt.CompoundTag root){
        var pool=root.getCompound("garageDemand");
        long shift=Shops.catalog.shift(Ledger.now());
        return pool.getLong("shift")==shift?Math.max(0,CAP-pool.getInt("spent")):CAP;
    }
    static boolean reserve(net.minecraft.nbt.CompoundTag root,int n){
        if(n<=0||n>balance(root))return false;
        var pool=new net.minecraft.nbt.CompoundTag();
        pool.putLong("shift",Shops.catalog.shift(Ledger.now()));
        pool.putInt("spent",CAP-balance(root)+n);root.put("garageDemand",pool);
        return true;
    }
}
