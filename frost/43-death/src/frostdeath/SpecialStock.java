package frostdeath;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.ModList;

/** Only the physical M05 volume. Never approve a local diary, legacy carrier or printed sheet here. */
public final class SpecialStock {
    private SpecialStock(){}
    static boolean atlas(ItemStack s){
        if(s.isEmpty()||!ModList.get().isLoaded("frost_private_atlas")||s.getCount()!=1||
                !Service.icon(s).equals("antiqueatlas:antique_atlas"))return false;
        var data=s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).getUnsafe();
        if(!data.hasUUID("frost_carrier")||data.getUUID("frost_carrier").equals(Wire.NONE)||
            !data.getAllKeys().equals(Set.of("frost_carrier")))return false;
        if(s.getMaxStackSize()!=1||!s.has(DataComponents.CUSTOM_NAME)||s.getTags().anyMatch(t->
            Set.of("frostwar:legendary","frostwar:bound","frostdeath:protected","frost:legendary").contains(t.location().toString())))return false;
        boolean bound=false;
        for(var part:s.getComponentsPatch().entrySet()){
            var key=part.getKey();
            if(part.getValue().isEmpty())return false;
            if(key==DataComponents.CUSTOM_DATA||key==DataComponents.CUSTOM_NAME||key==DataComponents.MAX_STACK_SIZE)continue;
            var id=BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(key);
            if(id==null||!id.toString().equals("antiqueatlas:atlas_id"))return false;
            bound=true;
        }
        return bound;
    }
    /** Extend the campaign's positive list with this single, typed object. Transfer, count, cooldown,
     * removal of old objects and player storage continue to belong to the existing Talisman. */
    public static boolean canSealMap(ItemStack stack){
        return stack!=null&&atlas(stack)&&stack.getItem().canFitInsideContainerItems();
    }
    // M05 stores pages under an opaque key in the world. The native number is NOT a route to
    // old player folders. No page, pin or identity is sent to the counter or the loot screen.
    static UUID carrier(ItemStack s){
        var data=s.get(DataComponents.CUSTOM_DATA);
        return data!=null&&data.getUnsafe().hasUUID("frost_carrier")?data.getUnsafe().getUUID("frost_carrier"):Wire.NONE;
    }
    static boolean recorded(ItemStack s){
        var game=FrostDeath.current;
        if(game==null||!game.server.isSameThread()||!atlas(s))return false;
        try{
            var store=Class.forName("privateatlas.FolioStore");
            var access=store.getDeclaredMethod("get",net.minecraft.server.MinecraftServer.class);
            var contents=store.getDeclaredField("volumes");
            if(!access.trySetAccessible()||!contents.trySetAccessible())return false;
            var bound=((Map<?,?>)contents.get(access.invoke(null,game.server))).get(carrier(s));
            if(bound==null)return false;
            var type=bound.getClass();
            var sheet=type.getDeclaredField("sheet");
            var title=type.getDeclaredField("name");
            var empty=type.getDeclaredMethod("empty");
            if(!sheet.trySetAccessible()||!title.trySetAccessible()||!empty.trySetAccessible()||
                sheet.getBoolean(bound)||(boolean)empty.invoke(bound))return false;
            var cover=net.minecraft.network.chat.Component.literal((String)title.get(bound)).withStyle(st->st.withItalic(false));
            return cover.equals(s.get(DataComponents.CUSTOM_NAME));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){return false;}
    }
    static Assay atlasPrice(ItemStack s,Rates rules){
        if(!SafeTerms.route()||!recorded(s))return Assay.keep("Пустая или неподтверждённая книга останется у владельца.");
        String key=Service.icon(s);
        var q=rules.price(key);
        if(q==null||rules.blocked(key))return Assay.keep("Книга закрыта правилами кампании.");
        return new Assay(key,key,"Полевой атлас",q.name(),
            "В мешке книга закрыта. Забери её в гараже, чтобы прочесть. Другие карты останутся у владельца.",
            q.points(),1,q.tone(),false);
    }
    static int wallet(ItemStack s){
        if(!Service.icon(s).equals("frostmarket:wallet")||s.getCount()!=1)return 0;
        try{
            // Shared read-only public API of both observed builds. No second balance or rewriting frost_coins.
            return (int)Class.forName("fw.market.Cash").getMethod("inside",ItemStack.class).invoke(null,s);
        }catch(ReflectiveOperationException|LinkageError unsupported){return -1;}
    }
}
