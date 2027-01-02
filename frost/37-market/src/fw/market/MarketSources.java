package fw.market;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fw.market.ShopCatalog.Offer;
import fw.market.guide.MarketBook;
import fw.market.guide.MarketBook.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** A read-only projection of the loaded catalogue. No item payloads, entity
 * positions, appointments, access keys or personal prices cross the wire. */
final class MarketSources {
    private static final String[] CHECK={"ender_chest"};
    private static final Set<String> approved=new HashSet<>();
    private static final IdentityHashMap<ServerGamePacketListenerImpl,Cursor> sent=new IdentityHashMap<>();
    private static boolean warned;
    private static int check;
    private MarketSources(){}
    private record Cursor(long serial,int removed,List<Row> rows){}

    private record Signature(String id,String kind,String item,String receive){
        static String icon(JsonObject item){
            return item.get("item").getAsString()+(item.has("variant")?"#"+item.get("variant").getAsString():"");
        }
        static Signature read(String vendor,JsonObject row){
            String kind=row.get("type").getAsString();
            return new Signature(vendor+"."+row.get("id").getAsString(),kind,icon(row),
                kind.equals("swap")?icon(row.getAsJsonObject("receive")):"");
        }
    }
    private static final Set<Signature> builtin=new HashSet<>();
    static void configure(String defaults){
        builtin.clear();
        try{
            var vendors=JsonParser.parseString(defaults).getAsJsonObject().getAsJsonObject("vendors");
            for(var key:vendors.keySet())for(var value:vendors.getAsJsonArray(key)){
                var json=value.getAsJsonObject();
                if(!Set.of("swap","stock").contains(json.get("type").getAsString())
                    ||json.has("testOnly")||json.has("phase")||json.has("flag")||json.has("access")||json.has("clock")
                    ||json.has("guide")&&!json.get("guide").getAsBoolean())continue;
                builtin.add(Signature.read(key,json));
            }
        }catch(RuntimeException invalid){warn();}
    }
    static void reset(){approved.clear();check=0;}
    static void approve(ShopRole role,Offer o,JsonObject json){
        if(!OfferRules.publicStock(o)||(!o.swap()&&!o.sell())||json.has("testOnly"))return;
        // A custom operator can opt in to a new public lot. Reusing an old
        // key with a different result never makes that result public by accident.
        try{
            if(json.has("guide")?json.get("guide").getAsBoolean():builtin.contains(Signature.read(role.face,json)))
                approved.add(o.id());
        }catch(RuntimeException malformed){warn();}
    }
    static void stop(){sent.clear();approved.clear();builtin.clear();check=0;warned=false;}
    static void logout(ServerPlayer p){sent.remove(p.connection);}
    static void dirty(){check=0;}
    private static void warn(){
        if(!warned){
            warned=true;
            System.err.println("[FrostMarket] A recipe hint could not be exposed. Check public guide settings.");
        }
    }

