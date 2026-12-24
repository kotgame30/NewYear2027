package privateatlas;

import hunternif.mc.impl.atlas.item.AtlasItem;
import hunternif.mc.impl.atlas.item.EmptyAtlasItem;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(PrivateAtlas.ID)
public final class PrivateAtlas {
    public static final String ID="frost_private_atlas";
    private static final String KEY="frost_carrier", WAX="frost_wax";
    // Public stationery only. No confidence level, identity of a source, route progress or coordinates.
    static final int MARK=1,REGION=2,PLAN=3,PATH=4,SEAL=5;
    private static int wax(Folio sheet){
        for(var page:sheet.pages.values()){
            for(var path:page.routes.values())if(path.sealed())return SEAL;
            if(!page.land.isEmpty())return REGION;
            if(!page.routes.isEmpty())return PATH;
            if(!page.plans.isEmpty())return PLAN;
        }
        return MARK;
    }
    static int wax(ItemStack item){
        var data=item.get(DataComponents.CUSTOM_DATA);
        return data==null?0:data.copyTag().getByte(WAX);
    }
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    static final java.util.function.Supplier<Item> SHEET=ITEMS.register("field_sheet",()->new Item(new Item.Properties().stacksTo(1)){
        @Override public InteractionResultHolder<ItemStack> use(Level world,Player user,InteractionHand hand){
            if(user instanceof ServerPlayer p)FolioService.open(p,hand);
            return InteractionResultHolder.sidedSuccess(user.getItemInHand(hand),world.isClientSide());
        }
    });
    public PrivateAtlas(IEventBus bus){ITEMS.register(bus);bus.addListener(FolioNet::register);}
    public static boolean book(ItemStack s){return s.getItem() instanceof AtlasItem;}
    static boolean blank(ItemStack s){
        return !s.isEmpty()&&s.getCount()<=s.getMaxStackSize()&&s.getItem() instanceof EmptyAtlasItem
            &&ItemStack.isSameItemSameComponents(s,s.getItem().getDefaultInstance());
    }
    public static boolean sheet(ItemStack s){return s.is(SHEET.get());}
    static boolean carrier(ItemStack s){return book(s)||sheet(s);}
    public static UUID key(ItemStack s){
        if(!carrier(s)||s.isEmpty()||s.getCount()!=1)return Folio.NONE;
        var data=s.get(DataComponents.CUSTOM_DATA);
        if(data==null||!data.contains(KEY))return Folio.NONE;
        return Folio.id(data.copyTag(),KEY);
    }
    static boolean tagged(ItemStack s){
        var data=s.get(DataComponents.CUSTOM_DATA);return data!=null&&data.contains(KEY);
    }
    static void identify(ItemStack s,UUID id,Folio v){
        CustomData.update(DataComponents.CUSTOM_DATA,s,d->{
            d.putUUID(KEY,id);
            if(v.sheet)d.putByte(WAX,(byte)wax(v));
        });
        s.set(DataComponents.MAX_STACK_SIZE,1);
        s.set(DataComponents.CUSTOM_NAME,Component.literal(v.sheet?"Лист · "+v.name:v.name).withStyle(st->st.withItalic(false)));
    }
}
