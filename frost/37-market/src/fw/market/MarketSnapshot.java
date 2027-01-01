package fw.market;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.storage.LevelResource;

/** Operator-only, on demand. Only registry defaults and recipes of the running server.
 * Never serializes player items, negotiated prices, map data, locations or personal orders. */
final class MarketSnapshot {
    private static final Gson JSON=new GsonBuilder().disableHtmlEscaping().create();
    private MarketSnapshot(){}
    private static String key(ItemStack item){
        if(item.isEmpty())return "";
        String id=Cash.id(item);
        if(id.equals("tacz:ammo")||id.equals("tacz:modern_kinetic_gun")){
            var data=item.get(DataComponents.CUSTOM_DATA);
            String sub=data==null?"":data.copyTag().getString(id.equals("tacz:ammo")?"AmmoId":"GunId");
            if(sub.matches("[a-z0-9._-]+:[a-z0-9._/-]+"))return id+"#"+sub;
            return id+"#?";
        }
        return id;
    }
    private static Map<String,Object> registry(MinecraftServer server,List<String> warnings){
        var index=new TreeMap<String,Object>();
        var ops=server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for(Item item:BuiltInRegistries.ITEM){
            String id=BuiltInRegistries.ITEM.getKey(item).toString();var row=new TreeMap<String,Object>();
            index.put(id,row);
            try{
                var t=new ItemStack(item);
                row.put("max",t.getMaxStackSize());row.put("wear",t.getMaxDamage());
                row.put("class",item.getClass().getName());row.put("enabled",t.isItemEnabled(server.getWorldData().enabledFeatures()));
                row.put("tags",item.builtInRegistryHolder().tags().map(x->x.location().toString()).sorted().toList());
                row.put("components",t.getComponents().keySet().stream().map(x->String.valueOf(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(x))).sorted().toList());
                // A few mods define transient attributes. Retain the partial result and flag it,
                // without losing the remainder or the conservative transfer decision.
                var data=DataComponentMap.CODEC.encodeStart(ops,t.getComponents());
                data.resultOrPartial(x->warnings.add("item "+id+" · partial defaults")).ifPresent(x->row.put("defaults",x));
                row.put("remainder",key(t.getCraftingRemainingItem()));
                row.put("trade",Cash.blocked(t)==null?"plain":"manual");
            }catch(RuntimeException|LinkageError bad){warnings.add("item "+id+" · "+bad.getClass().getSimpleName());}
        }
        return index;
    }
    private static Map<String,Object> recipes(MinecraftServer server,List<String> warnings){
        var index=new TreeMap<String,Object>();
        var ops=server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for(var e:server.getRecipeManager().getRecipes()){
            var row=new TreeMap<String,Object>();index.put(e.id().toString(),row);
            try{
                var r=e.value();
                row.put("type",""+BuiltInRegistries.RECIPE_TYPE.getKey(r.getType()));
                row.put("inputs",r.getIngredients().stream().map(i->Arrays.stream(i.getItems()).map(MarketSnapshot::key)
                    .distinct().sorted().toList()).toList());
                var output=r.getResultItem(server.registryAccess());
                row.put("result",key(output));row.put("count",output.getCount());
                if(!output.isEmpty())row.put("stack",ItemStack.CODEC.encodeStart(ops,output).result().orElse(JsonNull.INSTANCE));
                var loc=e.id().withPath(s->"recipe/"+s+".json");
                var file=server.getResourceManager().getResource(loc);
                file.ifPresent(x->row.put("source",x.sourcePackId()));
                // The runtime codec captures Create yields, chance, and heat. Some custom
                // serializers (notably TaCZ 1.2) deliberately provide no encoder.
                try{Recipe.CODEC.encodeStart(ops,r).result().ifPresent(x->row.put("body",x));}
                catch(RuntimeException|LinkageError noEncoder){ /* try the effective data pack below */ }
                if(!row.containsKey("body")&&file.isPresent()){
                    try(var reader=file.get().openAsReader()){
                        JsonElement object=JsonParser.parseReader(reader);
                        if(object.isJsonObject()){row.put("body",object);row.put("definition","resource");}
                    }catch(IOException|RuntimeException ignored){ /* flag for operator review below */ }
                }
                if(!row.containsKey("body"))warnings.add("recipe "+e.id()+" · no definition");
            }catch(RuntimeException|LinkageError bad){warnings.add("recipe "+e.id()+" · "+bad.getClass().getSimpleName());}
        }
        return index;
    }
    static String write(MinecraftServer server,String label)throws IOException{
        if(!Ledger.live(server)||!server.isSameThread())throw new IOException("Рынок не активен");
        if(!label.matches("[a-zA-Z0-9_-]{1,32}"))throw new IOException("Короткое имя латиницей, без пути");
        var folder=server.getWorldPath(LevelResource.ROOT).resolve("frost-market-audit");
        Files.createDirectories(folder);
        var target=folder.resolve("catalog-"+label+".json.gz");
        if(Files.exists(target))throw new IOException("Снимок уже есть. Укажи другое имя");
        var meta=new TreeMap<String,Object>();var warnings=new ArrayList<String>();meta.put("version",1);
        meta.put("mods",net.neoforged.fml.ModList.get().getMods().stream().map(m->m.getModId()+"@"+m.getVersion()).sorted().toList());
        var items=registry(server,warnings);var recipes=recipes(server,warnings);
        meta.put("registry",items);meta.put("recipes",recipes);meta.put("warnings",warnings);
        var sales=new TreeMap<String,Object>();
        for(var group:Shops.catalog.lists().values())for(var o:group){
            sales.put(o.id(),List.of(o.kind().toString(),o.goods().id(),o.goods().amount(),o.price(),
                o.receive()==null?"":o.receive().id(),o.receive()==null?0:o.receive().amount(),o.limit(),o.from()+1,o.group(),o.advance()));
        }
        meta.put("market",sales);
        var reasons=new TreeMap<String,List<StockNotes.Entry>>();
        for(var row:Shops.catalog.disabled())reasons.computeIfAbsent(row.id(),k->new ArrayList<>()).add(row);
        meta.put("disabled",reasons);
        Path tmp=Files.createTempFile(folder,".dump-",".tmp");
        try{
            try(var writer=new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(tmp)),StandardCharsets.UTF_8)){
                JSON.toJson(meta,writer);
            }
            Files.move(tmp,target);
        }finally{Files.deleteIfExists(tmp);}
        return "frost-market-audit/"+target.getFileName()+" · "+items.size()+" предметов, "+recipes.size()+
            " рецептов, "+sales.size()+" предложений, замечаний "+warnings.size();
    }
}
