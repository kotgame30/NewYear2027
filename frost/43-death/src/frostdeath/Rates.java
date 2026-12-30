package frostdeath;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;

/** Read exactly once at server startup. Active claims keep their own immutable terms. */
final class Rates {
    static final List<String> LEVELS=List.of("обычная","необычная","редкая","эпическая");
    record Grade(String name,int points,int portion,boolean bulk,String reason) {
        int tone(){return LEVELS.indexOf(name)+1;}
    }
    record Model(String ammo,int magazine,String name){}
    record Limit(String mode,int cap,int share) {
        int budget(int assets,int supplies) {
            int value=assets+supplies;
            if(value<=0)return 0;
            return switch(mode) {
                case "fixed" -> cap;
                case "share" -> value*share/100;
                // Cheap ballast can never unlock a 3+ point item. The 1-point floor still leaves a choice of supplies.
                case "reserve" -> Math.min(cap,Math.max(1,Math.max(assets*share/100,Math.min(2,supplies*share/100))));
                default -> throw new IllegalStateException(mode);
            };
        }
    }
    record Rule(String type,String id,String name){}
    record TagPrice(String grade,Set<String> mods){}
    private final Map<String,TagPrice> tags=new LinkedHashMap<>();
    private final Map<String,String> guards=new LinkedHashMap<>();
    private final Map<String,Grade> grades=new LinkedHashMap<>();
    private final Map<String,String> groups=new LinkedHashMap<>(),items=new LinkedHashMap<>();
    private final Set<String> retained=new LinkedHashSet<>();
    private final Map<String,Model> models=new LinkedHashMap<>();
    private final Map<String,Limit> limits=new LinkedHashMap<>();
    private int version,hold;
    private String vault;
    Rules route=DefaultRuleSet.RULES;
    private static class DefaultRuleSet { static final Rules RULES=Rules.standard(); }
    private Rates(){}
    static Rates load() throws IOException {
        var path=FMLPaths.CONFIGDIR.get().resolve("frostdeath/trophies.rules");
        Files.createDirectories(path.getParent());
        if(Files.notExists(path))try(var src=Rates.class.getResourceAsStream("/trophies.rules")){
            Files.copy(Objects.requireNonNull(src),path);
        }
        try {
            var r=parse(campaignRules(path));
            r.route=Rules.load();
            for(String key:r.ids()){
                String ns=ResourceLocation.parse(key).getNamespace();
                if(installed(key))continue;
                if(ns.equals("minecraft"))throw new IllegalArgumentException("Unregistered vanilla item "+key);
                // UnionLib and some other bridges register items only when a consumer is present.
                // This ignores an unused rule, never an item in a save (Lot.fromDisk is strict).
                if(net.neoforged.fml.ModList.get().isLoaded(ns))
                    System.err.println("[FrostDeath] Нет варианта в текущем реестре, правило неактивно: "+key);
            }
            var installed=r.ids().stream().filter(Rates::installed).count();
            System.out.println("[FrostDeath] table v"+r.version+" | "+installed+" active IDs | "+r.vault);
            return r;
        }catch(IllegalArgumentException ex){throw new IOException(path+" | "+ex.getMessage(),ex);}
    }
    // Only migrate known stock fields. Unknown comments, local overrides and existing quotes survive.
    static List<String> campaignRules(Path path)throws IOException {
        var old=Files.readString(path);
        String nl=old.contains("\r\n")?"\r\n":"\n";
        var lines=new ArrayList<>(old.lines().toList());
        boolean ender=false, stock=lines.stream().anyMatch(x->x.strip().equals("version 3"));
        for(int i=0;i<lines.size();i++){
            String line=lines.get(i),v=line.strip();
            if(stock&&v.equals("limit pvp reserve 6 40"))line="limit pvp reserve 6 50";
            if(v.equals("version 3"))line="version 4";
            if(v.startsWith("retain ")&&Arrays.asList(v.split("\\s+")).contains("minecraft:ender_chest"))ender=true;
            if(v.matches("group\\s+\\S+\\s+minecraft\\s+.*")){
                line=line.replaceFirst("\\s+ender_chest(?=\\s|$)","");
                if(line.strip().split("\\s+").length==3)line="";
            }
            lines.set(i,line);
        }
        if(!ender)lines.add("retain minecraft:ender_chest");
        parse(lines);
        if(!old.lines().toList().equals(lines)){
            var backup=path.resolveSibling("trophies.rules.before-v4");
            if(Files.notExists(backup))Files.copy(path,backup);
            var tmp=Files.createTempFile(path.getParent(),"trophy-",".part");
            Files.writeString(tmp,String.join(nl,lines)+nl);
            Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }
        return lines;
    }
    static boolean installed(String id){
        return BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(id));
    }
    static Rates parse(List<String> lines){
        var r=new Rates();
        for(int i=0;i<lines.size();i++){
            String line=lines.get(i).strip();
            if(line.isEmpty()||line.startsWith("#"))continue;
            try{r.row(line.split("\\s+"));}
            catch(RuntimeException ex){throw new IllegalArgumentException("Line "+(i+1)+" | "+line+" | "+ex.getMessage(),ex);}
        }
        check(r.version>0&&r.hold>0&&r.limits.size()==2&&r.vault!=null&&!r.grades.isEmpty(),"Incomplete rule table");
        for(var map:List.of(r.groups,r.items))map.forEach((k,v)->check(r.grades.containsKey(v),"No grade "+v+" for "+k));
        r.tags.forEach((key,tag)->check(r.grades.containsKey(tag.grade),"No grade for #"+key));
        r.models.forEach((k,v)->{
            check(r.items.containsKey("tacz:modern_kinetic_gun@"+k),"Missing gun "+k);
            check(r.items.containsKey("tacz:ammo@"+v.ammo),"Missing ammo "+v.ammo);
        });
        return r;
    }
    private static void check(boolean yes,String why){if(!yes)throw new IllegalArgumentException(why);}
    private static String id(String raw) {
        check(raw.indexOf(':')>0&&raw.length()<128&&ResourceLocation.tryParse(raw)!=null&&!raw.equals("minecraft:air"),"Invalid item ID");
        return raw;
    }
    private static String exact(String raw){
        int pos=raw.indexOf('@');
        if(pos<0)return id(raw);
        String item=id(raw.substring(0,pos)),variant=raw.substring(pos+1);
        if(item.equals("minecraft:gold_nugget"))check(variant.equals("lucky_coin"),"Invalid coin key");
        else {check(item.equals("tacz:ammo")||item.equals("tacz:modern_kinetic_gun")||Assay.BREWS.contains(item),"Unknown variant");id(variant);}
        return raw;
    }
    private static int number(String value,int min,int max) {
        int n=Integer.parseInt(value);
        check(n>=min&&n<=max,"Expected "+min+".."+max);
        return n;
    }
    private static <T> void add(Map<String,T> map,String key,T value){check(map.putIfAbsent(key,value)==null,"Duplicate "+key);}
    private void row(String[] a){
        switch(a[0]){
            case "version" -> {check(a.length==2&&version==0,"version");version=number(a[1],1,1000000);}
            case "hold_seconds" -> {check(a.length==2&&hold==0,"hold_seconds");hold=number(a[1],5,86400);}
            case "vault" -> {check(a.length==2&&vault==null&&Set.of("points","classic").contains(a[1]),"vault");vault=a[1];}
            case "limit" -> {
                check(a.length==5&&Set.of("pvp","safe").contains(a[1])&&Set.of("reserve","fixed","share").contains(a[2]),"limit");
                add(limits,a[1],new Limit(a[2],number(a[3],1,a[1].equals("safe")?8:256),number(a[4],1,100)));
            }
            case "grade" -> {
                check(a.length>=7&&LEVELS.contains(a[2])&&Set.of("supply","asset").contains(a[5]),"grade");
                String reason=String.join(" ",Arrays.copyOfRange(a,6,a.length));
                check(reason.length()<=165,"Long reason");
                add(grades,a[1],new Grade(a[2],number(a[3],1,64),number(a[4],1,99),a[5].equals("supply"),reason));
            }
            case "load" -> {
                check(a.length==5&&a[4].length()<=45,"load");
                add(models,id(a[1]),new Model(id(a[2]),number(a[3],1,250),a[4]));
            }
            case "item" -> {check(a.length==3,"item");add(items,exact(a[1]),a[2]);}
            case "group" -> {
                check(a.length>=4,"group");
                for(int i=3;i<a.length;i++)add(groups,id(a[2]+":"+a[i]),a[1]);
            }
            case "tag" -> {
                check(a.length>=4,"tag");
                for(int i=3;i<a.length;i++)check(a[i].matches("[a-z0-9_.-]+"),"tag namespace");
                add(tags,id(a[2]),new TagPrice(a[1],Set.of(Arrays.copyOfRange(a,3,a.length))));
            }
            case "protect" -> {
                check(a.length>=4&&Set.of("technical","container","personal","special","living").contains(a[1]),"protect");
                for(int i=3;i<a.length;i++)add(guards,id(a[2]+":"+a[i]),a[1]);
            }
            case "retain" -> {
                check(a.length>=2,"retain");
                for(int i=1;i<a.length;i++)check(retained.add(id(a[i])),"Duplicate "+a[i]);
            }
            default -> throw new IllegalArgumentException("Unknown directive");
        }
    }
    Set<String> ids(){
        Set<String> all=new TreeSet<>(groups.keySet());
        all.addAll(retained);all.addAll(guards.keySet());
        items.keySet().forEach(k->all.add(k.split("@")[0]));
        return all;
    }
    Grade price(String key){return grades.get(items.getOrDefault(key,groups.get(key)));}
    Rule rule(String key,ItemStack stack){
        if(items.containsKey(key))return new Rule("item",key,items.get(key));
        if(groups.containsKey(key))return new Rule("group",key,groups.get(key));
        if(!key.equals(Service.icon(stack))||tags.isEmpty())return null;
        var ids=stack.getTags().map(t->t.location().toString()).filter(tags::containsKey).toList();
        if(ids.isEmpty())return null;
        String ns=key.substring(0,key.indexOf(':'));
        for(var e:tags.entrySet())if(ids.contains(e.getKey())&&e.getValue().mods.contains(ns))
            return new Rule("tag",e.getKey(),e.getValue().grade);
        return null;
    }
    Grade price(String key,ItemStack stack){
        var source=rule(key,stack);
        return source==null?null:grades.get(source.name);
    }
    boolean blocked(String key){return retained.contains(key)||guards.containsKey(key);}
    String restriction(String key){
        return switch(guards.getOrDefault(key,"")){
            case "technical" -> "Служебный предмет или заготовка вне обычной выдачи.";
            case "container" -> "Закрытое хранилище. Нельзя отделить содержимое без риска.";
            case "living" -> "Содержит существо или его данные. Сохраняется целиком.";
            case "personal" -> "Личная запись, связь или право доступа. Остаётся у владельца.";
            case "special" -> "Особая механика кампании. Исключено из обычных трофеев.";
            default -> "Защищено правилами кампании.";
        };
    }
    Model model(String id){return models.get(id);}
    int version(){return version;}
    int hold(){return hold*20;}
    boolean points(){return vault.equals("points");}
    Limit limit(boolean safe){return limits.get(safe?"safe":"pvp");}
}
