package frostbases;

import java.io.IOException;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** FrostBases owns the lock, sample, stock, permissions and offline policy.
 * FrostDeath owns prices, carrier and receipt. Resolve the optional API once. */
final class RaidSeal {
    private static final Map<String,Method> API=bind();
    private static Map<String,Method> bind(){
        if(!ModList.get().isLoaded("frostdeath"))return Map.of();
        var api=new HashMap<String,Method>();
        try {
            for(String type:List.of("SafeTerms","Contraband")){
                var cls=Class.forName("frostdeath."+type,false,RaidSeal.class.getClassLoader());
                for(Method m:cls.getDeclaredMethods()){
                    if(m.isSynthetic()||!Modifier.isPublic(m.getModifiers()))continue;
                    if(type.equals("Contraband")&&!Set.of("exposed","sentry").contains(m.getName()))continue;
                    if(api.put(m.getName(),m)!=null)throw new IllegalStateException("Ambiguous FrostDeath method "+m.getName());
                }
            }
            for(String key:List.of("enabled","route","quote","volume","ownerCanStore","refusal","sealed","inspect",
                    "dispatched","finish","cap","cost","show","seal","save","load","exclude","sentry")){
                if(!api.containsKey(key))throw new IllegalStateException("Missing FrostDeath method "+key);
            }
            return Map.copyOf(api);
        }catch(ReflectiveOperationException e){
            throw new IllegalStateException("Incompatible FrostDeath API. Restore the matching mod before using a safe.",e);
        }
    }
    private static Object invoke(String name,Object self,Object... params){
        var m=API.get(name);
        if(m==null)throw new IllegalStateException("Missing FrostDeath service: "+name);
        try{return m.invoke(self,params);}
        catch(InvocationTargetException e){
            if(e.getCause() instanceof RuntimeException err)throw err;
            if(e.getCause() instanceof Error err)throw err;
            throw new IllegalStateException("FrostDeath transfer failed: "+name,e.getCause());
        }catch(IllegalAccessException e){throw new IllegalStateException(name,e);}
    }
    private final Object ticket;
    private final CompoundTag archived;
    private RaidSeal(Object ticket){this.ticket=Objects.requireNonNull(ticket);archived=null;}
    private RaidSeal(CompoundTag orphan){ticket=null;archived=orphan.copy();}
    static boolean connected(){return !API.isEmpty();}
    static boolean enabled(){return connected()&&(boolean)invoke("enabled",null);}
    static boolean route(){return connected()&&(boolean)invoke("route",null);}
    static boolean volume(ItemStack stack){return connected()&&(boolean)invoke("volume",null,stack);}
    static boolean ownerCanStore(ItemStack stack,UUID owner){
        return !connected()||(boolean)invoke("ownerCanStore",null,stack,owner);
    }
    static RaidSeal quote(List<ItemStack> slots,Predicate<ItemStack> allowed){
        return new RaidSeal(invoke("quote",null,slots,allowed));
    }
    int cap(){return archived==null?(int)invoke("cap",ticket):archived.getInt("cap");}
    boolean usable(){return ticket!=null;}
    int cost(int slot,int qty){return usable()?(int)invoke("cost",ticket,slot,qty):-1;}
    RaidSeal exclude(int slot){
        if(usable())return new RaidSeal(invoke("exclude",ticket,slot));
        // Owner withdrawals survive an optional mod being absent. A replacement
        // stack must not inherit the original price after the mod is restored.
        var cell=archived.copy();
        cell.getList("prices",10).removeIf(t->((CompoundTag)t).getInt("slot")==slot);
        return new RaidSeal(cell);
    }
    void save(CompoundTag vault){
        if(usable())invoke("save",ticket,vault);
        else vault.put("D03",archived.copy());
    }
    static RaidSeal load(CompoundTag vault){
        if(!vault.contains("D03"))return null;
        if(!connected())return new RaidSeal(vault.getCompound("D03"));
        return new RaidSeal(invoke("load",null,vault));
    }
    static void inspect(ServerPlayer owner,List<ItemStack> slots,RaidSeal quote,int left,boolean metered){
        invoke("inspect",null,owner,slots,quote==null?null:quote.ticket,left,metered);
    }
    void show(ServerPlayer p,List<ItemStack> slots,List<Integer> sample,int left,int ticks,String note,
              BiConsumer<Integer,Integer> action){
        invoke("show",ticket,p,slots,sample,left,ticks,note,action);
    }
    static void finish(ServerPlayer p,String note){if(connected())invoke("finish",null,p,note);}
    static String refusal(ServerPlayer p){return (String)invoke("refusal",null,p);}
    boolean seal(ServerPlayer p,UUID owner,UUID vault,UUID op,int slot,ItemStack take,int left){
        return (boolean)invoke("seal",ticket,p,owner,vault,op,slot,take,left);
    }
    static boolean sealed(MinecraftServer server,UUID op,UUID owner,UUID vault,UUID actor) throws IOException {
        // Missing bridge during a two-journal recovery is never equivalent to a missing receipt.
        if(!connected())throw new IOException("Restore FrostDeath to resolve a pending vault withdrawal.");
        try{return (boolean)invoke("sealed",null,server,op,owner,vault,actor);}
        catch(IllegalStateException e){throw new IOException("Could not verify vault receipt.",e);}
    }
    static void dispatched(ServerPlayer raider,UUID op){invoke("dispatched",null,raider,op);}
    static void breach(ServerPlayer raider){
        raider.getPersistentData().remove("frostbases_snow_grace");
        if(API.containsKey("exposed"))invoke("exposed",null,raider);
    }
    static boolean sentry(LivingEntity victim,UUID owner,DamageSource source,float damage){
        if(!(victim instanceof ServerPlayer)||!connected())return victim.hurt(source,damage);
        return (boolean)invoke("sentry",null,victim,owner,source,damage);
    }
}
