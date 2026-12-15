package groundwork;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class TalismanMenu extends AbstractContainerMenu {
    private static final DeferredRegister<MenuType<?>> TYPES=DeferredRegister.create(Registries.MENU,"luckygroundwork");
    public static final DeferredHolder<MenuType<?>,MenuType<TalismanMenu>> TYPE=TYPES.register("talisman",
        ()->IMenuTypeExtension.create((id,inv,buf)->new TalismanMenu(id,null,null)));
    public static void register(IEventBus bus) { TYPES.register(bus); }

    private final Talisman vault;
    private final ServerPlayer owner;
    private final Vec3 origin;
    private final long readyAt;
    private long nextClick;
    private final SimpleContainer preview=new SimpleContainer(3);
    private final DataSlot capacity=addDataSlot(DataSlot.standalone());
    private final DataSlot wait=addDataSlot(DataSlot.standalone());
    private final DataSlot status=addDataSlot(DataSlot.standalone());
    private final DataSlot allowed=addDataSlot(DataSlot.standalone());
    private final DataSlot corrupt=addDataSlot(DataSlot.standalone());

    TalismanMenu(int id,Talisman vault,ServerPlayer owner) {
        super(TYPE.get(),id);
        this.vault=vault;
        this.owner=owner;
        origin=owner==null?Vec3.ZERO:owner.position();
        readyAt=owner==null?0:owner.level().getGameTime()+
            (Groundwork.protects(owner.level(),owner.blockPosition())?0:100);
        for(int i=0;i<3;i++)addSlot(new Slot(preview,i,0,0) {
            @Override public boolean mayPlace(ItemStack stack){return false;}
            @Override public boolean mayPickup(Player player){return false;}
            @Override public boolean isActive(){return false;}
        });
        if(owner!=null)refresh(0);
    }

    public ItemStack hand(){return preview.getItem(0);}
    public ItemStack saved(int i){return preview.getItem(i+1);}
    public int capacity(){return capacity.get();}
    public int waitTicks(){return wait.get();}
    public int reason(){return status.get();}
    public boolean acceptsHand(){return allowed.get()!=0;}
    public boolean unreadable(int i){return (corrupt.get() & (1<<i))!=0;}

    @Override public ItemStack quickMoveStack(Player player,int index){return ItemStack.EMPTY;}
    @Override public void clicked(int slot,int button,ClickType type,Player player) {}
    @Override public boolean stillValid(Player player) {
        return owner==null || (owner==player && vault.eligible(owner) && origin.distanceToSqr(owner.position())<=.04);
    }

    private void refresh(int reason) {
        capacity.set(vault.capacity);
        wait.set((int)Math.max(0,readyAt-owner.level().getGameTime()));
        preview.setItem(0,owner.getMainHandItem().copy());
        allowed.set(Talisman.accepts(hand())?1:0);
        int broken=0;
        for(int i=0;i<2;i++){
            var entry=Talisman.read(owner,i);
            if(entry.unreadable())broken|=1<<i;
            preview.setItem(i+1,entry.item());
        }
        corrupt.set(broken);
        status.set(reason);
    }

    @Override public void broadcastChanges() {
        if(owner!=null) {
            wait.set((int)Math.max(0,readyAt-owner.level().getGameTime()));
            if(!ItemStack.matches(hand(),owner.getMainHandItem()))refresh(0);
        }
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player,int id) {
        if(id<0 || id>=4 || owner==null || player!=owner || owner.containerMenu!=this
                || !stillValid(player) || !getCarried().isEmpty())return false;
        long now=owner.level().getGameTime();
        if(now<readyAt || now<nextClick)return false;
        int slot=id%2;
        boolean withdraw=id>=2;
        if(unreadable(slot))return false;
        // Separate button IDs make repeated packets idempotent. Validate the preview again server-side.
        nextClick=now+5;
        int result=vault.transfer(owner,slot,withdraw,withdraw?saved(slot):hand());
        refresh(result);
        broadcastFullState();
        return true;
    }
}