    private static void append(Map<String,Row> out,ServerPlayer p,ShopRole role,Offer o,boolean current,long shift){
        if(out.size()>=256||out.containsKey(o.id())||!o.swap()&&!o.sell()||o.from()>shift)return;
        if(!o.repeatable()&&!approved.contains(o.id())||!OfferRules.publicStock(o)||!OfferRules.visible(p,o))return;
        // Only a vetted rotation already unlocked by the server can say
        // "sometimes stocked". A disabled trade is never a rotation.
        if(!current&&(!o.group().startsWith("pool/")||!o.sell()&&Legacy.sells(o.goods().item())))return;
        var goods=o.goods();var output=o.swap()?o.receive():goods;
        if(goods==null||output==null||MarketEvents.personal(p,output.id()))return;
        if(goods.item()==Items.AIR||output.item()==Items.AIR||forbidden(goods.item())||forbidden(output.item()))return;
        State state=State.ROTATING;int left=-1;
        if(current){
            var shops=Ledger.data().getCompound("shops");
            String who=p.getStringUUID();
            if(o.repeatable()){
                if(o.supply().quota()>0){
                    left=o.supply().allowance(shops,who,shift);
                    state=left>0?State.ALLOWANCE:State.WAIT;
                }else state=State.REPEAT;
            }else{
                left=Shops.remaining(shops,who,shift,o);
                state=left>0?State.CURRENT:Shops.stockLeft(shops,shift,o)==0?State.SOLD_OUT:State.LIMIT;
                int cap=Shops.openingLeft(shops,who,shift,o);
                if(state==State.CURRENT&&cap>0){left=Math.min(left,cap);state=State.ALLOWANCE;}
                if(role.face.equals("foma")&&state==State.CURRENT&&(Dispute.closed()||Dispute.suspended(p))){
                    // The clerk's location, passengers and activity are private.
                    // A suspended customer cannot buy even at a parked car.
                    state=State.CHECK_LOCAL;left=-1;
                }
            }
        }
        var a=new Good(goods.id(),goods.amount());
        var b=o.swap()?new Good(output.id(),output.amount()):null;
        var projected=MarketBook.project(true,o.id(),role.name,o.kind().name(),a,b,o.price(),state);
        if(projected.isPresent())out.put(o.id(),new Row(projected.get().route(),state,left));
    }
    private static boolean forbidden(net.minecraft.world.item.Item item){
        return item==Items.ENDER_CHEST||item==Items.ELYTRA||item==Items.SHULKER_SHELL
            ||item==Items.CHORUS_FRUIT||item==Items.CHORUS_FLOWER||item==Items.CHORUS_PLANT
            ||item instanceof net.minecraft.world.item.BlockItem block&&block.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock;
    }
    // The post office keeps its permanent stock in Groundwork, outside
    // shops.json. Only these three plain recipe ingredients were verified.
    // In particular a custom tea has no vanilla potion type; JEI would
    // conflate it with other potions. Never send names or custom components.
    private static void pantry(Map<String,Row> out,ServerPlayer p,ShopRole role,List<Offer> catalogue){
        var stock=Legacy.pantryStock();
        for(var lot:stock){
            var stack=lot.item();
            if(out.size()>=256||stack.isEmpty()||stack.getCount()>stack.getMaxStackSize())continue;
            String name=stack.is(Items.ENDER_PEARL)?"Жемчуг для экспедиции":
                stack.is(Items.GOLDEN_APPLE)?"Золотое яблоко":
                stack.is(Items.DIAMOND_PICKAXE)?"Кирка старателя":null;
            if(name==null)continue;
            var expected=new ItemStack(stack.getItem());
            if(!stack.is(Items.ENDER_PEARL))expected.set(DataComponents.CUSTOM_NAME,Component.literal(name));
            if(!ItemStack.isSameItemSameComponents(expected,stack))continue;
            String item=Cash.id(stack);
            if(MarketEvents.personal(p,item)||stock.stream().filter(a->a.item().is(stack.getItem())).count()!=1)continue;
            String id="grinch.pantry_"+item.substring(item.indexOf(':')+1);
            if(catalogue.stream().anyMatch(o->id.equals(o.id())))continue;
            MarketBook.project(true,id,role.name,"STOCK",new Good(item,stack.getCount()),null,lot.price(),State.REPEAT)
                .ifPresent(row->out.putIfAbsent(id,row));
        }
    }

    static List<Row> current(ServerPlayer viewer){
        if(!Market.active(viewer)||Shops.catalog==null)return List.of();
        var result=new LinkedHashMap<String,Row>();
        var shift=Shops.active();
        var desks=Shops.settlement();
        // Attachment is separate from the six desks. Use the same public
        // schedule as Shops.offers, even while the car's chunk is unloaded.
        for(int pass=0;pass<3;pass++)for(var entry:Shops.catalog.lists().entrySet()){
            ShopRole role=entry.getKey();
            boolean car=role.face.equals("foma");
            if(car&&Parking.sites.isEmpty()&&!Journey.enabled()||!car&&!role.resident()||!SiteBook.visible(role.face))continue;
            if(pass==1&&role.face.equals("grinch"))
                pantry(result,viewer,role,entry.getValue());
            var now=car?Shops.scheduled(role):desks.getOrDefault(role,List.of());
            for(var o:entry.getValue()){
                if((o.repeatable()?0:car?1:2)!=pass)continue;
                try{append(result,viewer,role,o,now.contains(o),shift);}
                catch(RuntimeException|LinkageError bad){warn();}
            }
        }
        return List.copyOf(result.values());
    }

    // Only reconcile an exact server-side removal. No dimension inference,
    // station-wide hiding, or interception of the player's normal crafting.
    private static int removed(MinecraftServer server){
        int bits=0;
        for(int i=0;i<CHECK.length;i++)
            if(server.getRecipeManager().byKey(ResourceLocation.withDefaultNamespace(CHECK[i])).isEmpty())bits|=1<<i;
        return bits;
    }
    static void tick(MinecraftServer server){
        if(--check>0)return;
        check=40;
        if(server.getPlayerCount()==0)return;
        int removed=removed(server);
        for(var p:server.getPlayerList().getPlayers()){
            if(p.connection==null||p.hasDisconnected())continue;
            try{
                var old=sent.get(p.connection);
                var rows=current(p);
                if(old!=null&&removed==old.removed&&rows.equals(old.rows))continue;
                long revision=old==null?1:Math.incrementExact(old.serial);
                GuidePacket.send(p,revision,removed,rows);
                sent.put(p.connection,new Cursor(revision,removed,rows));
            }catch(RuntimeException|LinkageError bad){warn();}
        }
    }
}
