package frostbases;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.registries.*;

/** The handheld kit is common to all finishes. A tool is never consumed as a fee. */
public enum Part {
    SPANNER(1), TESTER(1), CUTTERS(1), REPAIR_KIT(16),
    SUBSTRATE, WINDING, OPTIC, BOARD, SERVO, RADIO, DRIVER, PACK(1), AERIAL(8), CASSETTE(8), LOCK_PROBE(1), ROUND, ESCAPEMENT(16);

    private static final net.minecraft.tags.TagKey<Item> WRENCH=net.minecraft.tags.TagKey.create(
        net.minecraft.core.registries.Registries.ITEM,
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c","tools/wrench"));
    static boolean component(ItemStack s){return s.getItem() instanceof Tool;}
    public static boolean chargeable(ItemStack s){return Charge.accepts(s);}
    public static boolean wrench(ItemStack s){return SPANNER.is(s) || s.is(WRENCH);}
    private final int limit;
    private DeferredHolder<Item,Tool> entry;
    Part(){this(64);}
    Part(int limit){this.limit=limit;}
    public String id(){return name().toLowerCase(Locale.ROOT);}
    static void register(DeferredRegister<Item> items){
        for(var part:values())part.entry=items.register(part.id(),()->new Tool(part));
    }
    public Item item(){return entry.get();}
    public ItemStack stack(){return new ItemStack(item());}
    public boolean is(ItemStack s){return s.is(item());}
    public boolean clean(ItemStack s){return is(s) && s.getComponentsPatch().isEmpty();}

    private static final class Tool extends Item {
        final Part kind;
        Tool(Part p){super(p==CUTTERS?new Properties().durability(180):p==LOCK_PROBE?new Properties().durability(108):new Properties().stacksTo(p.limit));kind=p;}
        @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(
                net.minecraft.world.level.Level w,net.minecraft.world.entity.player.Player p,net.minecraft.world.InteractionHand hand){
            var cell=p.getItemInHand(hand);
            if(kind==SPANNER && hand==net.minecraft.world.InteractionHand.MAIN_HAND && !p.isShiftKeyDown() &&
                p instanceof net.minecraft.server.level.ServerPlayer server && Combat.trigger(server))
                return net.minecraft.world.InteractionResultHolder.consume(cell);
            if(kind!=PACK || hand!=net.minecraft.world.InteractionHand.MAIN_HAND)
                return net.minecraft.world.InteractionResultHolder.pass(cell);
            if(p instanceof net.minecraft.server.level.ServerPlayer server)ReceiverMenu.open(server,cell);
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(cell,w.isClientSide);
        }
        @Override public boolean isBarVisible(ItemStack s){return kind==PACK || super.isBarVisible(s);}
        @Override public int getBarColor(ItemStack s){return kind!=PACK?super.getBarColor(s):Charge.value(s,"fe")>0?0x63d4bc:0xf67142;}
        @Override public int getBarWidth(ItemStack s){
            if(kind!=PACK)return super.getBarWidth(s);
            return Math.clamp(Math.round(13f*Charge.value(s,"fe")/Math.max(1,Charge.value(s,"capacity"))),0,13);
        }
        @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> out,TooltipFlag flags){
            if(kind==PACK)out.add(Component.literal(Charge.value(s,"fe")+" FE").withStyle(ChatFormatting.AQUA));
            out.add(Component.translatable("part.frostbases."+kind.id()).withStyle(ChatFormatting.GRAY));
            for(var plan:Pattern.values())if(plan.product==kind)
                out.add(Component.translatable("part.frostbases.solder").withStyle(ChatFormatting.GOLD));
        }
    }

    /** One implementation for hand charging, item capabilities, a dock and emergency power.
     * The capacity written on the case is a display value only. A server never trusts it. */
    static final class Charge implements IEnergyStorage {
        private final ItemStack stack;
        Charge(ItemStack stack){this.stack=stack;}
        static boolean accepts(ItemStack stack){
            return !stack.isEmpty() && stack.getCount()==1 &&
                (PACK.is(stack) || stack.is(FrostBases.DRILL.get()) || stack.is(FrostBases.FINDER.get()));
        }
        private String key(){return stack.is(FrostBases.DRILL.get())?"charge":"fe";}
        static int value(ItemStack s,String key){
            var t=s.get(DataComponents.CUSTOM_DATA);
            return t==null?0:Math.max(0,t.getUnsafe().getInt(key));
        }
        private void store(int amount){
            CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{
                t.putInt(key(),amount);
                t.putInt("capacity",getMaxEnergyStored());
            });
        }
        @Override public int getMaxEnergyStored(){
            if(!accepts(stack))return 0;
            return PACK.is(stack)?Rules.PACK.get():stack.is(FrostBases.DRILL.get())?Rules.DRILL_CAP.get():Rules.FINDER_CAP.get();
        }
        @Override public int getEnergyStored(){return Math.min(value(stack,key()),getMaxEnergyStored());}
        @Override public boolean canReceive(){return accepts(stack);}
        @Override public boolean canExtract(){return accepts(stack) && PACK.is(stack);}
        @Override public int receiveEnergy(int request,boolean simulate){
            if(request<=0 || !canReceive())return 0;
            int fe=getEnergyStored(),accepted=Math.min(request,getMaxEnergyStored()-fe);
            if(accepted>0 && !simulate)store(fe+accepted);
            return accepted;
        }
        @Override public int extractEnergy(int request,boolean simulate){
            if(request<=0 || !canExtract())return 0;
            int fe=getEnergyStored(),spent=Math.min(fe,request);
            if(spent>0 && !simulate)store(fe-spent);
            return spent;
        }
    }
}
