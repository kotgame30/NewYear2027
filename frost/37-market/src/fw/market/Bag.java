package fw.market;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Copies only carried stacks and the off hand. Armor, storage and worn packs are never purses. */
public final class Bag {
    private final ItemStack[] slots=new ItemStack[37];
    private boolean vacatedHand;
    private Outfit worn;
    Outfit change(){return worn;}
    void tailor(ItemStack before,ItemStack after){
        if(worn!=null)throw new IllegalStateException("Two alterations in one order");
        worn=new Outfit(before.copy(),after.copy());
    }
    private final java.util.UUID actor;
    // Transient only. Quotes, previews and aborted transactions discard these with their Bag.
    private int paid,received;
    void playReceipt(ServerPlayer p){
        CoinSounds.queue(p,CoinSounds.Cue.PAY,paid);
        CoinSounds.queue(p,CoinSounds.Cue.EARN,received);
    }
    /** A personal barter may reuse a hand it actually emptied. Normal rewards never equip an item. */
    void reuseOffhand(){vacatedHand=slots[36].isEmpty();}
    static int real(int i){return i==36?Inventory.SLOT_OFFHAND:i;}
    private Bag(ServerPlayer p){
        actor=p.getUUID();
        for(int i=0;i<37;i++)slots[i]=p.getInventory().getItem(real(i)).copy();
    }
    public static Bag of(ServerPlayer p){return new Bag(p);}
    public ItemStack get(int i){return slots[i];}
    void set(int i,ItemStack s){slots[i]=s.copy();}
    boolean matches(ServerPlayer p){
        for(int i=0;i<37;i++)if(!ItemStack.matches(slots[i],p.getInventory().getItem(real(i))))return false;
        return true;
    }
    void apply(ServerPlayer p){
        if(worn!=null)worn.apply(p);
        for(int i=0;i<37;i++){
            if(!ItemStack.matches(p.getInventory().getItem(real(i)),slots[i]))
                p.getInventory().setItem(real(i),slots[i].copy());
        }
        p.getInventory().setChanged();
    }
    boolean valid(ServerPlayer p){
        if(worn!=null&&!worn.valid(p))return false;
        for(var s:slots)if(!s.isEmpty()){
            if(s.getCount()>s.getMaxStackSize())return false;
            var raw=s.save(p.registryAccess());
            var roundtrip=ItemStack.parse(p.registryAccess(),raw);
            // Traveler's Backpack trims trailing empty slots. Compare the canonical serialized form.
            if(roundtrip.isEmpty()||!raw.equals(roundtrip.get().save(p.registryAccess())))return false;
        }
        return true;
    }
    int loose(){int n=0;for(var s:slots)if(Cash.isCoin(s))n+=s.getCount();return n;}
    public int balance(){int n=loose();for(var s:slots)n+=Cash.inside(s);return n;}
    public String funds(){int n=balance();return "Доступно "+n+" · россыпью "+loose()+" · в кошельках "+(n-loose())+holdText();}
    int held(){return MarketCash.reserved(actor)+Consignments.held(actor)+(Ledger.data()!=null?BoardOrders.held(actor):0);}
    String holdText(){int n=held();return n==0?"":" · удержано "+n;}
    int removeLoose(int n){
        for(var s:slots)if(n>0&&Cash.isCoin(s)){
            int k=Math.min(n,s.getCount());s.shrink(k);n-=k;
        }
        return n;
    }
    public boolean pay(int n){
        if(n<0||balance()<n)return false;
        int amount=n;
        n=removeLoose(n);
        for(var s:slots)if(n>0&&Cash.inside(s)>0){
            int k=Math.min(n,Cash.inside(s));Cash.put(s,Cash.inside(s)-k);n-=k;
        }
        if(n==0)paid+=amount;
        return n==0;
    }
    public boolean credit(int n){
        if(n<0||n>Cash.CAP*37)return false;
        int amount=n;
        for(var s:slots)if(n>0&&Cash.wallet(s)){
            int k=Math.min(n,Cash.CAP-Cash.inside(s));Cash.put(s,Cash.inside(s)+k);n-=k;
        }
        if(!coins(n))return false;
        received+=amount;
        return true;
    }
    boolean coins(int n){
        while(n>0){int k=Math.min(n,64);if(!add(Cash.coin(k)))return false;n-=k;}
        return n==0;
    }
    public int count(ItemStack t){
        int n=0;for(var s:slots)if(!s.isEmpty()&&ItemStack.isSameItemSameComponents(s,t))n+=s.getCount();return n;
    }
    public boolean take(ItemStack t,int n){
        if(n<0||count(t)<n)return false;
        for(var s:slots)if(n>0&&ItemStack.isSameItemSameComponents(s,t)){
            int k=Math.min(s.getCount(),n);s.shrink(k);n-=k;
        }
        return n==0;
    }
    public boolean add(ItemStack stack){
        if(stack.isEmpty())return true;
        int n=stack.getCount(),mx=stack.getMaxStackSize();
        for(var s:slots)if(n>0&&!s.isEmpty()&&ItemStack.isSameItemSameComponents(s,stack)){
            int k=Math.min(n,mx-s.getCount());if(k>0){s.grow(k);n-=k;}
        }
        for(int i=0;i<(vacatedHand?37:36)&&n>0;i++)if(slots[i].isEmpty()){
            int k=Math.min(n,mx);slots[i]=stack.copyWithCount(k);n-=k;
        }
        return n==0;
    }
}
