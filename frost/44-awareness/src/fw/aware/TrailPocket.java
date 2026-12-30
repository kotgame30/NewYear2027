package fw.aware;

import com.tiviacz.travelersbackpack.capability.AttachmentUtils;
import com.tiviacz.travelersbackpack.inventory.menu.BackpackBaseMenu;
import com.tiviacz.travelersbackpack.inventory.menu.slot.BackpackSlotItemHandler;
import com.tiviacz.travelersbackpack.items.TravelersBackpackItem;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import northatlas.SurvivalSkills;

/** Extra rows belong to the worn item. Never resize the mod's own tier-dependent inventory. */
public final class TrailPocket extends SimpleContainer {
    private static final String TAG="fwTrailPocket";
    public static final int BASE=9,SIZE=13;
    private final BackpackBaseMenu menu;

    public TrailPocket(BackpackBaseMenu menu){
        super(SIZE);this.menu=menu;
        if(!attached()||menu.player.level().isClientSide)return;
        var tag=data();
        if(tag.contains(TAG)){
            var items=NonNullList.withSize(SIZE,ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag.getCompound(TAG),items,menu.player.registryAccess());
            for(int i=0;i<SIZE;i++)setItem(i,items.get(i));
        }
        addListener(ignored->save());
    }
    private CompoundTag data(){
        return menu.getWrapper().getBackpackStack().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
    }
    private boolean attached(){
        var pack=menu.getWrapper();var user=menu.player;
        return pack.getScreenID()==2&&pack.isOwner(user)&&pack.getBackpackStack().getItem() instanceof TravelersBackpackItem
            &&(user.level().isClientSide||AttachmentUtils.getWearingBackpack(user)==pack.getBackpackStack());
    }
    private void save(){
        if(!attached())return;
        var root=data();
        if(isEmpty())root.remove(TAG);
        else{
            var items=NonNullList.withSize(SIZE,ItemStack.EMPTY);
            for(int i=0;i<SIZE;i++)items.set(i,getItem(i));
            root.put(TAG,ContainerHelper.saveAllItems(new CompoundTag(),items,menu.player.registryAccess()));
        }
        menu.getWrapper().setData(DataComponents.CUSTOM_DATA,root.isEmpty()?null:CustomData.of(root));
    }
    public int capacity(){return attached()?Trail.active(menu.player,SurvivalSkills.PORTER)*3:0;}
    public int extra(){return attached()?Trail.active(menu.player,9)*2:0;}
    public int shown(){
        int n=capacity();
        for(int i=BASE-1;i>=n;i--)if(!getItem(i).isEmpty())return (i/3+1)*3;
        return n;
    }
    public int extrasShown(){
        int n=extra();
        for(int i=SIZE-1;i>=BASE+n;i--)if(!getItem(i).isEmpty())return ((i-BASE)/2+1)*2;
        return n;
    }
    public static boolean provision(ItemStack s){
        return s.has(DataComponents.FOOD)&&s.getUseAnimation()==net.minecraft.world.item.UseAnim.EAT||
            s.is(net.minecraft.world.item.Items.BOWL)||s.is(net.minecraft.world.item.Items.CAMPFIRE)||
            s.is(net.minecraft.world.item.Items.SOUL_CAMPFIRE)||s.is(Supplies.TENT.get())||s.is(Supplies.SOUP.get())||
            s.is(Supplies.POT_ITEM.get())||s.getItem() instanceof net.minecraft.world.item.BedItem;
    }
    public static boolean occupied(Player p){
        var bag=AttachmentUtils.getWearingBackpack(p);
        if(bag==null||bag.isEmpty()||!bag.has(DataComponents.CUSTOM_DATA))return false;
        var tag=Alchemy.data(bag).getCompound(TAG);if(tag.isEmpty())return false;
        for(var item:tag.getList("Items",10))if(((CompoundTag)item).getByte("Slot")>=BASE)return true;
        return false;
    }
    public final class Cell extends Slot {
        public Cell(int i,int x,int y){super(TrailPocket.this,i,x,y);}
        public boolean unlocked(){int i=getSlotIndex();return i<BASE?i<capacity():i-BASE<extra();}
        public boolean isActive(){return unlocked()||hasItem();}
        public boolean mayPlace(ItemStack s){
            return unlocked()&&!s.isEmpty()&&(getSlotIndex()<BASE||provision(s))&&!(s.getItem() instanceof TravelersBackpackItem)
                &&s.getItem().canFitInsideContainerItems()&&BackpackSlotItemHandler.isItemValid(s);
        }
        public boolean mayPickup(Player p){return p==menu.player&&attached()&&!p.isSpectator();}
    }
}
