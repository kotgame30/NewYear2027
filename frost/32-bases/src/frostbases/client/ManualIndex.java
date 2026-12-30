package frostbases.client;

import com.google.gson.Gson;
import frostbases.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;

/** Static text is shared with the workshop cards. Costs, results, material
 * tags and availability are resolved locally from the joined world's recipes. */
final class ManualIndex {
    record Page(String id,String icon,String title,String alias,String recipe,String diagram,String more,
                List<String> body,String section) {
        List<String> related(){return words(more);}
        List<ItemStack> materials(){return words(recipe).stream().map(ManualIndex::item).filter(s->!s.isEmpty()).toList();}
    }
    record Lesson(String id,String title,String[] parts){}
    record Layout(String method,List<ItemStack[]> cells,int width,ItemStack output,String instruction){}
    private final Map<String,List<Layout>> cache=new HashMap<>();
    private final Map<String,Page> pages=new LinkedHashMap<>();
    private final Map<String,Lesson> lessons=new HashMap<>();
    private final Map<String,Lesson> topics=new HashMap<>();
    private final List<String> names=new ArrayList<>();
    private final Map<String,String> labels=new HashMap<>();
    private final Minecraft mc=Minecraft.getInstance();
    private final Set<String> recognised=new HashSet<>();
    private static <T> T data(String file,Class<T> cls){
        try(var in=ManualIndex.class.getResourceAsStream("/frostbases/"+file+".json")){
            if(in==null)throw new FileNotFoundException(file);
            return new Gson().fromJson(new InputStreamReader(in,StandardCharsets.UTF_8),cls);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    ManualIndex(){
        for(var l:data("lessons",Lesson[].class)){
            topics.put(l.id,l);
            for(String part:l.parts)lessons.putIfAbsent(part,l);
        }
        boolean yard=Handbook.yardAvailable();
        for(var p:data("manual_ru",Page[].class)){
            if(p.section().equals("yard") && !yard)continue;
            if(p.section().equals("new_age") && item(p.icon()).isEmpty())continue;
            pages.put(p.id(),p);
        }
        for(var key:BuiltInRegistries.ITEM.keySet()){
            if(key.getNamespace().equals(FrostBases.ID) &&
                !Set.of("power_foot","frame","basin","rubble").contains(key.getPath()))names.add(key.getPath());
        }
        for(String id:names)labels.put(id,item(id).getHoverName().getString());
        names.sort(Comparator.comparing(this::name,String.CASE_INSENSITIVE_ORDER));
        for(var p:pages.values()){
            for(var stack:p.materials())recognised.add(key(stack));
            recognised.addAll(p.related());
        }
    }
    static List<String> words(String line){return line==null || line.isBlank()?List.of():List.of(line.split(" +"));}
    static ResourceLocation loc(String id){
        return ResourceLocation.parse(id.contains(":")?id:FrostBases.ID+":"+id);
    }
    static ItemStack item(String raw){
        if(raw==null || raw.isEmpty() || raw.charAt(0)=='#')return ItemStack.EMPTY;
        int n=raw.indexOf('*');
        var id=loc(n<0?raw:raw.substring(0,n));
        var it=BuiltInRegistries.ITEM.get(id);
        return new ItemStack(it,n<0?1:Integer.parseInt(raw.substring(n+1)));
    }
    static String key(ItemStack stack){
        if(stack==null || stack.isEmpty())return "";
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals(FrostBases.ID)?id.getPath():id.toString();
    }
    Page page(String id){return pages.get(id);}
    boolean known(String id){return pages.containsKey(id) || names.contains(id) || id.indexOf(':')>0 && !item(id).isEmpty();}
    String name(String id){
        var page=pages.get(id);
        if(page!=null)return page.title;
        return labels.computeIfAbsent(id,k->item(k).getHoverName().getString());
    }
    String icon(String id){
        if(id.startsWith("~"))return id.substring(1);
        var p=pages.get(id);return p==null?id:p.icon;
    }
    Lesson lesson(String ref){
        // A trip contact belongs to both the bell and the clutch. A page
        // should open its particular demonstration, not an arbitrary list.
        String same=switch(ref){
            case "#door","#doorfail","#wire","#yardenter"->"bell";
            case "#stash","#coins"->"home";
            case "#guest"->"gate";
            case "#light","#connect"->"spark";
            case "#shop","#firstplate","#pressfail"->"assembly";
            case "#feed"->"factory";
            case "#clutch"->"interlock";
            case "#powerfail","#repair"->"reserve";
            case "#air","#reverse","#airfail"->"extract";
            case "#watch"->"patrol";
            case "#radiofail","#wireless"->"portable";
            case "#beacon"->"beacon";
            case "#photo"->"lookout";
            case "#delivery","#yardshop"->"service";
            case "#water","#waterfail"->"sluice";
            case "#operator","#gunfail","#defence","#jets","#rails"->"duty";
            case "#collapse","#yardexit"->"seal";
            case "#recover","#wall"->"breach";
            case "#choose"->"bell";
            case "#yardpower"->"reserve";
            case "#heat"->"lab";
            default->"";
        };
        return !same.isEmpty()?topics.get(same):ref.startsWith("#") || ref.startsWith("=")?null:lessons.get(icon(ref));
    }
    List<String> first(){return pages.values().stream().filter(p->p.section.isEmpty()).map(Page::id).toList();}
    List<String> adjacent(String part){
        var rows=new LinkedHashSet<String>();
        for(var p:pages.values())if(p.icon.equals(part))rows.add(p.id);
        for(var p:pages.values())if(p.related().contains(part) ||
            words(p.recipe).stream().anyMatch(a->a.equals(part) || a.startsWith(part+"*")))rows.add(p.id);
        return rows.stream().limit(5).toList();
    }
    static String norm(String text){
        return text.toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("[^а-яa-z0-9]+"," ").strip();
    }
    List<String> search(String q){
        var query=norm(q);
        if(query.isEmpty())return List.copyOf(names);
        var terms=words(query);
        var rank=new LinkedHashMap<String,Integer>();
        for(var p:pages.values()){
            int score=rank(query,terms,p.title,p.alias+" "+name(p.icon),String.join(" ",p.body));
            if(score>0)rank.put(p.id,score);
        }
        for(var id:names){
            int score=rank(query,terms,name(id),id+" "+ManualAdvice.alias(id),String.join(" ",BenchNotes.card(id)));
            if(score>0)rank.put(id,score);
        }
        for(var id:recognised)if(id.contains(":") && !item(id).isEmpty()){
            int score=rank(query,terms,name(id),id,"");
            if(score>0)rank.put(id,score);
        }
        return rank.keySet().stream().sorted(Comparator.<String>comparingInt(rank::get).reversed()).toList();
    }
    private int rank(String q,List<String> terms,String label,String alias,String prose){
        String n=norm(label),a=norm(alias);
        if(n.equals(q))return 110;
        if(n.contains(q))return 95;
        if(a.contains(q))return 87;
        String all=n+" "+a;
        if(terms.stream().allMatch(all::contains))return 74;
        final var data=all+" "+norm(prose);
        if(data.contains(q))return 46;
        if(terms.stream().allMatch(s->s.length()<2 || data.contains(s)))return 29;
        return 0;
    }
    List<Layout> recipes(String id){return cache.computeIfAbsent(id,this::resolve);}
    private List<Layout> resolve(String id){
        if(mc.level==null || item(id).isEmpty())return List.of();
        var out=new ArrayList<Layout>();
        if(!id.contains(":"))for(var pattern:frostbases.Pattern.values())
            if(key(pattern.result()).equals(id)){
                List<ItemStack[]> parts=new ArrayList<>();
                for(int i=0;i<3;i++)parts.add(new ItemStack[]{new ItemStack(pattern.ingredient(i))});
                out.add(new Layout("Паяльная станция",parts,3,pattern.result(),
                    "Выбери изделие на станции. На одну партию уйдёт "+pattern.work+" FE. Красный камень останавливает работу."));
                return out;
            }
        var manager=mc.level.getRecipeManager();
        var result=item(id).getItem();
        // Keep all three skin selectors in a deterministic order, never
        // mistake the first output with an identical item name for the recipe.
        var candidates=manager.getRecipes().stream().filter(h->h.value() instanceof CraftingRecipe && !h.value().isSpecial())
            .filter(h->{var name=h.id().getNamespace();return name.equals(FrostBases.ID) || name.equals("create") || name.equals("create_new_age") || name.equals("minecraft");})
            .filter(h->h.value().getResultItem(mc.level.registryAccess()).is(result))
            .sorted(Comparator.<RecipeHolder<?>>comparingInt(h->priority(h.id().getPath())).thenComparing(h->h.id().toString())).toList();
        for(var h:candidates){
            Recipe<?> r=h.value();
            if(r.getIngredients().isEmpty() || r.getIngredients().size()>9)continue;
            var parts=r.getIngredients().stream().map(Ingredient::getItems).toList();
            var output=r.getResultItem(mc.level.registryAccess()).copy();
            String style=switch(priority(h.id().getPath())){
                case 0->"НИИ «Мороз»";case 1->"Гадкий я · Миньоны";case 2->"Финес и Ферб · Инаторы";
                default->"";
            };
            out.add(new Layout(r instanceof ShapedRecipe?"Верстак":"Верстак · любой порядок",parts,
                r instanceof ShapedRecipe shaped?shaped.getWidth():3,output,style.isEmpty()?"":style+". Меняется только отделка."));
        }
        if(out.isEmpty())processing(id,out);
        return out;
    }
    private static int priority(String id){
        return id.endsWith("_standard")?0:id.endsWith("_despicable")?1:id.endsWith("_phineas")?2:
            id.endsWith("_from_nuggets") || id.endsWith("_from_block")?6:3;
    }
    private void processing(String id,List<Layout> out){
        var routes=ManualAdvice.method(id);
        if(routes.isEmpty() || mc.level==null)return;
        for(var route:routes){
            var entry=mc.level.getRecipeManager().byKey(loc(route.id()));
            if(entry.isEmpty())continue;
            var r=entry.get().value();
            var res=r.getResultItem(mc.level.registryAccess()).copy();
            if(!res.is(item(id).getItem()))continue;
            var parts=r.getIngredients().stream().map(Ingredient::getItems).toList();
            out.add(new Layout(route.tool(),parts,3,res,route.need()));
        }
    }
}
