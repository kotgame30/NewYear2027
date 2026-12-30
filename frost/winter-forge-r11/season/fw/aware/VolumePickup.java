package fw.aware;

import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Cosmetic, local observer. Only the server's existing book-use path can unlock a chapter. */
@EventBusSubscriber(modid="frosteye", value=Dist.CLIENT)
public final class VolumePickup {
    private VolumePickup(){}

    private static LocalPlayer owner;
    private static ClientLevel world;
    private static final int[] count=new int[Chapters.CAP],peak=new int[Chapters.CAP];
    private static final int[] lastHeld=new int[Chapters.CAP],quietUntil=new int[Chapters.CAP];
    private static final int RETURN_TICKS=20*30, REPEAT_TICKS=20*6;

    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event){
        owner=null;
        world=null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        observe(Minecraft.getInstance());
    }

    // A book can arrive and be used between two post-tick samples.
    @SubscribeEvent(receiveCanceled=true)
    public static void using(PlayerInteractEvent.RightClickItem event){
        if(event.getEntity() instanceof LocalPlayer && Codex.volumeId(event.getItemStack())>0)
            observe(Minecraft.getInstance());
    }

    private static void observe(Minecraft mc){
        LocalPlayer p=mc.player;
        if(p==null||mc.level==null||!p.isAlive()){
            owner=null;
            world=null;
            return;
        }
        boolean first=p!=owner||mc.level!=world;
        // The server increments the menu state before sending initial contents.
        // An empty, unsynchronised login inventory must not become the baseline.
        if(first&&p.inventoryMenu.getStateId()==0)return;
        boolean silent=first||p.isCreative()||p.isSpectator()||mc.screen instanceof ReceivingLevelScreen;
        // Compare the settled player inventory across the whole container session.
        // The server returns a held cursor stack to it on close, or drops it if full.
        // Never count a recipe preview, a chest slot, or a temporarily lifted item.
        if(!silent&&(p.containerMenu!=p.inventoryMenu||mc.screen instanceof AbstractContainerScreen<?>))return;
        owner=p;
        world=mc.level;
        Arrays.fill(count,0);
        var inv=p.getInventory();
        for(int slot=0;slot<inv.getContainerSize();slot++){
            var stack=inv.getItem(slot);
            int root=Codex.volumeId(stack);
            if(root>0&&Chapters.root(root))count[root]+=stack.getCount();
        }
        for(var book:Chapters.books){
            int id=book.id();
            if(silent){
                peak[id]=count[id];
                lastHeld[id]=p.tickCount;
                quietUntil[id]=0;
            }else if(gained(id,count[id],p.tickCount)){
                VolumeScene.acquired(id);
            }
        }
    }

    private static boolean gained(int id,int now,int tick){
        // Keep the previous high-water mark briefly so dropping and retrieving
        // the same copy or reorganising a chest cannot repeatedly start a scene.
        if(now<peak[id]&&tick-lastHeld[id]<RETURN_TICKS)return false;
        boolean added=now>peak[id];
        peak[id]=now;
        lastHeld[id]=tick;
        if(!added||tick<quietUntil[id])return false;
        quietUntil[id]=tick+REPEAT_TICKS;
        return true;
    }
}
