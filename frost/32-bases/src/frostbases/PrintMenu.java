package frostbases;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Inspect a loose print. No workstation, camera, author or live subscription. */
public final class PrintMenu extends AbstractContainerMenu {
    private final ServerPlayer reader;
    private final InteractionHand hand;
    private final UUID key;
    private final long end;
    public final byte[] image;
    public final int seconds;

    PrintMenu(int window,ServerPlayer p,InteractionHand hand,UUID key,long end){
        super(FrostBases.PRINT_MENU.get(),window);
        this.reader=p;this.hand=hand;this.key=key;this.end=end;
        image=null;seconds=0;
    }
    public PrintMenu(int window,Inventory bag,RegistryFriendlyByteBuf buf){
        super(FrostBases.PRINT_MENU.get(),window);
        reader=null;hand=null;key=null;end=0;
        image=buf.readByteArray(Impressions.BYTES);
        seconds=buf.readVarInt();
    }
    @Override public boolean stillValid(Player p){
        if(reader==null)return true;
        var service=ShelterService.forLevel(p.level());
        return reader==p && service!=null && service.player(reader) && service.store.now<end
            && Impressions.at(reader.serverLevel()).readable(key,service.store.now)
            && key.equals(Impressions.key(p.getItemInHand(hand)));
    }
    @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    @Override public void clicked(int id,int button,ClickType type,Player p){}
}
